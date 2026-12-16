package com.cykit.mixin;

import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** 26.1.2 的 RenderType.create 是包私有静态方法，签名 (String, RenderSetup)。 */
@Mixin(RenderType.class)
public interface RenderTypeInvoker {

    @Invoker("create")
    static RenderType cytool$create(String name, RenderSetup setup) {
        throw new AssertionError();
    }
}
