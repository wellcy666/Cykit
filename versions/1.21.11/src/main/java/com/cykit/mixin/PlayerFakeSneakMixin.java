package com.cykit.mixin;

import com.cykit.CykitValues;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 伪潜行（Tweakeroo「tweakFakeSneaking」的移植）。
 *
 * <p>Tweakeroo 原文是在 {@code Player#maybeBackOffFromEdge} 里把
 * {@code isStayingOnGroundSurface()} 的调用结果改成恒 true，而
 * {@code Player#isStayingOnGroundSurface()} 本身只是 {@code return isShiftKeyDown();}。
 *
 * <p>效果：客户端每 tick 在移动后会检查「再往前一步是不是要掉下去」，是的话就把位移往回收，
 * 这就是原版潜行不掉边缘的原理。伪潜行只把这一步打开，**不**改 {@code isShiftKeyDown}，
 * 所以：
 * <ul>
 *     <li>走到方块边缘不会被推下去（和潜行一样的安全感）；</li>
 *     <li>姿态不蹲、移速不减、不会给服务端发潜行包 —— 服务器看你是站着的。</li>
 * </ul>
 *
 * <p>只对 {@link LocalPlayer} 生效，别的玩家/服务端实体不受影响。
 */
@Mixin(Player.class)
public class PlayerFakeSneakMixin {

    @Redirect(method = "maybeBackOffFromEdge",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/player/Player;isStayingOnGroundSurface()Z"))
    private boolean cykit$fakeSneak(Player self) {
        if (CykitValues.fakeSneak() && self instanceof LocalPlayer) {
            return true;
        }
        // 关掉时走原逻辑（isStayingOnGroundSurface 是 protected，用 @Invoker 桥接）
        return ((PlayerGroundSurfaceInvoker) self).cykit$invokeIsStayingOnGroundSurface();
    }
}
