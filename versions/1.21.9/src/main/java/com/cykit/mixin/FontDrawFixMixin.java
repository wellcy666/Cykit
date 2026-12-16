package com.cykit.mixin;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

/**
 * 修 `AbstractMethodError: Font.drawInBatch(Component, ...)`。
 *
 * <p>某些版本里 {@code Font#drawInBatch(Component, ...)} 这个重载在运行时变成了抽象方法
 * （被别的 mixin 顶掉了实现），于是只要渲染玩家名牌就会崩：
 *
 * <pre>
 * java.lang.AbstractMethodError: Receiver class net.minecraft.client.gui.Font does not define
 *   or inherit an implementation of the resolved method 'abstract void drawInBatch(Component, ...)'
 *     at NameTagFeatureRenderer.render(...)
 * </pre>
 *
 * <p>这里用 @Overwrite 把它补成「转调 FormattedCharSequence 重载」，
 * 和原版实现等价（原版内部也是走 {@code component.getVisualOrderText()}）。
 */
@Mixin(value = Font.class, priority = 500)
public class FontDrawFixMixin {

    @Overwrite
    public void drawInBatch(Component component, float x, float y, int color, boolean dropShadow,
                            Matrix4f matrix, MultiBufferSource buffers, Font.DisplayMode displayMode,
                            int backgroundColor, int lightCoords) {
        ((Font) (Object) this).drawInBatch(component.getVisualOrderText(), x, y, color, dropShadow,
                matrix, buffers, displayMode, backgroundColor, lightCoords);
    }
}
