package com.cykit;

import fi.dy.masa.malilib.config.IConfigOptionListEntry;
import top.hendrixshen.magiclib.api.i18n.I18n;
import top.hendrixshen.magiclib.api.malilib.annotation.Config;
import top.hendrixshen.magiclib.api.malilib.config.MagicConfigManager;
import top.hendrixshen.magiclib.impl.malilib.config.GlobalConfigManager;
import top.hendrixshen.magiclib.impl.malilib.config.MagicConfigFactory;
import top.hendrixshen.magiclib.impl.malilib.config.option.MagicConfigBoolean;
import top.hendrixshen.magiclib.impl.malilib.config.option.MagicConfigBooleanHotkeyed;
import top.hendrixshen.magiclib.impl.malilib.config.option.MagicConfigColor;
import top.hendrixshen.magiclib.impl.malilib.config.option.MagicConfigDouble;
import top.hendrixshen.magiclib.impl.malilib.config.option.MagicConfigHotkey;
import top.hendrixshen.magiclib.impl.malilib.config.option.MagicConfigInteger;
import top.hendrixshen.magiclib.impl.malilib.config.option.MagicConfigOptionList;
import top.hendrixshen.magiclib.impl.malilib.config.option.MagicConfigString;

/**
 * 配置（MagicLib 风格，和 Oh-My-Minecraft-Client 完全同一套）。
 *
 * 带热键的功能项一律用 {@link MagicConfigBooleanHotkeyed}：界面上是「开关 + 热键按钮」一体，
 * 热键按一下直接翻转开关（MaLiLib 内部已经接好 toggle 回调），和 OMC 的做法一致。
 */
public final class CykitOptions {

    /** 分类：Finder 高亮 */
    public static final String CAT_FINDER = "finder_highlight";
    /** 分类：功能（自动操作 / 移动与潜行 / 界面 / 连接与性能） */
    public static final String CAT_FEATURES = "features";
    /** 分类：假人（Carpet /player 命令封装） */
    public static final String CAT_FAKE = "fake_players";

    public static final MagicConfigManager MANAGER = GlobalConfigManager.getConfigManager(CykitMod.MOD_ID);
    public static final MagicConfigFactory FACTORY = MANAGER.getConfigFactory();

    // ---------------- Finder 高亮 ----------------

    @Config(category = CAT_FINDER)
    public static MagicConfigBooleanHotkeyed enabled = FACTORY.newConfigBooleanHotkeyed("enabled", true);

    @Config(category = CAT_FINDER)
    public static MagicConfigBooleanHotkeyed through = FACTORY.newConfigBooleanHotkeyed("through", true);

    @Config(category = CAT_FINDER)
    public static MagicConfigBoolean hud = FACTORY.newConfigBoolean("hud", true);

    @Config(category = CAT_FINDER)
    public static MagicConfigBooleanHotkeyed entities = FACTORY.newConfigBooleanHotkeyed("entities", true);

    @Config(category = CAT_FINDER)
    public static MagicConfigBoolean autoColor = FACTORY.newConfigBoolean("autoColor", false);

    @Config(category = CAT_FINDER)
    public static MagicConfigColor color = FACTORY.newConfigColor("color", "#55FF55");

    @Config(category = CAT_FINDER)
    public static MagicConfigDouble outlineWidth = FACTORY.newConfigDouble("outlineWidth", 3.0, 1.0, 8.0, true);
    @Config(category = CAT_FINDER)
    public static MagicConfigInteger outlineOpacity = FACTORY.newConfigInteger("outlineOpacity", 255, 0, 255, true);
    @Config(category = CAT_FINDER)
    public static MagicConfigHotkey clearHighlights = FACTORY.newConfigHotkey("clearHighlights", "");

    @Config(category = CAT_FINDER)
    public static MagicConfigInteger duration = FACTORY.newConfigInteger("duration", 60, 5, 600, true);

    @Config(category = CAT_FINDER)
    public static MagicConfigInteger maxTargets = FACTORY.newConfigInteger("maxTargets", 1024, 1, 4096, true);

    @Config(category = CAT_FINDER)
    public static MagicConfigBoolean announce = FACTORY.newConfigBoolean("announce", false);

    @Config(category = CAT_FINDER)
    public static MagicConfigBoolean debug = FACTORY.newConfigBoolean("debug", false);

    // ---------------- 功能 ----------------

