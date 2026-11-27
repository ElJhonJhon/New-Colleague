package com.newcolleague.mod.village;

import com.newcolleague.mod.NewColleagueMod;
import com.newcolleague.mod.entity.AbstractTribalEntity;
import com.newcolleague.mod.entity.KoboldTribeVariant;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Gestor persistente del estado de población y tribus de cada aldea Kobold generada.
 * Guarda y recupera datos de NBT en la carpeta 'data/' del mundo.
 */
public class KoboldVillageDataTracker {

    private static final KoboldVillageDataTracker INSTANCE = new KoboldVillageDataTracker();

    public static KoboldVillageDataTracker get() {
        return INSTANCE;
    }

    public static class VillageData {
        public final String id;
        public String tribeName;
        public int tribeVariant;
        public boolean hasQueen = false;
        public boolean hasSorceress = false;
        public boolean isInitialPopulated = false;
        public int nextWorkerIndex = 0;
        public final Map<String, Integer> watchtowerCounts = new ConcurrentHashMap<>();
        public final Set<Long> populatedBeds = ConcurrentHashMap.newKeySet();

        private static final AbstractTribalEntity.KoboldProfession[] WORKER_ROLES = new AbstractTribalEntity.KoboldProfession[]{
                AbstractTribalEntity.KoboldProfession.FARMER,
                AbstractTribalEntity.KoboldProfession.CARPENTER,
                AbstractTribalEntity.KoboldProfession.MINER,
                AbstractTribalEntity.KoboldProfession.HUNTER,
                AbstractTribalEntity.KoboldProfession.BUILDER,
                AbstractTribalEntity.KoboldProfession.ALCHEMIST,
                AbstractTribalEntity.KoboldProfession.SCOUT
        };

        public VillageData(String id, String tribeName, int tribeVariant) {
            this.id = id;
            this.tribeName = tribeName;
            this.tribeVariant = tribeVariant;
        }

        public boolean isBedPopulated(BlockPos pos) {
            return pos != null && this.populatedBeds.contains(pos.asLong());
        }

        public void markBedPopulated(BlockPos pos) {
            if (pos != null) {
                this.populatedBeds.add(pos.asLong());
            }
        }

        public int getAndIncrementWatchtowerBedCount(String pieceKey) {
            return this.watchtowerCounts.compute(pieceKey, (k, v) -> v == null ? 1 : v + 1) - 1;
        }

        public AbstractTribalEntity.KoboldProfession getNextWorkerProfession() {
            AbstractTribalEntity.KoboldProfession prof = WORKER_ROLES[Math.abs(this.nextWorkerIndex) % WORKER_ROLES.length];
            this.nextWorkerIndex++;
            return prof;
        }
    }

    private final Map<String, VillageData> villages = new ConcurrentHashMap<>();
    private boolean loaded = false;

    public synchronized void reset() {
        this.villages.clear();
        this.loaded = false;
    }

    public synchronized VillageData getOrCreateVillage(String villageId, StructureStart start, ServerLevel level) {
        ensureLoaded(level);
        return this.villages.computeIfAbsent(villageId, id -> {
            // Verificar si ya existe alguna Reina viva en el área de la aldea
            AABB villageBox = AABB.of(start.getBoundingBox()).inflate(32);
            List<AbstractTribalEntity> existing = level.getEntitiesOfClass(
                    AbstractTribalEntity.class, villageBox, k -> k.isAlive() && k.hasTribe());

            String tribe = null;
            int variant = -1;
            boolean hasQueen = false;

            for (AbstractTribalEntity k : existing) {
                if (k.isAnyQueen()) {
                    hasQueen = true;
                    tribe = k.getTribeName();
                    variant = k.getTribeVariant();
                    break;
                } else if (tribe == null) {
                    tribe = k.getTribeName();
                    variant = k.getTribeVariant();
                }
            }

            if (tribe == null || tribe.isEmpty()) {
                tribe = AbstractTribalEntity.generateRandomTribeName(level.getRandom());
            }
            if (variant < 0) {
                variant = KoboldTribeVariant.fromStructureStart(start, level).getId();
            }

            VillageData data = new VillageData(id, tribe, variant);
            data.hasQueen = hasQueen;
            return data;
        });
    }

