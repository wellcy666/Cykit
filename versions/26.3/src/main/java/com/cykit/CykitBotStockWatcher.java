package com.cykit;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;

/**
 * 监视玩家手动打开 GCA 假人背包（90 槽菜单）时从假人里取走物品：
 * 打开时记录假人容器（0..53 槽）的库存快照，关闭时对比净减少量并从历史缓存里扣减。
 */
public final class CykitBotStockWatcher {

    private static AbstractContainerScreen<?> trackedScreen;
    private static int trackedContainerId = -1;
    private static String trackedBot = null;
    private static Map<String, Integer> baseline = null;
    private static Map<String, Integer> latest = null;

    private CykitBotStockWatcher() {
    }

    /**
     * 假人背包里真正存放物品的槽位（DDS 统一镜像菜单按 targetMain/targetHotbar 分区；
     * 读不到时退回 0..53）。
     */
    private static int[][] targetRanges(AbstractContainerMenu menu) {
        try {
            Class<?> c = menu.getClass();
            int ms = (int) c.getMethod("targetMainStart").invoke(menu);
            int me = (int) c.getMethod("targetMainEnd").invoke(menu);
            int hs = (int) c.getMethod("targetHotbarStart").invoke(menu);
            int he = (int) c.getMethod("targetHotbarEnd").invoke(menu);
            if (ms >= 0 && me > ms && hs >= 0 && he > hs) {
                return new int[][]{{ms, me}, {hs, he}};
            }
        } catch (Throwable ignored) {
            // 非 DDS 镜像菜单：退回默认
        }
        return new int[][]{{0, Math.min(54, menu.slots.size())}};
    }

    private static Map<String, Integer> snapshot(AbstractContainerMenu menu) {
        Map<String, Integer> map = new HashMap<>();
        int limit = menu.slots.size();
        for (int[] range : targetRanges(menu)) {
            int from = Math.max(0, range[0]);
            int to = Math.min(limit, range[1]);
            for (int i = from; i < to; i++) {
                ItemStack st = menu.slots.get(i).getItem();
                if (st == null || st.isEmpty()) {
                    continue;
                }
                ItemStack counted = st;
                if (CykitShulker.isShulker(st)) {
                    ItemStack content = CykitShulker.singleTypeContent(st);
                    if (!content.isEmpty()) {
                        counted = content;
                    }
                }
                String id = BuiltInRegistries.ITEM.getKey(counted.getItem()).toString();
                map.merge(id, counted.getCount(), Integer::sum);
            }
        }
        return map;
    }

    private static void finalizeTracking() {
        if (trackedBot != null && baseline != null && latest != null) {
            for (Map.Entry<String, Integer> e : baseline.entrySet()) {
                int after = latest.getOrDefault(e.getKey(), 0);
                if (after < e.getValue()) {
                    CykitBotHistory.decrease(trackedBot, e.getKey(), e.getValue() - after);
                }
            }
        }
        trackedScreen = null;
        trackedContainerId = -1;
        trackedBot = null;
        baseline = null;
        latest = null;
    }

    public static void tick(Minecraft mc) {
        boolean open = mc.gui.screen() instanceof AbstractContainerScreen<?> acs
                && acs.getMenu().slots.size() >= 90;
        if (!open) {
            if (trackedScreen != null) {
                finalizeTracking();
            }
            return;
        }
        AbstractContainerScreen<?> acs = (AbstractContainerScreen<?>) mc.gui.screen();
        if (acs != trackedScreen || acs.getMenu().containerId != trackedContainerId) {
            if (trackedScreen != null) {
                finalizeTracking();
            }
            trackedScreen = acs;
            trackedContainerId = acs.getMenu().containerId;
            trackedBot = CykitBotHistory.matchBotByTitle(acs.getTitle().getString());
            baseline = trackedBot != null ? snapshot(acs.getMenu()) : null;
            latest = baseline != null ? new HashMap<>(baseline) : null;
            return;
        }
        if (trackedBot != null) {
            latest = snapshot(acs.getMenu());
        }
    }
}
