package com.newcolleague.mod.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.Optional;

public enum KoboldTribeVariant {
    DEFAULT(0, "default", "newcolleaguemod.variant.plains", "Planicie", "textures/entity/kobold_girl.png", "textures/entity/kobold_girl_survivor.png"),
    SABANA(1, "orange", "newcolleaguemod.variant.savanna", "Sabana", "textures/entity/kobold_girl_sabana.png", "textures/entity/kobold_girl_sabana_survivor.png"),
    ABEDUL(2, "gray", "newcolleaguemod.variant.birch", "Abedul", "textures/entity/kobold_girl_abedul.png", "textures/entity/kobold_girl_abedul_survivor.png"),
    CEREZOS(3, "pink", "newcolleaguemod.variant.cherry", "Cerezos", "textures/entity/kobold_girl_cerezos.png", "textures/entity/kobold_girl_cerezos_survivor.png"),
    TAIGA(4, "brown", "newcolleaguemod.variant.taiga", "Taiga", "textures/entity/kobold_girl_taiga.png", "textures/entity/kobold_girl_taiga_survivor.png");

    private final int id;
    private final String serializedName;
    private final String translationKey;
    private final String displayName;
    private final String texturePath;
    private final String survivorTexturePath;

    // Etiquetas de biomas personalizadas según las aldeas del mod
    public static final TagKey<Biome> TAG_VILLAGE_ABEDUL =
            TagKey.create(Registries.BIOME, Identifier.fromNamespaceAndPath("newcolleaguemod", "has_structure/kobold_village_abedul"));
    public static final TagKey<Biome> TAG_VILLAGE_CEREZOS =
            TagKey.create(Registries.BIOME, Identifier.fromNamespaceAndPath("newcolleaguemod", "has_structure/kobold_village_cerezos"));
    public static final TagKey<Biome> TAG_VILLAGE_SABANA =
            TagKey.create(Registries.BIOME, Identifier.fromNamespaceAndPath("newcolleaguemod", "has_structure/kobold_village_sabana"));
    public static final TagKey<Biome> TAG_VILLAGE_TAIGA =
            TagKey.create(Registries.BIOME, Identifier.fromNamespaceAndPath("newcolleaguemod", "has_structure/kobold_village_taiga"));
    public static final TagKey<Biome> TAG_VILLAGE_PLAINS =
            TagKey.create(Registries.BIOME, Identifier.fromNamespaceAndPath("newcolleaguemod", "has_structure/kobold_village_plains"));

    KoboldTribeVariant(int id, String serializedName, String translationKey, String displayName, String texturePath, String survivorTexturePath) {
        this.id = id;
        this.serializedName = serializedName;
        this.translationKey = translationKey;
        this.displayName = displayName;
        this.texturePath = texturePath;
        this.survivorTexturePath = survivorTexturePath;
    }

    public int getId() {
        return this.id;
    }

