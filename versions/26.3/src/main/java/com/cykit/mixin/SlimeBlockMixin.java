package com.cykit.mixin;

import com.cykit.CykitOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SlimeBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 禁用粘液块减速（对应 Fuzz 的 slimeBlockSlowDownDisabled 里的 SlimeBlockMixin）。
 *
 * 粘液块的「黏」不来自 friction/speedFactor，而是这两个方法：
 * - {@code stepOn}：每 tick 把垂直速度往下压（0.4 + |y| * 0.2），所以站上去走不快、也跳不起来；
 * - {@code fallOn}：落地时的处理（含弹跳/音效/伤害判定）。
 * 两个一起跳过，粘液块就和普通方块一样了。
 *
 * <p>26.2 起原版移除了 {@code updateEntityMovementAfterFallOn}（弹跳并进 fallOn），
 * 这里不再注入它（方法不存在，注入会导致加载崩溃）。
 */
@Mixin(SlimeBlock.class)
public class SlimeBlockMixin {

    @Inject(method = "stepOn", at = @At("HEAD"), cancellable = true)
    private void cykit$noStepSlow(Level level, BlockPos pos, BlockState state, Entity entity, CallbackInfo ci) {
        if (CykitOptions.slimeBlockSlowDisabled.getBooleanValue()) {
            ci.cancel();
        }
    }

    @Inject(method = "fallOn", at = @At("HEAD"), cancellable = true)
    private void cykit$noFallBounce(Level level, BlockState state, BlockPos pos, Entity entity,
                                    double fallDistance, CallbackInfo ci) {
        if (CykitOptions.slimeBlockSlowDisabled.getBooleanValue()) {
            ci.cancel();
        }
    }
}
