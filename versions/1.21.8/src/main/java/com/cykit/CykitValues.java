package com.cykit;

import fi.dy.masa.malilib.util.data.Color4f;

/**
 * 实时取值层：直接读 MagicLib 的配置对象（界面里一改立刻生效，不用关界面）。
 */
public final class CykitValues {

    private CykitValues() {
    }

    public static boolean enabled() {
        return CykitOptions.enabled.getBooleanValue();
    }

    public static void setEnabled(boolean v) {
        CykitOptions.enabled.setBooleanValue(v);
    }

    public static boolean hud() {
        return CykitOptions.hud.getBooleanValue();
    }

    public static boolean entities() {
        return CykitOptions.entities.getBooleanValue();
    }

    public static void setEntities(boolean v) {
        CykitOptions.entities.setBooleanValue(v);
    }

    public static boolean through() {
        return CykitOptions.through.getBooleanValue();
    }

    public static void setThrough(boolean v) {
        CykitOptions.through.setBooleanValue(v);
    }

    public static boolean announce() {
        return CykitOptions.announce.getBooleanValue();
    }

    public static boolean debug() {
        return CykitOptions.debug.getBooleanValue();
    }

    public static double outlineWidth() {
        double v = CykitOptions.outlineWidth.getDoubleValue();
        return Math.max(1.0, Math.min(8.0, v));
    }

    public static int outlineOpacity() {
        return CykitOptions.outlineOpacity.getIntegerValue();
    }

    public static int durationSeconds() {
        return CykitOptions.duration.getIntegerValue();
    }

    public static int maxTargets() {
        return CykitOptions.maxTargets.getIntegerValue();
    }

    /** 取色：返回 -1 表示按容器名散列（自动取色）。 */
    public static int color() {
        if (CykitOptions.autoColor.getBooleanValue()) {
            return -1;
        }
        return colorRgb();
    }

    /** 直接从 MaLiLib 的 Color4f 取 RGB —— 取色器改的就是这个对象。 */
    public static int colorRgb() {
        try {
            Color4f col = CykitOptions.color.getColor();
            if (col != null) {
                return ((col.ri & 0xFF) << 16) | ((col.gi & 0xFF) << 8) | (col.bi & 0xFF);
            }
        } catch (Throwable ignored) {
        }
        int c = parseColor(CykitOptions.color.getStringValue());
        return c >= 0 ? c : 0x55FF55;
    }

