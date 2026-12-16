package com.cykit.mixin;

import com.cykit.CykitOptions;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 跳跃延迟移除（对应 Fuzz 的 jumpDelayDisabled）：每 tick 把跳跃冷却清零。 */
@Mixin(LivingEntity.class)
public class LivingEntityMixin {

    @Shadow
    private int noJumpDelay;

    @Inject(method = "aiStep", at = @At("HEAD"))
    private void cykit$removeJumpDelay(CallbackInfo ci) {
        if (CykitOptions.jumpDelayDisabled.getBooleanValue()) {
            this.noJumpDelay = 0;
        }
    }
}
