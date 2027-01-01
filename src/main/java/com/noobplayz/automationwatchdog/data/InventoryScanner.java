package com.noobplayz.automationwatchdog.data;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

public final class InventoryScanner {
    private InventoryScanner() {}

    /** Returns the inventory at pos, or null if the block entity isn't one. */
    public static Inventory getInventory(World world, BlockPos pos) {
        BlockEntity be = world.getBlockEntity(pos);
        return be instanceof Inventory inv ? inv : null;
    }

    /** Total items across every slot, counting stack sizes. */
    public static int countTotalItems(Inventory inv) {
        int total = 0;
        for (int i = 0; i < inv.size(); i++) {
            ItemStack stack = inv.getStack(i);
            if (!stack.isEmpty()) total += stack.getCount();
        }
        return total;
    }

    /** Count only items whose Item is in the allowed set. */
    public static int countItems(Inventory inv, Set<Item> allowed) {
        int total = 0;
        for (int i = 0; i < inv.size(); i++) {
            ItemStack stack = inv.getStack(i);
            if (!stack.isEmpty() && allowed.contains(stack.getItem())) {
                total += stack.getCount();
            }
        }
        return total;
    }

    /** Fraction of slots that are non-empty, 0.0 to 1.0. */
    public static float getFillPercentage(Inventory inv) {
        if (inv.size() == 0) return 0f;
        int occupied = 0;
        for (int i = 0; i < inv.size(); i++) {
            if (!inv.getStack(i).isEmpty()) occupied++;
        }
        return (float) occupied / inv.size();
    }

    /** Map of item-id → count. Used by /watchdog inspect and future displays. */
    public static Map<String, Integer> getItemBreakdown(Inventory inv) {
        Map<String, Integer> result = new HashMap<>();
        for (int i = 0; i < inv.size(); i++) {
            ItemStack stack = inv.getStack(i);
            if (!stack.isEmpty()) {
                String id = Registries.ITEM.getId(stack.getItem()).toString();
                result.merge(id, stack.getCount(), Integer::sum);
            }
        }
        return result;
    }

    /** True if the block at pos has its LIT property set. */
    public static boolean isLit(World world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        return state.contains(Properties.LIT) && state.get(Properties.LIT);
    }

    /**
     * Snapshot of a furnace-like block entity's state.
     * Returns null if the block at pos is not an {@link AbstractFurnaceBlockEntity}.
     */
    public static FurnaceState getFurnaceState(World world, BlockPos pos) {
        BlockEntity be = world.getBlockEntity(pos);
        if (!(be instanceof AbstractFurnaceBlockEntity furnace)) return null;

        ItemStack input = furnace.getStack(0);
        ItemStack fuel  = furnace.getStack(1);
        return new FurnaceState(!input.isEmpty(), !fuel.isEmpty(), isLit(world, pos));
    }

    public record FurnaceState(boolean hasInput, boolean hasFuel, boolean isLit) {}
}