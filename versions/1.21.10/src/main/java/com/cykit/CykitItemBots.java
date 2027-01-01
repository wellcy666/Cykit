package com.cykit;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import top.hendrixshen.magiclib.api.malilib.config.MagicConfigManager;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 假人全物品（纯客户端的创造物品栏取货面板）。
 *
 * <p>在生存背包上方点「假人全物品」按钮打开（按钮显示由配置项 inventoryItemBotsButton 控制），
 * 显示创造模式物品栏的标签页与物品（完全本地绘制，不需要服务端是创造模式，也不发任何创造物品包）。
 *
 * <p>操作：左键点击物品 = 拿 1 个放到鼠标上并显示数量，继续左键同一物品 +1（面板内右键 -1），
 * 点击面板空白处清空；把鼠标上的物品拖出面板外松开 = 按当前数量召唤多个假人，发 {@code /player <名> spawn}。
 * 在面板外右键 = 清空所选、不召唤。
 *
 * <p>假人名 = 固定前缀 {@code ai} + 物品在创造栏中的全局序号（从 1 开始，按
 * {@link CreativeModeTabs#tabs()} 的标签页顺序、标签页内物品顺序，同一物品首次出现时计号）；
 * 鼠标上的数量 = 要召唤的个数，依次为 ai&lt;n&gt;、ai&lt;n&gt;_1、ai&lt;n&gt;_2……（跳过已在线/本批已用）。
 *
 * <p>右上角「存入假人」按钮打开纯客户端箱子界面，可把背包物品暂存进去，确定后按物品全局序号召唤假人并依次存入。
 *
 * <p>顶部搜索栏：直接打字按物品名、注册名或拼音（整拼/首字母）过滤全部标签页，点标签页或 Esc 取消搜索。
 */
public final class CykitItemBots {

    /** 假人名固定前缀。 */
    public static final String PREFIX = "ai";

    private static final int COLS = 9;
    private static final int ROWS = 6;
    private static final int CELL = 20;
    private static final int TAB = 22;
    private static final int TAB_GAP = 2;

    private CykitItemBots() {
    }

    /** 热键回调：打开假人全物品面板。 */
    public static void open() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        mc.setScreen(new PanelScreen());
    }

    /** 创造栏实际展示的标签页（跳过搜索页与生存模式物品栏）。 */
    private static List<CreativeModeTab> visibleTabs() {
        List<CreativeModeTab> out = new ArrayList<>();
        for (CreativeModeTab tab : CreativeModeTabs.tabs()) {
            CreativeModeTab.Type type = tab.getType();
            if (type == CreativeModeTab.Type.SEARCH || type == CreativeModeTab.Type.INVENTORY) {
                continue;
            }
            out.add(tab);
        }
        return out;
    }

    /** 物品 → 创造栏全局序号（1 起，按标签页顺序 + 页内顺序，同一物品只取首次出现）。 */
    private static Map<Item, Integer> buildNumbers(List<CreativeModeTab> tabs) {
        Map<Item, Integer> map = new HashMap<>();
        int next = 1;
        for (CreativeModeTab tab : tabs) {
            for (ItemStack stack : tab.getDisplayItems()) {
                if (stack.isEmpty()) {
                    continue;
                }
                Item item = stack.getItem();
                if (!map.containsKey(item)) {
                    map.put(item, next);
                    next++;
                }
            }
        }
        return map;
    }

    /** 供「存入假人」界面使用：当前创造栏全部物品的全局序号表。 */
    public static Map<Item, Integer> globalNumbers() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.level != null) {
            CreativeModeTabs.tryRebuildTabContents(
                    mc.level.enabledFeatures(), mc.player.canUseGameMasterBlocks(), mc.level.registryAccess());
        }
        return buildNumbers(visibleTabs());
    }

    /**
     * 服务端（GCA 等）可能给 /player <名> spawn 自动加假人名称前缀（如 bot_），
     * 这里列出该名字在服务器上可能实际显示的全部名字。
     */
    public static java.util.List<String> nameVariants(String name) {
        java.util.LinkedHashSet<String> set = new java.util.LinkedHashSet<>();
        set.add(name);
        String prefix = CykitValues.botPrefix();
        if (prefix != null && !prefix.isEmpty()
                && !name.toLowerCase(Locale.ROOT).startsWith(prefix.toLowerCase(Locale.ROOT))) {
            set.add(prefix + name);
        }
        set.add("bot_" + name);
        return new ArrayList<>(set);
    }

    /** 是否已有该名字（或其带服务器前缀/后缀、大小写变化）的在线假人。 */
    public static boolean isOnline(Minecraft mc, String name) {
        if (mc.level == null) {
            return false;
        }
        String base = name.toLowerCase(Locale.ROOT);
        List<String> variants = new ArrayList<>();
        for (String v : nameVariants(name)) {
            variants.add(v.toLowerCase(Locale.ROOT));
        }
        for (var p : mc.level.players()) {
            String n = p.getGameProfile().name().toLowerCase(Locale.ROOT);
            if (variants.contains(n) || n.endsWith("_" + base)) {
                return true;
            }
        }
        return false;
    }

    /** 全局序号 idx 对应的假人名：ai&lt;idx&gt; 被占用则顺延 ai&lt;idx&gt;_1、ai&lt;idx&gt;_2…… */
    public static String nextFreeName(Minecraft mc, int idx, Set<String> reserved) {
        String base = PREFIX + idx;
        if (!isOnline(mc, base) && (reserved == null || !reserved.contains(base))) {
            return base;
        }
        for (int k = 1; k < 1000; k++) {
            String candidate = base + "_" + k;
            if (!isOnline(mc, candidate) && (reserved == null || !reserved.contains(candidate))) {
                return candidate;
            }
        }
        return base;
    }

    private static String nextName(Minecraft mc, int n) {
        return nextFreeName(mc, n, null);
    }

    /** 全物品取货面板。 */
    static final class PanelScreen extends Screen {

        private static final int CARD_W = 232;
        private static final int HEADER = 18;
        private static final int SEARCH = 14;
        private static final int TABS = 22;
        private static final int SLOT = CELL - 2;
        private static final int FOOTER = 16;
        private static final int INFO = 12;
        private static final int STOCK = 12;
        private static final int ACCENT = 0xFF67D6C4;

        private static final int MAX_COUNT = 999;
        private static final int STORE_BTN_W = 48;
        private static final int STORE_BTN_H = 14;

        private List<CreativeModeTab> tabs = new ArrayList<>();
        private Map<Item, Integer> numbers = new HashMap<>();
        private List<ItemStack> items = new ArrayList<>();
        private int tabIndex = 0;
        private int page = 0;
        private String search = "";

        private int panelX;
        private int panelY;
        private int panelW;
        private int panelH;
        private int gridX;
        private int gridY;
        private int searchY;
        private int tabBarY;
        private int footerY;
        private int infoY;
        private int stockY;

        /** 是否拿着物品（鼠标上）。数量 dragCount 即召唤假人的尾数。 */
        private boolean dragging = false;
        private ItemStack dragStack = ItemStack.EMPTY;
        private int dragCount = 0;

        private String status = "";
        private long statusAt = 0;

        PanelScreen() {
            super(Component.literal("假人全物品"));
        }

        @Override
        protected void init() {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && mc.level != null) {
                CreativeModeTabs.tryRebuildTabContents(
                        mc.level.enabledFeatures(), mc.player.canUseGameMasterBlocks(), mc.level.registryAccess());
            }
            tabs = visibleTabs();
            numbers = buildNumbers(tabs);
            if (tabIndex >= tabs.size()) {
                tabIndex = 0;
            }
            refreshItems();
            layout();
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }

        private void layout() {
            panelW = CARD_W;
            panelH = 6 + HEADER + 4 + SEARCH + 4 + TABS + 2 + ROWS * CELL + 2 + FOOTER + 2 + INFO
                    + 2 + STOCK + 2;
            panelX = (width - panelW) / 2;
            panelY = Math.max(2, (height - panelH) / 2);
            searchY = panelY + 6 + HEADER + 4;
            tabBarY = searchY + SEARCH + 4;
            gridX = panelX + (panelW - COLS * CELL) / 2;
            gridY = tabBarY + TABS + 2;
            footerY = gridY + ROWS * CELL + 2;
            infoY = footerY + FOOTER + 2;
            stockY = infoY + 12;
        }

        /** 按当前搜索词刷新物品列表：空 = 当前标签页；非空 = 全部标签页按物品名/注册名过滤（去重、保持创造栏顺序）。 */
        private void refreshItems() {
            items = new ArrayList<>();
            page = 0;
            String q = search.trim().toLowerCase(Locale.ROOT);
            String qCompact = q.replace(" ", "");
            if (q.isEmpty()) {
                if (tabIndex >= 0 && tabIndex < tabs.size()) {
                    items.addAll(tabs.get(tabIndex).getDisplayItems());
                }
                return;
            }
            Set<Item> seen = new HashSet<>();
            for (CreativeModeTab tab : tabs) {
                for (ItemStack stack : tab.getDisplayItems()) {
                    if (stack.isEmpty()) {
                        continue;
                    }
                    Item item = stack.getItem();
                    if (!seen.add(item)) {
                        continue;
                    }
                    String name = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
                    String id = BuiltInRegistries.ITEM.getKey(item).toString().toLowerCase(Locale.ROOT);
                    if (name.contains(q) || id.contains(q)
                            || (!qCompact.isEmpty() && CykitPinyin.matches(name, qCompact))) {
                        items.add(stack);
                    }
                }
            }
        }

        private int pageCount() {
            return Math.max(1, (items.size() + COLS * ROWS - 1) / (COLS * ROWS));
        }

        private int tabsStart() {
            int total = tabs.size() * (TAB + TAB_GAP) - TAB_GAP;
            return (width - total) / 2;
        }

        private int tabX(int i) {
            return tabsStart() + i * (TAB + TAB_GAP);
        }

        private int cellX(int slot) {
            return gridX + (slot % COLS) * CELL;
        }

        private int cellY(int slot) {
            return gridY + (slot / COLS) * CELL;
        }

        private int slotAt(double mx, double my) {
            if (mx < gridX || my < gridY) {
                return -1;
            }
            int col = (int) ((mx - gridX) / CELL);
            int row = (int) ((my - gridY) / CELL);
            if (col < 0 || col >= COLS || row < 0 || row >= ROWS) {
                return -1;
            }
            int idx = page * COLS * ROWS + row * COLS + col;
            return idx >= 0 && idx < items.size() ? idx : -1;
        }

        private int tabAt(double mx, double my) {
            if (my < tabBarY || my >= tabBarY + TAB) {
                return -1;
            }
            int start = tabsStart();
            for (int i = 0; i < tabs.size(); i++) {
                int x = start + i * (TAB + TAB_GAP);
                if (mx >= x && mx < x + TAB) {
                    return i;
                }
            }
            return -1;
        }

        private int prevX() {
            return panelX + 12;
        }

        private int nextX() {
            return panelX + panelW - 12 - FOOTER;
        }

        private boolean inPrev(double mx, double my) {
            return pageCount() > 1 && mx >= prevX() && mx < prevX() + FOOTER
                    && my >= footerY && my < footerY + FOOTER;
        }

        private boolean inNext(double mx, double my) {
            return pageCount() > 1 && mx >= nextX() && mx < nextX() + FOOTER
                    && my >= footerY && my < footerY + FOOTER;
        }

        /** 是否仍在面板卡片内；拖出卡片外松开才召唤。 */
        private boolean inPanel(double mx, double my) {
            return mx >= panelX && mx < panelX + panelW && my >= panelY && my < panelY + panelH;
        }

        private int storeBtnX() {
            return panelX + panelW - 10 - STORE_BTN_W;
        }

        private int storeBtnY() {
            return panelY + 5;
        }

        private boolean inStoreButton(double mx, double my) {
            return mx >= storeBtnX() && mx < storeBtnX() + STORE_BTN_W
                    && my >= storeBtnY() && my < storeBtnY() + STORE_BTN_H;
        }

        /** 左键按下：返回 true 表示已接管（切换标签页 / 翻页 / 拿取物品计数 / 清空 / 打开存入界面）。 */
        private boolean pressAt(double mx, double my) {
            if (inStoreButton(mx, my)) {
                Minecraft.getInstance().setScreen(new CykitBotStorage.StorageScreen());
                return true;
            }
            int t = tabAt(mx, my);
            if (t >= 0) {
                if (t != tabIndex || !search.isEmpty()) {
                    search = "";
                    tabIndex = t;
                    refreshItems();
                }
                return true;
            }
            if (inPrev(mx, my)) {
                page = Math.max(0, page - 1);
                return true;
            }
            if (inNext(mx, my)) {
                page = Math.min(pageCount() - 1, page + 1);
                return true;
            }
            int idx = slotAt(mx, my);
            if (idx >= 0) {
                ItemStack clicked = items.get(idx);
                if (dragging && !dragStack.isEmpty() && dragStack.getItem() == clicked.getItem()) {
                    // 同一物品：累加数量
                    if (dragCount < MAX_COUNT) {
                        dragCount++;
                    }
                } else {
                    // 换物品：从 1 开始
                    dragStack = clicked;
                    dragCount = 1;
                    dragging = true;
                }
                return true;
            }
            // 点在面板空白处：清空手上的物品
            if (dragging && inPanel(mx, my)) {
                clearHeld();
                return true;
            }
            return false;
        }

        /** 右键：手上数量 -1，减到 0 清空。 */
        private boolean rightClickAt() {
            if (!dragging) {
                return false;
            }
            dragCount--;
            if (dragCount <= 0) {
                clearHeld();
            }
            return true;
        }

        private void clearHeld() {
            dragging = false;
            dragStack = ItemStack.EMPTY;
            dragCount = 0;
        }

        /** 左键松开：在面板内继续拿着（可继续点击累加）；拖到面板外松开才按数量召唤。 */
        private void releaseAt(double mx, double my) {
            if (!dragging) {
                return;
            }
            if (inPanel(mx, my)) {
                return;
            }
            ItemStack stack = dragStack;
            int n = dragCount;
            clearHeld();
            if (!stack.isEmpty() && n > 0) {
                summon(stack, n);
            }
        }

        /** 召唤：按物品全局序号召唤 count 个假人（ai序号、ai序号_1…），并在面板底部与聊天栏反馈。 */
        private void summon(ItemStack stack, int count) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null || mc.player.connection == null) {
                return;
            }
            int idx = numbers.getOrDefault(stack.getItem(), 0);
            if (idx <= 0) {
                return;
            }
            Set<String> reserved = new HashSet<>();
            List<String> names = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                String name = nextFreeName(mc, idx, reserved);
                reserved.add(name);
                mc.player.connection.sendCommand("player " + name + " spawn");
                names.add(name);
            }
            String itemName = stack.getHoverName().getString();
            String joined = String.join(", ", names);
            status = "§a已召唤 §f" + count + " §a个假人：§f" + joined + " §7(" + itemName + " · 全局序号 " + idx + ")";
            statusAt = System.currentTimeMillis();
            mc.player.displayClientMessage(Component.literal(
                    "§a[CY] 已召唤 " + count + " 个假人：§f" + joined
                            + " §7(" + itemName + " · 全局序号 " + idx + ")"), false);
        }

        // ---- 26.x 渲染（GuiGraphics）----
        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            this.renderBackground(g, mouseX, mouseY, partialTick);
            super.render(g, mouseX, mouseY, partialTick);
            // 背景（含模糊）已由基类 extractRenderStateWithTooltipAndSubtitles 先调 extractBackground 画过，
            // 这里不能再调一次：模糊一帧只能做一次，重复调用会抛 "Can only blur once per frame"

            // 卡片：投影 + 描边 + 底色
            g.fill(panelX - 4, panelY + 4, panelX + panelW + 4, panelY + panelH + 6, 0x66000000);
            roundFill(g, panelX - 1, panelY - 1, panelW + 2, panelH + 2, 0xFF3A4150);
            roundFill(g, panelX, panelY, panelW, panelH, 0xFF1C1F25);

            // 顶栏：强调色竖条 + 标题 + 右侧计数
            int hoverTab = tabAt(mouseX, mouseY);
            g.fill(panelX + 10, panelY + 8, panelX + 12, panelY + 20, ACCENT);
            g.drawString(font, "假人全物品", panelX + 16, panelY + 9, 0xFFF2F4F8);
            String statsText = items.size() + " 项";
            g.drawString(font, "§7" + statsText, storeBtnX() - 8 - font.width(statsText),
                    panelY + 9, 0xFF9AA4B2);
            boolean hoverStore = inStoreButton(mouseX, mouseY);
            roundFill(g, storeBtnX(), storeBtnY(), STORE_BTN_W, STORE_BTN_H,
                    hoverStore ? 0xFF38455A : 0xFF2A303A);
            String storeLabel = "存入假人";
            g.drawString(font, storeLabel,
                    storeBtnX() + (STORE_BTN_W - font.width(storeLabel)) / 2,
                    storeBtnY() + 3, hoverStore ? ACCENT : 0xFFD5DDE8);
            g.fill(panelX + 10, panelY + 23, panelX + panelW - 10, panelY + 24, 0xFF2A2F38);

            // 搜索框
            int sx1 = panelX + 8;
            int sx2 = panelX + panelW - 8;
            roundFill(g, sx1, searchY, sx2 - sx1, SEARCH, 0xFF2E3540);
            roundFill(g, sx1 + 1, searchY + 1, sx2 - sx1 - 2, SEARCH - 2, 0xFF14171C);
            String searchText;
            if (search.isEmpty()) {
                searchText = "§8搜索物品名 / 注册名 / 拼音...";
            } else {
                boolean caret = (System.currentTimeMillis() / 500) % 2 == 0;
                searchText = "§f" + search + (caret ? "§b_" : "");
            }
            g.drawString(font, searchText, sx1 + 6, searchY + 3, 0xFFE6EAF0);

            // 标签页栏（搜索时不高亮任何标签）
            for (int i = 0; i < tabs.size(); i++) {
                int x = tabX(i);
                boolean cur = i == tabIndex && search.isEmpty();
                int bg = cur ? 0xFF38455A : (i == hoverTab ? 0xFF2D3440 : 0xFF232830);
                roundFill(g, x, tabBarY, TAB, TAB, bg);
                if (cur) {
                    g.fill(x + 4, tabBarY + TAB - 4, x + TAB - 4, tabBarY + TAB - 2, ACCENT);
                }
                g.renderItem(tabs.get(i).getIconItem(), x + 3, tabBarY + 3);
            }

            // 物品格
            int hoverSlot = slotAt(mouseX, mouseY);
            int start = page * COLS * ROWS;
            for (int slot = 0; slot < COLS * ROWS; slot++) {
                int idx = start + slot;
                int cx = cellX(slot);
                int cy = cellY(slot);
                int sx = cx + 1;
                int sy = cy + 1;
                if (idx >= items.size()) {
                    roundFill(g, sx, sy, SLOT, SLOT, 0xFF181B20);
                    continue;
                }
                boolean hov = idx == hoverSlot;
                roundFill(g, sx, sy, SLOT, SLOT, hov ? 0xFF343C4A : 0xFF252A32);
                if (hov) {
                    frame(g, sx, sy, SLOT, SLOT, ACCENT);
                }
                g.renderItem(items.get(idx), cx + 2, cy + 2);
            }

            // 底栏：翻页按钮 / 当前标签名
            if (pageCount() > 1) {
                drawArrow(g, prevX(), footerY, "<", page > 0, inPrev(mouseX, mouseY));
                drawArrow(g, nextX(), footerY, ">", page < pageCount() - 1, inNext(mouseX, mouseY));
                String pg = (page + 1) + " / " + pageCount();
                g.drawString(font, pg, panelX + (panelW - font.width(pg)) / 2, footerY + 3, 0xFFB8C2D0);
            } else if (!tabs.isEmpty() && search.isEmpty()) {
                String tabName = tabs.get(tabIndex).getDisplayName().getString();
                g.drawString(font, tabName, panelX + (panelW - font.width(tabName)) / 2, footerY + 3, 0xFF8E99A8);
            }

            // 信息行：召唤反馈 > 手上物品（计数） > 悬停物品 > 悬停标签 > 搜索统计 > 默认提示
            String info;
            if (!status.isEmpty() && System.currentTimeMillis() - statusAt < 5000) {
                info = status;
            } else if (dragging && !dragStack.isEmpty()) {
                int idx = numbers.getOrDefault(dragStack.getItem(), 0);
                info = "§f" + dragStack.getHoverName().getString() + " §7× §e" + dragCount
                        + " §8→ §7松开召唤 §b" + dragCount + " §7个假人 §8(§b" + PREFIX + idx + "§8…)";
            } else if (hoverSlot >= 0) {
                ItemStack st = items.get(hoverSlot);
                int idx = numbers.getOrDefault(st.getItem(), 0);
                info = "§f" + st.getHoverName().getString() + " §8· §7全局序号 §b" + idx
                        + " §8· §7假人 §b" + PREFIX + idx + " §8· §7点击拿取计数";
            } else if (hoverTab >= 0) {
                info = "§7标签页：§f" + tabs.get(hoverTab).getDisplayName().getString();
            } else if (hoverStore) {
                info = "§7打开存入界面：把背包物品暂存后确定，按全局序号召唤假人并依次存入";
            } else if (!search.isEmpty()) {
                info = "§7搜索 “§f" + search + "§7”：§b" + items.size() + " §7个物品";
            } else {
                info = "§7左键点物品拿取计数（数量=召唤个数），面板外右键清空；拖出面板外松开召唤";
            }
            g.drawString(font, info, panelX + 10, infoY, 0xFFC3CCD9);

            // 历史存放库存行：悬停/拿起的物品在假人历史库存里还有多少个（取走会自动扣减）
            ItemStack stockTarget = null;
            if (hoverSlot >= 0) {
                stockTarget = items.get(hoverSlot);
            } else if (dragging && !dragStack.isEmpty()) {
                stockTarget = dragStack;
            }
            String stockText;
            if (!CykitValues.storageHistoryCache()) {
                stockText = "§8历史库存：未开启「GUI 显示存放物品库存」";
            } else if (stockTarget != null) {
                int stored = CykitBotHistory.storedCount(stockTarget.getItem());
                stockText = "§7历史库存：§b" + stored + " §7个 §8（从假人背包取走会自动扣减）";
            } else {
                stockText = "§8悬停物品查看历史存放数量";
            }
            g.drawString(font, stockText, panelX + 10, stockY, 0xFFC3CCD9);

            // 手上的物品跟随鼠标，并显示当前数量（= 假人尾数）
            if (dragging && !dragStack.isEmpty()) {
                roundFill(g, mouseX - 9, mouseY - 9, 18, 18, 0xE6000000);
                frame(g, mouseX - 9, mouseY - 9, 18, 18, ACCENT);
                g.renderItem(dragStack, mouseX - 8, mouseY - 8);
                String badge = String.valueOf(dragCount);
                int bx = mouseX + 3;
                int by = mouseY + 4;
                int bw = font.width(badge);
                roundFill(g, bx - 2, by - 1, bw + 4, 11, 0xF0000000);
                g.drawString(font, badge, bx, by, 0xFFFFE066, true);
            }
        }

        private void drawArrow(GuiGraphics g, int x, int y, String ch,
                               boolean enabled, boolean hover) {
            int bg = enabled ? (hover ? 0xFF38455A : 0xFF2A303A) : 0xFF22262D;
            roundFill(g, x, y, FOOTER, FOOTER, bg);
            int fg = enabled ? (hover ? ACCENT : 0xFFD5DDE8) : 0xFF4A515C;
            g.drawString(font, ch, x + (FOOTER - font.width(ch)) / 2, y + 3, fg);
        }

        /** 小圆角矩形（半径 2）。 */
        private static void roundFill(GuiGraphics g, int x, int y, int w, int h, int color) {
            g.fill(x + 2, y, x + w - 2, y + 1, color);
            g.fill(x + 1, y + 1, x + w - 1, y + 2, color);
            g.fill(x, y + 2, x + w, y + h - 2, color);
            g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, color);
            g.fill(x + 2, y + h - 1, x + w - 2, y + h, color);
        }

        /** 1px 描边。 */
        private static void frame(GuiGraphics g, int x, int y, int w, int h, int color) {
            g.fill(x, y, x + w, y + 1, color);
            g.fill(x, y + h - 1, x + w, y + h, color);
            g.fill(x, y, x + 1, y + h, color);
            g.fill(x + w - 1, y, x + w, y + h, color);
        }

        // ---- 26.x 键盘输入：搜索框直接打字 ----
        @Override
        public boolean keyPressed(KeyEvent ev) {
            if (ev.key() == 256 && !search.isEmpty()) {
                search = "";
                refreshItems();
                return true;
            }
            if (ev.key() == 259) { // GLFW_KEY_BACKSPACE
                if (!search.isEmpty()) {
                    search = search.substring(0, search.length() - 1);
                    refreshItems();
                }
                return true;
            }
            return super.keyPressed(ev);
        }

        @Override
        public boolean charTyped(CharacterEvent ev) {
            if (ev.isAllowedChatCharacter() && search.length() < 48) {
                search += ev.codepointAsString();
                refreshItems();
                return true;
            }
            return super.charTyped(ev);
        }

        // ---- 26.x 鼠标事件（MouseButtonEvent）----
        @Override
        public boolean mouseClicked(MouseButtonEvent ev, boolean doubled) {
            if (ev.button() == 1) {
                if (dragging) {
                    // 拖到面板外右键：清空所选，不召唤；面板内右键：数量 -1
                    if (!inPanel(ev.x(), ev.y())) {
                        clearHeld();
                    } else {
                        rightClickAt();
                    }
                    return true;
                }
                return super.mouseClicked(ev, doubled);
            }
            if (ev.button() != 0) {
                return super.mouseClicked(ev, doubled);
            }
            if (pressAt(ev.x(), ev.y())) {
                return true;
            }
            return super.mouseClicked(ev, doubled);
        }

        @Override
        public boolean mouseDragged(MouseButtonEvent ev, double dx, double dy) {
            if (dragging) {
                return true;
            }
            return super.mouseDragged(ev, dx, dy);
        }

        @Override
        public boolean mouseReleased(MouseButtonEvent ev) {
            if (dragging && ev.button() == 0) {
                releaseAt(ev.x(), ev.y());
                if (dragging) {
                    return true; // 还在面板内松手：物品继续拿在手上
                }
                return true;
            }
            return super.mouseReleased(ev);
        }
    }
}
