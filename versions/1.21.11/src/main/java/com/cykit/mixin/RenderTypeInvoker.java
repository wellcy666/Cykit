package com.cykit.mixin;

import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** 1.21.11 的 RenderType.create 是包私有静态方法，签名改成 (String, RenderSetup)。 */
@Mixin(RenderType.class)
public interface RenderTypeInvoker {

    @Invoker("create")
    static RenderType cytool$create(String name, RenderSetup setup) {
        throw new AssertionError();
    }
}