    public synchronized void ensureLoaded(ServerLevel level) {
        if (this.loaded) return;
        this.loaded = true;
        try {
            Path file = level.getServer().getWorldPath(LevelResource.ROOT).resolve("data/newcolleaguemod_villages.dat");
            if (Files.exists(file)) {
                CompoundTag root = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
                ListTag list = root.getListOrEmpty("Villages");
                for (Tag tag : list) {
                    if (tag instanceof CompoundTag vTag) {
                        String id = vTag.getStringOr("Id", "");
                        if (id.isEmpty()) continue;
                        String tribeName = vTag.getStringOr("TribeName", "Kobolds");
                        int tribeVariant = vTag.getIntOr("TribeVariant", 0);
                        VillageData vd = new VillageData(id, tribeName, tribeVariant);
                        vd.hasQueen = vTag.getBooleanOr("HasQueen", false);
                        vd.hasSorceress = vTag.getBooleanOr("HasSorceress", false);
                        vd.isInitialPopulated = vTag.getBooleanOr("IsInitialPopulated", false);
                        vd.nextWorkerIndex = vTag.getIntOr("NextWorkerIndex", 0);

                        CompoundTag wtTag = vTag.getCompoundOrEmpty("WatchtowerCounts");
                        for (String key : wtTag.keySet()) {
                            vd.watchtowerCounts.put(key, wtTag.getIntOr(key, 0));
                        }

                        vTag.getLongArray("PopulatedBeds").ifPresent(beds -> {
                            for (long b : beds) {
                                vd.populatedBeds.add(b);
                            }
                        });
                        this.villages.put(id, vd);
                    }
                }
            }
        } catch (Exception e) {
            NewColleagueMod.LOGGER.error("Failed to load Kobold village data", e);
        }
    }

    public synchronized void save(ServerLevel level) {
        if (!this.loaded) {
            ensureLoaded(level);
        }
        try {
            Path dataDir = level.getServer().getWorldPath(LevelResource.ROOT).resolve("data");
            Path file = dataDir.resolve("newcolleaguemod_villages.dat");
            if (this.villages.isEmpty() && Files.exists(file)) {
                // Memoria vacía pero hay archivo en disco: recargar para prevenir sobreescritura accidental
                this.loaded = false;
                ensureLoaded(level);
                if (this.villages.isEmpty()) {
                    return;
                }
            }
            Files.createDirectories(dataDir);
            CompoundTag root = new CompoundTag();
            ListTag list = new ListTag();
            for (VillageData v : this.villages.values()) {
                CompoundTag vTag = new CompoundTag();
                vTag.putString("Id", v.id);
                vTag.putString("TribeName", v.tribeName);
                vTag.putInt("TribeVariant", v.tribeVariant);
                vTag.putBoolean("HasQueen", v.hasQueen);
                vTag.putBoolean("HasSorceress", v.hasSorceress);
                vTag.putBoolean("IsInitialPopulated", v.isInitialPopulated);
                vTag.putInt("NextWorkerIndex", v.nextWorkerIndex);

                CompoundTag wtTag = new CompoundTag();
                for (Map.Entry<String, Integer> entry : v.watchtowerCounts.entrySet()) {
                    wtTag.putInt(entry.getKey(), entry.getValue());
                }
                vTag.put("WatchtowerCounts", wtTag);

                long[] bedsArr = v.populatedBeds.stream().mapToLong(Long::longValue).toArray();
                vTag.putLongArray("PopulatedBeds", bedsArr);

                list.add(vTag);
            }
            root.put("Villages", list);
            NbtIo.writeCompressed(root, file);
        } catch (Exception e) {
            NewColleagueMod.LOGGER.error("Failed to save Kobold village data", e);
        }
    }
}
