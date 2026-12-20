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
 *
 * <p>只有“正在使用食物”且使用键是 mod 自己按下的才算自动进食（供禁用减速用）；
 * 举盾 / 拉弓 / 钓鱼等非食物使用不置位，也不会被松手逻辑打断。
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

    /** 自动进食正在按住使用键（给禁用减速用）。 */
    private static boolean holdingUse = false;
    /** 使用键是不是 mod 按下的（只有自己按的才在松手时去抬键）。 */
    private static boolean pressedByMod = false;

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
            // 只有正在吃食物才算“自动进食中”；举盾 / 拉弓等非食物使用不置位
            ItemStack using = player.getUseItem();
            holdingUse = pressedByMod && using != null && using.get(DataComponents.FOOD) != null;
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
        pressedByMod = true;
    }

    private static void release(Minecraft mc) {
        boolean wasPressed = pressedByMod;
        holdingUse = false;
        pressedByMod = false;
        if (!wasPressed) {
            return;
        }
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
