package com.newcolleague.mod.village;

import com.newcolleague.mod.NewColleagueMod;
import com.newcolleague.mod.entity.KoboldTribeVariant;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.jspecify.annotations.Nullable;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.*;

/**
 * Motor central de estructuras tribales 100% basado en NBT.
 * Carga estructuras desde archivos .nbt exportados con el Structure Block,
 * calcula los materiales requeridos y gestiona las parcelas de la aldea.
 */
public class NbtStructureLoader {
    private static final Logger LOGGER = LoggerFactory.getLogger(NbtStructureLoader.class);
    private static Field PALETTES_FIELD = null;

    static {
        try {
            PALETTES_FIELD = StructureTemplate.class.getDeclaredField("palettes");
            PALETTES_FIELD.setAccessible(true);
        } catch (Throwable t) {
            LOGGER.debug("Campo 'palettes' no accesible directamente, se utilizará fallback NBT nativo: {}", t.getMessage());
            PALETTES_FIELD = null;
        }
    }

    public enum StructureType {
        CAMPFIRE_BASE("newcolleaguemod.structure.campfire_base", "planicie/kobold_campfire_base", 5, 5, 3),
        TENT("newcolleaguemod.structure.tent", "planicie/kobold_tent", 5, 5, 5),
        FARM("newcolleaguemod.structure.farm", "planicie/kobold_farm", 21, 21, 4),
        STOREHOUSE("newcolleaguemod.structure.storehouse", "planicie/kobold_storehouse", 5, 5, 5),
        WATCHTOWER("newcolleaguemod.structure.watchtower", "planicie/peque_watchtower", 5, 5, 7);

        private final String translationKey;
        private final String structurePath;
        private final int width;
        private final int length;
        private final int height;

        StructureType(String translationKey, String structurePath, int width, int length, int height) {
            this.translationKey = translationKey;
            this.structurePath = structurePath;
            this.width = width;
            this.length = length;
            this.height = height;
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

        public String getStructurePath() {
            return this.structurePath;
        }

        public String getStructurePath(@Nullable KoboldTribeVariant variant) {
            if (variant == null) return this.structurePath;
            return switch (variant) {
                case ABEDUL -> switch (this) {
                    case CAMPFIRE_BASE -> "abedul/kobold_campfire_base_abedul";
                    case TENT -> "abedul/kobold_tent_abedul";
                    case FARM -> "abedul/farm_abedul";
                    case STOREHOUSE -> "abedul/kobold_storehouse_abedul";
                    case WATCHTOWER -> "abedul/peque_watchtower_abedul";
                };
                case CEREZOS -> switch (this) {
                    case CAMPFIRE_BASE -> "cerezos/kobold_campfire_base_pink";
                    case TENT -> "cerezos/kobold_tent_pink";
                    case FARM -> "cerezos/farm_pink";
                    case STOREHOUSE -> "cerezos/kobold_storehouse_pink";
                    case WATCHTOWER -> "cerezos/peque_watchtower_pink";
                };
                case SABANA -> switch (this) {
                    case CAMPFIRE_BASE -> "sabana/kobold_campfire_base_sabana";
                    case TENT -> "sabana/kobold_tent_sabana";
                    case FARM -> "sabana/farm_sabana";
                    case STOREHOUSE -> "sabana/kobold_storehouse_sabana";
                    case WATCHTOWER -> "sabana/peque_watchtower_sabana";
                };
                case TAIGA -> switch (this) {
                    case CAMPFIRE_BASE -> "taiga/kobold_campfire_base_taiga";
                    case TENT -> "taiga/kobold_tent_taiga";
                    case FARM -> "taiga/farm_taiga";
                    case STOREHOUSE -> "taiga/kobold_storehouse_taiga";
                    case WATCHTOWER -> "taiga/peque_watchtower_taiga";
                };
                case DEFAULT -> this.structurePath;
            };
        }

        public int getWidth() {
            return this.width;
        }

        public int getLength() {
            return this.length;
        }

        public int getHeight() {
            return this.height;
        }
    }

    public record BlueprintEntry(int relX, int relY, int relZ, BlockState state, boolean isBed, boolean isChest) {}

    public record VillagePlot(int minX, int minZ, int maxX, int maxZ, @Nullable StructureType structureType) {
        public VillagePlot(int minX, int minZ, int maxX, int maxZ) {
            this(minX, minZ, maxX, maxZ, null);
        }

