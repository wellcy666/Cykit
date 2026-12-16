package com.cykit.mixin;

import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.feature.NameTagFeatureRenderer;
import net.minecraft.network.chat.Component;
import org.joml.Matrix4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 绕过 `Font#drawInBatch(Component, ...)` 的 AbstractMethodError。
 *
 * <p>某个兼容层会把 {@code Font} 里这个重载改写成 abstract（谁先写取决于 mod 加载顺序），
 * 于是渲染玩家名牌时 {@code NameTagFeatureRenderer} 一调用就崩：
 *
 * <pre>
 * java.lang.AbstractMethodError: Receiver class net.minecraft.client.gui.Font does not define
 *   or inherit an implementation of the resolved method 'abstract void drawInBatch(Component, ...)'
 * </pre>
 *
 * <p>与其去抢 {@code @Overwrite}（抢不过就崩），不如**改调用点**：把
 * {@code NameTagFeatureRenderer} 里那次调用换成走 {@code FormattedCharSequence} 的重载。
 * 两个重载的实现逐字节一致（只差 {@code component.getVisualOrderText()}），行为完全等价，
 * 而且不依赖任何 mixin 顺序。
 */
@Mixin(NameTagFeatureRenderer.class)
public class NameTagFontFixMixin {

    @Redirect(method = "renderTranslucent",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/Font;drawInBatch(Lnet/minecraft/network/chat/Component;FFIZLorg/joml/Matrix4fc;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/client/gui/Font$DisplayMode;II)V"))
    private void cykit$drawViaSequence(Font font, Component text, float x, float y, int color,
                                       boolean dropShadow, Matrix4fc matrix, MultiBufferSource buffers,
                                       Font.DisplayMode displayMode, int backgroundColor, int lightCoords) {
        font.drawInBatch(text.getVisualOrderText(), x, y, color, dropShadow,
                matrix, buffers, displayMode, backgroundColor, lightCoords);
    }
}
