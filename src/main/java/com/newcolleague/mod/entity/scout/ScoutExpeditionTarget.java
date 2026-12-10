package com.newcolleague.mod.entity.scout;

import com.newcolleague.mod.NewColleagueMod;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.StructureTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.saveddata.maps.MapDecorationType;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Catálogo de estructuras disponibles para las expediciones de la Kobold Exploradora,
 * organizadas por Tier (1-4) y dimensión (Overworld, Nether, End).
 */
public enum ScoutExpeditionTarget {

    // ==================== TIER 1 — NOVATA ====================
    VANILLA_VILLAGE(
            1, ExpeditionDimension.OVERWORLD, 1.0D, 15, 120,
            StructureTags.VILLAGE, null, MapDecorationTypes.PLAINS_VILLAGE,
            Items.BELL, ChatFormatting.GREEN,
            2, false, null, 0, false, false
    ),
    KOBOLD_VILLAGE_ANY(
            1, ExpeditionDimension.OVERWORLD, 1.5D, 20, 150,
            TagKey.create(Registries.STRUCTURE, Identifier.fromNamespaceAndPath(NewColleagueMod.MODID, "kobold_villages")),
            null, MapDecorationTypes.TARGET_X,
            Items.CAMPFIRE, ChatFormatting.GOLD,
            2, false, null, 0, false, false
    ),
    KOBOLD_VILLAGE_PLAINS(
            1, ExpeditionDimension.OVERWORLD, 2.0D, 22, 160,
            null, modStruct("kobold_village_plains"), MapDecorationTypes.PLAINS_VILLAGE,
            Items.GRASS_BLOCK, ChatFormatting.GREEN,
            3, false, null, 0, false, false
    ),
    KOBOLD_VILLAGE_BIRCH(
            1, ExpeditionDimension.OVERWORLD, 2.0D, 22, 160,
            null, modStruct("kobold_village_abedul"), MapDecorationTypes.TAIGA_VILLAGE,
            Items.BIRCH_SAPLING, ChatFormatting.YELLOW,
            3, false, null, 0, false, false
    ),
    KOBOLD_VILLAGE_CHERRY(
            1, ExpeditionDimension.OVERWORLD, 2.0D, 22, 160,
            null, modStruct("kobold_village_cerezos"), MapDecorationTypes.PLAINS_VILLAGE,
            Items.CHERRY_SAPLING, ChatFormatting.LIGHT_PURPLE,
            3, false, null, 0, false, false
    ),
    KOBOLD_VILLAGE_SAVANNA(
            1, ExpeditionDimension.OVERWORLD, 2.0D, 22, 160,
            null, modStruct("kobold_village_sabana"), MapDecorationTypes.SAVANNA_VILLAGE,
            Items.ACACIA_SAPLING, ChatFormatting.GOLD,
            3, false, null, 0, false, false
    ),
    KOBOLD_VILLAGE_TAIGA(
            1, ExpeditionDimension.OVERWORLD, 2.0D, 22, 160,
            null, modStruct("kobold_village_taiga"), MapDecorationTypes.TAIGA_VILLAGE,
            Items.SPRUCE_SAPLING, ChatFormatting.DARK_GREEN,
            3, false, null, 0, false, false
    ),
    RUINED_PORTAL(
            1, ExpeditionDimension.OVERWORLD, 1.0D, 15, 120,
            StructureTags.RUINED_PORTAL, null, MapDecorationTypes.RED_X,
            Items.CRYING_OBSIDIAN, ChatFormatting.DARK_PURPLE,
            2, false, null, 0, false, false
    ),
    IGLOO(
            1, ExpeditionDimension.OVERWORLD, 1.5D, 20, 140,
            null, BuiltinStructures.IGLOO, MapDecorationTypes.SNOWY_VILLAGE,
            Items.SNOWBALL, ChatFormatting.AQUA,
            3, false, null, 0, false, false
    ),
    SWAMP_HUT(
            1, ExpeditionDimension.OVERWORLD, 1.5D, 20, 140,
            null, BuiltinStructures.SWAMP_HUT, MapDecorationTypes.SWAMP_HUT,
            Items.CAULDRON, ChatFormatting.DARK_GREEN,
            3, false, null, 0, false, false
    ),
    TRAIL_RUINS(
            1, ExpeditionDimension.OVERWORLD, 1.5D, 20, 140,
            null, BuiltinStructures.TRAIL_RUINS, MapDecorationTypes.RED_X,
            Items.BRUSH, ChatFormatting.GOLD,
            3, false, null, 0, false, false
    ),

