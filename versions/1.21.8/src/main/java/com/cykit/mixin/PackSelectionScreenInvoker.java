package com.cykit.mixin;

import net.minecraft.client.gui.screens.packs.PackSelectionModel;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.client.gui.screens.packs.TransferableSelectionList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.stream.Stream;

/** 1.21.8 的 PackSelectionScreen#updateList 是私有的，拖动后要用它刷新右侧「已启用」列表。 */
@Mixin(PackSelectionScreen.class)
public interface PackSelectionScreenInvoker {

    @Invoker("updateList")
    void cykit$updateList(TransferableSelectionList list, Stream<PackSelectionModel.Entry> entries);
}
