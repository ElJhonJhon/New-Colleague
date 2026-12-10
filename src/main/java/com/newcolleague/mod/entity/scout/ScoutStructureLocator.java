package com.newcolleague.mod.entity.scout;

import com.mojang.datafixers.util.Pair;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.Optional;

/**
 * Localizador de estructuras para expediciones de Exploradora.
 * Evita repetir ubicaciones ya mapeadas y soporta detección de Ghast Seco en fósiles del Nether.
 */
public final class ScoutStructureLocator {

    private static final int DUPLICATE_THRESHOLD_SQ = 48 * 48;

    private ScoutStructureLocator() {}

    public record LocateResult(BlockPos pos, boolean hasDriedGhast) {}

    public static @Nullable LocateResult locateTarget(
            ServerLevel level,
            ScoutExpeditionTarget target,
            BlockPos originPos,
            Collection<BlockPos> alreadyMapped
    ) {
        HolderSet<Structure> holderSet = resolveHolderSet(level, target);
        if (holderSet == null) {
            return null;
        }

        ChunkGenerator generator = level.getChunkSource().getGenerator();
        int radius = target.searchRadiusChunks();

        // 1. Intento directo saltando estructuras conocidas si aplica
        Pair<BlockPos, Holder<Structure>> direct = generator.findNearestMapStructure(level, holderSet, originPos, radius, true);
        if (direct == null || direct.getFirst() == null) {
            // Reintentar con skipKnownStructures = false por si la única estructura en rango ya estaba generada
            direct = generator.findNearestMapStructure(level, holderSet, originPos, radius, false);
        }
        if (direct == null || direct.getFirst() == null) {
            return null;
        }

        BlockPos chosenPos = direct.getFirst();

        // 2. Si ya se había entregado un mapa de esa misma estructura, probar desplazamientos cardinales para encontrar otra
        if (isTooCloseToMapped(chosenPos, alreadyMapped)) {
            int offset = Math.max(800, radius * 6);
            int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, -1}};
            for (int[] dir : dirs) {
                BlockPos probeOrigin = originPos.offset(dir[0] * offset, 0, dir[1] * offset);
                Pair<BlockPos, Holder<Structure>> alt = generator.findNearestMapStructure(level, holderSet, probeOrigin, radius, true);
                if (alt != null && alt.getFirst() != null && !isTooCloseToMapped(alt.getFirst(), alreadyMapped)) {
                    chosenPos = alt.getFirst();
                    break;
                }
            }
        }

        return new LocateResult(chosenPos, false);
    }

    /**
     * Inspecciona si un Fósil del Nether candidato contiene un bloque de Ghast Seco (Blocks.DRIED_GHAST).
     */
    public static boolean checkFossilHasDriedGhast(ServerLevel netherLevel, BlockPos fossilPos) {
        HolderLookup.RegistryLookup<Structure> structLookup = netherLevel.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        Optional<Holder.Reference<Structure>> fossilHolder = structLookup.get(net.minecraft.world.level.levelgen.structure.BuiltinStructures.NETHER_FOSSIL);
        if (fossilHolder.isEmpty()) {
            return false;
        }

        // Asegurar generación del chunk del fósil para verificar bloques dentro de su BoundingBox
        netherLevel.getChunk(fossilPos);
        StructureStart start = netherLevel.structureManager().getStructureAt(fossilPos, fossilHolder.get().value());
        BoundingBox box = start.isValid()
                ? start.getBoundingBox()
                : new BoundingBox(fossilPos.getX() - 10, Math.max(netherLevel.getMinY(), fossilPos.getY() - 6), fossilPos.getZ() - 10,
                fossilPos.getX() + 10, Math.min(netherLevel.getMaxY(), fossilPos.getY() + 14), fossilPos.getZ() + 10);

        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();
        int minY = Math.max(netherLevel.getMinY(), box.minY() - 2);
        int maxY = Math.min(netherLevel.getMaxY() - 1, box.maxY() + 2);
        for (int x = box.minX() - 2; x <= box.maxX() + 2; x++) {
            for (int z = box.minZ() - 2; z <= box.maxZ() + 2; z++) {
                for (int y = minY; y <= maxY; y++) {
                    mpos.set(x, y, z);
                    if (netherLevel.getBlockState(mpos).is(Blocks.DRIED_GHAST)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * Busca un fósil del Nether alternativo desplazándose desde un índice de sondeo (0..4).
     */
    public static @Nullable BlockPos findAlternativeNetherFossil(
            ServerLevel netherLevel,
            BlockPos originPos,
            int probeIndex,
            Collection<BlockPos> excludePositions
    ) {
        HolderSet<Structure> holderSet = resolveHolderSet(netherLevel, ScoutExpeditionTarget.NETHER_FOSSIL);
        if (holderSet == null) {
            return null;
        }
        int[][] probes = {{450, 0}, {-450, 0}, {0, 450}, {0, -450}, {650, 650}};
        if (probeIndex < 0 || probeIndex >= probes.length) {
            return null;
        }
        BlockPos probeOrigin = originPos.offset(probes[probeIndex][0], 0, probes[probeIndex][1]);
        Pair<BlockPos, Holder<Structure>> res = netherLevel.getChunkSource().getGenerator()
                .findNearestMapStructure(netherLevel, holderSet, probeOrigin, 120, false);
        if (res != null && res.getFirst() != null && !isTooCloseToMapped(res.getFirst(), excludePositions)) {
            return res.getFirst();
        }
        return null;
    }

    public static @Nullable HolderSet<Structure> resolveHolderSet(ServerLevel level, ScoutExpeditionTarget target) {
        HolderLookup.RegistryLookup<Structure> structLookup = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        if (target.structureTag() != null) {
            Optional<HolderSet.Named<Structure>> named = structLookup.get(target.structureTag());
            return named.orElse(null);
        }
        if (target.structureKey() != null) {
            Optional<Holder.Reference<Structure>> ref = structLookup.get(target.structureKey());
            return ref.map(HolderSet::direct).orElse(null);
        }
        return null;
    }

    private static boolean isTooCloseToMapped(BlockPos candidate, Collection<BlockPos> mapped) {
        for (BlockPos existing : mapped) {
            long dx = (long) candidate.getX() - existing.getX();
            long dz = (long) candidate.getZ() - existing.getZ();
            if (dx * dx + dz * dz <= DUPLICATE_THRESHOLD_SQ) {
                return true;
            }
        }
        return false;
    }
}
