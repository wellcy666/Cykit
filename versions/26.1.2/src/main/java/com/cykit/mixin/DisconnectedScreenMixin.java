package com.cykit.mixin;

import com.cykit.CykitAutoReconnect;
import com.cykit.CykitValues;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 断线界面出现时开始倒计时（对应 TweakMyClient 的 MixinDisconnectedScreen）。 */
@Mixin(DisconnectedScreen.class)
public class DisconnectedScreenMixin {

    @Inject(method = "init", at = @At("TAIL"))
    private void cykit$scheduleReconnect(CallbackInfo ci) {
        if (CykitValues.autoReconnect()) {
            CykitAutoReconnect.schedule(CykitValues.autoReconnectInterval());
        }
    }
}
