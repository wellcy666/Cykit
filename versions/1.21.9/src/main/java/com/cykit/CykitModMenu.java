package com.cykit;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import net.minecraft.client.gui.screens.Screen;

/** Mod Menu 联动：模组列表里点“配置”直接进本 mod 的配置界面（有 MaLiLib 就走 MaLiLib）。 */
public final class CykitModMenu implements ModMenuApi {

    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return (Screen parent) -> new CykitMaliConfigs(parent);
    }
}
