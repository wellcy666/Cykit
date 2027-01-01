package com.cykit;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 「存入分类假人」：纯客户端箱子暂存界面 + 自动存入任务。
 *
 * <p>玩家把背包物品整组移入暂存箱（本地快照，不动真实背包），点「确定存入」后：
 * 按物品在创造栏的全局序号召唤假人（ai&lt;序号&gt;；有同名假人在线则拒绝），
 * 再右键假人打开 GCA 假人背包菜单，用 Shift-点击（QUICK_MOVE）把暂存箱里的物品依次移进假人背包，
 * 关掉菜单后处理下一个假人。
 */
public final class CykitBotStorage {

    private CykitBotStorage() {
    }

    // ---- 自动存入任务（客户端 tick 驱动）----
    public static final class Job {

        private enum State { SPAWN, OPEN, MOVE, CLOSE, KILL, BETWEEN }

        private static final class Entry {
            final int index;
            final String botName;
            final List<ItemStack> stacks;
            final List<ItemStack> deposited = new ArrayList<>();

            Entry(int index, String botName, List<ItemStack> stacks) {
                this.index = index;
                this.botName = botName;
                this.stacks = stacks;
            }
        }

        private static final ArrayDeque<Entry> QUEUE = new ArrayDeque<>();
        private static final List<String> DONE = new ArrayList<>();
        private static final List<String> MISSING = new ArrayList<>();
        private static Entry current;
        private static State state = State.SPAWN;
        private static boolean running = false;
        private static int waitTicks = 0;
        private static int cooldown = 0;
        private static int stackPos = 0;
        private static int menuId = -1;
        private static String resolvedName = "";
        private static final java.util.HashSet<String> PRE_EXISTING = new java.util.HashSet<>();
        private static final java.util.HashSet<String> USED_NAMES = new java.util.HashSet<>();
        /** 每个 stack 是否已处理（已移入或背包找不到）。 */
        private static boolean[] done = new boolean[0];
        /** 已发出的 Shift 点击：源槽位 → 该 stack。 */
        private static final LinkedHashMap<Integer, Pending> PENDING = new LinkedHashMap<>();
        /** 点击发出后最多等多少 tick 仍无槽位变化，就判定假人背包已满。 */
        private static final int MAX_CONFIRM_WAIT = 10;

        private static final class Pending {
            final int stackIndex;
            final ItemStack wanted;
            int age;

            Pending(int stackIndex, ItemStack wanted) {
                this.stackIndex = stackIndex;
                this.wanted = wanted;
            }
        }

        private Job() {
        }

        public static boolean isRunning() {
            return running;
        }

        public static void start(LinkedHashMap<Integer, List<ItemStack>> plan) {
            if (running) {
                feedback("§e[CY] 已有存入任务正在进行中");
                return;
            }
            QUEUE.clear();
            DONE.clear();
            MISSING.clear();
            USED_NAMES.clear();
            PENDING.clear();
            done = new boolean[0];
            for (Map.Entry<Integer, List<ItemStack>> e : plan.entrySet()) {
                String baseName = CykitItemBots.PREFIX + e.getKey();
                USED_NAMES.add(baseName);
                QUEUE.add(new Entry(e.getKey(), baseName, e.getValue()));
            }
            running = true;
            current = null;
            menuId = -1;
            nextBot();
        }

        private static void nextBot() {
            current = QUEUE.poll();
            if (current == null) {
                finish();
                return;
            }
            state = State.SPAWN;
            waitTicks = 0;
            cooldown = 0;
            stackPos = 0;
            resolvedName = "";
            PRE_EXISTING.clear();
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.player.connection == null) {
                abort("已离线，存入中断");
                return;
            }
            if (mc.level != null) {
                for (Player p : mc.level.players()) {
                    PRE_EXISTING.add(p.getGameProfile().name().toLowerCase(java.util.Locale.ROOT));
                }
            }
            mc.player.connection.sendCommand("player " + current.botName + " spawn");
        }

