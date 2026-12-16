package com.cykit;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.item.ItemStack;

import java.util.Set;

/**
 * 自动进食。
 *
 * <p>每 tick 检查：饱食度 ≤ 阈值 → 在快捷栏里找能吃的东西（跳过黑名单）→ 切到那一格
 * （本地切 + 发 {@code ServerboundSetCarriedItemPacket}）→ 按住使用键；饱了就松手。
 *
 * <p>只在快捷栏里找（和原版“能直接吃”的范围一致，不动背包、不动副手），
 * 所以不会出现“把副手的图腾换走”这种副作用。
 */
public final class CykitAutoEat {

    /** 别自动吃的东西：吃了有负面效果 */
    private static final Set<String> BLACKLIST = Set.of(
            "minecraft:spider_eye",
            "minecraft:pufferfish",
            "minecraft:rotten_flesh",
            "minecraft:poisonous_potato",
            "minecraft:chorus_fruit",
            "minecraft:suspicious_stew"
    );

    private static boolean holdingUse = false;

    private CykitAutoEat() {
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(CykitAutoEat::tick);
    }

    /** 当前是不是“自动进食按着使用键”（给禁用减速用）。 */
    public static boolean eating() {
        return holdingUse;
    }

    private static void tick(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (!CykitValues.autoEat() || player == null || mc.gameMode == null || mc.level == null) {
            release(mc);
            return;
        }
        if (player.getFoodData().getFoodLevel() > CykitValues.autoEatHunger()) {
            release(mc);
            return;
        }
        if (player.isUsingItem()) {
            // 正在吃（或正在用别的东西），保持按住
            holdingUse = true;
            return;
        }
        int slot = findFood(player);
        if (slot < 0) {
            release(mc);
            return;
        }
        if (player.getInventory().getSelectedSlot() != slot) {
            player.getInventory().setSelectedSlot(slot);
            if (player.connection != null) {
                player.connection.send(new ServerboundSetCarriedItemPacket(slot));
            }
            return;
        }
        mc.options.keyUse.setDown(true);
        holdingUse = true;
    }

    private static void release(Minecraft mc) {
        if (!holdingUse) {
            return;
        }
        holdingUse = false;
        KeyMapping use = mc.options.keyUse;
        if (use.isDown()) {
            use.setDown(false);
        }
    }

    /** 快捷栏 0~8 里第一个能吃的（跳过黑名单）。 */
    private static int findFood(LocalPlayer player) {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.isEmpty() || stack.get(DataComponents.FOOD) == null) {
                continue;
            }
            if (CykitValues.autoEatSkipHarmful()
                    && BLACKLIST.contains(stack.getItem().getDescriptionId())) {
                continue;
            }
            return i;
        }
        return -1;
    }
}
