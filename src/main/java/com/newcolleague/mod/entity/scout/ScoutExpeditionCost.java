package com.newcolleague.mod.entity.scout;

import com.newcolleague.mod.entity.AbstractTribalEntity;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

import java.util.function.Predicate;

/**
 * Utilidad compartida entre cliente y servidor para verificar y consumir
 * las provisiones requeridas al iniciar una expedición de Exploradora.
 */
public final class ScoutExpeditionCost {

    private ScoutExpeditionCost() {}

    public record CostStatus(
            int ownedMaps,
            int ownedFood,
            int ownedCompasses,
            int ownedExtra,
            boolean hasAll
    ) {}

    public static boolean isFoodProvision(ItemStack stack) {
        return !stack.isEmpty() && (stack.is(Items.BREAD) || stack.is(ItemTags.MEAT));
    }

    public static boolean hasSpyglass(AbstractTribalEntity kobold) {
        if (kobold.getItemBySlot(EquipmentSlot.OFFHAND).is(Items.SPYGLASS)
                || kobold.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.SPYGLASS)) {
            return true;
        }
        Container inv = kobold.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i).is(Items.SPYGLASS)) {
                return true;
            }
        }
        return false;
    }

    public static CostStatus evaluate(Player player, @Nullable AbstractTribalEntity kobold, ScoutExpeditionTarget target) {
        int maps = countMatching(player, kobold, s -> s.is(Items.MAP));
        int food = countMatching(player, kobold, ScoutExpeditionCost::isFoodProvision);
        int compasses = target.requiresCompass() ? countMatching(player, kobold, s -> s.is(Items.COMPASS)) : 0;
        int extra = (target.extraItem() != null && target.extraCount() > 0)
                ? countMatching(player, kobold, s -> s.is(target.extraItem()))
                : 0;

        boolean hasAll = player.isCreative() || (
                maps >= 1
                        && food >= target.foodCount()
                        && (!target.requiresCompass() || compasses >= 1)
                        && (target.extraItem() == null || extra >= target.extraCount())
        );

        return new CostStatus(maps, food, compasses, extra, hasAll);
    }

    public static boolean consumeProvisions(Player player, AbstractTribalEntity kobold, ScoutExpeditionTarget target) {
        if (player.isCreative()) {
            return true;
        }
        CostStatus status = evaluate(player, kobold, target);
        if (!status.hasAll()) {
            return false;
        }

        consumeMatching(player, kobold, s -> s.is(Items.MAP), 1);
        consumeMatching(player, kobold, ScoutExpeditionCost::isFoodProvision, target.foodCount());
        if (target.requiresCompass()) {
            consumeMatching(player, kobold, s -> s.is(Items.COMPASS), 1);
        }
        Item extra = target.extraItem();
        if (extra != null && target.extraCount() > 0) {
            consumeMatching(player, kobold, s -> s.is(extra), target.extraCount());
        }
        return true;
    }

    private static int countMatching(Player player, @Nullable AbstractTribalEntity kobold, Predicate<ItemStack> predicate) {
        int total = countInContainer(player.getInventory(), predicate);
        if (kobold != null) {
            total += countInContainer(kobold.getInventory(), predicate);
        }
        return total;
    }

    private static int countInContainer(Container container, Predicate<ItemStack> predicate) {
        int count = 0;
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (predicate.test(stack)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    private static void consumeMatching(Player player, AbstractTribalEntity kobold, Predicate<ItemStack> predicate, int needed) {
        int remaining = consumeFromContainer(player.getInventory(), predicate, needed);
        if (remaining > 0) {
            consumeFromContainer(kobold.getInventory(), predicate, remaining);
        }
    }

    private static int consumeFromContainer(Container container, Predicate<ItemStack> predicate, int needed) {
        int remaining = needed;
        for (int i = 0; i < container.getContainerSize() && remaining > 0; i++) {
            ItemStack stack = container.getItem(i);
            if (predicate.test(stack)) {
                int take = Math.min(remaining, stack.getCount());
                stack.shrink(take);
                if (stack.isEmpty()) {
                    container.setItem(i, ItemStack.EMPTY);
                }
                remaining -= take;
            }
        }
        container.setChanged();
        return remaining;
    }
}
