package com.cykit.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 读取容器界面布局（leftPos / topPos / imageWidth 都声明在 AbstractContainerScreen 上）。 */
@Mixin(AbstractContainerScreen.class)
public interface ContainerScreenAccessor {

    @Accessor("leftPos")
    int cykit$leftPos();

    @Accessor("topPos")
    int cykit$topPos();

    @Accessor("imageWidth")
    int cykit$imageWidth();
}