    // ==================== TIER 2 — APRENDIZ ====================
    SPIKE_CAVE(
            2, ExpeditionDimension.OVERWORLD, 1.0D, 30, 160,
            null, modStruct("spike_cave"), MapDecorationTypes.RED_X,
            Items.POINTED_DRIPSTONE, ChatFormatting.RED,
            3, false, null, 0, true, false
    ),
    SHIPWRECK(
            2, ExpeditionDimension.OVERWORLD, 1.5D, 25, 140,
            StructureTags.SHIPWRECK, null, MapDecorationTypes.RED_X,
            Items.OAK_BOAT, ChatFormatting.AQUA,
            3, false, null, 0, false, false
    ),
    OCEAN_RUIN(
            2, ExpeditionDimension.OVERWORLD, 1.5D, 25, 140,
            StructureTags.OCEAN_RUIN, null, MapDecorationTypes.RED_X,
            Items.PRISMARINE_SHARD, ChatFormatting.DARK_AQUA,
            3, false, null, 0, false, false
    ),
    MINESHAFT(
            2, ExpeditionDimension.OVERWORLD, 1.5D, 25, 120,
            StructureTags.MINESHAFT, null, MapDecorationTypes.RED_X,
            Items.RAIL, ChatFormatting.GRAY,
            3, false, Items.TORCH, 4, false, false
    ),
    DESERT_PYRAMID(
            2, ExpeditionDimension.OVERWORLD, 2.0D, 35, 150,
            null, BuiltinStructures.DESERT_PYRAMID, MapDecorationTypes.DESERT_VILLAGE,
            Items.CHISELED_SANDSTONE, ChatFormatting.YELLOW,
            4, true, null, 0, false, false
    ),
    JUNGLE_PYRAMID(
            2, ExpeditionDimension.OVERWORLD, 2.0D, 35, 150,
            null, BuiltinStructures.JUNGLE_TEMPLE, MapDecorationTypes.JUNGLE_TEMPLE,
            Items.MOSSY_COBBLESTONE, ChatFormatting.GREEN,
            4, true, null, 0, false, false
    ),
    PILLAGER_OUTPOST(
            2, ExpeditionDimension.OVERWORLD, 2.0D, 35, 150,
            null, BuiltinStructures.PILLAGER_OUTPOST, MapDecorationTypes.TARGET_X,
            Items.CROSSBOW, ChatFormatting.DARK_GRAY,
            4, true, null, 0, false, false
    ),

    // ==================== TIER 3 — VETERANA ====================
    OCEAN_MONUMENT(
            3, ExpeditionDimension.OVERWORLD, 2.5D, 50, 170,
            null, BuiltinStructures.OCEAN_MONUMENT, MapDecorationTypes.OCEAN_MONUMENT,
            Items.PRISMARINE_CRYSTALS, ChatFormatting.DARK_AQUA,
            4, true, Items.EMERALD, 1, false, false
    ),
    TRIAL_CHAMBERS(
            3, ExpeditionDimension.OVERWORLD, 3.0D, 60, 180,
            null, BuiltinStructures.TRIAL_CHAMBERS, MapDecorationTypes.TRIAL_CHAMBERS,
            Items.TRIAL_KEY, ChatFormatting.GOLD,
            5, true, Items.EMERALD, 2, false, false
    ),
    STRONGHOLD(
            3, ExpeditionDimension.OVERWORLD, 3.5D, 70, 220,
            null, BuiltinStructures.STRONGHOLD, MapDecorationTypes.TARGET_X,
            Items.ENDER_EYE, ChatFormatting.DARK_AQUA,
            5, true, Items.ENDER_EYE, 1, false, false
    ),
    NETHER_RUINED_PORTAL(
            3, ExpeditionDimension.NETHER, 1.0D, 40, 120,
            null, BuiltinStructures.RUINED_PORTAL_NETHER, MapDecorationTypes.RED_X,
            Items.OBSIDIAN, ChatFormatting.DARK_PURPLE,
            4, false, null, 0, false, false
    ),
    NETHER_FOSSIL(
            3, ExpeditionDimension.NETHER, 1.0D, 45, 140,
            null, BuiltinStructures.NETHER_FOSSIL, MapDecorationTypes.TARGET_X,
            Items.BONE_BLOCK, ChatFormatting.WHITE,
            4, false, null, 0, false, true
    ),
    NETHER_FORTRESS(
            3, ExpeditionDimension.NETHER, 2.5D, 65, 160,
            null, BuiltinStructures.FORTRESS, MapDecorationTypes.RED_X,
            Items.BLAZE_ROD, ChatFormatting.GOLD,
            5, true, Items.GOLD_INGOT, 2, false, false
    ),
    BASTION_REMNANT(
            3, ExpeditionDimension.NETHER, 3.0D, 75, 160,
            null, BuiltinStructures.BASTION_REMNANT, MapDecorationTypes.TARGET_X,
            Items.PIGLIN_BANNER_PATTERN, ChatFormatting.YELLOW,
            5, true, Items.GOLD_INGOT, 4, false, false
    ),

