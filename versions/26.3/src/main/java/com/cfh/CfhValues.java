package com.cfh;

import fi.dy.masa.malilib.util.data.Color4f;

/**
 * 实时取值层：直接读 MagicLib 的配置对象（界面里一改立刻生效，不用关界面）。
 */
public final class CfhValues {

    private CfhValues() {
    }

    public static boolean enabled() {
        return CfhOptions.enabled.getBooleanValue();
    }

    public static void setEnabled(boolean v) {
        CfhOptions.enabled.setBooleanValue(v);
    }

    public static boolean hud() {
        return CfhOptions.hud.getBooleanValue();
    }

    public static boolean entities() {
        return CfhOptions.entities.getBooleanValue();
    }

    public static void setEntities(boolean v) {
        CfhOptions.entities.setBooleanValue(v);
    }

    public static boolean through() {
        return CfhOptions.through.getBooleanValue();
    }

    public static void setThrough(boolean v) {
        CfhOptions.through.setBooleanValue(v);
    }

    public static boolean announce() {
        return CfhOptions.announce.getBooleanValue();
    }

    public static boolean debug() {
        return CfhOptions.debug.getBooleanValue();
    }

    public static double outlineWidth() {
        double v = CfhOptions.outlineWidth.getDoubleValue();
        return Math.max(1.0, Math.min(8.0, v));
    }

    public static int durationSeconds() {
        return CfhOptions.duration.getIntegerValue();
    }

    public static int maxTargets() {
        return CfhOptions.maxTargets.getIntegerValue();
    }

    /** 取色：返回 -1 表示按容器名散列（自动取色）。 */
    public static int color() {
        if (CfhOptions.autoColor.getBooleanValue()) {
            return -1;
        }
        return colorRgb();
    }

    /** 直接从 MaLiLib 的 Color4f 取 RGB —— 取色器改的就是这个对象。 */
    public static int colorRgb() {
        try {
            Color4f col = CfhOptions.color.getColor();
            if (col != null) {
                return ((col.ri & 0xFF) << 16) | ((col.gi & 0xFF) << 8) | (col.bi & 0xFF);
            }
        } catch (Throwable ignored) {
        }
        int c = parseColor(CfhOptions.color.getStringValue());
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
        return CfhOptions.autoSwitchElytra.getBooleanValue();
    }

    public static boolean autoTotem() {
        return CfhOptions.autoTotem.getBooleanValue();
    }

    public static boolean disableGuiShadow() {
        return CfhOptions.disableGuiShadow.getBooleanValue();
    }

    public static boolean dragServers() {
        return CfhOptions.dragServers.getBooleanValue();
    }

    public static boolean dragPacks() {
        return CfhOptions.dragPacks.getBooleanValue();
    }

    /** 伪潜行：边缘防坠但不改潜行状态。 */
    public static boolean fakeSneak() {
        return CfhOptions.fakeSneak.getBooleanValue();
    }

    /** 始终潜行（原 Tweakeroo 永久潜行）。 */
    public static boolean alwaysSneak() {
        return CfhOptions.alwaysSneak.getBooleanValue();
    }

    /** 始终潜行在打开 GUI 时是否依然生效。 */
    public static boolean alwaysSneakInGui() {
        return CfhOptions.alwaysSneakInGui.getBooleanValue();
    }

    /** 玩家定位栏头像。 */
    public static boolean locatorHeads() {
        return CfhOptions.locatorHeads.getBooleanValue();
    }

    public static boolean autoEat() {
        return CfhOptions.autoEat.getBooleanValue();
    }

    public static int autoEatHunger() {
        return CfhOptions.autoEatHunger.getIntegerValue();
    }

    public static boolean autoEatNoSlowdown() {
        return CfhOptions.autoEatNoSlowdown.getBooleanValue();
    }

    public static boolean autoEatSkipHarmful() {
        return CfhOptions.autoEatSkipHarmful.getBooleanValue();
    }

    public static boolean locatorNames() {
        return CfhOptions.locatorNames.getBooleanValue();
    }

    public static boolean locatorBorder() {
        return CfhOptions.locatorBorder.getBooleanValue();
    }

    /** 描边颜色（解析失败就用不透明白）。 */
    public static int locatorBorderRgb() {
        int c = parseColor(CfhOptions.locatorBorderColor.getStringValue());
        return c < 0 ? 0xFFFFFF : c;
    }

    public static boolean autoReconnect() {
        return CfhOptions.autoReconnect.getBooleanValue();
    }

    public static int autoReconnectInterval() {
        return CfhOptions.autoReconnectInterval.getIntegerValue();
    }

    /** 每 tick 把“实时值”同步给结果仓库，保证时长/条数也是即时生效。 */
    public static void syncStore() {
        CfhMod.STORE.setDefaultDurationMs(durationSeconds() * 1000L);
        CfhMod.STORE.setMaxTargets(maxTargets());
    }
}
