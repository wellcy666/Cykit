package com.cykit;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * 假人存入历史记录（默认只记假人名与时间；打开配置「GUI 显示存放物品库存」后同时缓存每次存入的物品与数量）。
 *
 * <p>数据保存在 config/cykit-storage-history.json。历史界面里每条记录右侧有「召唤」按钮，
 * 可直接再次 /player &lt;名&gt; spawn 把该假人叫回来（已在线则提示）。
 */
public final class CykitBotHistory {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Type LIST_TYPE = new TypeToken<List<Record>>() {
    }.getType();
    private static final int MAX_RECORDS = 100;
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("cykit-storage-history.json");
    private static final List<Record> RECORDS = new ArrayList<>();
    private static boolean loaded = false;

    private CykitBotHistory() {
    }

    /** 一条存入记录。 */
    public static final class Record {
        public String bot = "";
        public long time = 0L;
        public List<StackEntry> items = new ArrayList<>();
    }

    /** 物品缓存条目（只存注册名与数量）。 */
    public static final class StackEntry {
        public String id = "";
        public int count = 0;

        public StackEntry() {
        }

        public StackEntry(String id, int count) {
            this.id = id;
            this.count = count;
        }
    }

    private static synchronized void ensureLoaded() {
        if (loaded) {
            return;
        }
        loaded = true;
        try {
            if (Files.isRegularFile(FILE)) {
                String json = Files.readString(FILE, StandardCharsets.UTF_8);
                List<Record> list = GSON.fromJson(json, LIST_TYPE);
                if (list != null) {
                    RECORDS.clear();
                    RECORDS.addAll(list);
                }
            }
        } catch (Exception ignored) {
            // 损坏或旧格式：忽略，当作空记录
        }
    }