    public String getSerializedName() {
        return this.serializedName;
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

    public String getTexturePath() {
        return this.texturePath;
    }

    public String getSurvivorTexturePath() {
        return this.survivorTexturePath;
    }

    public static KoboldTribeVariant byId(int id) {
        for (KoboldTribeVariant variant : values()) {
            if (variant.id == id) {
                return variant;
            }
        }
        return DEFAULT;
    }

    public static @Nullable KoboldTribeVariant byName(String name) {
        if (name == null || name.isBlank()) return null;
        String clean = name.trim().toLowerCase(Locale.ROOT);
        for (KoboldTribeVariant variant : values()) {
            if (variant.serializedName.equalsIgnoreCase(clean)
                    || variant.name().equalsIgnoreCase(clean)
                    || variant.displayName.equalsIgnoreCase(clean)) {
                return variant;
            }
        }
        return switch (clean) {
            case "sabana", "savanna", "naranja", "orange" -> SABANA;
            case "abedul", "birch", "gris", "gray", "grey" -> ABEDUL;
            case "cerezos", "cerezo", "cherry", "pink", "rosa" -> CEREZOS;
            case "taiga", "marron", "brown" -> TAIGA;
            case "plains", "planicie", "default", "original" -> DEFAULT;
            default -> null;
        };
    }

    /**
     * Determina la variante tribal correspondiente según el bioma del mundo.
     */
    public static KoboldTribeVariant fromBiome(@Nullable Holder<Biome> biomeHolder) {
        if (biomeHolder == null) {
            return DEFAULT;
        }

        // 1. Cerezos (Rosa)
        if (biomeHolder.is(TAG_VILLAGE_CEREZOS) || biomeHolder.is(Biomes.CHERRY_GROVE)) {
            return CEREZOS;
        }

        // 2. Abedul (Gris)
        if (biomeHolder.is(TAG_VILLAGE_ABEDUL)
                || biomeHolder.is(Biomes.BIRCH_FOREST)
                || biomeHolder.is(Biomes.OLD_GROWTH_BIRCH_FOREST)) {
            return ABEDUL;
        }

        // 3. Sabana (Naranja)
        if (biomeHolder.is(TAG_VILLAGE_SABANA)
                || biomeHolder.is(BiomeTags.IS_SAVANNA)
                || biomeHolder.is(Biomes.SAVANNA)
                || biomeHolder.is(Biomes.SAVANNA_PLATEAU)
                || biomeHolder.is(Biomes.WINDSWEPT_SAVANNA)) {
            return SABANA;
        }

        // 4. Taiga (Marrón)
        if (biomeHolder.is(TAG_VILLAGE_TAIGA)
                || biomeHolder.is(BiomeTags.IS_TAIGA)
                || biomeHolder.is(Biomes.TAIGA)
                || biomeHolder.is(Biomes.SNOWY_TAIGA)
                || biomeHolder.is(Biomes.OLD_GROWTH_PINE_TAIGA)
                || biomeHolder.is(Biomes.OLD_GROWTH_SPRUCE_TAIGA)) {
            return TAIGA;
        }

        // 5. Comprobación por nombre/identificador para biomas de otros mods
        Optional<ResourceKey<Biome>> keyOpt = biomeHolder.unwrapKey();
        if (keyOpt.isPresent()) {
            String path = keyOpt.get().identifier().getPath().toLowerCase(Locale.ROOT);
            if (path.contains("cherry") || path.contains("cerez")) return CEREZOS;
            if (path.contains("birch") || path.contains("abedul")) return ABEDUL;
            if (path.contains("savanna") || path.contains("sabana")) return SABANA;
            if (path.contains("taiga") || path.contains("spruce") || path.contains("pine")) return TAIGA;
        }

        return DEFAULT;
    }

    /**
     * Determina la variante según la estructura de aldea donde se está poblando o generando.
     */
    public static KoboldTribeVariant fromStructureStart(@Nullable StructureStart start, @Nullable ServerLevel level) {
        if (start == null || !start.isValid() || level == null) {
            return DEFAULT;
        }

        // 1. Revisar ID registrado de la estructura
        var registry = level.registryAccess().lookup(Registries.STRUCTURE);
        if (registry.isPresent()) {
            Identifier id = registry.get().getKey(start.getStructure());
            if (id != null) {
                String path = id.getPath().toLowerCase(Locale.ROOT);
                if (path.contains("abedul")) return ABEDUL;
                if (path.contains("cerezos") || path.contains("pink") || path.contains("cherry")) return CEREZOS;
                if (path.contains("sabana") || path.contains("savanna")) return SABANA;
                if (path.contains("taiga")) return TAIGA;
                if (path.contains("plains") || path.contains("planicie")) return DEFAULT;
            }
        }

        // 2. Revisar piezas jigsaw generadas (ej. template_pool abedul, cerezos, sabana, etc.)
        for (StructurePiece piece : start.getPieces()) {
            if (piece instanceof PoolElementStructurePiece poolPiece
                    && poolPiece.getElement() instanceof SinglePoolElement single) {
                Identifier templateLoc = single.getTemplateLocation();
                if (templateLoc != null) {
                    String path = templateLoc.getPath().toLowerCase(Locale.ROOT);
                    if (path.contains("abedul")) return ABEDUL;
                    if (path.contains("cerezos") || path.contains("pink") || path.contains("cherry")) return CEREZOS;
                    if (path.contains("sabana") || path.contains("savanna")) return SABANA;
                    if (path.contains("taiga")) return TAIGA;
                    if (path.contains("planicie") || path.contains("plains")) return DEFAULT;
                }
            }
        }

        // 3. Fallback: usar el bioma del centro de la estructura
        BlockPos center = start.getBoundingBox().getCenter();
        return fromBiome(level.getBiome(center));
    }

    public static KoboldTribeVariant getRandom(RandomSource random) {
        KoboldTribeVariant[] values = values();
        return values[random.nextInt(values.length)];
    }

    public static int getTotalVariants() {
        return values().length;
    }
}