    // ==================== TIER 4 — MAESTRA ====================
    WOODLAND_MANSION(
            4, ExpeditionDimension.OVERWORLD, 4.0D, 100, 250,
            null, BuiltinStructures.WOODLAND_MANSION, MapDecorationTypes.WOODLAND_MANSION,
            Items.TOTEM_OF_UNDYING, ChatFormatting.DARK_GREEN,
            6, true, Items.EMERALD, 4, false, false
    ),
    ANCIENT_CITY(
            4, ExpeditionDimension.OVERWORLD, 4.0D, 100, 220,
            null, BuiltinStructures.ANCIENT_CITY, MapDecorationTypes.TARGET_X,
            Items.ECHO_SHARD, ChatFormatting.DARK_AQUA,
            6, true, Items.EMERALD, 4, false, false
    ),
    END_CITY(
            4, ExpeditionDimension.END, 3.5D, 120, 200,
            null, BuiltinStructures.END_CITY, MapDecorationTypes.TARGET_X,
            Items.SHULKER_SHELL, ChatFormatting.LIGHT_PURPLE,
            6, true, Items.ENDER_PEARL, 2, false, false
    );

    public enum ExpeditionDimension {
        OVERWORLD(Level.OVERWORLD),
        NETHER(Level.NETHER),
        END(Level.END);

        private final ResourceKey<Level> levelKey;

        ExpeditionDimension(ResourceKey<Level> levelKey) {
            this.levelKey = levelKey;
        }

        public ResourceKey<Level> levelKey() {
            return this.levelKey;
        }

        public Component getDisplayNameComponent() {
            return Component.translatable("expedition_dimension.newcolleaguemod." + this.name().toLowerCase(Locale.ROOT));
        }

        public static ExpeditionDimension fromLevel(Level level) {
            ResourceKey<Level> key = level.dimension();
            if (key == Level.NETHER) return NETHER;
            if (key == Level.END) return END;
            return OVERWORLD;
        }
    }

    private final int requiredTier;
    private final ExpeditionDimension dimension;
    private final double baseDays;
    private final int xpReward;
    private final int searchRadiusChunks;
    private final @Nullable TagKey<Structure> structureTag;
    private final @Nullable ResourceKey<Structure> structureKey;
    private final Holder<MapDecorationType> decorationType;
    private final Item iconItem;
    private final ChatFormatting nameColor;
    private final int foodCount;
    private final boolean requiresCompass;
    private final @Nullable Item extraItem;
    private final int extraCount;
    private final boolean hasWarning;
    private final boolean prioritizeDriedGhast;