        public boolean intersects(int otherMinX, int otherMinZ, int otherMaxX, int otherMaxZ, int buffer) {
            return !(otherMaxX + buffer < this.minX - buffer
                    || otherMinX - buffer > this.maxX + buffer
                    || otherMaxZ - buffer < this.minZ - buffer
                    || otherMinZ - buffer > this.maxZ + buffer);
        }

        public boolean contains(int x, int z) {
            return x >= this.minX && x <= this.maxX && z >= this.minZ && z <= this.maxZ;
        }

        public double centerDistanceSqr(int x, int z) {
            double cx = (this.minX + this.maxX) / 2.0D;
            double cz = (this.minZ + this.maxZ) / 2.0D;
            double dx = cx - x;
            double dz = cz - z;
            return dx * dx + dz * dz;
        }
    }

    /**
     * Determina si un bloque es puramente técnico de Minecraft (Jigsaw, Structure Block, Structure Void, Barrera, Bloques de comandos)
     * que nunca deben ser exigidos como materiales de construcción ni colocados en survival.
     */
    public static boolean isTechnicalBlock(@Nullable BlockState state) {
        if (state == null || state.isAir()) return false;
        return state.is(Blocks.JIGSAW)
                || state.is(Blocks.STRUCTURE_BLOCK)
                || state.is(Blocks.STRUCTURE_VOID)
                || state.is(Blocks.BARRIER)
                || state.is(Blocks.LIGHT)
                || state.is(Blocks.COMMAND_BLOCK)
                || state.is(Blocks.CHAIN_COMMAND_BLOCK)
                || state.is(Blocks.REPEATING_COMMAND_BLOCK);
    }

    /**
     * Intenta resolver el bloque final que un bloque Jigsaw representa a través de su etiqueta 'final_state'.
     * Si no tiene final_state, o es aire/jigsaw/bloque técnico, devuelve null.
     */
    public static @Nullable BlockState resolveJigsawFinalState(Level level, @Nullable CompoundTag nbt) {
        if (nbt == null || !nbt.contains("final_state")) return null;
        String finalStateStr = nbt.getStringOr("final_state", "");
        if (finalStateStr.isEmpty() || finalStateStr.equalsIgnoreCase("minecraft:air") || finalStateStr.equalsIgnoreCase("air")) {
            return null;
        }

        try {
            String rawId = finalStateStr.split("\\[", 2)[0].trim();
            Identifier id = Identifier.tryParse(rawId);
            if (id != null) {
                Optional<Holder.Reference<Block>> opt = BuiltInRegistries.BLOCK.get(id);
                if (opt.isPresent()) {
                    Block block = opt.get().value();
                    if (block != Blocks.AIR && !isTechnicalBlock(block.defaultBlockState())) {
                        return block.defaultBlockState();
                    }
                }
            }
        } catch (Throwable t) {
            LOGGER.debug("No se pudo interpretar final_state '{}': {}", finalStateStr, t.getMessage());
        }
        return null;
    }

    /**
     * Determina si un bloque es parte del terreno natural (tierra, césped, caminos, grava, arena o tierra arada).
     * Las constructoras Kobold aprovechan el propio suelo circundante in situ (aplanándolo con pala o utilizándolo
     * de base) sin exigir al jugador recolectar ni almacenar stacks de tierra o bloques de césped con toque de seda.
     */
    public static boolean isNaturalTerrainBlock(@Nullable BlockState state) {
        if (state == null || state.isAir()) return false;
        return state.is(Blocks.DIRT_PATH)
                || state.is(Blocks.GRASS_BLOCK)
                || state.is(Blocks.DIRT)
                || state.is(Blocks.COARSE_DIRT)
                || state.is(Blocks.ROOTED_DIRT)
                || state.is(Blocks.MUD)
                || state.is(Blocks.FARMLAND)
                || state.is(Blocks.SAND)
                || state.is(Blocks.GRAVEL);
    }

