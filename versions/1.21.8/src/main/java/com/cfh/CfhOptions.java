package com.cfh;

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

/**
 * 配置（MagicLib 风格，和 Oh-My-Minecraft-Client 完全同一套）。
 *
 * 带热键的功能项一律用 {@link MagicConfigBooleanHotkeyed}：界面上是「开关 + 热键按钮」一体，
 * 热键按一下直接翻转开关（MaLiLib 内部已经接好 toggle 回调），和 OMC 的做法一致。
 */
public final class CfhOptions {

    /** 分类：Finder 高亮（渲染相关） */
    public static final String CAT_FINDER = "finder_highlight";
    /** 分类：功能（自动切换鞘翅 / 自动图腾 / 禁用界面阴影 / 自动重连） */
    public static final String CAT_FEATURES = "features";
    /** 分类：通用（打开设置热键） */
    public static final String CAT_GENERIC = "generic";

    public static final MagicConfigManager MANAGER = GlobalConfigManager.getConfigManager(CfhMod.MOD_ID);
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
    public static MagicConfigInteger duration = FACTORY.newConfigInteger("duration", 60, 5, 600, true);

    @Config(category = CAT_FINDER)
    public static MagicConfigInteger maxTargets = FACTORY.newConfigInteger("maxTargets", 96, 1, 512, true);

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
    public static MagicConfigBooleanHotkeyed alwaysSneak = FACTORY.newConfigBooleanHotkeyed("alwaysSneak", true);

    @Config(category = CAT_FEATURES)
    public static MagicConfigBoolean alwaysSneakInGui = FACTORY.newConfigBoolean("alwaysSneakInGui", true);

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

    @Config(category = CAT_GENERIC)
    public static MagicConfigHotkey openConfig = FACTORY.newConfigHotkey("openConfig", "F,C");

    private CfhOptions() {
    }
}
