package com.cykit.mixin;

import com.cykit.CykitOptions;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HoneyBlock;
import net.minecraft.world.level.block.SlimeBlock;
import net.minecraft.world.level.block.SoulSandBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 方块层面的「减速 / 打滑」开关（对应 Fuzz 的 honey/slime/soulSand/ice 四个规则）。
 *
 * 原版这三个方法就是全部手感来源：
 * - {@code getFriction()}：0.6 是正常摩擦，冰 0.98（打滑）、蜜块/粘液块 0.8；
 * - {@code getSpeedFactor()}：蜜块/粘液块/灵魂沙 0.4（走上去变慢）；
 * - {@code getJumpFactor()}：蜜块/粘液块 0.4（跳不高）。
 */
@Mixin(Block.class)
public class BlockMixin {

    @Inject(method = "getFriction", at = @At("RETURN"), cancellable = true)
    private void cykit$friction(CallbackInfoReturnable<Float> cir) {
        Block self = (Block) (Object) this;
        if (isIce(self) && CykitOptions.iceSlipperinessDisabled.getBooleanValue()) {
            cir.setReturnValue(0.6F);
        } else if (self instanceof HoneyBlock && CykitOptions.honeyBlockSlowDisabled.getBooleanValue()) {
            cir.setReturnValue(0.6F);
        } else if (self instanceof SlimeBlock && CykitOptions.slimeBlockSlowDisabled.getBooleanValue()) {
            cir.setReturnValue(0.6F);
        }
    }

    @Inject(method = "getSpeedFactor", at = @At("RETURN"), cancellable = true)
    private void cykit$speedFactor(CallbackInfoReturnable<Float> cir) {
        Block self = (Block) (Object) this;
        if (self instanceof HoneyBlock && CykitOptions.honeyBlockSlowDisabled.getBooleanValue()) {
            cir.setReturnValue(1.0F);
        } else if (self instanceof SlimeBlock && CykitOptions.slimeBlockSlowDisabled.getBooleanValue()) {
            cir.setReturnValue(1.0F);
        } else if (self instanceof SoulSandBlock && CykitOptions.soulSandSlowDisabled.getBooleanValue()) {
            cir.setReturnValue(1.0F);
        }
    }

    @Inject(method = "getJumpFactor", at = @At("RETURN"), cancellable = true)
    private void cykit$jumpFactor(CallbackInfoReturnable<Float> cir) {
        Block self = (Block) (Object) this;
        if (self instanceof HoneyBlock && CykitOptions.honeyBlockSlowDisabled.getBooleanValue()) {
            cir.setReturnValue(1.0F);
        } else if (self instanceof SlimeBlock && CykitOptions.slimeBlockSlowDisabled.getBooleanValue()) {
            cir.setReturnValue(1.0F);
        }
    }

    private static boolean isIce(Block block) {
        return block == Blocks.ICE || block == Blocks.PACKED_ICE || block == Blocks.BLUE_ICE
                || block == Blocks.FROSTED_ICE;
    }
}
