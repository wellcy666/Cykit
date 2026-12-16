package com.cykit.mixin;

import com.cykit.CykitOptions;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.WebBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** 禁用蛛网减速（对应 Fuzz 的 cobwebSlowDownDisabled）：跳过 entityInside 里的 makeStuckInBlock。 */
@Mixin(WebBlock.class)
public class WebBlockMixin {

    @Redirect(method = "entityInside",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/Entity;makeStuckInBlock(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/phys/Vec3;)V"))
    private void cykit$noCobwebSlow(Entity entity, BlockState state, Vec3 motion) {
        if (!CykitOptions.cobwebSlowDisabled.getBooleanValue()) {
            entity.makeStuckInBlock(state, motion);
        }
    }
}