    /**
     * Calcula qué ítem requiere un bloque para ser colocado por una Kobold constructora.
     */
    public static Item getRequiredItemForBlock(BlockState state) {
        if (state == null || state.isAir() || isTechnicalBlock(state)) return Items.AIR;

        // Bloques de terreno natural: se moldean y aplanan directamente en el terreno sin coste en cofres
        if (isNaturalTerrainBlock(state)) {
            return Items.AIR;
        }

        if (state.is(Blocks.WATER)) {
            return Items.AIR; // Las kobolds riegan o llenan el pozo comunal sin requerir cubos de hierro
        }
        if (state.is(Blocks.WHEAT) || state.is(Blocks.CARROTS) || state.is(Blocks.POTATOES) || state.is(Blocks.BEETROOTS)) {
            return Items.WHEAT_SEEDS; // Admite semillas de trigo recolectables para toda la siembra
        }
        if (state.is(Blocks.LANTERN) || state.is(Blocks.SOUL_LANTERN)) {
            return Items.TORCH; // Sustituto automático tribal para iluminación
        }
        if (state.is(BlockTags.WOOL)) {
            return Blocks.WOOL.white().asItem(); // Lana genérica crafteable / hilable
        }
        if (state.getBlock() instanceof BedBlock && state.hasProperty(BedBlock.PART)) {
            if (state.getValue(BedBlock.PART) == BedPart.HEAD) {
                return Items.AIR; // La cama se consume completamente al colocar la parte FOOT
            }
            return Blocks.BED.white().asItem();
        }
        Item item = state.getBlock().asItem();
        if (item == Items.JIGSAW || item == Items.STRUCTURE_BLOCK || item == Items.STRUCTURE_VOID || item == Items.BARRIER || item == Items.LIGHT) {
            return Items.AIR;
        }
        return item != null ? item : Items.AIR;
    }

    /**
     * Devuelve un mapa con el resumen de ítems y cantidades totales necesarios para construir una estructura según la variante tribal.
     */
    public static Map<Item, Integer> getRequiredMaterialsSummary(Level level, StructureType type, @Nullable KoboldTribeVariant variant) {
        Map<Item, Integer> map = new LinkedHashMap<>();
        List<BlueprintEntry> entries = loadEntries(level, type, variant);
        for (BlueprintEntry entry : entries) {
            Item item = getRequiredItemForBlock(entry.state());
            if (item != null && item != Items.AIR) {
                map.merge(item, 1, Integer::sum);
            }
        }
        return map;
    }

    public static Map<Item, Integer> getRequiredMaterialsSummary(Level level, StructureType type) {
        return getRequiredMaterialsSummary(level, type, null);
    }

    /**
     * Obtiene el identificador estándar en el namespace del mod para un nombre de estructura dado.
     */
    public static Identifier getStructureId(String name) {
        if (name.contains(":")) {
            String[] parts = name.split(":", 2);
            return Identifier.fromNamespaceAndPath(parts[0], parts[1]);
        }
        return Identifier.fromNamespaceAndPath(NewColleagueMod.MODID, name);
    }

    /**
     * Intenta obtener la plantilla StructureTemplate desde el StructureTemplateManager de Minecraft.
     * Busca primero en el namespace del mod (newcolleaguemod), aplica fallbacks inteligentes de migración de rutas
     * y si no existe, prueba en minecraft (por si se guardó sin prefijo).
     */
    public static Optional<StructureTemplate> getTemplate(Level level, Identifier id) {
        if (!(level instanceof ServerLevel sl)) return Optional.empty();
        StructureTemplateManager manager = sl.getStructureManager();

        // 1. Intento directo con el identificador solicitado
        Optional<StructureTemplate> opt = manager.get(id);
        if (opt.isPresent()) return opt;

        // 2. Fallbacks de compatibilidad hacia atrás si se busca por nombres antiguos sin carpeta de bioma
        String path = id.getPath();
        String fallbackPath = switch (path) {
            case "campfire_base", "kobold_campfire_base" -> "planicie/kobold_campfire_base";
            case "tent", "kobold_tent" -> "planicie/kobold_tent";
            case "farm", "kobold_farm" -> "planicie/kobold_farm";
            case "storehouse", "kobold_storehouse" -> "planicie/kobold_storehouse";
            case "watchtower", "peque_watchtower" -> "planicie/peque_watchtower";
            default -> null;
        };
        if (fallbackPath != null) {
            Optional<StructureTemplate> fallbackOpt = manager.get(Identifier.fromNamespaceAndPath(NewColleagueMod.MODID, fallbackPath));
            if (fallbackOpt.isPresent()) return fallbackOpt;
        }

        // 3. Fallback en namespace minecraft
        if (!id.getNamespace().equals("minecraft")) {
            Optional<StructureTemplate> fallbackOpt = manager.get(Identifier.fromNamespaceAndPath("minecraft", id.getPath()));
            if (fallbackOpt.isPresent()) return fallbackOpt;
        }

        return Optional.empty();
    }

    /**
     * Comprueba si existe un archivo de plantilla NBT registrado para el identificador dado.
     */
    public static boolean hasTemplate(Level level, Identifier id) {
        return getTemplate(level, id).isPresent();
    }

