package com.cykit.mixin;

import com.cykit.CykitOptions;
import com.cykit.CykitValues;
import com.cykit.CykitAutoEat;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 玩家侧的减速开关。
 *
 * 真正的「使用物品减速」发生在 {@code LocalPlayer#modifyInput} 里（不是 isSlowDueToUsingItem）：
 *
 * <pre>
 * Vec2 v = input.scale(0.98F);
 * if (this.isUsingItem() && !this.isPassenger()) {
 *     v = v.scale(0.2F);              // ← 1.21.8 直接内联；1.21.11 走 itemUseSpeedMultiplier()
 * }
 * if (this.isMovingSlowly()) {
 *     v = v.scale(SNEAKING_SPEED);    // ← 潜行减速
 * }
 * </pre>
 *
 * 所以这里 redirect `isUsingItem()` 让条件恒为 false（两个版本都能命中），
 * 潜行则让 `isMovingSlowly()` 返回 false。
 */
@Mixin(LocalPlayer.class)
public class LocalPlayerMixin {

    @Redirect(method = "modifyInput",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/player/LocalPlayer;isUsingItem()Z"))
    private boolean cykit$noUsingItemSlow(LocalPlayer self) {
        if (CykitOptions.usingItemSlowDisabled.getBooleanValue()) {
            return false;
        }
        // 自动进食期间也可以保持正常移速
        if (CykitValues.autoEatNoSlowdown() && CykitAutoEat.eating()) {
            return false;
        }
        return self.isUsingItem();
    }

    @Inject(method = "isMovingSlowly", at = @At("RETURN"), cancellable = true)
    private void cykit$noSneakingSlow(CallbackInfoReturnable<Boolean> cir) {
        if (CykitOptions.sneakingSlowDisabled.getBooleanValue()) {
            cir.setReturnValue(false);
        }
    }
}
