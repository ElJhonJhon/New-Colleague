package com.newcolleague.mod.village;

import com.newcolleague.mod.NewColleagueMod;
import com.newcolleague.mod.entity.AbstractTribalEntity;
import com.newcolleague.mod.entity.KoboldGirlEntity;
import com.newcolleague.mod.entity.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Genera y puebla de forma natural y determinista a las Kobold Girls en las aldeas Kobold.
 * Por cada cama generada en una aldea Kobold, spawnea una Kobold asignada a dicha cama:
 * - En "peque_watchtower": 2 camas -> 1 Guardiana y 1 Vigilante.
 * - En "kobold_tent": 1 cama -> La Reina (primera tienda), la Hechicera (segunda tienda) y las demás profesiones de la tribu.
 */
@EventBusSubscriber(modid = NewColleagueMod.MODID)
public class KoboldVillagePopulator {

    private static final TagKey<Structure> KOBOLD_VILLAGES_TAG =
            TagKey.create(Registries.STRUCTURE, Identifier.fromNamespaceAndPath("newcolleaguemod", "kobold_villages"));

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel serverLevel)) return;
        LevelChunk chunk = event.getChunk();

        List<StructureStart> starts = findKoboldVillageStarts(serverLevel, chunk);
        if (starts.isEmpty()) return;

        KoboldVillageDataTracker tracker = KoboldVillageDataTracker.get();
        tracker.ensureLoaded(serverLevel);
        boolean spawnedAny = false;

        for (StructureStart start : starts) {
            if (!start.isValid()) continue;

            String villageId = start.getChunkPos().x() + "_" + start.getChunkPos().z();
            KoboldVillageDataTracker.VillageData villageData = tracker.getOrCreateVillage(villageId, start, serverLevel);

            for (StructurePiece piece : start.getPieces()) {
                BoundingBox box = piece.getBoundingBox();
                if (!box.intersects(chunk.getPos().getMinBlockX(), chunk.getPos().getMinBlockZ(),
                        chunk.getPos().getMaxBlockX(), chunk.getPos().getMaxBlockZ())) {
                    continue;
                }

                if (!(piece instanceof PoolElementStructurePiece poolPiece)) continue;
                if (!(poolPiece.getElement() instanceof SinglePoolElement single)) continue;

                Identifier templateLoc = single.getTemplateLocation();
                if (templateLoc == null) continue;

                boolean isWatchtower = templateLoc.getPath().contains("peque_watchtower");
                boolean isTent = templateLoc.getPath().contains("kobold_tent");
                if (!isWatchtower && !isTent) continue;

                // Identificador único de esta pieza para alternar roles en torres
                String pieceKey = box.minX() + "_" + box.minY() + "_" + box.minZ();

                // Buscar las cabeceras de cama dentro de esta pieza y en este chunk
                List<BlockPos> beds = findBedHeadsInChunkAndPiece(chunk, box);

                for (BlockPos bedHeadPos : beds) {
                    if (villageData.isBedPopulated(bedHeadPos)) continue;
                    if (isBedOccupied(serverLevel, bedHeadPos, chunk, villageData)) {
                        villageData.markBedPopulated(bedHeadPos);
                        continue;
                    }

                    BlockState bedState = chunk.getBlockState(bedHeadPos);

                    if (isWatchtower) {
                        int index = villageData.getAndIncrementWatchtowerBedCount(pieceKey);
                        AbstractTribalEntity.KoboldProfession prof = (index % 2 == 0)
                                ? AbstractTribalEntity.KoboldProfession.GUARD
                                : AbstractTribalEntity.KoboldProfession.VIGILANT;

                        spawnInhabitant(serverLevel, bedHeadPos, bedState, villageData, prof, false,
                                AbstractTribalEntity.CommandStance.GUARD);
                        spawnedAny = true;
                    } else {
                        // Es una kobold_tent
                        if (!villageData.hasQueen) {
                            villageData.hasQueen = true;
                            spawnInhabitant(serverLevel, bedHeadPos, bedState, villageData,
                                    AbstractTribalEntity.KoboldProfession.NONE, true,
                                    AbstractTribalEntity.CommandStance.WORK);
                            spawnedAny = true;
                        } else if (!villageData.hasSorceress) {
                            villageData.hasSorceress = true;
                            spawnInhabitant(serverLevel, bedHeadPos, bedState, villageData,
                                    AbstractTribalEntity.KoboldProfession.SORCERESS, false,
                                    AbstractTribalEntity.CommandStance.WORK);
                            spawnedAny = true;
                        } else {
                            AbstractTribalEntity.KoboldProfession prof = villageData.getNextWorkerProfession();
                            spawnInhabitant(serverLevel, bedHeadPos, bedState, villageData, prof, false,
                                    AbstractTribalEntity.CommandStance.WORK);
                            spawnedAny = true;
                        }
                    }
                }
            }
        }

        if (spawnedAny) {
            tracker.save(serverLevel);
        }
    }

    private static void spawnInhabitant(ServerLevel serverLevel, BlockPos bedHeadPos, BlockState bedState,
                                        KoboldVillageDataTracker.VillageData villageData,
                                        AbstractTribalEntity.KoboldProfession profession,
                                        boolean isQueen, AbstractTribalEntity.CommandStance stance) {
        KoboldGirlEntity kobold = new KoboldGirlEntity(ModEntities.KOBOLD_GIRL.get(), serverLevel);

        kobold.setPos(bedHeadPos.getX() + 0.5D, bedHeadPos.getY() + 0.5625D, bedHeadPos.getZ() + 0.5D);

        Direction facing = (bedState.getBlock() instanceof BedBlock)
                ? bedState.getValue(BedBlock.FACING)
                : Direction.NORTH;
        kobold.setYRot(facing.toYRot());
        kobold.setYHeadRot(facing.toYRot());

        kobold.setQueen(isQueen);
        kobold.setTribeName(villageData.tribeName);
        kobold.setTribeVariant(villageData.tribeVariant);
        kobold.setProfession(profession);
        kobold.setCommandStance(stance);
        if (stance == AbstractTribalEntity.CommandStance.GUARD) {
            kobold.setGuardPosition(bedHeadPos);
        }
        kobold.setAssignedBed(bedHeadPos);
        kobold.setHomeTo(bedHeadPos, isQueen ? 60 : 40);

        kobold.finalizeSpawn(serverLevel, serverLevel.getCurrentDifficultyAt(bedHeadPos),
                EntitySpawnReason.STRUCTURE,
                new AbstractTribalEntity.KoboldGroupData(isQueen, villageData.tribeName, villageData.tribeVariant));
        kobold.initProfessionEquipment();

        serverLevel.addFreshEntity(kobold);
        villageData.markBedPopulated(bedHeadPos);

        net.minecraft.world.level.block.entity.BlockEntity be = serverLevel.getBlockEntity(bedHeadPos);
        if (be != null) {
            be.getPersistentData().putBoolean("KoboldPopulated", true);
            be.getPersistentData().putString("VillageId", villageData.id);
            be.getPersistentData().putString("TribeName", villageData.tribeName);
            be.setChanged();
        }
    }

    private static List<BlockPos> findBedHeadsInChunkAndPiece(LevelChunk chunk, BoundingBox box) {
        int minX = Math.max(box.minX(), chunk.getPos().getMinBlockX());
        int maxX = Math.min(box.maxX(), chunk.getPos().getMaxBlockX());
        int minZ = Math.max(box.minZ(), chunk.getPos().getMinBlockZ());
        int maxZ = Math.min(box.maxZ(), chunk.getPos().getMaxBlockZ());
        int minY = box.minY();
        int maxY = box.maxY();

        List<BlockPos> beds = new ArrayList<>();
        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();

        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int y = minY; y <= maxY; y++) {
                    mpos.set(x, y, z);
                    BlockState state = chunk.getBlockState(mpos);
                    if (state.getBlock() instanceof BedBlock && state.getValue(BedBlock.PART) == BedPart.HEAD) {
                        beds.add(mpos.immutable());
                    }
                }
            }
        }
        return beds;
    }

    private static boolean isBedOccupied(ServerLevel level, BlockPos bedHeadPos, LevelChunk chunk,
                                         KoboldVillageDataTracker.VillageData villageData) {
        if (villageData != null && villageData.isBedPopulated(bedHeadPos)) {
            return true;
        }
        net.minecraft.world.level.block.entity.BlockEntity be = chunk.getBlockEntity(bedHeadPos);
        if (be != null && be.getPersistentData().getBooleanOr("KoboldPopulated", false)) {
            if (villageData != null) {
                villageData.markBedPopulated(bedHeadPos);
            }
            return true;
        }
        if (AbstractTribalEntity.isBedGloballyClaimed(bedHeadPos)) {
            if (villageData != null) {
                villageData.markBedPopulated(bedHeadPos);
            }
            return true;
        }
        List<AbstractTribalEntity> nearby = level.getEntitiesOfClass(
                AbstractTribalEntity.class,
                new AABB(bedHeadPos).inflate(32.0D, 8.0D, 32.0D),
                k -> k.isAlive() && k.hasAssignedBed() && bedHeadPos.equals(k.getAssignedBedPos())
        );
        if (!nearby.isEmpty()) {
            if (villageData != null) {
                villageData.markBedPopulated(bedHeadPos);
            }
            if (be != null) {
                be.getPersistentData().putBoolean("KoboldPopulated", true);
                be.setChanged();
            }
            return true;
        }
        return false;
    }

    private static List<StructureStart> findKoboldVillageStarts(ServerLevel serverLevel, LevelChunk chunk) {
        List<StructureStart> starts = new ArrayList<>();

        for (StructureStart s : serverLevel.structureManager().startsForStructure(chunk.getPos().x(), chunk.getPos().z(), struct -> isKoboldVillage(struct, serverLevel))) {
            if (s != null && s.isValid() && !starts.contains(s)) {
                starts.add(s);
            }
        }

        for (StructureStart s : chunk.getAllStarts().values()) {
            if (s != null && s.isValid() && isKoboldVillage(s.getStructure(), serverLevel) && !starts.contains(s)) {
                starts.add(s);
            }
        }

        if (starts.isEmpty()) {
            StructureStart atCenter = serverLevel.structureManager().getStructureWithPieceAt(chunk.getPos().getMiddleBlockPosition(64), KOBOLD_VILLAGES_TAG);
            if (atCenter != null && atCenter.isValid() && !starts.contains(atCenter)) {
                starts.add(atCenter);
            }
        }

        return starts;
    }

    private static boolean isKoboldVillage(Structure structure, ServerLevel serverLevel) {
        if (structure == null) return false;
        Optional<HolderSet.Named<Structure>> tagHolders = serverLevel.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(KOBOLD_VILLAGES_TAG);
        if (tagHolders.isPresent()) {
            for (Holder<Structure> holder : tagHolders.get()) {
                if (holder.value() == structure) {
                    return true;
                }
            }
        }
        Identifier id = serverLevel.registryAccess().lookupOrThrow(Registries.STRUCTURE).getKey(structure);
        return id != null && id.getNamespace().equals("newcolleaguemod") && id.getPath().contains("kobold_village");
    }
}
