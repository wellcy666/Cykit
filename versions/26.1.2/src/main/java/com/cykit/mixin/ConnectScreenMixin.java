package com.cykit.mixin;

import com.cykit.CykitAutoReconnect;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.TransferState;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 记住这次连接的服务器信息，断线后才能原样重连（对应 TweakMyClient 的 MixinConnectScreen）。 */
@Mixin(ConnectScreen.class)
public class ConnectScreenMixin {

    @Inject(method = "startConnecting", at = @At("HEAD"))
    private static void cykit$captureServer(Screen parent, Minecraft minecraft, ServerAddress address,
                                            ServerData serverData, boolean quickPlay,
                                            TransferState transferState, CallbackInfo ci) {
        CykitAutoReconnect.capture(address, serverData, quickPlay, transferState);
    }
}