    /** 解析 #RRGGBB / #AARRGGBB / #RGB；非法返回 -1。 */
    public static int parseColor(String hex) {
        if (hex == null) {
            return -1;
        }
        String s = hex.trim();
        if (s.startsWith("#")) {
            s = s.substring(1);
        }
        if (s.length() == 8) {
            s = s.substring(2);
        } else if (s.length() == 3) {
            s = "" + s.charAt(0) + s.charAt(0) + s.charAt(1) + s.charAt(1) + s.charAt(2) + s.charAt(2);
        }
        if (s.length() != 6) {
            return -1;
        }
        try {
            return Integer.parseInt(s, 16) & 0xFFFFFF;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    // ---------------- 功能 ----------------

    public static boolean autoSwitchElytra() {
        return CykitOptions.autoSwitchElytra.getBooleanValue();
    }

    public static boolean autoTotem() {
        return CykitOptions.autoTotem.getBooleanValue();
    }

    public static boolean disableGuiShadow() {
        return CykitOptions.disableGuiShadow.getBooleanValue();
    }

    /** 限流 CustomSkinLoader 的线程池（装了这个 mod 才有效）。 */
    public static boolean cslThrottle() {
        return CykitOptions.cslThrottle.getBooleanValue();
    }

    /** 完全跳过假人的皮肤查询（装 CustomSkinLoader 才生效）。 */
    public static boolean skipBotSkins() {
        return CykitOptions.skipBotSkins.getBooleanValue();
    }

    /** 跳过进服/切维度时的「加载地形中」界面。 */
    public static boolean skipJoinScreen() {
        return CykitOptions.skipJoinScreen.getBooleanValue();
    }

    public static boolean dragServers() {
        return CykitOptions.dragServers.getBooleanValue();
    }

    public static boolean dragPacks() {
        return CykitOptions.dragPacks.getBooleanValue();
    }

    /** 伪潜行：边缘防坠但不改潜行状态。 */
    public static boolean fakeSneak() {
        return CykitOptions.fakeSneak.getBooleanValue();
    }

    /** 始终潜行（原 Tweakeroo 永久潜行）。 */
    public static boolean alwaysSneak() {
        return CykitOptions.alwaysSneak.getBooleanValue();
    }

    /** 始终潜行在打开 GUI 时是否依然生效。 */
    public static boolean alwaysSneakInGui() {
        return CykitOptions.alwaysSneakInGui.getBooleanValue();
    }

    /** 玩家定位栏头像。 */
    public static boolean locatorHeads() {
        return CykitOptions.locatorHeads.getBooleanValue();
    }

    public static boolean autoEat() {
        return CykitOptions.autoEat.getBooleanValue();
    }

    public static int autoEatHunger() {
        return CykitOptions.autoEatHunger.getIntegerValue();
    }

    public static boolean autoEatNoSlowdown() {
        return CykitOptions.autoEatNoSlowdown.getBooleanValue();
    }

    public static boolean autoEatSkipHarmful() {
        return CykitOptions.autoEatSkipHarmful.getBooleanValue();
    }

    public static boolean locatorNames() {
        return CykitOptions.locatorNames.getBooleanValue();
    }

    public static boolean locatorBorder() {
        return CykitOptions.locatorBorder.getBooleanValue();
    }

    /** 描边颜色（解析失败就用不透明白）。 */
    public static int locatorBorderRgb() {
        int c = parseColor(CykitOptions.locatorBorderColor.getStringValue());
        return c < 0 ? 0xFFFFFF : c;
    }

    public static boolean autoReconnect() {
        return CykitOptions.autoReconnect.getBooleanValue();
    }

    public static int autoReconnectInterval() {
        return CykitOptions.autoReconnectInterval.getIntegerValue();
    }

    /** 每 tick 把“实时值”同步给结果仓库，保证时长/条数也是即时生效。 */
    public static void syncStore() {
        CykitMod.STORE.setDefaultDurationMs(durationSeconds() * 1000L);
        CykitMod.STORE.setMaxTargets(maxTargets());
    }

    // ---------------- 假人 ----------------

    /** 假人名前缀，空串回落 bot_。 */
    /** 假人名前缀：只允许 1~14 位字母数字下划线，非法就回落 bot_（防止拼进 /player 命令出问题）。 */
    public static String botPrefix() {
        String p = CykitOptions.botPrefix.getStringValue();
        if (p == null || !p.matches("[A-Za-z0-9_]{1,14}")) {
            return "bot_";
        }
        return p;
    }

    /** 尾数起始点：下一个假人编号的起点。 */
    public static int botTailStart() {
        return CykitOptions.botTailStart.getIntegerValue();
    }

    public static void setBotTailStart(int v) {
        CykitOptions.botTailStart.setIntegerValue(Math.max(1, v));
        CykitOptions.botTailStart.onValueChanged(true);
    }

    /** 下线判定距离（方块）。 */
    public static double killRange() {
        double v = CykitOptions.killRange.getDoubleValue();
        return Math.max(1.0, Math.min(64.0, v));
    }

    /** 当前下线方案是否为「双击召唤键」（另一个方案是专用下线热键）。 */
    /** 生存背包右侧是否显示「假人全物品」按钮。 */
    public static boolean inventoryItemBotsButton() {
        return CykitOptions.inventoryItemBotsButton.getBooleanValue();
    }

    /** 假人存入历史记录里是否缓存并显示物品库存。 */
    public static boolean storageHistoryCache() {
        return CykitOptions.storageHistoryCache.getBooleanValue();
    }

    public static boolean doublePressKill() {
        return CykitOptions.killMethod.getOptionListValue() == CykitOptions.KillMethod.DOUBLE_PRESS;
    }

}
