package com.cykit.mixin;

import com.cykit.CykitLocatorHeads;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.contextualbar.LocatorBarRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.waypoints.TrackedWaypoint;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

/** 玩家定位栏头像（1.21.8 版）。1.21.8 的 method_70870 比 1.21.11 少了 Entity / PartialTickSupplier 两个参数。 */
@Mixin(LocatorBarRenderer.class)
public class LocatorBarRendererMixin {

    @Unique
    private static UUID cykit$uuid;
    @Unique
    private static int cykit$headY;

    @Inject(method = "method_70870", at = @At("HEAD"))
    private void cykit$capture(Level level, GuiGraphics graphics, int index,
                               TrackedWaypoint waypoint, CallbackInfo ci) {
        cykit$uuid = waypoint == null ? null : waypoint.id().left().orElse(null);
    }

    @Redirect(method = "method_70870", require = 0,
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/ResourceLocation;IIIII)V"))
    private void cykit$headOrIcon(GuiGraphics graphics, RenderPipeline pipeline, ResourceLocation sprite,
                                  int x, int y, int w, int h, int color) {
        if (CykitLocatorHeads.draw(graphics, cykit$uuid, x, y, w, h)) {
            int dh = Math.max(4, Math.round(h * CykitLocatorHeads.scale()));
            cykit$headY = y + h / 2 - dh / 2;
            return;
        }
        graphics.blitSprite(pipeline, sprite, x, y, w, h, color);
    }

    @Redirect(method = "method_70870", require = 0,
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/ResourceLocation;IIII)V"))
    private void cykit$pitchArrow(GuiGraphics graphics, RenderPipeline pipeline, ResourceLocation sprite,
                                  int x, int y, int w, int h) {
        int offset = (CykitLocatorHeads.headHeight() - 9) / 2;
        int newY = y > CykitLocatorHeads.headCenterY() ? y + offset : y - offset;
        graphics.blitSprite(pipeline, sprite, x, newY, w, h);
    }
}