        /** 当前假人背包满了：关菜单、记录已存入部分、安排同序号顺延假人（ai9_1…），然后让当前假人下线。 */
        private static void handleFull(Minecraft mc) {
            String curName = resolvedName.isEmpty() ? current.botName : resolvedName;
            if (!current.deposited.isEmpty()) {
                DONE.add(curName);
                CykitBotHistory.addRecord(curName, current.deposited);
            }
            List<ItemStack> remaining = new ArrayList<>();
            for (int i = 0; i < current.stacks.size(); i++) {
                if (i >= done.length || !done[i]) {
                    remaining.add(current.stacks.get(i));
                }
            }
            mc.player.connection.send(new ServerboundContainerClosePacket(menuId));
            if (mc.screen instanceof AbstractContainerScreen<?>) {
                mc.setScreen(null);
            }
            // 同序号顺延：ai9 → ai9_1 → ai9_2…（跳过已在线/本次已用）
            String nextName = CykitItemBots.nextFreeName(mc, current.index, USED_NAMES);
            USED_NAMES.add(nextName);
            QUEUE.addFirst(new Entry(current.index, nextName, remaining));
            feedback("§e[CY] 假人 " + curName + " 背包已满，改存到 " + nextName);
            PENDING.clear();
            done = new boolean[0];
            state = State.KILL;
            cooldown = 3;
        }

        private static void finish() {
            running = false;
            current = null;
            StringBuilder sb = new StringBuilder("§a[CY] 存入完成（假人已下线）：");
            if (DONE.isEmpty()) {
                sb.append("§e没有存入任何假人");
            } else {
                sb.append("§f").append(String.join(", ", DONE));
            }
            if (!MISSING.isEmpty()) {
                sb.append(" §c未找到物品: ").append(String.join(", ", MISSING));
            }
            feedback(sb.toString());
            QUEUE.clear();
        }

