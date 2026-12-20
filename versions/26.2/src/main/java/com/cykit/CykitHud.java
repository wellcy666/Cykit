package com.cykit;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 左上角极简结果列表：名称 ×数量 · 距离 · 上下。 */
public final class CykitHud {

    private static final int LIST_MAX = 6;
    private static final Identifier HUD_ID = Identifier.fromNamespaceAndPath("cykit", "finder_hud");

    private CykitHud() {
    }

    public static void register() {
        HudElementRegistry.addLast(HUD_ID, CykitHud::onHud);
    }

    private static void onHud(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (!CykitValues.enabled() || !CykitValues.hud() || mc.level == null || mc.player == null
                || mc.gui.hud.isHidden() || mc.gui.screen() != null) {
            return;
        }
        long now = System.currentTimeMillis();
        CykitMod.STORE.prune(now);
        List<HighlightTarget> targets = CykitMod.visibleTargets();
        if (targets.isEmpty()) {
            return;
        }
        double px = mc.player.getX();
        double py = mc.player.getY();
        double pz = mc.player.getZ();
        List<HighlightTarget> sorted = new ArrayList<>(targets);
        sorted.sort((a, b) -> Double.compare(CykitRenderer.distSq(a, px, py, pz),
                CykitRenderer.distSq(b, px, py, pz)));

        int rows = Math.min(LIST_MAX, sorted.size());
        int lineH = 10;
        int x = 6;
        int y = 6;
        String header = String.format(Locale.ROOT, "CYKit  %d", sorted.size());
        String[] rowTexts = new String[rows];
        int maxWidth = mc.font.width(header) + 5;
        for (int i = 0; i < rows; i++) {
            HighlightTarget t = sorted.get(i);
            rowTexts[i] = String.format(Locale.ROOT, "%s%s  %.0fm%s",
                    t.label(),
                    t.count() == null ? "" : " ×" + t.count(),
                    Math.sqrt(CykitRenderer.distSq(t, px, py, pz)),
                    t.y + 0.5 > py + 0.5 ? "  ↑" : t.y + 0.5 < py - 0.5 ? "  ↓" : "");
            maxWidth = Math.max(maxWidth, mc.font.width(rowTexts[i]) + 7);
        }
        g.fill(x - 3, y - 3, x + maxWidth, y + 11 + rows * lineH, 0x66000000);
        g.text(mc.font, header, x, y, 0xFF8FD6FF, false);
        int yy = y + 11;
        for (int i = 0; i < rows; i++) {
            HighlightTarget t = sorted.get(i);
            int rgb = CykitRenderer.colorOf(t) | 0xFF000000;
            g.fill(x, yy + 2, x + 2, yy + 7, rgb);
            g.text(mc.font, rowTexts[i], x + 5, yy, 0xFFE2E2E2, false);
            yy += lineH;
        }
    }
}
