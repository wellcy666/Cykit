package com.cykit.mixin;

import net.minecraft.client.gui.screens.packs.PackSelectionModel;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.client.gui.screens.packs.TransferableSelectionList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 资源包列表拖动：读 PackSelectionScreen 的 model / selectedPackList。 */
@Mixin(PackSelectionScreen.class)
public interface PackSelectionScreenAccessor {

    @Accessor("model")
    PackSelectionModel cykit$model();

    @Accessor("selectedPackList")
    TransferableSelectionList cykit$selectedList();
}
