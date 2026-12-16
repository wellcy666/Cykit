package com.cykit.mixin;

import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** 把 {@code Player#isStayingOnGroundSurface()}（protected）桥接出来给伪潜行的 Redirect 用。 */
@Mixin(Player.class)
public interface PlayerGroundSurfaceInvoker {

    @Invoker("isStayingOnGroundSurface")
    boolean cykit$invokeIsStayingOnGroundSurface();
}
