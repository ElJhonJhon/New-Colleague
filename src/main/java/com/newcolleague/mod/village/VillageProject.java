package com.newcolleague.mod.village;

import com.newcolleague.mod.entity.KoboldTribeVariant;
import com.newcolleague.mod.village.NbtStructureLoader.BlueprintEntry;
import com.newcolleague.mod.village.NbtStructureLoader.StructureType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.List;

public class VillageProject {

    private final @Nullable StructureType structureType;
    private final @Nullable Identifier customTemplateId;
    private final @Nullable String customDisplayName;
    private final BlockPos origin;
    private final int targetY;
    private final int width;
    private final int length;
    private final int height;
    private final Rotation rotation;
    private final KoboldTribeVariant variant;
    private final List<BlueprintEntry> entries;

    private boolean terraformed = false;
    private int buildIndex = 0;

    /**
     * Constructor con variante tribal y rotación.
     */
    public VillageProject(StructureType structureType, BlockPos origin, @Nullable Level level, @Nullable KoboldTribeVariant variant, @Nullable Rotation rotation) {
        this.structureType = structureType;
        this.customTemplateId = null;
        this.customDisplayName = null;
        this.origin = origin;
        this.targetY = origin.getY();
        this.rotation = (rotation != null) ? rotation : Rotation.NONE;
        this.variant = (variant != null) ? variant : KoboldTribeVariant.DEFAULT;

        Vec3i dims = NbtStructureLoader.getDimensions(level, structureType, this.variant, this.rotation);
        this.width = dims.getX();
        this.height = dims.getY();
        this.length = dims.getZ();

        this.entries = NbtStructureLoader.loadEntries(level, structureType, this.variant, this.rotation);
    }

    /**
     * Constructor con variante tribal (Planicie, Sabana, Abedul, Cerezos, Taiga)
     */
    public VillageProject(StructureType structureType, BlockPos origin, @Nullable Level level, @Nullable KoboldTribeVariant variant) {
        this(structureType, origin, level, variant, Rotation.NONE);
    }

    /**
     * Constructor estándar para tipos de estructura conocidos, con carga NBT o fallback procedural.
     */
    public VillageProject(StructureType structureType, BlockPos origin, @Nullable Level level) {
        this(structureType, origin, level, null, Rotation.NONE);
    }

    public VillageProject(StructureType structureType, BlockPos origin) {
        this(structureType, origin, null, null, Rotation.NONE);
    }

    /**
     * Constructor dinámico para cualquier estructura NBT personalizada (ej: casas, templos, talleres creados con structure_block).
     */
    public VillageProject(Identifier customTemplateId, String displayName, BlockPos origin, Level level) {
        this(customTemplateId, displayName, origin, level, Rotation.NONE);
    }

    public VillageProject(Identifier customTemplateId, String displayName, BlockPos origin, Level level, @Nullable Rotation rotation) {
        this.structureType = null;
        this.customTemplateId = customTemplateId;
        this.customDisplayName = displayName;
        this.origin = origin;
        this.targetY = origin.getY();
        this.rotation = (rotation != null) ? rotation : Rotation.NONE;
        this.variant = KoboldTribeVariant.DEFAULT;

        Vec3i dims = NbtStructureLoader.getDimensions(level, customTemplateId).orElse(new Vec3i(5, 5, 5));
        if (this.rotation == Rotation.CLOCKWISE_90 || this.rotation == Rotation.COUNTERCLOCKWISE_90) {
            this.width = dims.getZ();
            this.length = dims.getX();
        } else {
            this.width = dims.getX();
            this.length = dims.getZ();
        }
        this.height = dims.getY();

        List<BlueprintEntry> rawEntries = NbtStructureLoader.loadEntries(level, customTemplateId);
        this.entries = NbtStructureLoader.rotateEntries(rawEntries, this.rotation, dims.getX(), dims.getZ());
    }

    public Rotation getRotation() {
        return this.rotation;
    }

    public KoboldTribeVariant getVariant() {
        return this.variant != null ? this.variant : KoboldTribeVariant.DEFAULT;
    }

    public StructureType getStructureType() {
        return this.structureType != null ? this.structureType : StructureType.TENT;
    }

    public @Nullable Identifier getCustomTemplateId() {
        return this.customTemplateId;
    }

    public @Nullable String getCustomStructureName() {
        return this.customDisplayName;
    }

