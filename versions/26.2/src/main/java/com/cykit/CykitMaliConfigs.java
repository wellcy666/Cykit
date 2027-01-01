package com.cykit;

import fi.dy.masa.malilib.gui.GuiConfigsBase;
import net.minecraft.client.gui.screens.Screen;
import top.hendrixshen.magiclib.api.i18n.I18n;
import top.hendrixshen.magiclib.impl.malilib.config.gui.MagicConfigGui;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 配置界面：MagicLib 的 {@link MagicConfigGui}，加上「分组标题」。
 *
 * <p>MagicLib 只按「分类」过滤，没有子分类，也不支持自定义排序（只有字母/最近使用）。
 * 所以这里在 {@link #getConfigs()} 里把当前分类的选项按主题重新聚拢，
 * 每组前面插一行标题（MaLiLib 的 {@code ConfigOptionWrapper(String)} 就是纯文本行）。
 *
 * <p>分组（7 个）：Finder 显示 / Finder 提示 / 自动操作 / 移动与潜行 / 界面 / 连接与性能 / 假人。
 * 每个选项只归入一个分组，按当前分类过滤后只显示有内容的分组。
 */
public final class CykitMaliConfigs extends MagicConfigGui {

    /** 分组顺序 = 这个表的顺序；组内顺序沿用 MagicLib 的排序 */
    private static final Map<String, Set<String>> GROUPS = new LinkedHashMap<>();

    static {
        // 分组顺序：Finder 高亮 → 功能（自动操作 / 移动与潜行 / 界面 / 连接与性能）→ 假人
        GROUPS.put(I18n.tr("cykit.config.group.finder_display"),
                Set.of("enabled", "through", "entities", "autoColor", "color",
                        "outlineWidth", "outlineOpacity", "duration", "maxTargets", "clearHighlights"));
        GROUPS.put(I18n.tr("cykit.config.group.finder_tips"),
                Set.of("hud", "announce", "debug"));
        GROUPS.put(I18n.tr("cykit.config.group.auto"),
                Set.of("autoEat", "autoEatHunger", "autoEatNoSlowdown", "autoEatSkipHarmful",
                        "autoSwitchElytra", "autoTotem"));
        GROUPS.put(I18n.tr("cykit.config.group.movement"),
                Set.of("jumpDelayDisabled", "honeyBlockSlowDisabled", "iceSlipperinessDisabled",
                        "slimeBlockSlowDisabled", "soulSandSlowDisabled", "usingItemSlowDisabled",
                        "sneakingSlowDisabled", "cobwebSlowDisabled",
                        "fakeSneak", "alwaysSneak", "alwaysSneakInGui"));
        GROUPS.put(I18n.tr("cykit.config.group.interface"),
                Set.of("disableGuiShadow", "skipJoinScreen",
                        "locatorHeads", "locatorHeadSize", "locatorNames", "locatorBorder", "locatorBorderColor",
                        "dragServers", "dragPacks", "openConfig"));
        GROUPS.put(I18n.tr("cykit.config.group.connection"),
                Set.of("autoReconnect", "autoReconnectInterval", "cslThrottle", "skipBotSkins"));
        GROUPS.put(I18n.tr("cykit.config.group.fake_players"),
                Set.of("spawnBot", "botPrefix", "botTailStart", "killMethod",
                        "killBot", "killRange", "resetBotCounter", "inventoryItemBotsButton",
                        "storageHistoryCache"));
    }

    public CykitMaliConfigs(Screen parent) {
        super(CykitMod.MOD_ID, CykitOptions.MANAGER, I18n.tr("cykit.gui.title.configs"));
    }

    @Override
    public boolean isDebug() {
        return CykitOptions.debug.getBooleanValue();
    }

    @Override
    public List<GuiConfigsBase.ConfigOptionWrapper> getConfigs() {
        List<GuiConfigsBase.ConfigOptionWrapper> all = super.getConfigs();
        if (all.isEmpty()) {
            return all;
        }

        List<GuiConfigsBase.ConfigOptionWrapper> out = new ArrayList<>(all.size() + GROUPS.size());
        for (Map.Entry<String, Set<String>> entry : GROUPS.entrySet()) {
            List<GuiConfigsBase.ConfigOptionWrapper> matched = new ArrayList<>();
            for (GuiConfigsBase.ConfigOptionWrapper wrapper : all) {
                if (wrapper.getConfig() == null) {
                    continue;
                }
                if (entry.getValue().contains(wrapper.getConfig().getName())) {
                    matched.add(wrapper);
                }
            }
            if (matched.isEmpty()) {
                continue;
            }
            out.add(new GuiConfigsBase.ConfigOptionWrapper(entry.getKey()));
            out.addAll(matched);
        }

        // 新加选项必须同步登记进 GROUPS，否则不会出现在界面里
        return out;
    }
}
