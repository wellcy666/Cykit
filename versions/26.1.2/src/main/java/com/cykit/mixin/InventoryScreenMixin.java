package com.cykit.mixin;

import com.cykit.CykitItemBots;
import com.cykit.CykitValues;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 生存背包（InventoryScreen）右侧加一个「假人全物品」按钮，点击打开假人全物品面板。
 *
 * <p>按钮是否显示由配置项 {@code inventoryItemBotsButton} 控制（默认关）。
 * 创造模式不进这里：InventoryScreen.init 会先把界面切成 CreativeModeInventoryScreen 再提前返回。
 */
@Mixin(InventoryScreen.class)
public abstract class InventoryScreenMixin {

    @Inject(method = "init", at = @At("RETURN"))
    private void cykit$addItemBotsButton(CallbackInfo ci) {
        if (!CykitValues.inventoryItemBotsButton()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.hasInfiniteMaterials()) {
            return;
        }
        ContainerScreenAccessor layout = (ContainerScreenAccessor) this;
        Component label = Component.literal("假人全物品");
        int bw = Math.max(54, mc.font.width(label) + 12);
        // 放在背包面板正上方，水平居中
        int bx = layout.cykit$leftPos() + (layout.cykit$imageWidth() - bw) / 2;
        int by = layout.cykit$topPos() - 18;
        Button button = Button.builder(label, b -> CykitItemBots.open())
                .bounds(bx, by, bw, 16)
                .tooltip(Tooltip.create(Component.literal("打开假人全物品：把物品拖出面板外即可召唤对应假人")))
                .build();
        ((ScreenInvoker) this).cykit$addRenderableWidget(button);
    }
}