    @Config(category = CAT_FEATURES)
    public static MagicConfigBooleanHotkeyed autoSwitchElytra = FACTORY.newConfigBooleanHotkeyed("autoSwitchElytra", false);

    @Config(category = CAT_FEATURES)
    public static MagicConfigBooleanHotkeyed autoTotem = FACTORY.newConfigBooleanHotkeyed("autoTotem", false);

    @Config(category = CAT_FEATURES)
    public static MagicConfigBooleanHotkeyed disableGuiShadow = FACTORY.newConfigBooleanHotkeyed("disableGuiShadow", false);

    @Config(category = CAT_FEATURES)
    public static MagicConfigBooleanHotkeyed cslThrottle = FACTORY.newConfigBooleanHotkeyed("cslThrottle", false);

    @Config(category = CAT_FEATURES)
    public static MagicConfigBooleanHotkeyed skipBotSkins = FACTORY.newConfigBooleanHotkeyed("skipBotSkins", false);

    @Config(category = CAT_FEATURES)
    public static MagicConfigBooleanHotkeyed skipJoinScreen = FACTORY.newConfigBooleanHotkeyed("skipJoinScreen", false);

    @Config(category = CAT_FEATURES)
    public static MagicConfigBooleanHotkeyed autoReconnect = FACTORY.newConfigBooleanHotkeyed("autoReconnect", false);

    @Config(category = CAT_FEATURES)
    public static MagicConfigBooleanHotkeyed jumpDelayDisabled = FACTORY.newConfigBooleanHotkeyed("jumpDelayDisabled", false);

    @Config(category = CAT_FEATURES)
    public static MagicConfigBooleanHotkeyed honeyBlockSlowDisabled = FACTORY.newConfigBooleanHotkeyed("honeyBlockSlowDisabled", false);

    @Config(category = CAT_FEATURES)
    public static MagicConfigBooleanHotkeyed iceSlipperinessDisabled = FACTORY.newConfigBooleanHotkeyed("iceSlipperinessDisabled", false);

    @Config(category = CAT_FEATURES)
    public static MagicConfigBooleanHotkeyed slimeBlockSlowDisabled = FACTORY.newConfigBooleanHotkeyed("slimeBlockSlowDisabled", false);

    @Config(category = CAT_FEATURES)
    public static MagicConfigBooleanHotkeyed soulSandSlowDisabled = FACTORY.newConfigBooleanHotkeyed("soulSandSlowDisabled", false);

    @Config(category = CAT_FEATURES)
    public static MagicConfigBooleanHotkeyed usingItemSlowDisabled = FACTORY.newConfigBooleanHotkeyed("usingItemSlowDisabled", false);

    @Config(category = CAT_FEATURES)
    public static MagicConfigBooleanHotkeyed sneakingSlowDisabled = FACTORY.newConfigBooleanHotkeyed("sneakingSlowDisabled", false);

    @Config(category = CAT_FEATURES)
    public static MagicConfigBooleanHotkeyed cobwebSlowDisabled = FACTORY.newConfigBooleanHotkeyed("cobwebSlowDisabled", false);

    @Config(category = CAT_FEATURES)
    public static MagicConfigBooleanHotkeyed fakeSneak = FACTORY.newConfigBooleanHotkeyed("fakeSneak", false);

    @Config(category = CAT_FEATURES)
    public static MagicConfigBooleanHotkeyed alwaysSneak = FACTORY.newConfigBooleanHotkeyed("alwaysSneak", false);

    @Config(category = CAT_FEATURES)
    public static MagicConfigBoolean alwaysSneakInGui = FACTORY.newConfigBoolean("alwaysSneakInGui", false);

    @Config(category = CAT_FEATURES)
    public static MagicConfigBooleanHotkeyed locatorHeads = FACTORY.newConfigBooleanHotkeyed("locatorHeads", false);

    @Config(category = CAT_FEATURES)
    public static MagicConfigDouble locatorHeadSize = FACTORY.newConfigDouble("locatorHeadSize", 100.0, 50.0, 150.0, true);

    @Config(category = CAT_FEATURES)
    public static MagicConfigBooleanHotkeyed autoEat = FACTORY.newConfigBooleanHotkeyed("autoEat", false);

    @Config(category = CAT_FEATURES)
    public static MagicConfigInteger autoEatHunger = FACTORY.newConfigInteger("autoEatHunger", 14, 1, 20, true);

