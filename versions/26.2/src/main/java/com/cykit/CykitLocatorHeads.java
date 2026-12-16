package com.cykit;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.entity.player.PlayerSkin;

import java.util.UUID;

/**
 * 玩家定位栏头像（26.1.2 版）：把定位栏上的方位点换成玩家皮肤头像。
 *
 * <p>头像取自该玩家 {@code PlayerInfo#getSkin().body()} 的皮肤图，UV 用 (8, 8) 那块 8×8 的脸，
 * 皮肤图整体 64×64。只画脸，不做描边/名字/罗盘。
 */
public final class CykitLocatorHeads {

    private static int lastDh = 9;
    private static int lastCenterY = 0;

    public static int headHeight() {
        return lastDh;
    }

    public static int headCenterY() {
        return lastCenterY;
    }

    private CykitLocatorHeads() {
    }

    public static boolean enabled() {
        return CykitOptions.locatorHeads.getBooleanValue();
    }

    public static float scale() {
        return (float) (CykitOptions.locatorHeadSize.getDoubleValue() / 100.0);
    }

    /**
     * 在 {@code (x, y, w, h)} 这块区域里画玩家头像。
     *
     * @return true = 已经画了头像（调用方不要再画原图标）；false = 画不了，走原逻辑
     */
    public static boolean draw(GuiGraphicsExtractor graphics, UUID uuid, int x, int y, int w, int h) {
        if (!enabled() || uuid == null) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() == null) {
            return false;
        }
        PlayerInfo info = mc.getConnection().getPlayerInfo(uuid);
        if (info == null) {
            return false;
        }
        PlayerSkin skin;
        try {
            skin = info.getSkin();
        } catch (Throwable t) {
            return false;
        }
        if (skin == null || skin.body() == null) {
            return false;
        }
        float s = scale();
        int dw = Math.max(4, Math.round(w * s));
        int dh = Math.max(4, Math.round(h * s));
        // 以「原图标矩形中心」为基准居中（四舍五入，避免 odd/even 差半像素看着偏）
        int cx = x + w / 2;
        int cy = y + h / 2;
        int dx = cx - dw / 2;
        int dy = cy - dh / 2;
        lastDh = dh;
        lastCenterY = cy;
        PlayerFaceExtractor.extractRenderState(graphics, skin, dx, dy, dw);

        if (CykitValues.locatorBorder()) {
            int color = 0xFF000000 | CykitValues.locatorBorderRgb();
            // 边框贴着当前头像的矩形（随头像大小一起变），厚度 1px
            graphics.fill(dx, dy, dx + dw, dy + 1, color);
            graphics.fill(dx, dy + dh - 1, dx + dw, dy + dh, color);
            graphics.fill(dx, dy, dx + 1, dy + dh, color);
            graphics.fill(dx + dw - 1, dy, dx + dw, dy + dh, color);
        }

        if (CykitValues.locatorNames()) {
            try {
                String name = info.getProfile().name();
                if (name != null && !name.isEmpty()) {
                    int width = mc.font.width(name);
                    graphics.text(mc.font, name, dx + (dw - width) / 2, dy - mc.font.lineHeight - 1, 0xFFFFFFFF, true);
                }
            } catch (Throwable ignored) {
            }
        }
        return true;
    }
}
