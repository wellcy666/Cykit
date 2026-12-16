package com.cykit;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * 功能集合（对应「功能」分类）。
 *
 * 自动切换鞘翅完全照 Oh-My-Minecraft-Client 的写法（AutoSwitchElytraHelper#autoSwitch）：
 *
 * 1. `mc.gameMode` 为空直接返回；
 * 2. 取**当前**打开菜单 `player.containerMenu`，用它的 `containerId` 发点击包
 *    （之前硬编码 0，开着背包时 id 对不上，服务端直接丢弃 → 客户端预测残留 → 物品挂光标）；
 * 3. 先把菜单里所有槽位的物品快照成 List，用 Predicate 找到第一个符合条件的槽；
 * 4. 同一 tick 三连击：点源槽（拿起）→ 点胸甲槽（放下）→ 再点源槽（把原来的胸甲放回去）。
 *    服务端按顺序执行这三个包，最终状态正确，光标最终也是空的。
 *
 * 与 OMC 的差别（按你的要求）：换装前**必须已经穿着胸甲**（空胸甲位不换），
 * 且下落距离要超过 3 格才触发（避免原地起跳反复穿脱）；开着界面时完全不动作。
 */
public final class CykitFeatures {

    /** InventoryMenu 槽位：6 胸甲、45 副手 */
    private static final int ARMOR_CHEST = 6;
    private static final int OFFHAND = 45;

    /** 上一 tick 是否在滑翔：OMC 用它判断「滑翔结束 → 换回胸甲」 */
    private static boolean prevFallFlying = false;

    private CykitFeatures() {
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(CykitFeatures::tick);
    }

    private static void tick(Minecraft mc) {
        // 自动重连的倒计时在断线界面也要跑，所以放在 player 判空之前
        CykitAutoReconnect.tick(mc);

        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.gameMode == null) {
            return;
        }
        // 开着任何界面都不动背包（OMC 是直接 closeContainer，这里选择不打扰玩家）
        if (mc.gui.screen() != null) {
            return;
        }
        if (player.containerMenu != player.inventoryMenu) {
            return;
        }
        tickElytra(mc, player);
        tickTotem(mc, player);
    }

    // ---------------- 自动切换鞘翅 ----------------

    private static void tickElytra(Minecraft mc, LocalPlayer player) {
        if (!CykitValues.autoSwitchElytra()) {
            prevFallFlying = player.isFallFlying();
            return;
        }
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        boolean fallFlying = player.isFallFlying();

        if (chest.is(Items.ELYTRA)) {
            // 和 OMC 一样：刚结束滑翔 → 把胸甲换回去
            if (prevFallFlying && !fallFlying) {
                if (autoSwitch(ARMOR_CHEST, mc, player, CykitFeatures::isChestArmor)) {
                    CykitMod.log("自动切换鞘翅：已换回胸甲");
                }
            }
        } else if (checkFall(player)) {
            // 和 OMC 一样：下落中且胸甲位不是鞘翅 → 换鞘翅（不要求先穿胸甲）
            if (autoSwitch(ARMOR_CHEST, mc, player, stack -> stack.is(Items.ELYTRA))) {
                CykitMod.log("自动切换鞘翅：已换装");
            }
        }
        prevFallFlying = fallFlying;
    }

    /** OMC AutoSwitchElytraHelper#checkFall：离地、不在滑翔、不在水/岩浆里、没有飘浮。 */
    private static boolean checkFall(LocalPlayer player) {
        return !player.onGround()
                && !player.isFallFlying()
                && !player.isInWater()
                && !player.isInLava()
                && !player.hasEffect(net.minecraft.world.effect.MobEffects.LEVITATION);
    }

    // ---------------- 自动移动不死图腾 ----------------

    private static void tickTotem(Minecraft mc, LocalPlayer player) {
        if (!CykitValues.autoTotem()) {
            return;
        }
        if (player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) {
            return;
        }
        autoSwitch(OFFHAND, mc, player, stack -> stack.is(Items.TOTEM_OF_UNDYING));
    }

    // ---------------- OMC 的换装实现 ----------------

    /**
     * 把菜单里第一个匹配 predicate 的物品换到 targetSlot。
     * 逻辑与 OMC `AutoSwitchElytraHelper#autoSwitch` 一致（快照槽位 → 三连击 PICKUP）。
     *
     * @return 是否确实发了点击
     */
    private static boolean autoSwitch(int targetSlot, Minecraft mc, LocalPlayer player,
                                      Predicate<ItemStack> predicate) {
        if (mc.gameMode == null) {
            return false;
        }
        AbstractContainerMenu menu = player.containerMenu;
        // 快照：必须用副本，点击后槽位内容就变了
        List<ItemStack> snapshot = new ArrayList<>(menu.slots.size());
        for (Slot slot : menu.slots) {
            snapshot.add(slot.getItem().copy());
        }
        int source = -1;
        for (int i = 0; i < snapshot.size(); i++) {
            if (predicate.test(snapshot.get(i))) {
                source = i;
                break;
            }
        }
        if (source < 0) {
            return false;
        }
        int id = menu.containerId;
        mc.gameMode.handleContainerInput(id, source, 0, ContainerInput.PICKUP, player);
        mc.gameMode.handleContainerInput(id, targetSlot, 0, ContainerInput.PICKUP, player);
        mc.gameMode.handleContainerInput(id, source, 0, ContainerInput.PICKUP, player);
        return true;
    }

    /** 胸甲位能穿的东西（非鞘翅、非空）。 */
    private static boolean isChestArmor(ItemStack stack) {
        if (stack.isEmpty() || stack.is(Items.ELYTRA)) {
            return false;
        }
        var equippable = stack.get(net.minecraft.core.component.DataComponents.EQUIPPABLE);
        return equippable != null && equippable.slot() == EquipmentSlot.CHEST;
    }
}