    @Config(category = CAT_FEATURES)
    public static MagicConfigBoolean autoEatNoSlowdown = FACTORY.newConfigBoolean("autoEatNoSlowdown", true);

    @Config(category = CAT_FEATURES)
    public static MagicConfigBoolean autoEatSkipHarmful = FACTORY.newConfigBoolean("autoEatSkipHarmful", true);

    @Config(category = CAT_FEATURES)
    public static MagicConfigBoolean locatorNames = FACTORY.newConfigBoolean("locatorNames", false);

    @Config(category = CAT_FEATURES)
    public static MagicConfigBoolean locatorBorder = FACTORY.newConfigBoolean("locatorBorder", false);

    @Config(category = CAT_FEATURES)
    public static MagicConfigColor locatorBorderColor = FACTORY.newConfigColor("locatorBorderColor", "#FFFFFFFF");

    @Config(category = CAT_FEATURES)
    public static MagicConfigBooleanHotkeyed dragServers = FACTORY.newConfigBooleanHotkeyed("dragServers", true);

    @Config(category = CAT_FEATURES)
    public static MagicConfigBooleanHotkeyed dragPacks = FACTORY.newConfigBooleanHotkeyed("dragPacks", true);

    @Config(category = CAT_FEATURES)
    public static MagicConfigInteger autoReconnectInterval = FACTORY.newConfigInteger("autoReconnectInterval", 5, 1, 300, true);

    // ---------------- 通用 ----------------

    // ---------------- 假人（发 Carpet /player 命令，服务器需装 Carpet 或 Carpet Org Addition） ----------------

    @Config(category = CAT_FAKE)
    public static MagicConfigHotkey spawnBot = FACTORY.newConfigHotkey("spawnBot", "");

    @Config(category = CAT_FAKE)
    public static MagicConfigString botPrefix = FACTORY.newConfigString("botPrefix", "bot_");

    @Config(category = CAT_FAKE)
    public static MagicConfigInteger botTailStart = FACTORY.newConfigInteger("botTailStart", 1, 1, 9999, true);

    @Config(category = CAT_FAKE)
    public static MagicConfigOptionList killMethod =
            FACTORY.newConfigOptionList("killMethod", KillMethod.DOUBLE_PRESS);

    /** 下线方案：双击召唤键 / 专用下线热键，界面里点按钮循环切换。 */
    public enum KillMethod implements IConfigOptionListEntry {
        DOUBLE_PRESS, HOTKEY;

        @Override
        public String getStringValue() {
            return name().toLowerCase();
        }

        @Override
        public String getDisplayName() {
            return I18n.tr("cykit.config.option.killMethod.value." + getStringValue());
        }

        @Override
        public IConfigOptionListEntry cycle(boolean forward) {
            // 只有两个方案，正向反向切换都是另一个
            return this == DOUBLE_PRESS ? HOTKEY : DOUBLE_PRESS;
        }

        @Override
        public IConfigOptionListEntry fromString(String value) {
            if (value == null) {
                return DOUBLE_PRESS;
            }
            try {
                return valueOf(value.toUpperCase());
            } catch (IllegalArgumentException e) {
                return DOUBLE_PRESS;
            }
        }
    }

    @Config(category = CAT_FAKE)
    public static MagicConfigDouble killRange = FACTORY.newConfigDouble("killRange", 8.0, 1.0, 64.0, true);

    @Config(category = CAT_FAKE)
    public static MagicConfigHotkey killBot = FACTORY.newConfigHotkey("killBot", "");

    @Config(category = CAT_FAKE)
    public static MagicConfigHotkey resetBotCounter = FACTORY.newConfigHotkey("resetBotCounter", "");

    @Config(category = CAT_FAKE)
    public static MagicConfigBooleanHotkeyed inventoryItemBotsButton =
            FACTORY.newConfigBooleanHotkeyed("inventoryItemBotsButton", false);

    @Config(category = CAT_FAKE)
    public static MagicConfigBooleanHotkeyed storageHistoryCache =
            FACTORY.newConfigBooleanHotkeyed("storageHistoryCache", false);

    @Config(category = CAT_FEATURES)
    public static MagicConfigHotkey openConfig = FACTORY.newConfigHotkey("openConfig", "F,C");

    private CykitOptions() {
    }
}
