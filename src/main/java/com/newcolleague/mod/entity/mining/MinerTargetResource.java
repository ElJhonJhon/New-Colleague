package com.newcolleague.mod.entity.mining;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public enum MinerTargetResource {
    ALL("newcolleaguemod.miner_target.all", "§d", -58),
    DIAMOND("newcolleaguemod.miner_target.diamond", "§b", -58),
    EMERALD("newcolleaguemod.miner_target.emerald", "§a", 232),
    REDSTONE("newcolleaguemod.miner_target.redstone", "§c", -58),
    GOLD("newcolleaguemod.miner_target.gold", "§6", -16),
    LAPIS("newcolleaguemod.miner_target.lapis", "§9", 0),
    IRON("newcolleaguemod.miner_target.iron", "§f", 16),
    COPPER("newcolleaguemod.miner_target.copper", "§6", 48),
    COAL("newcolleaguemod.miner_target.coal", "§8", 96);

    private final String translationKey;
    private final String colorCode;
    private final int defaultOptimalY;

    MinerTargetResource(String translationKey, String colorCode, int defaultOptimalY) {
        this.translationKey = translationKey;
        this.colorCode = colorCode;
        this.defaultOptimalY = defaultOptimalY;
    }

    public String getTranslationKey() {
        return this.translationKey;
    }

    public Component getDisplayNameComponent() {
        return Component.translatable(this.translationKey);
    }

    public String getDisplayName() {
        return Component.translatable(this.translationKey).getString();
    }

    public String getColorCode() {
        return this.colorCode;
    }

    public int getOptimalY(Level level, BlockPos pos) {
        if (this == GOLD) {
            if (level.getBiome(pos).is(BiomeTags.IS_BADLANDS)) {
                return 48; // Pico de oro en biomas Badlands / Mesa
            }
            return -16; // Subsuelo estándar
        }
        if (this == COAL) {
            int surfaceY = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ());
            return Math.min(surfaceY - 4, 96);
        }
        if (this == EMERALD) {
            int surfaceY = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ());
            return Math.min(surfaceY - 2, 232);
        }
        return this.defaultOptimalY;
    }

    public boolean matchesBlock(BlockState state) {
        if (state.isAir()) return false;
        return switch (this) {
            case ALL -> isAnyOreBlock(state);
            case DIAMOND -> state.is(Blocks.DIAMOND_ORE) || state.is(Blocks.DEEPSLATE_DIAMOND_ORE);
            case EMERALD -> state.is(Blocks.EMERALD_ORE) || state.is(Blocks.DEEPSLATE_EMERALD_ORE);
            case REDSTONE -> state.is(Blocks.REDSTONE_ORE) || state.is(Blocks.DEEPSLATE_REDSTONE_ORE);
            case GOLD -> state.is(Blocks.GOLD_ORE) || state.is(Blocks.DEEPSLATE_GOLD_ORE);
            case LAPIS -> state.is(Blocks.LAPIS_ORE) || state.is(Blocks.DEEPSLATE_LAPIS_ORE);
            case IRON -> state.is(Blocks.IRON_ORE) || state.is(Blocks.DEEPSLATE_IRON_ORE);
            case COPPER -> state.is(Blocks.COPPER_ORE) || state.is(Blocks.DEEPSLATE_COPPER_ORE);
            case COAL -> state.is(Blocks.COAL_ORE) || state.is(Blocks.DEEPSLATE_COAL_ORE);
        };
    }

    public static boolean isAnyOreBlock(BlockState state) {
        return state.is(Blocks.DIAMOND_ORE) || state.is(Blocks.DEEPSLATE_DIAMOND_ORE)
                || state.is(Blocks.IRON_ORE) || state.is(Blocks.DEEPSLATE_IRON_ORE)
                || state.is(Blocks.GOLD_ORE) || state.is(Blocks.DEEPSLATE_GOLD_ORE)
                || state.is(Blocks.COPPER_ORE) || state.is(Blocks.DEEPSLATE_COPPER_ORE)
                || state.is(Blocks.COAL_ORE) || state.is(Blocks.DEEPSLATE_COAL_ORE)
                || state.is(Blocks.REDSTONE_ORE) || state.is(Blocks.DEEPSLATE_REDSTONE_ORE)
                || state.is(Blocks.LAPIS_ORE) || state.is(Blocks.DEEPSLATE_LAPIS_ORE)
                || state.is(Blocks.EMERALD_ORE) || state.is(Blocks.DEEPSLATE_EMERALD_ORE);
    }

    public static MinerTargetResource fromItem(ItemStack stack) {
        if (stack.isEmpty()) return null;
        Item item = stack.getItem();
        if (item == Items.DIAMOND || item == Items.DIAMOND_BLOCK || item == Items.DIAMOND_ORE || item == Items.DEEPSLATE_DIAMOND_ORE) {
            return DIAMOND;
        }
        if (item == Items.EMERALD || item == Items.EMERALD_BLOCK || item == Items.EMERALD_ORE || item == Items.DEEPSLATE_EMERALD_ORE) {
            return EMERALD;
        }
        if (item == Items.RAW_IRON || item == Items.IRON_INGOT || item == Items.IRON_BLOCK || item == Items.IRON_ORE || item == Items.DEEPSLATE_IRON_ORE) {
            return IRON;
        }
        if (item == Items.RAW_GOLD || item == Items.GOLD_INGOT || item == Items.GOLD_BLOCK || item == Items.GOLD_ORE || item == Items.DEEPSLATE_GOLD_ORE) {
            return GOLD;
        }
        if (item == Items.REDSTONE || item == Items.REDSTONE_BLOCK || item == Items.REDSTONE_ORE || item == Items.DEEPSLATE_REDSTONE_ORE) {
            return REDSTONE;
        }
        if (item == Items.LAPIS_LAZULI || item == Items.LAPIS_BLOCK || item == Items.LAPIS_ORE || item == Items.DEEPSLATE_LAPIS_ORE) {
            return LAPIS;
        }
        if (stack.is(Items.RAW_COPPER) || stack.is(Items.COPPER_INGOT) || stack.is(Items.COPPER_ORE) || stack.is(Items.DEEPSLATE_COPPER_ORE)) {
            return COPPER;
        }
        if (item == Items.COAL || item == Items.COAL_BLOCK || item == Items.COAL_ORE || item == Items.DEEPSLATE_COAL_ORE) {
            return COAL;
        }
        return null;
    }

    public ItemStack getRepresentativeDrop(BlockState state) {
        if (state.is(Blocks.DIAMOND_ORE) || state.is(Blocks.DEEPSLATE_DIAMOND_ORE)) return new ItemStack(Items.DIAMOND);
        if (state.is(Blocks.IRON_ORE) || state.is(Blocks.DEEPSLATE_IRON_ORE)) return new ItemStack(Items.RAW_IRON);
        if (state.is(Blocks.GOLD_ORE) || state.is(Blocks.DEEPSLATE_GOLD_ORE)) return new ItemStack(Items.RAW_GOLD);
        if (state.is(Blocks.COPPER_ORE) || state.is(Blocks.DEEPSLATE_COPPER_ORE)) return new ItemStack(Items.RAW_COPPER, 2);
        if (state.is(Blocks.COAL_ORE) || state.is(Blocks.DEEPSLATE_COAL_ORE)) return new ItemStack(Items.COAL);
        if (state.is(Blocks.REDSTONE_ORE) || state.is(Blocks.DEEPSLATE_REDSTONE_ORE)) return new ItemStack(Items.REDSTONE, 4);
        if (state.is(Blocks.LAPIS_ORE) || state.is(Blocks.DEEPSLATE_LAPIS_ORE)) return new ItemStack(Items.LAPIS_LAZULI, 4);
        if (state.is(Blocks.EMERALD_ORE) || state.is(Blocks.DEEPSLATE_EMERALD_ORE)) return new ItemStack(Items.EMERALD);
        if (state.is(Blocks.GRANITE)) return new ItemStack(Items.GRANITE);
        if (state.is(Blocks.DIORITE)) return new ItemStack(Items.DIORITE);
        if (state.is(Blocks.ANDESITE)) return new ItemStack(Items.ANDESITE);
        if (state.is(Blocks.TUFF)) return new ItemStack(Items.TUFF);
        if (state.is(Blocks.CALCITE)) return new ItemStack(Items.CALCITE);
        if (state.is(Blocks.DEEPSLATE) || state.is(Blocks.COBBLED_DEEPSLATE)) return new ItemStack(Items.COBBLED_DEEPSLATE);
        return new ItemStack(Items.COBBLESTONE);
    }
}
