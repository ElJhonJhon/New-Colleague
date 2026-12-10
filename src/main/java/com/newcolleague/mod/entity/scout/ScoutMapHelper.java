package com.newcolleague.mod.entity.scout;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

import java.util.ArrayList;
import java.util.List;

/**
 * Crea el mapa de explorador estilo Cartógrafo vanilla y recuerdos temáticos de viaje.
 */
public final class ScoutMapHelper {

    private ScoutMapHelper() {}

    public static ItemStack createExpeditionMap(
            ServerLevel targetLevel,
            ScoutExpeditionTarget target,
            BlockPos structurePos,
            String scoutName,
            boolean hasDriedGhast
    ) {
        byte scale = (target == ScoutExpeditionTarget.WOODLAND_MANSION
                || target == ScoutExpeditionTarget.END_CITY
                || target == ScoutExpeditionTarget.STRONGHOLD) ? (byte) 3 : (byte) 2;

        ItemStack mapStack = MapItem.create(targetLevel, structurePos.getX(), structurePos.getZ(), scale, true, true);
        if (target.dimension() != ScoutExpeditionTarget.ExpeditionDimension.NETHER) {
            MapItem.renderBiomePreviewMap(targetLevel, mapStack);
        }
        MapItemSavedData.addTargetDecoration(mapStack, structurePos, "+", target.decorationType());

        mapStack.set(
                DataComponents.CUSTOM_NAME,
                Component.translatable("item.newcolleaguemod.expedition_map.name", target.getDisplayNameComponent())
                        .withStyle(target.nameColor())
        );

        List<Component> loreLines = new ArrayList<>();
        loreLines.add(Component.translatable(
                "item.newcolleaguemod.expedition_map.dimension",
                target.dimension().getDisplayNameComponent()
        ).withStyle(ChatFormatting.GRAY));

        if (target.dimension() == ScoutExpeditionTarget.ExpeditionDimension.NETHER) {
            loreLines.add(Component.translatable(
                    "item.newcolleaguemod.expedition_map.nether_coords",
                    structurePos.getX(),
                    structurePos.getZ()
            ).withStyle(ChatFormatting.GOLD));
        }

        if (hasDriedGhast) {
            loreLines.add(Component.translatable("item.newcolleaguemod.expedition_map.dried_ghast")
                    .withStyle(ChatFormatting.AQUA));
        }

        if (scoutName != null && !scoutName.isBlank()) {
            loreLines.add(Component.translatable("item.newcolleaguemod.expedition_map.scout", scoutName)
                    .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        }

        mapStack.set(DataComponents.LORE, new ItemLore(loreLines));
        return mapStack;
    }

    public static List<ItemStack> generateSouvenirs(ScoutExpeditionTarget target, RandomSource random) {
        List<ItemStack> souvenirs = new ArrayList<>();
        if (random.nextFloat() > 0.75F) {
            return souvenirs;
        }

        ItemStack bonus = switch (target) {
            case SHIPWRECK, OCEAN_RUIN, OCEAN_MONUMENT -> random.nextFloat() < 0.25F
                    ? new ItemStack(Items.NAUTILUS_SHELL, 1)
                    : new ItemStack(Items.PRISMARINE_SHARD, 2 + random.nextInt(3));
            case PILLAGER_OUTPOST, WOODLAND_MANSION -> new ItemStack(Items.EMERALD, 1 + random.nextInt(3));
            case DESERT_PYRAMID -> new ItemStack(Items.GOLD_NUGGET, 3 + random.nextInt(5));
            case JUNGLE_PYRAMID -> new ItemStack(Items.BAMBOO, 3 + random.nextInt(4));
            case TRAIL_RUINS -> new ItemStack(Items.AMETHYST_SHARD, 1 + random.nextInt(2));
            case MINESHAFT -> new ItemStack(Items.RAW_IRON, 1 + random.nextInt(3));
            case TRIAL_CHAMBERS -> new ItemStack(Items.COPPER_INGOT, 2 + random.nextInt(3));
            case ANCIENT_CITY -> new ItemStack(Items.AMETHYST_SHARD, 2 + random.nextInt(3));
            case SPIKE_CAVE -> new ItemStack(Items.POINTED_DRIPSTONE, 2 + random.nextInt(3));
            case NETHER_FORTRESS, BASTION_REMNANT, NETHER_RUINED_PORTAL, NETHER_FOSSIL -> random.nextBoolean()
                    ? new ItemStack(Items.GLOWSTONE_DUST, 2 + random.nextInt(4))
                    : new ItemStack(Items.QUARTZ, 2 + random.nextInt(4));
            case END_CITY -> new ItemStack(Items.CHORUS_FRUIT, 2 + random.nextInt(3));
            case KOBOLD_VILLAGE_ANY, KOBOLD_VILLAGE_PLAINS, KOBOLD_VILLAGE_BIRCH,
                 KOBOLD_VILLAGE_CHERRY, KOBOLD_VILLAGE_SAVANNA, KOBOLD_VILLAGE_TAIGA ->
                    new ItemStack(Items.GOLD_NUGGET, 2 + random.nextInt(3));
            default -> new ItemStack(Items.PAPER, 2 + random.nextInt(3));
        };

        souvenirs.add(bonus);
        return souvenirs;
    }
}
