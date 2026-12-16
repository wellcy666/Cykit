package com.cykit.mixin;

import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import net.minecraft.client.multiplayer.ServerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 服务器列表拖动：读 JoinMultiplayerScreen 的 servers / serverSelectionList（都是私有字段）。 */
@Mixin(JoinMultiplayerScreen.class)
public interface JoinMultiplayerScreenAccessor {

    @Accessor("servers")
    ServerList cykit$servers();

    @Accessor("serverSelectionList")
    ServerSelectionList cykit$serverList();
}
