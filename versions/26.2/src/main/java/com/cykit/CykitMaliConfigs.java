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
 * <p>这套分组对每个分类都生效：所以「全部」页里 Finder 相关设置会挨在一起，
 * 「功能」页里自动进食 / 自动换装 / 移动手感 / 潜行 / 定位栏 / 界面与连接 / 列表拖动 各自成块。
 */
public final class CykitMaliConfigs extends MagicConfigGui {

    /** 分组顺序 = 这个表的顺序；组内顺序沿用 MagicLib 的排序 */
    private static final Map<String, Set<String>> GROUPS = new LinkedHashMap<>();

    static {
        GROUPS.put("§6§l自动进食",
                Set.of("autoEat", "autoEatHunger", "autoEatNoSlowdown", "autoEatSkipHarmful"));
        GROUPS.put("§6§l自动换装",
                Set.of("autoSwitchElytra", "autoTotem"));
        GROUPS.put("§6§l移动手感",
                Set.of("jumpDelayDisabled", "honeyBlockSlowDisabled", "iceSlipperinessDisabled",
                        "slimeBlockSlowDisabled", "soulSandSlowDisabled", "usingItemSlowDisabled",
                        "sneakingSlowDisabled", "cobwebSlowDisabled"));
        GROUPS.put("§6§l潜行",
                Set.of("fakeSneak", "alwaysSneak", "alwaysSneakInGui"));
        GROUPS.put("§6§l玩家定位栏",
                Set.of("locatorHeads", "locatorHeadSize", "locatorNames", "locatorBorder", "locatorBorderColor"));
        GROUPS.put("§6§l界面与连接",
                Set.of("disableGuiShadow", "autoReconnect", "autoReconnectInterval"));
        GROUPS.put("§6§l列表拖动",
                Set.of("dragServers", "dragPacks"));
        GROUPS.put("§6§lFinder 高亮",
                Set.of("enabled", "through", "entities", "autoColor", "color"));
        GROUPS.put("§6§lFinder 显示",
                Set.of("duration", "maxTargets", "outlineWidth", "outlineOpacity", "clearHighlights"));
        GROUPS.put("§6§lFinder 提示",
                Set.of("hud", "announce", "debug"));
        GROUPS.put("§6§l通用",
                Set.of("openConfig"));
        GROUPS.put("§6§l假人",
                Set.of("spawnBot", "botPrefix", "botTailStart", "killMethod",
                       "killBot", "killRange", "resetBotCounter"));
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

        // 没归到任何一组的（以后新加的选项）放最后，不至于凭空消失
        List<GuiConfigsBase.ConfigOptionWrapper> rest = new ArrayList<>();
        for (GuiConfigsBase.ConfigOptionWrapper wrapper : all) {
            boolean grouped = false;
            if (wrapper.getConfig() != null) {
                String name = wrapper.getConfig().getName();
                for (Set<String> names : GROUPS.values()) {
                    if (names.contains(name)) {
                        grouped = true;
                        break;
                    }
                }
            }
            if (!grouped) {
                rest.add(wrapper);
            }
        }
        if (!rest.isEmpty()) {
            out.add(new GuiConfigsBase.ConfigOptionWrapper("§6§l其它"));
            out.addAll(rest);
        }
        return out;
    }
}