    /**
     * Obtiene las dimensiones físicas (ancho X, alto Y, largo Z) definidas en la plantilla NBT.
     */
    public static Optional<Vec3i> getDimensions(Level level, Identifier id) {
        return getTemplate(level, id).map(StructureTemplate::getSize);
    }

    /**
     * Obtiene las dimensiones físicas para un tipo de estructura según la variante tribal.
     */
    public static Vec3i getDimensions(Level level, StructureType type, @Nullable KoboldTribeVariant variant) {
        if (level != null) {
            Identifier id = getStructureId(type.getStructurePath(variant));
            Optional<Vec3i> dims = getDimensions(level, id);
            if (dims.isPresent()) {
                return dims.get();
            }
        }
        return new Vec3i(type.getWidth(), type.getHeight(), type.getLength());
    }

    public static Vec3i getDimensions(Level level, StructureType type, @Nullable KoboldTribeVariant variant, @Nullable Rotation rotation) {
        Vec3i dims = getDimensions(level, type, variant);
        if (rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90) {
            return new Vec3i(dims.getZ(), dims.getY(), dims.getX());
        }
        return dims;
    }

    public static Vec3i getDimensions(Level level, StructureType type) {
        return getDimensions(level, type, null);
    }

    /**
     * Aplica rotación a una lista de BlueprintEntries y ajusta los estados de bloque y coordenadas relativas.
     */
    public static List<BlueprintEntry> rotateEntries(List<BlueprintEntry> entries, @Nullable Rotation rotation, int width, int length) {
        if (rotation == null || rotation == Rotation.NONE || entries.isEmpty()) {
            return entries;
        }
        List<BlueprintEntry> rotated = new ArrayList<>(entries.size());
        for (BlueprintEntry entry : entries) {
            int rx, rz;
            switch (rotation) {
                case CLOCKWISE_90 -> {
                    rx = length - 1 - entry.relZ();
                    rz = entry.relX();
                }
                case CLOCKWISE_180 -> {
                    rx = width - 1 - entry.relX();
                    rz = length - 1 - entry.relZ();
                }
                case COUNTERCLOCKWISE_90 -> {
                    rx = entry.relZ();
                    rz = width - 1 - entry.relX();
                }
                default -> {
                    rx = entry.relX();
                    rz = entry.relZ();
                }
            }
            BlockState rotState = entry.state().rotate(rotation);
            rotated.add(new BlueprintEntry(rx, entry.relY(), rz, rotState, entry.isBed(), entry.isChest()));
        }
        rotated.sort(Comparator.comparingInt(BlueprintEntry::relY));
        return rotated;
    }

    /**
     * Carga y convierte todos los bloques de la plantilla NBT para un tipo de estructura según la variante tribal.
     */
    public static List<BlueprintEntry> loadEntries(Level level, StructureType type, @Nullable KoboldTribeVariant variant) {
        if (level == null) return Collections.emptyList();
        Identifier id = getStructureId(type.getStructurePath(variant));
        return loadEntries(level, id);
    }

    public static List<BlueprintEntry> loadEntries(Level level, StructureType type, @Nullable KoboldTribeVariant variant, @Nullable Rotation rotation) {
        List<BlueprintEntry> raw = loadEntries(level, type, variant);
        if (rotation == null || rotation == Rotation.NONE) {
            return raw;
        }
        Vec3i rawDims = getDimensions(level, type, variant);
        return rotateEntries(raw, rotation, rawDims.getX(), rawDims.getZ());
    }

    public static List<BlueprintEntry> loadEntries(Level level, StructureType type) {
        return loadEntries(level, type, null);
    }

    /**
     * Carga y convierte todos los bloques de la plantilla NBT en una lista ordenada de BlueprintEntry.
     * Los bloques son ordenados por altura relY ascendente para que se construyan cimientos -> paredes -> techo.
     */
    public static List<BlueprintEntry> loadEntries(Level level, Identifier id) {
        Optional<StructureTemplate> templateOpt = getTemplate(level, id);
        if (templateOpt.isEmpty()) {
            LOGGER.warn("No se encontró la plantilla NBT para el ID: {}", id);
            return Collections.emptyList();
        }
        return extractEntries(level, templateOpt.get());
    }

