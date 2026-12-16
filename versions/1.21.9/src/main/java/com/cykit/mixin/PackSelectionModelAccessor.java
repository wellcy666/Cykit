package com.cykit.mixin;

import net.minecraft.client.gui.screens.packs.PackSelectionModel;
import net.minecraft.server.packs.repository.Pack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

/** 资源包拖动需要直接改 PackSelectionModel 里「已启用」列表的顺序。 */
@Mixin(PackSelectionModel.class)
public interface PackSelectionModelAccessor {

    @Accessor("selected")
    List<Pack> cykit$selected();

    @Accessor("unselected")
    List<Pack> cykit$unselected();
}
