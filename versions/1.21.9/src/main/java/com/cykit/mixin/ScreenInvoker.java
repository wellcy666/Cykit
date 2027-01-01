package com.cykit.mixin;

import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** 让外部能调用 Screen 的 protected addRenderableWidget，用来给生存背包加按钮。 */
@Mixin(Screen.class)
public interface ScreenInvoker {

    /** 目标签名：{@code <T extends GuiEventListener & Renderable & NarratableEntry> T addRenderableWidget(T)}，擦除后即此签名。 */
    @Invoker("addRenderableWidget")
    GuiEventListener cykit$addRenderableWidget(GuiEventListener widget);
}
