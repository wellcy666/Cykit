package com.cykit.mixin;

import com.cykit.CykitValues;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 禁用界面阴影层（来自 TweakMyClient 的 disableGuiShadowLayer）：
 * 所有界面的 {@code renderBackground} 直接跳过 —— 背景模糊 + 那层半透明黑底都没有了。
 */
@Mixin(Screen.class)
public class ScreenMixin {

    @Inject(method = "renderBackground", at = @At("HEAD"), cancellable = true)
    private void cykit$disableGuiShadow(GuiGraphics guiGraphics, int mouseX, int mouseY,
                                        float partialTick, CallbackInfo ci) {
        if (CykitValues.disableGuiShadow()) {
            ci.cancel();
        }
    }
}