    private static synchronized void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(RECORDS, LIST_TYPE), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
    }

    /** 新增一条存入记录（最新在前）。 */
    public static synchronized void addRecord(String botName, List<ItemStack> stacks) {
        ensureLoaded();
        Record r = new Record();
        r.bot = botName;
        r.time = System.currentTimeMillis();
        if (stacks != null) {
            for (ItemStack st : stacks) {
                if (st == null || st.isEmpty()) {
                    continue;
                }
                // 潜影盒（单一内容物）按内容物计入库存数量
                ItemStack counted = st;
                if (CykitShulker.isShulker(st)) {
                    ItemStack content = CykitShulker.singleTypeContent(st);
                    if (!content.isEmpty()) {
                        counted = content;
                    }
                }
                String id = BuiltInRegistries.ITEM.getKey(counted.getItem()).toString();
                int add = counted.getCount();
                boolean merged = false;
                for (StackEntry e : r.items) {
                    if (e.id.equals(id)) {
                        e.count += add;
                        merged = true;
                        break;
                    }
                }
                if (!merged) {
                    r.items.add(new StackEntry(id, add));
                }
            }
        }
        org.slf4j.LoggerFactory.getLogger("CYKit").info("[CY] 存入记录 {}: 物品 {} 种", botName, r.items.size());
        RECORDS.add(0, r);
        while (RECORDS.size() > MAX_RECORDS) {
            RECORDS.remove(RECORDS.size() - 1);
        }
        save();
    }

    public static synchronized List<Record> records() {
        ensureLoaded();
        return new ArrayList<>(RECORDS);
    }

    public static synchronized void clear() {
        ensureLoaded();
        RECORDS.clear();
        save();
    }

    /** 某个物品在所有假人历史库存里的缓存总数。 */
    public static synchronized int storedCount(Item item) {
        if (item == null) {
            return 0;
        }
        ensureLoaded();
        String id = BuiltInRegistries.ITEM.getKey(item).toString();
        int total = 0;
        for (Record r : RECORDS) {
            for (StackEntry e : r.items) {
                if (e.id.equals(id)) {
                    total += e.count;
                }
            }
        }
        return total;
    }

    /** 从某个假人的历史库存里扣减取走的物品（最新的记录先扣），数量扣完删除条目。 */
    public static synchronized void decrease(String botName, String itemId, int delta) {
        if (botName == null || itemId == null || delta <= 0) {
            return;
        }
        ensureLoaded();
        boolean changed = false;
        int left = delta;
        for (Record r : RECORDS) {
            if (!r.bot.equalsIgnoreCase(botName)) {
                continue;
            }
            java.util.Iterator<StackEntry> it = r.items.iterator();
            while (it.hasNext() && left > 0) {
                StackEntry e = it.next();
                if (!e.id.equals(itemId)) {
                    continue;
                }
                int sub = Math.min(e.count, left);
                e.count -= sub;
                left -= sub;
                if (e.count <= 0) {
                    it.remove();
                }
                changed = true;
            }
            if (left <= 0) {
                break;
            }
        }
        if (changed) {
            save();
        }
    }

    /** 按界面标题（如「xxx的背包」）匹配历史里出现过的假人名，找不到返回 null。 */
    public static synchronized String matchBotByTitle(String title) {
        if (title == null || title.isEmpty()) {
            return null;
        }
        ensureLoaded();
        String lowerTitle = title.toLowerCase(java.util.Locale.ROOT);
        String best = null;
        for (Record r : RECORDS) {
            if (r.bot == null || r.bot.isEmpty()) {
                continue;
            }
            if (lowerTitle.contains(r.bot.toLowerCase(java.util.Locale.ROOT))
                    && (best == null || r.bot.length() > best.length())) {
                best = r.bot;
            }
        }
        return best;
    }

    /** 注册名 → 物品；无效返回 null。 */
    private static Item itemOf(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null) {
            return null;
        }
        return BuiltInRegistries.ITEM.getValue(rl);
    }

    private static String formatTime(long millis) {
        return DateTimeFormatter.ofPattern("MM-dd HH:mm")
                .withZone(ZoneId.systemDefault())
                .format(Instant.ofEpochMilli(millis));
    }

    // ---- 历史存放记录界面 ----
    public static final class HistoryScreen extends Screen {

        private static final int CARD_W = 310;
        private static final int CARD_H = 206;
        private static final int ACCENT = 0xFF67D6C4;
        private static final int ROW_H = 32;
        private static final int VISIBLE_ROWS = 4;

        private final List<Record> records;
        private int scrollRow = 0;
        private String message = "";
        private boolean messageError = false;

        private int panelX;
        private int panelY;
        private int panelW;
        private int panelH;
        private int listX;
        private int listY;
        private int listW;
        private int listH;
        private int btnY;

        public HistoryScreen() {
            super(Component.literal("历史存放记录"));
            records = CykitBotHistory.records();
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }

        @Override
        protected void init() {
            panelW = CARD_W;
            panelH = CARD_H;
            panelX = (width - panelW) / 2;
            panelY = Math.max(4, (height - panelH) / 2);
            listX = panelX + 8;
            listY = panelY + 24;
            listW = panelW - 16;
            listH = VISIBLE_ROWS * ROW_H;
            btnY = listY + listH + 20;
            scrollRow = clampScroll(scrollRow);
        }

        private int clampScroll(int v) {
            int max = Math.max(0, records.size() - VISIBLE_ROWS);
            return Math.max(0, Math.min(max, v));
        }

        private int rowRectY(int visibleIndex) {
            return listY + visibleIndex * ROW_H;
        }

        private int summonBtnX() {
            return listX + listW - 44;
        }

        private boolean inReturn(double mx, double my) {
            return mx >= panelX + 10 && mx < panelX + 64 && my >= btnY && my < btnY + 14;
        }

        private boolean inClear(double mx, double my) {
            return mx >= panelX + 70 && mx < panelX + 124 && my >= btnY && my < btnY + 14;
        }

        private boolean inClose(double mx, double my) {
            return mx >= panelX + panelW - 54 && mx < panelX + panelW - 10 && my >= btnY && my < btnY + 14;
        }

        private int visibleRowAt(double mx, double my) {
            if (mx < listX || mx >= listX + listW || my < listY || my >= listY + listH) {
                return -1;
            }
            int idx = (int) ((my - listY) / ROW_H);
            int recordIdx = scrollRow + idx;
            return recordIdx >= 0 && recordIdx < records.size() ? recordIdx : -1;
        }

        private boolean inSummon(int recordIdx, double mx, double my) {
            int visible = recordIdx - scrollRow;
            if (visible < 0 || visible >= VISIBLE_ROWS) {
                return false;
            }
            int y = rowRectY(visible);
            return mx >= summonBtnX() && mx < summonBtnX() + 38 && my >= y + 2 && my < y + 14;
        }

        /** 记录里第二行能放下的物品图标数。 */
        private int maxIcons() {
            return Math.max(1, (listW - 16) / 18);
        }

        /** 鼠标悬停的物品缓存条目（用于底部提示）；找不到返回 null。 */
        private StackEntry hoveredEntry(double mx, double my) {
            int recordIdx = visibleRowAt(mx, my);
            if (recordIdx < 0 || inSummon(recordIdx, mx, my)) {
                return null;
            }
            Record r = records.get(recordIdx);
            int visible = recordIdx - scrollRow;
            int y = rowRectY(visible) + 15;
            if (my < y || my >= y + 16) {
                return null;
            }
            int idx = (int) ((mx - (listX + 6)) / 18);
            if (idx < 0 || idx >= Math.min(r.items.size(), maxIcons())) {
                return null;
            }
            return r.items.get(idx);
        }

        private void feedback(String msg, boolean error) {
            message = msg;
            messageError = error;
        }

        private void summonRecord(Record r) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.player.connection == null) {
                return;
            }
            if (CykitItemBots.isOnline(mc, r.bot)) {
                feedback("假人 " + r.bot + " 已在线", true);
                return;
            }
            mc.player.connection.sendCommand("player " + r.bot + " spawn");
            feedback("已发送召唤：/player " + r.bot + " spawn", false);
            mc.player.displayClientMessage(Component.literal("§a[CY] 已召唤假人 §f" + r.bot), false);
        }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            this.renderBackground(g, mouseX, mouseY, partialTick);
            super.render(g, mouseX, mouseY, partialTick);

            g.fill(panelX - 4, panelY + 4, panelX + panelW + 4, panelY + panelH + 6, 0x66000000);
            roundFill(g, panelX - 1, panelY - 1, panelW + 2, panelH + 2, 0xFF3A4150);
            roundFill(g, panelX, panelY, panelW, panelH, 0xFF1C1F25);

            g.fill(panelX + 10, panelY + 8, panelX + 12, panelY + 18, ACCENT);
            g.drawString(font, "历史存放记录", panelX + 16, panelY + 8, 0xFFF2F4F8);
            String cnt = records.size() + " 条";
            g.drawString(font, "§7" + cnt, panelX + panelW - 10 - font.width(cnt), panelY + 8, 0xFF9AA4B2);
            g.fill(panelX + 10, panelY + 21, panelX + panelW - 10, panelY + 22, 0xFF2A2F38);

            if (records.isEmpty()) {
                String empty = "§8还没有存入记录";
                g.drawString(font, empty, panelX + (panelW - font.width("还没有存入记录")) / 2, listY + 28, 0xFF8E99A8);
            } else {
                int hoverRow = visibleRowAt(mouseX, mouseY);
                for (int vi = 0; vi < VISIBLE_ROWS; vi++) {
                    int ri = scrollRow + vi;
                    if (ri >= records.size()) {
                        break;
                    }
                    Record r = records.get(ri);
                    int y = rowRectY(vi);
                    int rowBg = ri == hoverRow ? 0xFF2E3542 : 0xFF232830;
                    roundFill(g, listX, y, listW, ROW_H - 2, rowBg);

                    // 第一行：假人名 + 时间 + 召唤按钮
                    g.drawString(font, r.bot, listX + 6, y + 3, 0xFFF2F4F8);
                    String time = formatTime(r.time);
                    int tx = listX + 6 + font.width(r.bot) + 8;
                    g.drawString(font, "§8" + time, tx, y + 3, 0xFF7C8797);
                    boolean hoverSummon = inSummon(ri, mouseX, mouseY);
                    roundFill(g, summonBtnX(), y + 2, 38, 12,
                            hoverSummon ? 0xFF3F8F7E : 0xFF2F6F63);
                    String sLabel = "召唤";
                    g.drawString(font, sLabel, summonBtnX() + (38 - font.width(sLabel)) / 2, y + 4, 0xFFF2F4F8);

                    // 第二行：缓存的物品库存
                    if (!r.items.isEmpty()) {
                        int iconY = y + 15;
                        int maxIcons = maxIcons();
                        for (int i = 0; i < r.items.size() && i < maxIcons; i++) {
                            StackEntry e = r.items.get(i);
                            Item item = itemOf(e.id);
                            if (item == null) {
                                continue;
                            }
                            int ix = listX + 6 + i * 18;
                            ItemStack icon = new ItemStack(item);
                            g.renderItem(icon, ix, iconY);
                            String c = e.count > 1 ? String.valueOf(e.count) : "";
                            if (!c.isEmpty()) {
                                g.drawString(font, c, ix + 16 - font.width(c), iconY + 8, 0xFFFFE066, true);
                            }
                        }
                        if (r.items.size() > maxIcons) {
                            String more = "+" + (r.items.size() - maxIcons);
                            g.drawString(font, more, listX + 6 + maxIcons * 18, iconY + 4, 0xFF9AA4B2);
                        }
                    } else {
                        g.drawString(font, "§8未缓存物品（开启「GUI 显示存放物品库存」后记录）",
                                listX + 6, y + 18, 0xFF6F7A88);
                    }
                }

                // 滚动条
                if (records.size() > VISIBLE_ROWS) {
                    int trackX = panelX + panelW - 6;
                    int trackH = listH - 2;
                    g.fill(trackX, listY, trackX + 2, listY + trackH, 0xFF2A2F38);
                    int barH = Math.max(14, trackH * VISIBLE_ROWS / records.size());
                    int maxScroll = records.size() - VISIBLE_ROWS;
                    int barY = listY + (trackH - barH) * scrollRow / Math.max(1, maxScroll);
                    g.fill(trackX, barY, trackX + 2, barY + barH, ACCENT);
                }
            }

            // 按钮
            boolean hoverReturn = inReturn(mouseX, mouseY);
            roundFill(g, panelX + 10, btnY, 54, 14, hoverReturn ? 0xFF38455A : 0xFF2A303A);
            g.drawString(font, "返回存入", panelX + 10 + (54 - font.width("返回存入")) / 2, btnY + 3, 0xFFD5DDE8);
            boolean hoverClear = inClear(mouseX, mouseY);
            roundFill(g, panelX + 70, btnY, 54, 14, hoverClear ? 0xFF38455A : 0xFF2A303A);
            g.drawString(font, "清空记录", panelX + 70 + (54 - font.width("清空记录")) / 2, btnY + 3, 0xFFD5DDE8);
            boolean hoverClose = inClose(mouseX, mouseY);
            roundFill(g, panelX + panelW - 54, btnY, 44, 14, hoverClose ? 0xFF38455A : 0xFF2A303A);
            g.drawString(font, "关闭", panelX + panelW - 54 + (44 - font.width("关闭")) / 2, btnY + 3, 0xFFD5DDE8);

            // 底部提示行
            String info;
            StackEntry hoverEntry = hoveredEntry(mouseX, mouseY);
            if (!message.isEmpty()) {
                info = (messageError ? "§c" : "§7") + message;
            } else if (hoverEntry != null) {
                Item item = itemOf(hoverEntry.id);
                String name = item != null ? new ItemStack(item).getHoverName().getString() : hoverEntry.id;
                info = "§f" + name + " §7× §e" + hoverEntry.count;
            } else {
                info = "§7点「召唤」让该假人重新上线（已在线会提示）；滚轮翻看更早记录";
            }
            g.drawString(font, info, panelX + 10, btnY + 18, 0xFFC3CCD9);
        }

        @Override
        public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
            if (records.size() > VISIBLE_ROWS) {
                scrollRow = clampScroll(scrollRow - (int) Math.signum(scrollY));
                return true;
            }
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent ev, boolean doubled) {
            if (ev.button() == 0) {
                if (inReturn(ev.x(), ev.y())) {
                    Minecraft.getInstance().setScreen(new CykitBotStorage.StorageScreen());
                    return true;
                }
                if (inClear(ev.x(), ev.y())) {
                    CykitBotHistory.clear();
                    records.clear();
                    scrollRow = 0;
                    feedback("已清空历史记录", false);
                    return true;
                }
                if (inClose(ev.x(), ev.y())) {
                    Minecraft.getInstance().setScreen(null);
                    return true;
                }
                int ri = visibleRowAt(ev.x(), ev.y());
                if (ri >= 0 && inSummon(ri, ev.x(), ev.y())) {
                    summonRecord(records.get(ri));
                    return true;
                }
            }
            return super.mouseClicked(ev, doubled);
        }

        private static void roundFill(GuiGraphics g, int x, int y, int w, int h, int color) {
            g.fill(x + 2, y, x + w - 2, y + 1, color);
            g.fill(x + 1, y + 1, x + w - 1, y + 2, color);
            g.fill(x, y + 2, x + w, y + h - 2, color);
            g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, color);
            g.fill(x + 2, y + h - 1, x + w - 2, y + h, color);
        }
    }
}