    /**
     * Extrae todos los bloques de una StructureTemplate y los transforma en BlueprintEntry.
     */
    public static List<BlueprintEntry> extractEntries(Level level, StructureTemplate template) {
        List<BlueprintEntry> entries = new ArrayList<>();

        // 1. Intento por reflexión en palettes (acceso directo en memoria a los StructureBlockInfo)
        if (PALETTES_FIELD != null) {
            try {
                List<?> palettes = (List<?>) PALETTES_FIELD.get(template);
                if (palettes != null && !palettes.isEmpty()) {
                    Object firstPalette = palettes.get(0);
                    Method blocksMethod = firstPalette.getClass().getMethod("blocks");
                    @SuppressWarnings("unchecked")
                    List<StructureTemplate.StructureBlockInfo> blockInfos =
                            (List<StructureTemplate.StructureBlockInfo>) blocksMethod.invoke(firstPalette);
                    for (StructureTemplate.StructureBlockInfo info : blockInfos) {
                        BlockState state = info.state();
                        if (state == null || state.isAir()) continue;

                        if (isTechnicalBlock(state)) {
                            if (state.is(Blocks.JIGSAW)) {
                                BlockState resolved = resolveJigsawFinalState(level, info.nbt());
                                if (resolved != null && !resolved.isAir() && !isTechnicalBlock(resolved)) {
                                    state = resolved;
                                } else {
                                    continue;
                                }
                            } else {
                                continue;
                            }
                        }

                        boolean isBed = state.getBlock() instanceof BedBlock;
                        boolean isChest = state.is(Blocks.CHEST) || state.is(Blocks.BARREL);
                        entries.add(new BlueprintEntry(
                                info.pos().getX(), info.pos().getY(), info.pos().getZ(),
                                state, isBed, isChest
                        ));
                    }
                    if (!entries.isEmpty()) {
                        entries.sort(Comparator.comparingInt(BlueprintEntry::relY));
                        return entries;
                    }
                }
            } catch (Throwable t) {
                LOGGER.debug("Extracción por reflexión falló, recurriendo al método NBT nativo: {}", t.getMessage());
            }
        }

        // 2. Método NBT Fallback nativo: serializa la plantilla en CompoundTag y lee palette + blocks
        try {
            CompoundTag tag = template.save(new CompoundTag());
            ListTag paletteTag = tag.getListOrEmpty("palette");
            ListTag blocksTag = tag.getListOrEmpty("blocks");
            HolderGetter<Block> blockGetter = level.registryAccess().lookupOrThrow(Registries.BLOCK);

            List<BlockState> paletteStates = new ArrayList<>();
            for (int i = 0; i < paletteTag.size(); i++) {
                CompoundTag stateTag = paletteTag.getCompoundOrEmpty(i);
                paletteStates.add(NbtUtils.readBlockState(blockGetter, stateTag));
            }

            for (int i = 0; i < blocksTag.size(); i++) {
                CompoundTag bTag = blocksTag.getCompoundOrEmpty(i);
                ListTag posTag = bTag.getListOrEmpty("pos");
                if (posTag.size() < 3) continue;
                int x = posTag.getIntOr(0, 0);
                int y = posTag.getIntOr(1, 0);
                int z = posTag.getIntOr(2, 0);
                int stateIdx = bTag.getIntOr("state", 0);
                if (stateIdx >= 0 && stateIdx < paletteStates.size()) {
                    BlockState state = paletteStates.get(stateIdx);
                    if (state == null || state.isAir()) continue;

                    if (isTechnicalBlock(state)) {
                        if (state.is(Blocks.JIGSAW)) {
                            CompoundTag nbtTag = bTag.getCompoundOrEmpty("nbt");
                            BlockState resolved = resolveJigsawFinalState(level, nbtTag);
                            if (resolved != null && !resolved.isAir() && !isTechnicalBlock(resolved)) {
                                state = resolved;
                            } else {
                                continue;
                            }
                        } else {
                            continue;
                        }
                    }

                    boolean isBed = state.getBlock() instanceof BedBlock;
                    boolean isChest = state.is(Blocks.CHEST) || state.is(Blocks.BARREL);
                    entries.add(new BlueprintEntry(x, y, z, state, isBed, isChest));
                }
            }
        } catch (Throwable t) {
            LOGGER.error("Error al extraer bloques de StructureTemplate mediante NBT: {}", t.getMessage(), t);
        }

        entries.sort(Comparator.comparingInt(BlueprintEntry::relY));
        return entries;
    }

    /**
     * Devuelve una lista con todos los IDs de plantillas disponibles en el namespace del mod.
     */
    public static List<Identifier> listAvailableModTemplates(Level level) {
        if (!(level instanceof ServerLevel sl)) return Collections.emptyList();
        return sl.getStructureManager().listTemplates()
                .filter(id -> id.getNamespace().equals(NewColleagueMod.MODID))
                .toList();
    }
}
