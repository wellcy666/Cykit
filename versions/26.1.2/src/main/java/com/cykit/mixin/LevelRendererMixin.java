package com.cykit.mixin;

import com.cykit.CykitRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 1.21.9 起 Fabric 移除了 WorldRenderEvents，世界渲染挂钩改为直接在
 * {@code LevelRenderer#renderBlockOutline} 尾部追加。该方法是 framegraph 里
 * 方块轮廓的绘制点，此时 PoseStack 干净（不含相机平移）、BufferSource 可用，
 * 画出来的线框与 1.21.8 的 AFTER_TRANSLUCENT 回调位置等价。
 */
@Mixin(LevelRenderer.class)
public class LevelRendererMixin {

    /**
     * renderBlockOutline 会被调用两次（半透明 / 非半透明），只挑非半透明那次画，
     * 避免高亮框画两遍。
     */
    @Inject(method = "renderBlockOutline", at = @At("HEAD"))
    private void cykit$renderHighlights(MultiBufferSource.BufferSource buffers, PoseStack pose,
                                        boolean translucent, LevelRenderState state, CallbackInfo ci) {
        if (translucent) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.gameRenderer == null || mc.gameRenderer.getMainCamera() == null) {
            return;
        }
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        CykitRenderer.renderLevel(pose, buffers, cam);
    }
}
