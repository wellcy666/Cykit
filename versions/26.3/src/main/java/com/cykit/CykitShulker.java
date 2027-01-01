package com.cykit;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

/**
 * 潜影盒辅助：判断潜影盒、提取「单一物品种类」的内容物数量。
 *
 * <p>存入分类假人时，潜影盒里只装一种物品，就按该物品归类（存到该物品的假人）；
 * 历史库存统计与取走扣减也按内容物数量计算，而不是把它当成一个潜影盒道具。
 */
public final class CykitShulker {

    private CykitShulker() {
    }

    public static boolean isShulker(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return path.equals("shulker_box") || path.endsWith("_shulker_box");
    }

    /**
     * 潜影盒内的内容物若只有一种物品（任意数量），返回一个类型为该物品、数量为总数的 ItemStack；
     * 空盒、混装或不是潜影盒时返回 {@link ItemStack#EMPTY}。
     */
    public static ItemStack singleTypeContent(ItemStack box) {
        if (!isShulker(box)) {
            return ItemStack.EMPTY;
        }
        ItemContainerContents contents = box.get(DataComponents.CONTAINER);
        if (contents == null) {
            return ItemStack.EMPTY;
        }
        Item first = null;
        int total = 0;
        for (ItemStack s : contents.nonEmptyItemCopyStream().toList()) {
            if (s.isEmpty()) {
                continue;
            }
            if (first == null) {
                first = s.getItem();
            } else if (first != s.getItem()) {
                return ItemStack.EMPTY;
            }
            total += s.getCount();
        }
        if (first == null) {
            return ItemStack.EMPTY;
        }
        return new ItemStack(first, total);
    }
}