        private static void abort(String reason) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && mc.screen instanceof AbstractContainerScreen<?> && menuId >= 0) {
                mc.player.connection.send(new ServerboundContainerClosePacket(menuId));
                mc.setScreen(null);
            }
            feedback("§c[CY] " + reason);
            running = false;
            current = null;
            menuId = -1;
            PENDING.clear();
            done = new boolean[0];
            QUEUE.clear();
        }

        private static void feedback(String msg) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                mc.player.displayClientMessage(Component.literal(msg), false);
            }
        }

        private static boolean isPending(int stackIndex) {
            for (Pending pend : PENDING.values()) {
                if (pend.stackIndex == stackIndex) {
                    return true;
                }
            }
            return false;
        }

        private static Entity findBot(Minecraft mc, String name) {
            if (mc.level == null) {
                return null;
            }
            // 服务器可能给假人自动加前后缀/改大小写（GCA 前缀规则等）：
            // 先按各种变体不区分大小写精确匹配，再退回「新出现且名字包含该名」的玩家
            String base = name.toLowerCase(java.util.Locale.ROOT);
            List<String> variants = new ArrayList<>();
            for (String v : CykitItemBots.nameVariants(name)) {
                variants.add(v.toLowerCase(java.util.Locale.ROOT));
            }
            for (Player p : mc.level.players()) {
                String n = p.getGameProfile().name();
                String lower = n.toLowerCase(java.util.Locale.ROOT);
                if (variants.contains(lower) || lower.endsWith("_" + base)) {
                    if (!PRE_EXISTING.contains(lower)) {
                        resolvedName = n;
                        return p;
                    }
                }
            }
            for (Player p : mc.level.players()) {
                String n = p.getGameProfile().name();
                String lower = n.toLowerCase(java.util.Locale.ROOT);
                if (!PRE_EXISTING.contains(lower) && lower.contains(base)) {
                    resolvedName = n;
                    return p;
                }
            }
            return null;
        }

        /** 玩家（viewer）自己的背包槽位：按槽位容器是否就是玩家背包来识别；skip 里的槽已被本批点击占用。 */
        private static int findPlayerSlot(Minecraft mc, AbstractContainerMenu menu, ItemStack wanted, Set<Integer> skip) {
            Inventory inv = mc.player != null ? mc.player.getInventory() : null;
            if (inv == null) {
                return -1;
            }
            int n = menu.slots.size();
            for (int i = 0; i < n; i++) {
                if (skip.contains(i)) {
                    continue;
                }
                Slot slot = menu.slots.get(i);
                if (slot.container != inv) {
                    continue;
                }
                ItemStack s = slot.getItem();
                if (!s.isEmpty() && ItemStack.isSameItemSameComponents(s, wanted) && s.getCount() == wanted.getCount()) {
                    return i;
                }
            }
            for (int i = 0; i < n; i++) {
                if (skip.contains(i)) {
                    continue;
                }
                Slot slot = menu.slots.get(i);
                if (slot.container != inv) {
                    continue;
                }
                ItemStack s = slot.getItem();
                if (!s.isEmpty() && ItemStack.isSameItemSameComponents(s, wanted)) {
                    return i;
                }
            }
            return -1;
        }

        public static void tick(Minecraft mc) {
            if (!running) {
                return;
            }
            if (mc.player == null || mc.level == null) {
                abort("已离开世界，存入中断");
                return;
            }
            if (current == null) {
                if (QUEUE.isEmpty()) {
                    finish();
                } else {
                    nextBot();
                }
                return;
            }
            switch (state) {
                case SPAWN -> {
                    Entity bot = findBot(mc, current.botName);
                    if (bot != null) {
                        state = State.OPEN;
                        waitTicks = 0;
                        // 右键假人：GCA 收到交互包后会打开假人背包菜单
                        double half = Math.max(0.5, bot.getBbHeight() * 0.5);
                        mc.player.connection.send(ServerboundInteractPacket.createInteractionPacket(
                                bot, false, InteractionHand.MAIN_HAND, new Vec3(0.0, half, 0.0)));
                    } else if (++waitTicks > 160) {
                        abort("召唤假人 " + current.botName + " 超时，存入中断");
                    }
                }
                case OPEN -> {
                    if (mc.screen instanceof AbstractContainerScreen<?> acs && acs.getMenu().slots.size() >= 90) {
                        menuId = acs.getMenu().containerId;
                        state = State.MOVE;
                        stackPos = 0;
                        cooldown = 1;
                        waitTicks = 0;
                        PENDING.clear();
                        done = new boolean[current.stacks.size()];
                    } else if (++waitTicks > 120) {
                        abort("打开假人 " + current.botName + " 背包超时（确认服务器装了 GCA 且开启了假人背包规则）");
                    }
                }
                case MOVE -> {
                    if (!(mc.screen instanceof AbstractContainerScreen<?> acs)
                            || acs.getMenu().containerId != menuId) {
                        abort("假人背包被关闭，存入中断");
                        return;
                    }
                    if (cooldown > 0) {
                        cooldown--;
                        return;
                    }
                    AbstractContainerMenu menu = acs.getMenu();
                    boolean anyMoved = false;
                    // 1) 核对已发出的批次：源槽一变（空/变少/换物）就记成功
                    Iterator<Map.Entry<Integer, Pending>> it = PENDING.entrySet().iterator();
                    while (it.hasNext()) {
                        Map.Entry<Integer, Pending> e = it.next();
                        int slot = e.getKey();
                        Pending pend = e.getValue();
                        ItemStack after = slot >= 0 && slot < menu.slots.size()
                                ? menu.slots.get(slot).getItem() : ItemStack.EMPTY;
                        boolean moved = after.isEmpty()
                                || !ItemStack.isSameItemSameComponents(after, pend.wanted)
                                || after.getCount() < pend.wanted.getCount();
                        if (moved) {
                            done[pend.stackIndex] = true;
                            current.deposited.add(pend.wanted.copy());
                            it.remove();
                            anyMoved = true;
                        } else {
                            pend.age++;
                        }
                    }
                    // 2) 有等待超时且整轮毫无进展 → 假人背包已满
                    boolean stalled = false;
                    for (Pending pend : PENDING.values()) {
                        if (pend.age > MAX_CONFIRM_WAIT) {
                            stalled = true;
                            break;
                        }
                    }
                    if (stalled && !anyMoved) {
                        handleFull(mc);
                        return;
                    }
                    // 3) 同 tick 把剩余 stack 的 Shift 点击一次性全发出去（各占不同源槽，服务器按序处理）
                    if (!stalled) {
                        for (int i = 0; i < current.stacks.size(); i++) {
                            if (done[i] || isPending(i)) {
                                continue;
                            }
                            ItemStack wanted = current.stacks.get(i);
                            int slotId = findPlayerSlot(mc, menu, wanted, PENDING.keySet());
                            if (slotId < 0) {
                                MISSING.add(wanted.getHoverName().getString() + "×" + wanted.getCount());
                                done[i] = true;
                                continue;
                            }
                            mc.gameMode.handleInventoryMouseClick(menuId, slotId, 0, ClickType.QUICK_MOVE, mc.player);
                            PENDING.put(slotId, new Pending(i, wanted));
                        }
                    }
                    // 4) 全部处理完
                    boolean allDone = PENDING.isEmpty();
                    if (allDone) {
                        for (int i = 0; i < current.stacks.size(); i++) {
                            if (!done[i]) {
                                allDone = false;
                                break;
                            }
                        }
                    }
                    if (allDone) {
                        state = State.CLOSE;
                        cooldown = 1;
                    }
                }
                case CLOSE -> {
                    if (cooldown > 0) {
                        cooldown--;
                        return;
                    }
                    mc.player.connection.send(new ServerboundContainerClosePacket(menuId));
                    if (mc.screen instanceof AbstractContainerScreen<?>) {
                        mc.setScreen(null);
                    }
                    String actualName = resolvedName.isEmpty() ? current.botName : resolvedName;
                    DONE.add(actualName);
                    CykitBotHistory.addRecord(actualName, current.deposited);
                    state = State.KILL;
                    cooldown = 3; // 等服务器处理完关容器/物品落盘后，再让假人下线
                }
                case KILL -> {
                    if (cooldown > 0) {
                        cooldown--;
                        return;
                    }
                    String name = resolvedName.isEmpty() ? current.botName : resolvedName;
                    // 存完让假人下线（Carpet kill 会让假人退出并保存背包）
                    mc.player.connection.sendCommand("player " + name + " kill");
                    current = null;
                    resolvedName = "";
                    menuId = -1;
                    state = State.BETWEEN;
                    waitTicks = 0;
                }
                case BETWEEN -> {
                    if (++waitTicks >= 1) {
                        nextBot();
                    }
                }
            }
        }
    }

    // ---- 纯客户端暂存箱界面 ----
    public static final class StorageScreen extends Screen {

        private static final int CELL = 18;
        private static final int CHEST_ROWS = 6;
        private static final int INV_ROWS = 3;
        private static final int CHEST_SLOTS = CHEST_ROWS * 9;
        private static final int TOTAL_SLOTS = CHEST_SLOTS + 36;
        private static final int ACCENT = 0xFF67D6C4;

        private final ItemStack[] chest = new ItemStack[CHEST_SLOTS];
        private final ItemStack[] inv = new ItemStack[36];
        private ItemStack cursor = ItemStack.EMPTY;
        private String message = "";
        private boolean messageError = false;
        private boolean shiftDragging = false;
        private final java.util.HashSet<Integer> dragVisited = new java.util.HashSet<>();

        private int panelX;
        private int panelY;
        private int panelW;
        private int panelH;
        private int gridX;
        private int chestY;
        private int invY;
        private int hotbarY;
        private int btnY;
        private int infoY;

        public StorageScreen() {
            super(Component.literal("存入分类假人"));
            for (int i = 0; i < CHEST_SLOTS; i++) {
                chest[i] = ItemStack.EMPTY;
            }
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                for (int i = 0; i < 36; i++) {
                    inv[i] = mc.player.getInventory().getItem(i).copy();
                }
            } else {
                for (int i = 0; i < 36; i++) {
                    inv[i] = ItemStack.EMPTY;
                }
            }
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }

        @Override
        protected void init() {
            int gridW = 9 * CELL;
            panelW = gridW + 28;
            panelH = 6 + 14 + 4 + CHEST_ROWS * CELL + 6 + INV_ROWS * CELL + 2 + CELL + 8 + 14 + 4 + 10 + 6;
            panelX = (width - panelW) / 2;
            panelY = Math.max(2, (height - panelH) / 2);
            gridX = panelX + 14;
            chestY = panelY + 6 + 14 + 4;
            invY = chestY + CHEST_ROWS * CELL + 6;
            hotbarY = invY + INV_ROWS * CELL + 2;
            btnY = hotbarY + CELL + 8;
            infoY = btnY + 14 + 4;
        }

        private int historyX() {
            return panelX + panelW - 10 - 38;
        }

        private int dropAllX() {
            return historyX() - 4 - 46;
        }

        private boolean inHistory(double mx, double my) {
            return mx >= historyX() && mx < historyX() + 38 && my >= panelY + 5 && my < panelY + 17;
        }

        private boolean inDropAll(double mx, double my) {
            return mx >= dropAllX() && mx < dropAllX() + 46 && my >= panelY + 5 && my < panelY + 17;
        }

        /** 把玩家背包里的物品全部搬进暂存箱（填到暂存箱满）。 */
        private void dropAllFromInv() {
            for (int i = 0; i < 36; i++) {
                if (inv[i].isEmpty()) {
                    continue;
                }
                for (int j = 0; j < CHEST_SLOTS; j++) {
                    if (chest[j].isEmpty()) {
                        chest[j] = inv[i];
                        inv[i] = ItemStack.EMPTY;
                        break;
                    }
                }
            }
        }

        private int confirmX() {
            return gridX;
        }

        private int clearX() {
            return gridX + 66;
        }

        private int cancelX() {
            return gridX + 116;
        }

        private boolean inConfirm(double mx, double my) {
            return mx >= confirmX() && mx < confirmX() + 62 && my >= btnY && my < btnY + 14;
        }

        private boolean inClear(double mx, double my) {
            return mx >= clearX() && mx < clearX() + 44 && my >= btnY && my < btnY + 14;
        }

        private boolean inCancel(double mx, double my) {
            return mx >= cancelX() && mx < cancelX() + 46 && my >= btnY && my < btnY + 14;
        }

        /** 返回鼠标下的槽位：0..53 暂存箱，54..80 背包主区，81..89 快捷栏；-1 无。 */
        private int slotAt(double mx, double my) {
            if (mx >= gridX && mx < gridX + 9 * CELL) {
                int col = (int) ((mx - gridX) / CELL);
                if (my >= chestY && my < chestY + CHEST_ROWS * CELL) {
                    return (int) ((my - chestY) / CELL) * 9 + col;
                }
                if (my >= invY && my < invY + INV_ROWS * CELL) {
                    return CHEST_SLOTS + (int) ((my - invY) / CELL) * 9 + col;
                }
                if (my >= hotbarY && my < hotbarY + CELL) {
                    return CHEST_SLOTS + INV_ROWS * 9 + col;
                }
            }
            return -1;
        }

        private int slotX(int id) {
            if (id < CHEST_SLOTS) {
                return gridX + (id % 9) * CELL;
            }
            int i = id - CHEST_SLOTS;
            return gridX + (i >= 27 ? i - 27 : i % 9) * CELL;
        }

        private int slotY(int id) {
            if (id < CHEST_SLOTS) {
                return chestY + (id / 9) * CELL;
            }
            int i = id - CHEST_SLOTS;
            if (i < 27) {
                return invY + (i / 9) * CELL;
            }
            return hotbarY;
        }

        private ItemStack getSlot(int id) {
            if (id < CHEST_SLOTS) {
                return chest[id];
            }
            int i = id - CHEST_SLOTS;
            return i < 27 ? inv[9 + i] : inv[i - 27];
        }

        private void setSlot(int id, ItemStack stack) {
            if (id < CHEST_SLOTS) {
                chest[id] = stack;
            } else {
                int i = id - CHEST_SLOTS;
                if (i < 27) {
                    inv[9 + i] = stack;
                } else {
                    inv[i - 27] = stack;
                }
            }
        }

        /** 左上角暂存箱是否还有物品。 */
        private int chestCount() {
            int n = 0;
            for (ItemStack s : chest) {
                if (!s.isEmpty()) {
                    n++;
                }
            }
            return n;
        }

        private void clearChestToInv() {
            for (int i = 0; i < CHEST_SLOTS; i++) {
                if (chest[i].isEmpty()) {
                    continue;
                }
                int free = -1;
                for (int j = 0; j < 36; j++) {
                    if (inv[j].isEmpty()) {
                        free = j;
                        break;
                    }
                }
                if (free < 0) {
                    break;
                }
                inv[free] = chest[i];
                chest[i] = ItemStack.EMPTY;
            }
        }

        private void confirm() {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) {
                return;
            }
            if (cursor != null && !cursor.isEmpty()) {
                setError("鼠标上还拿着物品，先放回背包或暂存箱");
                return;
            }
            Map<Item, Integer> numbers = CykitItemBots.globalNumbers();
            LinkedHashMap<Integer, List<ItemStack>> plan = new LinkedHashMap<>();
            for (ItemStack st : chest) {
                if (st == null || st.isEmpty()) {
                    continue;
                }
                // 潜影盒按内容物归类：只装一种物品时按该物品的全局序号存入
                Item kind = st.getItem();
                if (CykitShulker.isShulker(st)) {
                    ItemStack content = CykitShulker.singleTypeContent(st);
                    if (content.isEmpty()) {
                        setError("潜影盒「" + st.getHoverName().getString() + "」里需要只有一种物品");
                        return;
                    }
                    kind = content.getItem();
                }
                int idx = numbers.getOrDefault(kind, 0);
                if (idx <= 0) {
                    setError("物品「" + st.getHoverName().getString() + "」不在创造栏中，无法确定全局序号");
                    return;
                }
                plan.computeIfAbsent(idx, k -> new ArrayList<>()).add(st.copy());
            }
            if (plan.isEmpty()) {
                setError("暂存箱是空的，先把要存的物品放进来");
                return;
            }
            List<String> online = new ArrayList<>();
            for (Integer idx : plan.keySet()) {
                if (CykitItemBots.isOnline(mc, CykitItemBots.PREFIX + idx)) {
                    online.add(CykitItemBots.PREFIX + idx);
                }
            }
            if (!online.isEmpty()) {
                setError("以下假人已在线，无法存入：" + String.join(", ", online));
                return;
            }
            mc.setScreen(null);
            Job.start(plan);
        }

        /** Shift 快速移动：背包 ↔ 暂存箱，放入对面第一个空槽。 */
        private void quickMove(int id) {
            ItemStack st = getSlot(id);
            if (st == null || st.isEmpty()) {
                return;
            }
            if (id < CHEST_SLOTS) {
                for (int j = 0; j < 36; j++) {
                    if (inv[j].isEmpty()) {
                        inv[j] = st;
                        setSlot(id, ItemStack.EMPTY);
                        message = "";
                        messageError = false;
                        return;
                    }
                }
                setError("背包已满，放不回去");
            } else {
                for (int j = 0; j < CHEST_SLOTS; j++) {
                    if (chest[j].isEmpty()) {
                        chest[j] = st;
                        setSlot(id, ItemStack.EMPTY);
                        message = "";
                        messageError = false;
                        return;
                    }
                }
                setError("暂存箱已满");
            }
        }

        private void setError(String msg) {
            message = msg;
            messageError = true;
        }

        private void setHint(String msg) {
            message = msg;
            messageError = false;
        }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            this.renderBackground(g, mouseX, mouseY, partialTick);
            super.render(g, mouseX, mouseY, partialTick);

            // 卡片
            g.fill(panelX - 4, panelY + 4, panelX + panelW + 4, panelY + panelH + 6, 0x66000000);
            roundFill(g, panelX - 1, panelY - 1, panelW + 2, panelH + 2, 0xFF3A4150);
            roundFill(g, panelX, panelY, panelW, panelH, 0xFF1C1F25);

            // 标题
            g.fill(panelX + 10, panelY + 8, panelX + 12, panelY + 17, ACCENT);
            g.drawString(font, "存入分类假人", panelX + 16, panelY + 7, 0xFFF2F4F8);
            boolean hoverHistory = inHistory(mouseX, mouseY);
            int histX = historyX();
            roundFill(g, histX, panelY + 5, 38, 12, hoverHistory ? 0xFF38455A : 0xFF2A303A);
            String histLabel = "历史";
            g.drawString(font, histLabel, histX + (38 - font.width(histLabel)) / 2, panelY + 7,
                    hoverHistory ? ACCENT : 0xFFD5DDE8);
            boolean hoverDrop = inDropAll(mouseX, mouseY);
            int dropX = dropAllX();
            roundFill(g, dropX, panelY + 5, 46, 12, hoverDrop ? 0xFF38455A : 0xFF2A303A);
            String dropLabel = "全部放入";
            g.drawString(font, dropLabel, dropX + (46 - font.width(dropLabel)) / 2, panelY + 7,
                    hoverDrop ? ACCENT : 0xFFD5DDE8);
            String cnt = chestCount() + " 格";
            g.drawString(font, "§7" + cnt, dropX - 6 - font.width(cnt), panelY + 7, 0xFF9AA4B2);

            int hoverSlot = slotAt(mouseX, mouseY);
            for (int id = 0; id < TOTAL_SLOTS; id++) {
                int x = slotX(id);
                int y = slotY(id);
                boolean chestSlot = id < CHEST_SLOTS;
                int bg = chestSlot ? 0xFF2B313B : 0xFF252A32;
                roundFill(g, x + 1, y + 1, CELL - 2, CELL - 2, bg);
                if (id == hoverSlot) {
                    frame(g, x + 1, y + 1, CELL - 2, CELL - 2, ACCENT);
                }
                ItemStack st = getSlot(id);
                if (st != null && !st.isEmpty()) {
                    g.renderItem(st, x + 1, y + 1);
                    if (st.getCount() > 1) {
                        String c = String.valueOf(st.getCount());
                        g.drawString(font, c, x + CELL - font.width(c) - 1, y + CELL - 9, 0xFFFFE066, true);
                    }
                }
            }

            // 按钮
            boolean hoverConfirm = inConfirm(mouseX, mouseY);
            roundFill(g, confirmX(), btnY, 62, 14, hoverConfirm ? 0xFF3F8F7E : 0xFF2F6F63);
            g.drawString(font, "确定存入", confirmX() + (62 - font.width("确定存入")) / 2, btnY + 3, 0xFFF2F4F8);
            boolean hoverClear = inClear(mouseX, mouseY);
            roundFill(g, clearX(), btnY, 44, 14, hoverClear ? 0xFF38455A : 0xFF2A303A);
            g.drawString(font, "清空", clearX() + (44 - font.width("清空")) / 2, btnY + 3, 0xFFD5DDE8);
            boolean hoverCancel = inCancel(mouseX, mouseY);
            roundFill(g, cancelX(), btnY, 46, 14, hoverCancel ? 0xFF38455A : 0xFF2A303A);
            g.drawString(font, "取消", cancelX() + (46 - font.width("取消")) / 2, btnY + 3, 0xFFD5DDE8);

            // 信息行
            String info;
            if (!message.isEmpty()) {
                info = (messageError ? "§c" : "§7") + message;
            } else {
                info = "§7假人最多存 47 组（超出顺延）；潜影盒只装一种物品也可按该物品存入；「全部放入」一键搬空背包";
            }
            g.drawString(font, info, panelX + 10, infoY, 0xFFC3CCD9);

            // 鼠标上的物品
            if (cursor != null && !cursor.isEmpty()) {
                roundFill(g, mouseX - 9, mouseY - 9, 18, 18, 0xE6000000);
                frame(g, mouseX - 9, mouseY - 9, 18, 18, ACCENT);
                g.renderItem(cursor, mouseX - 8, mouseY - 8);
                if (cursor.getCount() > 1) {
                    String c = String.valueOf(cursor.getCount());
                    g.drawString(font, c, mouseX + 2, mouseY + 3, 0xFFFFE066, true);
                }
            }
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent ev, boolean doubled) {
            if (ev.button() == 0) {
                if (inHistory(ev.x(), ev.y())) {
                    Minecraft.getInstance().setScreen(new CykitBotHistory.HistoryScreen());
                    return true;
                }
                if (inDropAll(ev.x(), ev.y())) {
                    dropAllFromInv();
                    setHint("已把背包物品全部放入暂存箱");
                    return true;
                }
                if (inConfirm(ev.x(), ev.y())) {
                    confirm();
                    return true;
                }
                if (inClear(ev.x(), ev.y())) {
                    clearChestToInv();
                    setHint("已把暂存箱物品放回背包");
                    return true;
                }
                if (inCancel(ev.x(), ev.y())) {
                    Minecraft.getInstance().setScreen(null);
                    return true;
                }
                int id = slotAt(ev.x(), ev.y());
                if (id >= 0) {
                    if (ev.hasShiftDown()) {
                        // Shift 点击：整组快速移动到对面；按住拖动可滑过多个槽连续移动
                        quickMove(id);
                        shiftDragging = true;
                        dragVisited.clear();
                        dragVisited.add(id);
                    } else {
                        clickSlot(id);
                    }
                    return true;
                }
            } else if (ev.button() == 1) {
                // 右键：鼠标空着时把暂存格整组放回背包；拿着物品时放回原处（不留在鼠标上）
                int id = slotAt(ev.x(), ev.y());
                if (id >= 0 && id < CHEST_SLOTS && (cursor == null || cursor.isEmpty())
                        && chest[id] != null && !chest[id].isEmpty()) {
                    for (int j = 0; j < 36; j++) {
                        if (inv[j].isEmpty()) {
                            inv[j] = chest[id];
                            chest[id] = ItemStack.EMPTY;
                            return true;
                        }
                    }
                    setError("背包已满，放不回去");
                    return true;
                }
                if (cursor != null && !cursor.isEmpty()) {
                    for (int j = 0; j < 36; j++) {
                        if (inv[j].isEmpty()) {
                            inv[j] = cursor;
                            cursor = ItemStack.EMPTY;
                            return true;
                        }
                    }
                }
            }
            return super.mouseClicked(ev, doubled);
        }

        @Override
        public boolean mouseDragged(MouseButtonEvent ev, double dx, double dy) {
            if (shiftDragging) {
                int id = slotAt(ev.x(), ev.y());
                if (id >= 0 && dragVisited.add(id)) {
                    quickMove(id);
                }
                return true;
            }
            return super.mouseDragged(ev, dx, dy);
        }

        @Override
        public boolean mouseReleased(MouseButtonEvent ev) {
            if (shiftDragging) {
                shiftDragging = false;
                dragVisited.clear();
                return true;
            }
            return super.mouseReleased(ev);
        }

        private void clickSlot(int id) {
            ItemStack slotStack = getSlot(id);
            if (slotStack == null) {
                slotStack = ItemStack.EMPTY;
            }
            if (cursor == null) {
                cursor = ItemStack.EMPTY;
            }
            if (cursor.isEmpty()) {
                if (!slotStack.isEmpty()) {
                    cursor = slotStack;
                    setSlot(id, ItemStack.EMPTY);
                }
            } else if (slotStack.isEmpty()) {
                setSlot(id, cursor);
                cursor = ItemStack.EMPTY;
            } else {
                // 交换（整组移动，不拆分/合并，保证之后按原样存入假人）
                setSlot(id, cursor);
                cursor = slotStack;
            }
            message = "";
            messageError = false;
        }

        private static void roundFill(GuiGraphics g, int x, int y, int w, int h, int color) {
            g.fill(x + 2, y, x + w - 2, y + 1, color);
            g.fill(x + 1, y + 1, x + w - 1, y + 2, color);
            g.fill(x, y + 2, x + w, y + h - 2, color);
            g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, color);
            g.fill(x + 2, y + h - 1, x + w - 2, y + h, color);
        }

        private static void frame(GuiGraphics g, int x, int y, int w, int h, int color) {
            g.fill(x, y, x + w, y + 1, color);
            g.fill(x, y + h - 1, x + w, y + h, color);
            g.fill(x, y, x + 1, y + h, color);
            g.fill(x + w - 1, y, x + w, y + h, color);
        }
    }
}
