package com.cykit.mixin;

import com.cykit.CykitValues;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 跳过进服加载屏：进入服务器（及维度传送）时 {@code ClientPacketListener.startWaitingForNewLevel}
 * 会以 {@code setScreenAndShow(LevelLoadingScreen)} 显示「加载地形中」。
 * 开启 skipJoinScreen 时直接设为无界面（进入游戏画面），区块仍在后台继续接收。
 */
@Mixin(Minecraft.class)
public class MinecraftMixin {

    @Inject(method = "setScreenAndShow", at = @At("HEAD"), cancellable = true)
    private void cykit$skipJoinScreen(Screen screen, CallbackInfo ci) {
        if (CykitValues.skipJoinScreen() && screen instanceof LevelLoadingScreen) {
            Minecraft self = (Minecraft) (Object) this;
            self.gui.setScreen(null);
            ci.cancel();
        }
    }
}