    public boolean isCustom() {
        return this.customTemplateId != null;
    }

    public String getDisplayName() {
        if (this.customDisplayName != null) return this.customDisplayName;
        return this.structureType != null ? this.structureType.getDisplayName() : Component.translatable("newcolleaguemod.structure.tribal_default").getString();
    }

    public Component getDisplayNameComponent() {
        if (this.customDisplayName != null) return Component.literal(this.customDisplayName);
        return this.structureType != null ? this.structureType.getDisplayNameComponent() : Component.translatable("newcolleaguemod.structure.tribal_default");
    }

    public BlockPos getOrigin() {
        return this.origin;
    }

    public int getTargetY() {
        return this.targetY;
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

    public BlockPos getCenter() {
        return this.origin.offset(this.width / 2, 1, this.length / 2);
    }

    public boolean isInsideOrNear(BlockPos pos, int padding) {
        int minX = this.origin.getX() - padding;
        int maxX = this.origin.getX() + this.width + padding;
        int minZ = this.origin.getZ() - padding;
        int maxZ = this.origin.getZ() + this.length + padding;
        int minY = this.origin.getY() - 1;
        int maxY = this.origin.getY() + this.height + padding;
        return pos.getX() >= minX && pos.getX() <= maxX
                && pos.getZ() >= minZ && pos.getZ() <= maxZ
                && pos.getY() >= minY && pos.getY() <= maxY;
    }

    public boolean isTerraformed() {
        return this.terraformed;
    }

    public void setTerraformed(boolean terraformed) {
        this.terraformed = terraformed;
    }

    public boolean isCompleted() {
        return this.buildIndex >= this.entries.size();
    }

    public int getBuildIndex() {
        return this.buildIndex;
    }

    public int getTotalBlocks() {
        return this.entries.size();
    }

    public BlueprintEntry getCurrentEntry() {
        if (this.isCompleted()) return null;
        return this.entries.get(this.buildIndex);
    }

    public void advanceBuild() {
        if (!this.isCompleted()) {
            this.buildIndex++;
        }
    }

    public BlockPos getWorldPosForEntry(BlueprintEntry entry) {
        if (entry == null) return null;
        return this.origin.offset(entry.relX(), entry.relY(), entry.relZ());
    }

    public static final int MAX_UNDERFILL_DEPTH = 10;

    /**
     * Busca la siguiente posición dentro del área de la estructura que requiere aplanado o relleno.
     * Retorna null si toda el área ya está perfectamente nivelada y con cimentación completa.
     */
    public BlockPos findNextTerraformTarget(Level level) {
        if (this.terraformed) return null;

        int w = this.width;
        int l = this.length;

        // 1. Prioridad: Despeje y Tala Previa de árboles naturales, follaje y montículos sobre el nivel objetivo Y
        // Se escanea hasta targetY + 16 hacia abajo para talar copas completas de árboles altos sin dejar hojas flotantes
        for (int y = this.targetY + 16; y > this.targetY; y--) {
            for (int x = 0; x < w; x++) {
                for (int z = 0; z < l; z++) {
                    BlockPos pos = new BlockPos(this.origin.getX() + x, y, this.origin.getZ() + z);
                    BlockState state = level.getBlockState(pos);
                    if (isClearableNaturalBlock(state)) {
                        return pos; // Requiere tala o excavación de despeje
                    }
                }
            }
        }

        // 1.B. Prioridad: Despejar tocones de árboles, troncos caídos y maleza densa a nivel de suelo (targetY)
        for (int x = 0; x < w; x++) {
            for (int z = 0; z < l; z++) {
                BlockPos pos = new BlockPos(this.origin.getX() + x, this.targetY, this.origin.getZ() + z);
                BlockState state = level.getBlockState(pos);
                if (isGroundObstacleVegetationOrStump(state)) {
                    return pos; // Requiere talar tocón o retirar maleza a ras de suelo
                }
            }
        }

        // 2. Prioridad: Cimentación Inteligente (Auto-Underfill) de abajo hacia arriba
        // Rellena cualquier depresión o vacío bajo la base de la estructura (desde targetY - MAX_UNDERFILL_DEPTH hasta targetY - 1)
        // Se construye capa por capa ascendente garantizando que cada bloque colocado se apoye sobre suelo firme
        for (int y = this.targetY - MAX_UNDERFILL_DEPTH; y < this.targetY; y++) {
            for (int x = 0; x < w; x++) {
                for (int z = 0; z < l; z++) {
                    BlockPos pos = new BlockPos(this.origin.getX() + x, y, this.origin.getZ() + z);
                    BlockState state = level.getBlockState(pos);
                    if (isHoleNeedingFill(state)) {
                        // Construcción de abajo hacia arriba: colocar si la cota inferior ya tiene base sólida
                        BlockPos belowPos = pos.below();
                        BlockState belowState = level.getBlockState(belowPos);
                        if (isSolidLoadBearing(belowState)) {
                            return pos;
                        }
                    }
                }
            }
        }

        // 3. Prioridad: Rellenar huecos y desniveles en la cota de suelo targetY
        for (int x = 0; x < w; x++) {
            for (int z = 0; z < l; z++) {
                BlockPos pos = new BlockPos(this.origin.getX() + x, this.targetY, this.origin.getZ() + z);
                BlockState state = level.getBlockState(pos);
                if (isHoleNeedingFill(state)) {
                    return pos; // Requiere colocar base de suelo
                }
            }
        }

        // El terreno está 100% plano, asentado y listo para construir
        this.terraformed = true;
        return null;
    }

    /**
     * Determina el bloque óptimo de cimentación para una posición de relleno o cimiento,
     * adaptándose orgánicamente a la variante tribal, al bioma y al rol arquitectónico
     * (pilares de troncos, muros perimetrales de contención o relleno interior compacto).
     */
    public BlockState getUnderfillBlockState(BlockPos pos, Level level) {
        int y = pos.getY();
        int relX = pos.getX() - this.origin.getX();
        int relZ = pos.getZ() - this.origin.getZ();

        // Si está a nivel de suelo (targetY) o superior: tierra fértil de base
        if (y >= this.targetY) {
            return Blocks.DIRT.defaultBlockState();
        }

        // 1. Detección de columna de soporte estructural (Pilares / Postes / Esquinas de troncos)
        if (this.entries != null) {
            for (BlueprintEntry entry : this.entries) {
                if (entry.relX() == relX && entry.relZ() == relZ && entry.relY() <= 2) {
                    BlockState bs = entry.state();
                    if (bs.is(BlockTags.LOGS)) {
                        return bs; // Continúa el pilar de madera hacia abajo como pilote estructural
                    }
                }
            }
        }

        // 2. Muro perimetral de cimentación (Retaining Wall exterior visible en desniveles y laderas)
        boolean isPerimeter = (relX == 0 || relX == this.width - 1 || relZ == 0 || relZ == this.length - 1);
        if (isPerimeter) {
            KoboldTribeVariant var = getVariant();
            int seed = Math.abs(pos.getX() * 31 + pos.getZ() * 17 + pos.getY());
            return switch (var) {
                case SABANA -> (y == this.targetY - 1)
                        ? Blocks.CUT_SANDSTONE.defaultBlockState()
                        : Blocks.SANDSTONE.defaultBlockState();
                case CEREZOS -> Blocks.MUD_BRICKS.defaultBlockState();
                case ABEDUL -> ((seed % 4 == 0)
                        ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState()
                        : Blocks.STONE_BRICKS.defaultBlockState());
                case TAIGA -> ((seed % 5 == 0)
                        ? Blocks.MOSSY_COBBLESTONE.defaultBlockState()
                        : Blocks.COBBLESTONE.defaultBlockState());
                default -> ((seed % 6 == 0)
                        ? Blocks.MOSSY_COBBLESTONE.defaultBlockState()
                        : Blocks.COBBLESTONE.defaultBlockState());
            };
        }

        // 3. Relleno interior subterráneo bajo el suelo de la casa
        // En los 2 bloques superiores bajo el suelo: tierra firme; a mayor profundidad: adoquín de soporte
        if (y >= this.targetY - 2) {
            return Blocks.DIRT.defaultBlockState();
        }
        return Blocks.COBBLESTONE.defaultBlockState();
    }

    /**
     * Busca la coordenada Y del suelo sólido natural en una columna (worldX, worldZ)
     * escaneando hacia abajo hasta maxDepth bloques. Retorna Integer.MIN_VALUE si no hay suelo firme.
     */
    public static int findGroundY(Level level, int worldX, int worldZ, int startY, int maxDepth) {
        if (level == null) return Integer.MIN_VALUE;
        for (int y = startY; y >= startY - maxDepth; y--) {
            BlockPos p = new BlockPos(worldX, y, worldZ);
            BlockState s = level.getBlockState(p);
            if (isSolidLoadBearing(s)) {
                return y;
            }
        }
        return Integer.MIN_VALUE;
    }

    /**
     * Determina si un bloque sobre el suelo debe ser removido (montículos de tierra, césped, piedra, hojas, árboles, flores, etc.)
     * Utiliza tags estándar de Minecraft para soportar cualquier bioma (acacias, cerezos, manglares, etc.).
     * Nunca destruye bloques de jugadores, contenedores o lecho de roca.
     */
    public static boolean isClearableNaturalBlock(BlockState state) {
        if (state.isAir()) return false;
        if (state.is(Blocks.BEDROCK) || state.is(Blocks.OBSIDIAN)) return false;
        if (state.hasBlockEntity()) return false; // Proteger cofres y entidades de bloques
        if (state.getBlock() instanceof BedBlock) return false;

        return state.is(BlockTags.LEAVES)
                || state.is(BlockTags.LOGS)
                || state.is(BlockTags.FLOWERS)
                || state.is(BlockTags.DIRT)
                || state.is(BlockTags.BASE_STONE_OVERWORLD)
                || state.is(BlockTags.SAND)
                || state.is(BlockTags.SNOW)
                || state.is(Blocks.GRAVEL)
                || state.is(Blocks.SANDSTONE)
                || state.is(Blocks.RED_SANDSTONE)
                || state.is(Blocks.SHORT_GRASS)
                || state.is(Blocks.TALL_GRASS)
                || state.is(Blocks.FERN)
                || state.is(Blocks.LARGE_FERN)
                || state.is(Blocks.BAMBOO)
                || state.is(Blocks.SUGAR_CANE)
                || state.is(Blocks.CACTUS)
                || state.is(Blocks.VINE)
                || state.is(Blocks.HANGING_ROOTS);
    }

    /**
     * Determina si un bloque a nivel de suelo targetY es una obstrucción de vegetación (tocón de árbol,
     * ramas caídas, flores, bambú, hierba alta) que debe ser despejada antes de nivelar y colocar el suelo.
     */
    public static boolean isGroundObstacleVegetationOrStump(BlockState state) {
        if (state == null || state.isAir()) return false;
        if (state.hasBlockEntity()) return false;
        if (state.getBlock() instanceof BedBlock) return false;
        return state.is(BlockTags.LOGS)
                || state.is(BlockTags.LEAVES)
                || state.is(BlockTags.FLOWERS)
                || state.is(Blocks.SHORT_GRASS)
                || state.is(Blocks.TALL_GRASS)
                || state.is(Blocks.FERN)
                || state.is(Blocks.LARGE_FERN)
                || state.is(Blocks.BAMBOO)
                || state.is(Blocks.SUGAR_CANE)
                || state.is(Blocks.CACTUS)
                || state.is(Blocks.DEAD_BUSH)
                || state.is(Blocks.VINE)
                || state.is(Blocks.HANGING_ROOTS);
    }

    /**
     * Determina si una posición a nivel o bajo el suelo es un hueco, vacío o líquido que debe rellenarse.
     */
    public static boolean isHoleNeedingFill(BlockState state) {
        if (state == null) return true;
        return state.isAir() || state.is(Blocks.WATER) || state.is(Blocks.LAVA)
                || state.is(Blocks.SHORT_GRASS) || state.is(Blocks.TALL_GRASS) || state.is(Blocks.FERN)
                || state.is(Blocks.LARGE_FERN) || state.is(Blocks.DEAD_BUSH)
                || state.is(Blocks.SEAGRASS) || state.is(Blocks.TALL_SEAGRASS) || state.is(Blocks.KELP)
                || state.is(Blocks.KELP_PLANT)
                || state.is(BlockTags.FLOWERS) || state.is(BlockTags.LEAVES) || state.is(BlockTags.REPLACEABLE);
    }

    /**
     * Determina si un bloque es un terreno firme capaz de soportar carga y cimientos estructurales.
     */
    public static boolean isSolidLoadBearing(BlockState state) {
        if (state == null || state.isAir()) return false;
        if (isHoleNeedingFill(state)) return false;
        return state.isSolid();
    }
}