    ScoutExpeditionTarget(
            int requiredTier,
            ExpeditionDimension dimension,
            double baseDays,
            int xpReward,
            int searchRadiusChunks,
            @Nullable TagKey<Structure> structureTag,
            @Nullable ResourceKey<Structure> structureKey,
            Holder<MapDecorationType> decorationType,
            Item iconItem,
            ChatFormatting nameColor,
            int foodCount,
            boolean requiresCompass,
            @Nullable Item extraItem,
            int extraCount,
            boolean hasWarning,
            boolean prioritizeDriedGhast
    ) {
        this.requiredTier = requiredTier;
        this.dimension = dimension;
        this.baseDays = baseDays;
        this.xpReward = xpReward;
        this.searchRadiusChunks = searchRadiusChunks;
        this.structureTag = structureTag;
        this.structureKey = structureKey;
        this.decorationType = decorationType;
        this.iconItem = iconItem;
        this.nameColor = nameColor;
        this.foodCount = foodCount;
        this.requiresCompass = requiresCompass;
        this.extraItem = extraItem;
        this.extraCount = extraCount;
        this.hasWarning = hasWarning;
        this.prioritizeDriedGhast = prioritizeDriedGhast;
    }

    private static ResourceKey<Structure> modStruct(String path) {
        return ResourceKey.create(Registries.STRUCTURE, Identifier.fromNamespaceAndPath(NewColleagueMod.MODID, path));
    }

    public int requiredTier() {
        return this.requiredTier;
    }

    public ExpeditionDimension dimension() {
        return this.dimension;
    }

    public double baseDays() {
        return this.baseDays;
    }

    public int xpReward() {
        return this.xpReward;
    }

    public int searchRadiusChunks() {
        return this.searchRadiusChunks;
    }

    public @Nullable TagKey<Structure> structureTag() {
        return this.structureTag;
    }

    public @Nullable ResourceKey<Structure> structureKey() {
        return this.structureKey;
    }

    public Holder<MapDecorationType> decorationType() {
        return this.decorationType;
    }

    public Item iconItem() {
        return this.iconItem;
    }

    public ChatFormatting nameColor() {
        return this.nameColor;
    }

    public int foodCount() {
        return this.foodCount;
    }

    public boolean requiresCompass() {
        return this.requiresCompass;
    }

    public @Nullable Item extraItem() {
        return this.extraItem;
    }

    public int extraCount() {
        return this.extraCount;
    }

    public boolean hasWarning() {
        return this.hasWarning;
    }

    public boolean prioritizeDriedGhast() {
        return this.prioritizeDriedGhast;
    }

    public double getEffectiveDays(int scoutTier, boolean hasSpyglass) {
        int tierBonus = Math.max(0, scoutTier - this.requiredTier);
        double days = Math.max(0.5D, this.baseDays - 0.5D * tierBonus);
        if (hasSpyglass) {
            days = Math.max(0.5D, Math.round((days * 0.85D) * 10.0D) / 10.0D);
        }
        return days;
    }

    public long getDurationTicks(int scoutTier, boolean hasSpyglass) {
        return Math.max(12000L, Math.round(getEffectiveDays(scoutTier, hasSpyglass) * 24000.0D));
    }

    public String getIdKey() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    public MutableComponent getDisplayNameComponent() {
        return Component.translatable("expedition_target.newcolleaguemod." + getIdKey());
    }

    public MutableComponent getWarningComponent() {
        return Component.translatable("expedition_target.newcolleaguemod." + getIdKey() + ".warning");
    }

    public static ScoutExpeditionTarget fromOrdinal(int ordinal) {
        ScoutExpeditionTarget[] vals = values();
        if (ordinal < 0 || ordinal >= vals.length) {
            return VANILLA_VILLAGE;
        }
        return vals[ordinal];
    }

    public static @Nullable ScoutExpeditionTarget byName(String name) {
        if (name == null || name.isBlank()) return null;
        for (ScoutExpeditionTarget target : values()) {
            if (target.name().equalsIgnoreCase(name)) {
                return target;
            }
        }
        return null;
    }

    public static List<ScoutExpeditionTarget> orderedForDimension(ExpeditionDimension currentDim) {
        List<ScoutExpeditionTarget> matching = new ArrayList<>();
        List<ScoutExpeditionTarget> others = new ArrayList<>();
        for (ScoutExpeditionTarget target : values()) {
            if (target.dimension == currentDim) {
                matching.add(target);
            } else {
                others.add(target);
            }
        }
        matching.addAll(others);
        return matching;
    }
}
