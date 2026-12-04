package com.newcolleague.mod.village;

import com.newcolleague.mod.NewColleagueMod;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Gestor persistente del estado de población de las cuevas de Spike generadas.
 */
public class SpikeCaveDataTracker {

    private static final SpikeCaveDataTracker INSTANCE = new SpikeCaveDataTracker();

    public static SpikeCaveDataTracker get() {
        return INSTANCE;
    }

    private final Map<String, BlockPos> populatedCaves = new ConcurrentHashMap<>();
    private boolean loaded = false;

    public synchronized void reset() {
        this.populatedCaves.clear();
        this.loaded = false;
    }

    public synchronized boolean isCavePopulated(String caveId) {
        return this.populatedCaves.containsKey(caveId);
    }

    public synchronized void markCavePopulated(String caveId, BlockPos homePos) {
        if (caveId != null && homePos != null) {
            this.populatedCaves.put(caveId, homePos);
        }
    }

    public synchronized @org.jspecify.annotations.Nullable BlockPos getCaveHomePos(String caveId) {
        return this.populatedCaves.get(caveId);
    }

    public synchronized void ensureLoaded(ServerLevel level) {
        if (this.loaded) return;
        this.loaded = true;
        try {
            Path savePath = getSaveFilePath(level);
            if (!Files.exists(savePath)) return;

            CompoundTag root = NbtIo.readCompressed(savePath, NbtAccounter.unlimitedHeap());
            if (root == null) return;

            ListTag list = root.getListOrEmpty("Caves");
            for (Tag element : list) {
                if (element instanceof CompoundTag tag) {
                    String id = tag.getStringOr("Id", "");
                    if (!id.isEmpty()) {
                        BlockPos pos = new BlockPos(tag.getIntOr("X", 0), tag.getIntOr("Y", 0), tag.getIntOr("Z", 0));
                        this.populatedCaves.put(id, pos);
                    }
                }
            }
        } catch (Exception e) {
            NewColleagueMod.LOGGER.error("Error al cargar datos de cuevas de Spike", e);
        }
    }

    public synchronized void save(ServerLevel level) {
        if (!this.loaded) {
            ensureLoaded(level);
        }
        try {
            Path savePath = getSaveFilePath(level);
            if (this.populatedCaves.isEmpty() && Files.exists(savePath)) {
                this.loaded = false;
                ensureLoaded(level);
                if (this.populatedCaves.isEmpty()) {
                    return;
                }
            }
            Files.createDirectories(savePath.getParent());

            CompoundTag root = new CompoundTag();
            ListTag list = new ListTag();

            for (Map.Entry<String, BlockPos> entry : this.populatedCaves.entrySet()) {
                CompoundTag tag = new CompoundTag();
                tag.putString("Id", entry.getKey());
                tag.putInt("X", entry.getValue().getX());
                tag.putInt("Y", entry.getValue().getY());
                tag.putInt("Z", entry.getValue().getZ());
                list.add(tag);
            }

            root.put("Caves", list);
            NbtIo.writeCompressed(root, savePath);
        } catch (Exception e) {
            NewColleagueMod.LOGGER.error("Error al guardar datos de cuevas de Spike", e);
        }
    }

    private Path getSaveFilePath(ServerLevel level) {
        return level.getServer().getWorldPath(LevelResource.ROOT)
                .resolve("data")
                .resolve(NewColleagueMod.MODID + "_spike_caves.dat");
    }
}
