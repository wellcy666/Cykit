package com.cykit.mixin;

import com.cykit.CykitValues;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 跳过进服加载屏：1.21.8 没有 setScreenAndShow，进服/切维度走 setScreen(ReceivingLevelScreen)。 */
@Mixin(Minecraft.class)
public class MinecraftMixin {

    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void cykit$skipJoinScreen(Screen screen, CallbackInfo ci) {
        if (CykitValues.skipJoinScreen()
                && (screen instanceof ReceivingLevelScreen || screen instanceof LevelLoadingScreen)) {
            Minecraft self = (Minecraft) (Object) this;
            self.setScreen(null);
            ci.cancel();
        }
    }
}
