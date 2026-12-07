package com.newcolleague.mod.entity;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class QueenSoulTracker {

    public static class ActiveSoul {
        public final UUID playerUUID;
        public final String queenRank;
        public final String queenName;
        public final String tribeName;
        public final int queenTierLevel;
        public Vec3 currentPos;
        public int ticksAlive = 0;

        public ActiveSoul(UUID playerUUID, String queenName, String tribeName, Vec3 currentPos) {
            this(playerUUID, "Princesa", queenName, tribeName, 1, currentPos);
        }

        public ActiveSoul(UUID playerUUID, String queenRank, String queenName, String tribeName, int queenTierLevel, Vec3 currentPos) {
            this.playerUUID = playerUUID;
            this.queenRank = (queenRank != null && !queenRank.isEmpty()) ? queenRank : "Princesa";
            this.queenName = queenName != null ? queenName : "";
            this.tribeName = tribeName != null ? tribeName : "";
            this.queenTierLevel = Math.max(1, queenTierLevel);
            this.currentPos = currentPos;
        }

        public String getRankAndName() {
            return this.queenName.isEmpty() ? this.queenRank : this.queenRank + " " + this.queenName;
        }
    }

    private static final Map<UUID, ActiveSoul> ACTIVE_SOULS = new ConcurrentHashMap<>();

    public static void spawnSoul(Player player, String queenName, String tribeName, Vec3 startPos) {
        spawnSoul(player, "Princesa", queenName, tribeName, 1, startPos);
    }

    public static void spawnSoul(Player player, String queenRank, String queenName, String tribeName, int queenTierLevel, Vec3 startPos) {
        if (player == null) return;
        ACTIVE_SOULS.put(player.getUUID(), new ActiveSoul(player.getUUID(), queenRank, queenName, tribeName, queenTierLevel, startPos));
    }

    public static boolean hasSoul(UUID playerUUID) {
        return playerUUID != null && ACTIVE_SOULS.containsKey(playerUUID);
    }

    public static @Nullable ActiveSoul getSoul(UUID playerUUID) {
        return playerUUID != null ? ACTIVE_SOULS.get(playerUUID) : null;
    }

    public static void removeSoul(UUID playerUUID) {
        if (playerUUID != null) {
            ACTIVE_SOULS.remove(playerUUID);
        }
    }

    public static void reset() {
        ACTIVE_SOULS.clear();
    }
}
