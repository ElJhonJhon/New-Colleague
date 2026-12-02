package com.newcolleague.mod.village;

import com.newcolleague.mod.NewColleagueMod;
import com.newcolleague.mod.entity.ModEntities;
import com.newcolleague.mod.entity.boss.SpikeBeastEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Puebla de manera natural y determinista a la bestia "Spike" en su cueva.
 * Localiza la estructura spike_cave y genera exactamente a Spike sobre su bloque jigsaw de referencia.
 */
@EventBusSubscriber(modid = NewColleagueMod.MODID)
public class SpikeCavePopulator {

    private static final TagKey<Structure> SPIKE_CAVES_TAG =
            TagKey.create(Registries.STRUCTURE, Identifier.fromNamespaceAndPath("newcolleaguemod", "spike_caves"));

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel serverLevel)) return;
        LevelChunk chunk = event.getChunk();

        List<StructureStart> starts = findSpikeCaveStarts(serverLevel, chunk);
        if (starts.isEmpty()) return;

        SpikeCaveDataTracker tracker = SpikeCaveDataTracker.get();
        tracker.ensureLoaded(serverLevel);
        boolean spawnedAny = false;

        for (StructureStart start : starts) {
            if (!start.isValid()) continue;

            BoundingBox startBox = start.getBoundingBox();

            // Localizar el spawn exacto de Spike sobre el jigsaw de la cueva
            BlockPos spawnPos = findSpikeSpawnPosInCave(serverLevel, start);
            if (spawnPos == null) continue;

            // Identificador único y determinista basado en la posición de spawn de Spike
            String caveId = "cave_" + spawnPos.getX() + "_" + spawnPos.getY() + "_" + spawnPos.getZ();
            if (tracker.isCavePopulated(caveId)) continue;

            // Regla estricta: ÚNICAMENTE el chunk que contiene la posición de spawn de Spike puede generarlo.
            // Los demás chunks adyacentes de la cueva se ignoran para evitar duplicaciones.
            ChunkPos spawnChunk = new ChunkPos(
                    net.minecraft.core.SectionPos.blockToSectionCoord(spawnPos.getX()),
                    net.minecraft.core.SectionPos.blockToSectionCoord(spawnPos.getZ())
            );
            if (!chunk.getPos().equals(spawnChunk)) {
                continue;
            }

            // Verificar si ya existe un Spike vivo en el área de la cueva
            AABB searchBox = AABB.of(startBox).inflate(48.0D);
            List<SpikeBeastEntity> existing = serverLevel.getEntitiesOfClass(
                    SpikeBeastEntity.class, searchBox, s -> s.isAlive());
            if (!existing.isEmpty()) {
                tracker.markCavePopulated(caveId, existing.get(0).blockPosition());
                continue;
            }

            spawnSpike(serverLevel, spawnPos, caveId, tracker);
            spawnedAny = true;
        }

        if (spawnedAny) {
            tracker.save(serverLevel);
        }
    }

    private static void spawnSpike(ServerLevel serverLevel, BlockPos spawnPos, String caveId, SpikeCaveDataTracker tracker) {
        SpikeBeastEntity spike = new SpikeBeastEntity(ModEntities.SPIKE_BEAST.get(), serverLevel);
        spike.setPos(spawnPos.getX() + 0.5D, spawnPos.getY(), spawnPos.getZ() + 0.5D);
        spike.setHomePos(spawnPos);
        spike.setPersistenceRequired(); // Nunca despawnea por distancia

        spike.finalizeSpawn(serverLevel, serverLevel.getCurrentDifficultyAt(spawnPos),
                EntitySpawnReason.STRUCTURE, null);

        serverLevel.addFreshEntity(spike);
        tracker.markCavePopulated(caveId, spawnPos);
    }

    /**
     * Localiza la posición exacta donde debe spawnear Spike en la cueva:
     * 1. Busca en la plantilla de la estructura el bloque Jigsaw de referencia (ej. con nombre "newcolleaguemod:spike_spawn").
     * 2. Transforma sus coordenadas locales según la rotación y posición de la pieza en el mundo.
     * 3. Establece la posición justo ENCIMA del bloque jigsaw (pos.above()), en el aire abierto de la cueva.
     * 4. Valida y ajusta para que Spike nunca quede dentro de bloques sólidos ni sufra asfixia.
     */
    private static BlockPos findSpikeSpawnPosInCave(ServerLevel serverLevel, StructureStart start) {
        BoundingBox startBox = start.getBoundingBox();

        for (StructurePiece piece : start.getPieces()) {
            if (!(piece instanceof PoolElementStructurePiece poolPiece)) continue;
            if (!(poolPiece.getElement() instanceof SinglePoolElement single)) continue;

            Identifier templateLoc = single.getTemplateLocation();
            if (templateLoc != null && !templateLoc.getPath().contains("spike_cave")) continue;

            BlockPos piecePos = poolPiece.getPosition();
            Rotation rot = poolPiece.getRotation();
            StructureTemplateManager tm = serverLevel.getServer().getStructureTemplateManager();

            Identifier loc = templateLoc != null ? templateLoc : Identifier.fromNamespaceAndPath("newcolleaguemod", "jefes/spike/spike_cave");
            Optional<StructureTemplate> templateOpt = tm.get(loc);

            BlockPos targetPos = null;

            if (templateOpt.isPresent()) {
                StructureTemplate template = templateOpt.get();
                StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(rot).setMirror(Mirror.NONE);

                // 1. Prioridad: Buscar la superficie de "Moss Carpet" (alfombra de musgo) agregada como lecho/spawn de Spike
                List<StructureTemplate.StructureBlockInfo> mossBlocks = template.filterBlocks(piecePos, settings, Blocks.MOSS_CARPET);
                if (!mossBlocks.isEmpty()) {
                    double sumX = 0, sumY = 0, sumZ = 0;
                    for (StructureTemplate.StructureBlockInfo info : mossBlocks) {
                        sumX += info.pos().getX();
                        sumY += info.pos().getY();
                        sumZ += info.pos().getZ();
                    }
                    double avgX = sumX / mossBlocks.size();
                    double avgY = sumY / mossBlocks.size();
                    double avgZ = sumZ / mossBlocks.size();

                    StructureTemplate.StructureBlockInfo bestMoss = mossBlocks.get(0);
                    double bestDistSq = Double.MAX_VALUE;
                    for (StructureTemplate.StructureBlockInfo info : mossBlocks) {
                        double dx = info.pos().getX() - avgX;
                        double dy = info.pos().getY() - avgY;
                        double dz = info.pos().getZ() - avgZ;
                        double dSq = dx * dx + dy * dy + dz * dz;
                        if (dSq < bestDistSq) {
                            bestDistSq = dSq;
                            bestMoss = info;
                        }
                    }
                    targetPos = bestMoss.pos();
                }

                // 2. Fallback: Buscar bloque Jigsaw de referencia si existiera
                if (targetPos == null) {
                    List<StructureTemplate.StructureBlockInfo> jigsawBlocks = template.filterBlocks(piecePos, settings, Blocks.JIGSAW);
                    for (StructureTemplate.StructureBlockInfo info : jigsawBlocks) {
                        if (info.nbt() != null) {
                            String name = info.nbt().getStringOr("name", "");
                            if (name.contains("spike")) {
                                targetPos = info.pos().above();
                                break;
                            }
                        }
                    }
                    if (targetPos == null && !jigsawBlocks.isEmpty()) {
                        targetPos = jigsawBlocks.get(0).pos().above();
                    }
                }
            }

            // Fallback a las coordenadas locales (16, 6, 16) donde se ubica el centro de la alfombra de musgo en spike_cave.nbt
            if (targetPos == null) {
                targetPos = StructureTemplate.transform(
                        new BlockPos(16, 6, 16),
                        Mirror.NONE,
                        rot,
                        BlockPos.ZERO
                ).offset(piecePos);
            }

            return ensureSafeSpawnPos(serverLevel, targetPos);
        }

        // Fallback si no se encontró la pieza: centro de la cueva buscando suelo seguro
        int midX = startBox.minX() + (startBox.getXSpan() / 2);
        int midZ = startBox.minZ() + (startBox.getZSpan() / 2);
        BlockPos fallback = new BlockPos(midX, startBox.minY() + 6, midZ);
        for (int y = startBox.maxY(); y >= startBox.minY(); y--) {
            BlockPos test = new BlockPos(midX, y, midZ);
            if (NewColleagueMod.blocksMotion(serverLevel.getBlockState(test))) {
                fallback = test.above();
                break;
            }
        }
        return ensureSafeSpawnPos(serverLevel, fallback);
    }

    /**
     * Valida que la posición de spawn esté libre de asfixia (considerando los 3.4 bloques de altura de Spike)
     * y con suelo sólido bajo sus pies.
     */
    private static BlockPos ensureSafeSpawnPos(ServerLevel level, BlockPos pos) {
        BlockPos current = pos;

        // Subir si el bloque o el cuerpo de Spike colisionan con bloques que provocan asfixia
        int attempts = 0;
        while (current.getY() < level.getMaxY() && attempts < 20) {
            boolean suffocating = level.getBlockState(current).isSuffocating(level, current)
                    || level.getBlockState(current.above()).isSuffocating(level, current.above())
                    || level.getBlockState(current.above(2)).isSuffocating(level, current.above(2));

            if (suffocating) {
                current = current.above();
                attempts++;
            } else {
                break;
            }
        }

        // Si quedó en el aire (sin bloque sólido o alfombra de musgo bajo sus pies),
        // bajar hasta apoyarse sobre el suelo
        attempts = 0;
        while (current.getY() > level.getMinY()
                && !NewColleagueMod.blocksMotion(level.getBlockState(current.below()))
                && !level.getBlockState(current).is(Blocks.MOSS_CARPET)
                && !level.getBlockState(current.below()).is(Blocks.MOSS_CARPET)
                && attempts < 20) {
            current = current.below();
            attempts++;
        }

        return current;
    }

    private static List<StructureStart> findSpikeCaveStarts(ServerLevel serverLevel, LevelChunk chunk) {
        List<StructureStart> starts = new ArrayList<>();

        for (StructureStart s : serverLevel.structureManager().startsForStructure(chunk.getPos().x(), chunk.getPos().z(), struct -> isSpikeCave(struct, serverLevel))) {
            if (s != null && s.isValid() && !starts.contains(s)) {
                starts.add(s);
            }
        }

        for (StructureStart s : chunk.getAllStarts().values()) {
            if (s != null && s.isValid() && isSpikeCave(s.getStructure(), serverLevel) && !starts.contains(s)) {
                starts.add(s);
            }
        }

        if (starts.isEmpty()) {
            StructureStart atCenter = serverLevel.structureManager().getStructureWithPieceAt(chunk.getPos().getMiddleBlockPosition(64), SPIKE_CAVES_TAG);
            if (atCenter != null && atCenter.isValid() && !starts.contains(atCenter)) {
                starts.add(atCenter);
            }
        }

        return starts;
    }

    private static boolean isSpikeCave(Structure structure, ServerLevel serverLevel) {
        if (structure == null) return false;
        Optional<HolderSet.Named<Structure>> tagHolders = serverLevel.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(SPIKE_CAVES_TAG);
        if (tagHolders.isPresent()) {
            for (Holder<Structure> holder : tagHolders.get()) {
                if (holder.value() == structure) {
                    return true;
                }
            }
        }
        Identifier id = serverLevel.registryAccess().lookupOrThrow(Registries.STRUCTURE).getKey(structure);
        return id != null && id.getNamespace().equals("newcolleaguemod") && id.getPath().contains("spike_cave");
    }
}
