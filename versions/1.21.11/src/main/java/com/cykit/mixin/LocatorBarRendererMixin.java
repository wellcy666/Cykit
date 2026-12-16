package com.cykit.mixin;

import com.cykit.CykitLocatorHeads;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.contextualbar.LocatorBarRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.waypoints.PartialTickSupplier;
import net.minecraft.world.waypoints.TrackedWaypoint;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

/**
 * 玩家定位栏头像（1.21.11 版）。
 *
 * <p>定位栏每个点都是 {@code LocatorBarRenderer#method_70870(...)} 里
 * {@code blitSprite(GUI_TEXTURED, 箭头图标, x, y, 9, 9, 颜色)} 画出来的。
 * 这里先在方法头把当前路径点的 UUID 记下来，再把那次 blitSprite 换成玩家皮肤的脸。
 */
@Mixin(LocatorBarRenderer.class)
public class LocatorBarRendererMixin {

    @Unique
    private static UUID cykit$uuid;
    /** 头像左上角 y，用来判断上下箭头该往外顶多少 */
    @Unique
    private static int cykit$headY;

    @Inject(method = "method_70870", at = @At("HEAD"))
    private void cykit$capture(Entity entity, Level level, PartialTickSupplier supplier,
                               GuiGraphics graphics, int index, TrackedWaypoint waypoint,
                               CallbackInfo ci) {
        cykit$uuid = waypoint == null ? null : waypoint.id().left().orElse(null);
    }

    @Redirect(method = "method_70870", require = 0,
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIII)V"))
    private void cykit$headOrIcon(GuiGraphics graphics, RenderPipeline pipeline, Identifier sprite,
                                  int x, int y, int w, int h, int color) {
        if (CykitLocatorHeads.draw(graphics, cykit$uuid, x, y, w, h)) {
            // 记下头像位置（居中后的左上角），上下箭头按它做偏移
            int dh = Math.max(4, Math.round(h * CykitLocatorHeads.scale()));
            cykit$headY = y + h / 2 - dh / 2;
            return;
        }
        graphics.blitSprite(pipeline, sprite, x, y, w, h, color);
    }

    /** 上下方向的小三角：头像放大/缩小时一起往外/往里挪，不然头像一变它就悬空了。 */
    @Redirect(method = "method_70870", require = 0,
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"))
    private void cykit$pitchArrow(GuiGraphics graphics, RenderPipeline pipeline, Identifier sprite,
                                  int x, int y, int w, int h) {
        int offset = (CykitLocatorHeads.headHeight() - 9) / 2;
        int newY = y > CykitLocatorHeads.headCenterY() ? y + offset : y - offset;
        graphics.blitSprite(pipeline, sprite, x, newY, w, h);
    }
}
