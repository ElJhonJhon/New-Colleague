package com.newcolleague.mod.entity.scout;

import com.newcolleague.mod.NewColleagueMod;
import com.newcolleague.mod.entity.AbstractTribalEntity;
import com.newcolleague.mod.entity.KoboldGirlEntity;
import com.newcolleague.mod.sound.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityProcessor;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Gestor persistente de expediciones activas de Kobolds Exploradoras.
 * Serializa la entidad al partir, mide el tiempo en ticks de día del mundo (dayTime)
 * para resistir descarga de chunks y ciclos de sueño, y la reintegra al finalizar.
 */
@EventBusSubscriber(modid = NewColleagueMod.MODID)
public class ScoutExpeditionTracker {

    private static final ScoutExpeditionTracker INSTANCE = new ScoutExpeditionTracker();
    private static final int MAX_HISTORY_PER_OWNER = 32;

    public static ScoutExpeditionTracker get() {
        return INSTANCE;
    }

    public static class ActiveExpedition {
        public final UUID koboldUuid;
        public final UUID ownerUuid;
        public final String koboldName;
        public final ScoutExpeditionTarget target;
        public final ResourceKey<Level> dimension;
        public final BlockPos originPos;
        public BlockPos targetPos;
        public long startDayTime;
        public long returnDayTime;
        public int netherFossilProbesDone;
        public boolean hasDriedGhast;
        public boolean readyToReturn;
        public final CompoundTag serializedKobold;

        public ActiveExpedition(
                UUID koboldUuid,
                UUID ownerUuid,
                String koboldName,
                ScoutExpeditionTarget target,
                ResourceKey<Level> dimension,
                BlockPos originPos,
                BlockPos targetPos,
                long startDayTime,
                long returnDayTime,
                int netherFossilProbesDone,
                boolean hasDriedGhast,
                boolean readyToReturn,
                CompoundTag serializedKobold
        ) {
            this.koboldUuid = koboldUuid;
            this.ownerUuid = ownerUuid;
            this.koboldName = koboldName;
            this.target = target;
            this.dimension = dimension;
            this.originPos = originPos;
            this.targetPos = targetPos;
            this.startDayTime = startDayTime;
            this.returnDayTime = returnDayTime;
            this.netherFossilProbesDone = netherFossilProbesDone;
            this.hasDriedGhast = hasDriedGhast;
            this.readyToReturn = readyToReturn;
            this.serializedKobold = serializedKobold;
        }
    }

    private final Map<UUID, ActiveExpedition> activeExpeditions = new ConcurrentHashMap<>();
    private final Map<UUID, List<BlockPos>> mappedHistoryByOwner = new ConcurrentHashMap<>();
    private boolean loaded = false;
    private boolean dirty = false;
    private int tickCounter = 0;

    public synchronized void reset() {
        this.activeExpeditions.clear();
        this.mappedHistoryByOwner.clear();
        this.loaded = false;
        this.dirty = false;
        this.tickCounter = 0;
    }

    public synchronized boolean isKoboldOnExpedition(UUID koboldUuid) {
        return koboldUuid != null && this.activeExpeditions.containsKey(koboldUuid);
    }

    public synchronized List<ActiveExpedition> getExpeditionsForOwner(UUID ownerUuid) {
        if (ownerUuid == null) return List.of();
        List<ActiveExpedition> list = new ArrayList<>();
        for (ActiveExpedition exp : this.activeExpeditions.values()) {
            if (ownerUuid.equals(exp.ownerUuid)) {
                list.add(exp);
            }
        }
        return list;
    }

    public synchronized boolean startExpedition(ServerPlayer player, KoboldGirlEntity kobold, ScoutExpeditionTarget target) {
        if (!(kobold.level() instanceof ServerLevel koboldLevel)) {
            return false;
        }
        ServerLevel overworld = koboldLevel.getServer().overworld();
        ensureLoaded(overworld);

        if (isKoboldOnExpedition(kobold.getUUID())) {
            player.sendSystemMessage(Component.translatable("message.newcolleaguemod.expedition.already_active").withStyle(ChatFormatting.RED));
            return false;
        }

        if (kobold.getProfession() != AbstractTribalEntity.KoboldProfession.SCOUT) {
            player.sendSystemMessage(Component.translatable("message.newcolleaguemod.expedition.not_scout").withStyle(ChatFormatting.RED));
            return false;
        }

        if (kobold.getProfessionTier() < target.requiredTier()) {
            player.sendSystemMessage(Component.translatable("message.newcolleaguemod.expedition.tier_required", target.requiredTier()).withStyle(ChatFormatting.RED));
            return false;
        }

        if (koboldLevel.dimension() != target.dimension().levelKey()) {
            player.sendSystemMessage(Component.translatable("message.newcolleaguemod.expedition.wrong_dimension",
                    target.dimension().getDisplayNameComponent()).withStyle(ChatFormatting.RED));
            return false;
        }

        if (kobold.isSleeping() || kobold.isDownedQueen() || kobold.isRebel() || kobold.isInPowerStruggle() || kobold.isInPlayerDuel() || kobold.isInQueenDuel()) {
            player.sendSystemMessage(Component.translatable("message.newcolleaguemod.expedition.busy").withStyle(ChatFormatting.RED));
            return false;
        }

        ScoutExpeditionCost.CostStatus costStatus = ScoutExpeditionCost.evaluate(player, kobold, target);
        if (!costStatus.hasAll()) {
            player.sendSystemMessage(Component.translatable("message.newcolleaguemod.expedition.missing_provisions").withStyle(ChatFormatting.RED));
            return false;
        }

        List<BlockPos> history = this.mappedHistoryByOwner.getOrDefault(player.getUUID(), Collections.emptyList());
        ScoutStructureLocator.LocateResult located = ScoutStructureLocator.locateTarget(koboldLevel, target, kobold.blockPosition(), history);
        if (located == null) {
            player.sendSystemMessage(Component.translatable(
                    "message.newcolleaguemod.expedition.not_found",
                    target.getDisplayNameComponent()
            ).withStyle(ChatFormatting.YELLOW));
            return false;
        }

        if (!ScoutExpeditionCost.consumeProvisions(player, kobold, target)) {
            player.sendSystemMessage(Component.translatable("message.newcolleaguemod.expedition.missing_provisions").withStyle(ChatFormatting.RED));
            return false;
        }

        // Entregar cualquier recompensa previa antes de partir
        if (kobold.hasPendingExpeditionReward()) {
            kobold.deliverPendingExpeditionRewards(player);
        }

        boolean hasSpyglass = ScoutExpeditionCost.hasSpyglass(kobold);
        double effectiveDays = target.getEffectiveDays(kobold.getProfessionTier(), hasSpyglass);
        long durationTicks = target.getDurationTicks(kobold.getProfessionTier(), hasSpyglass);
        long startDayTime = getWorldDayClock(overworld);
        long returnDayTime = startDayTime + durationTicks;

        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, koboldLevel.registryAccess());
        if (!kobold.save(out)) {
            NewColleagueMod.LOGGER.error("No se pudo serializar a la Kobold Exploradora {} antes de partir.", kobold.getUUID());
            return false;
        }
        CompoundTag serialized = out.buildResult();

        String scoutName = kobold.getScoutDisplayNameComponent().getString();
        ActiveExpedition expedition = new ActiveExpedition(
                kobold.getUUID(),
                player.getUUID(),
                scoutName,
                target,
                koboldLevel.dimension(),
                kobold.blockPosition(),
                located.pos(),
                startDayTime,
                returnDayTime,
                0,
                false,
                false,
                serialized
        );

        // Efectos visuales/sonoros de partida y retirada segura del mundo
        koboldLevel.playSound(null, kobold.getX(), kobold.getY(), kobold.getZ(), SoundEvents.SPYGLASS_USE, SoundSource.NEUTRAL, 1.0F, 1.1F);
        koboldLevel.playSound(null, kobold.getX(), kobold.getY(), kobold.getZ(), ModSounds.KOBOLD_ACCEPT.get(), SoundSource.NEUTRAL, 0.9F, 1.15F);
        koboldLevel.sendParticles(ParticleTypes.POOF, kobold.getX(), kobold.getY() + 0.8D, kobold.getZ(), 14, 0.35D, 0.4D, 0.35D, 0.05D);
        koboldLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, kobold.getX(), kobold.getY() + 1.1D, kobold.getZ(), 8, 0.3D, 0.3D, 0.3D, 0.05D);

        kobold.discard();

        this.activeExpeditions.put(expedition.koboldUuid, expedition);
        this.dirty = true;
        save(overworld);

        String daysText = (effectiveDays % 1.0D == 0.0D)
                ? String.valueOf((int) effectiveDays)
                : String.format(java.util.Locale.ROOT, "%.1f", effectiveDays);

        player.sendSystemMessage(Component.translatable(
                "message.newcolleaguemod.expedition.started",
                Component.literal(scoutName).withStyle(ChatFormatting.AQUA),
                target.getDisplayNameComponent().copy().withStyle(target.nameColor()),
                daysText
        ).withStyle(ChatFormatting.GREEN));
        return true;
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        INSTANCE.tickServer(event.getServer());
    }

    public synchronized void tickServer(MinecraftServer server) {
        this.tickCounter++;
        if (this.tickCounter % 20 != 0) {
            return;
        }
        if (this.activeExpeditions.isEmpty()) {
            return;
        }

        ServerLevel overworld = server.overworld();
        ensureLoaded(overworld);
        long currentDayTime = getWorldDayClock(overworld);

        Iterator<ActiveExpedition> it = this.activeExpeditions.values().iterator();
        while (it.hasNext()) {
            ActiveExpedition exp = it.next();

            // Protección ante retroceso manual de reloj (/time set 0)
            if (currentDayTime < exp.startDayTime) {
                long remaining = Math.max(1200L, exp.returnDayTime - exp.startDayTime);
                exp.startDayTime = currentDayTime;
                exp.returnDayTime = currentDayTime + remaining;
                this.dirty = true;
            }

            // Sondeo gradual de Fósil del Nether para priorizar Ghast Seco sin congelar el servidor
            if (!exp.readyToReturn
                    && exp.target.prioritizeDriedGhast()
                    && !exp.hasDriedGhast
                    && exp.netherFossilProbesDone < 5
                    && this.tickCounter % 40 == 0) {
                ServerLevel nether = server.getLevel(Level.NETHER);
                if (nether != null) {
                    runNetherFossilProbe(nether, exp);
                    this.dirty = true;
                }
            }

            if (!exp.readyToReturn && currentDayTime >= exp.returnDayTime) {
                exp.readyToReturn = true;
                this.dirty = true;
            }

            if (exp.readyToReturn) {
                if (tryCompleteAndRespawn(server, exp)) {
                    it.remove();
                    recordMappedPos(exp.ownerUuid, exp.targetPos);
                    this.dirty = true;
                }
            }
        }

        if (this.dirty) {
            save(overworld);
        }
    }

    private void runNetherFossilProbe(ServerLevel nether, ActiveExpedition exp) {
        int probeStep = exp.netherFossilProbesDone;
        exp.netherFossilProbesDone++;

        if (probeStep == 0) {
            if (ScoutStructureLocator.checkFossilHasDriedGhast(nether, exp.targetPos)) {
                exp.hasDriedGhast = true;
            }
            return;
        }

        List<BlockPos> history = this.mappedHistoryByOwner.getOrDefault(exp.ownerUuid, Collections.emptyList());
        List<BlockPos> exclude = new ArrayList<>(history);
        exclude.add(exp.targetPos);
        BlockPos candidate = ScoutStructureLocator.findAlternativeNetherFossil(nether, exp.originPos, probeStep - 1, exclude);
        if (candidate != null && ScoutStructureLocator.checkFossilHasDriedGhast(nether, candidate)) {
            exp.targetPos = candidate;
            exp.hasDriedGhast = true;
        }
    }

    private boolean tryCompleteAndRespawn(MinecraftServer server, ActiveExpedition exp) {
        ServerLevel targetLevel = server.getLevel(exp.dimension);
        if (targetLevel == null) {
            return false;
        }

        ServerPlayer owner = server.getPlayerList().getPlayer(exp.ownerUuid);
        BlockPos desiredCenter = null;

        if (targetLevel.isLoaded(exp.originPos)) {
            desiredCenter = exp.originPos;
        } else if (owner != null && owner.isAlive() && owner.level().dimension() == exp.dimension) {
            desiredCenter = owner.blockPosition();
        }

        if (desiredCenter == null) {
            return false;
        }

        BlockPos spawnPos = findSafeReturnPos(targetLevel, desiredCenter);
        ValueInput input = TagValueInput.create(ProblemReporter.DISCARDING, targetLevel.registryAccess(), exp.serializedKobold);
        Entity loadedEntity = EntityType.loadEntityRecursive(input, targetLevel, EntitySpawnReason.LOAD, EntityProcessor.NOP);
        if (!(loadedEntity instanceof KoboldGirlEntity scout)) {
            NewColleagueMod.LOGGER.error("No se pudo restaurar la Kobold Exploradora {} tras expedición.", exp.koboldUuid);
            return true;
        }

        scout.snapTo(spawnPos.getX() + 0.5D, spawnPos.getY(), spawnPos.getZ() + 0.5D, scout.getYRot(), 0.0F);
        scout.setDeltaMovement(0, 0, 0);
        if (!targetLevel.addFreshEntity(scout)) {
            return false;
        }

        scout.addProfessionXP(exp.target.xpReward());

        ItemStack mapStack = ScoutMapHelper.createExpeditionMap(
                targetLevel,
                exp.target,
                exp.targetPos,
                exp.koboldName,
                exp.hasDriedGhast
        );
        List<ItemStack> rewards = new ArrayList<>();
        rewards.add(mapStack);
        rewards.addAll(ScoutMapHelper.generateSouvenirs(exp.target, targetLevel.getRandom()));

        targetLevel.playSound(null, scout.getX(), scout.getY(), scout.getZ(), ModSounds.KOBOLD_ACCEPT.get(), SoundSource.NEUTRAL, 1.0F, 1.1F);
        targetLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, scout.getX(), scout.getY() + 1.2D, scout.getZ(), 14, 0.35D, 0.4D, 0.35D, 0.06D);

        scout.setPendingExpeditionReward(rewards, exp.target, exp.hasDriedGhast);

        if (owner != null && owner.isAlive() && owner.level() == targetLevel && owner.distanceToSqr(scout) <= 24.0D * 24.0D) {
            scout.deliverPendingExpeditionRewards(owner);
        } else if (owner != null) {
            owner.sendSystemMessage(Component.translatable(
                    "message.newcolleaguemod.expedition.returned_waiting",
                    scout.getScoutDisplayNameComponent().copy().withStyle(ChatFormatting.AQUA),
                    exp.target.getDisplayNameComponent().copy().withStyle(exp.target.nameColor())
            ).withStyle(ChatFormatting.GOLD));
        }

        return true;
    }

    private static BlockPos findSafeReturnPos(ServerLevel level, BlockPos center) {
        if (level.dimension() == Level.NETHER) {
            for (int r = 1; r <= 6; r++) {
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        for (int dy = -3; dy <= 4; dy++) {
                            BlockPos candidate = center.offset(dx, dy, dz);
                            if (isSafeStandPos(level, candidate)) {
                                return candidate;
                            }
                        }
                    }
                }
            }
            return center;
        }

        for (int r = 1; r <= 6; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    int x = center.getX() + dx;
                    int z = center.getZ() + dz;
                    int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                    BlockPos candidate = new BlockPos(x, y, z);
                    if (isSafeStandPos(level, candidate)) {
                        return candidate;
                    }
                }
            }
        }
        return center;
    }

    private static long getWorldDayClock(ServerLevel overworld) {
        long t = overworld.getOverworldClockTime();
        if (t == 0L && overworld.getLevelData() != null) {
            t = overworld.getLevelData().getGameTime();
        }
        return t;
    }

    private static boolean isSafeStandPos(ServerLevel level, BlockPos pos) {
        if (pos.getY() <= level.getMinY() || pos.getY() >= level.getMaxY() - 2) {
            return false;
        }
        BlockState below = level.getBlockState(pos.below());
        BlockState at = level.getBlockState(pos);
        BlockState above = level.getBlockState(pos.above());
        boolean solidGround = below.isFaceSturdy(level, pos.below(), Direction.UP) || below.isSolid();
        return solidGround
                && !NewColleagueMod.blocksMotion(at)
                && !NewColleagueMod.blocksMotion(above)
                && level.getFluidState(pos).isEmpty();
    }

    private void recordMappedPos(UUID ownerUuid, BlockPos pos) {
        List<BlockPos> list = this.mappedHistoryByOwner.computeIfAbsent(ownerUuid, k -> new ArrayList<>());
        list.add(pos);
        while (list.size() > MAX_HISTORY_PER_OWNER) {
            list.remove(0);
        }
    }

    public synchronized void ensureLoaded(ServerLevel overworld) {
        if (this.loaded) return;
        this.loaded = true;
        try {
            Path savePath = getSaveFilePath(overworld);
            if (!Files.exists(savePath)) return;

            CompoundTag root = NbtIo.readCompressed(savePath, NbtAccounter.unlimitedHeap());
            if (root == null) return;

            ListTag expList = root.getListOrEmpty("Expeditions");
            for (Tag element : expList) {
                if (!(element instanceof CompoundTag tag)) continue;
                String koboldUuidStr = tag.getStringOr("KoboldUUID", "");
                String ownerUuidStr = tag.getStringOr("OwnerUUID", "");
                ScoutExpeditionTarget target = ScoutExpeditionTarget.byName(tag.getStringOr("Target", ""));
                if (koboldUuidStr.isEmpty() || ownerUuidStr.isEmpty() || target == null) continue;

                UUID koboldUuid = UUID.fromString(koboldUuidStr);
                UUID ownerUuid = UUID.fromString(ownerUuidStr);
                String dimStr = tag.getStringOr("Dimension", "minecraft:overworld");
                Identifier dimLoc = Identifier.tryParse(dimStr);
                ResourceKey<Level> dimKey = dimLoc != null
                        ? ResourceKey.create(Registries.DIMENSION, dimLoc)
                        : Level.OVERWORLD;

                BlockPos originPos = new BlockPos(tag.getIntOr("OriginX", 0), tag.getIntOr("OriginY", 64), tag.getIntOr("OriginZ", 0));
                BlockPos targetPos = new BlockPos(tag.getIntOr("TargetX", 0), tag.getIntOr("TargetY", 64), tag.getIntOr("TargetZ", 0));
                CompoundTag entityTag = tag.getCompoundOrEmpty("EntityData");

                ActiveExpedition exp = new ActiveExpedition(
                        koboldUuid,
                        ownerUuid,
                        tag.getStringOr("KoboldName", "Exploradora"),
                        target,
                        dimKey,
                        originPos,
                        targetPos,
                        tag.getLongOr("StartDayTime", 0L),
                        tag.getLongOr("ReturnDayTime", 0L),
                        tag.getIntOr("FossilProbes", 0),
                        tag.getBooleanOr("HasDriedGhast", false),
                        tag.getBooleanOr("ReadyToReturn", false),
                        entityTag
                );
                this.activeExpeditions.put(koboldUuid, exp);
            }

            ListTag histList = root.getListOrEmpty("MappedHistory");
            for (Tag element : histList) {
                if (!(element instanceof CompoundTag hTag)) continue;
                String ownerStr = hTag.getStringOr("OwnerUUID", "");
                if (ownerStr.isEmpty()) continue;
                UUID ownerUuid = UUID.fromString(ownerStr);
                List<BlockPos> positions = new ArrayList<>();
                for (Tag pEl : hTag.getListOrEmpty("Positions")) {
                    if (pEl instanceof CompoundTag pTag) {
                        positions.add(new BlockPos(pTag.getIntOr("X", 0), pTag.getIntOr("Y", 0), pTag.getIntOr("Z", 0)));
                    }
                }
                if (!positions.isEmpty()) {
                    this.mappedHistoryByOwner.put(ownerUuid, positions);
                }
            }
        } catch (Exception e) {
            NewColleagueMod.LOGGER.error("Error al cargar expediciones de Exploradoras", e);
        }
    }

    public synchronized void save(ServerLevel overworld) {
        if (!this.loaded) {
            ensureLoaded(overworld);
        }
        try {
            Path savePath = getSaveFilePath(overworld);
            if (this.activeExpeditions.isEmpty() && this.mappedHistoryByOwner.isEmpty() && !Files.exists(savePath)) {
                return;
            }
            Files.createDirectories(savePath.getParent());

            CompoundTag root = new CompoundTag();
            ListTag expList = new ListTag();
            for (ActiveExpedition exp : this.activeExpeditions.values()) {
                CompoundTag tag = new CompoundTag();
                tag.putString("KoboldUUID", exp.koboldUuid.toString());
                tag.putString("OwnerUUID", exp.ownerUuid.toString());
                tag.putString("KoboldName", exp.koboldName);
                tag.putString("Target", exp.target.name());
                tag.putString("Dimension", exp.dimension.identifier().toString());
                tag.putInt("OriginX", exp.originPos.getX());
                tag.putInt("OriginY", exp.originPos.getY());
                tag.putInt("OriginZ", exp.originPos.getZ());
                tag.putInt("TargetX", exp.targetPos.getX());
                tag.putInt("TargetY", exp.targetPos.getY());
                tag.putInt("TargetZ", exp.targetPos.getZ());
                tag.putLong("StartDayTime", exp.startDayTime);
                tag.putLong("ReturnDayTime", exp.returnDayTime);
                tag.putInt("FossilProbes", exp.netherFossilProbesDone);
                tag.putBoolean("HasDriedGhast", exp.hasDriedGhast);
                tag.putBoolean("ReadyToReturn", exp.readyToReturn);
                tag.put("EntityData", exp.serializedKobold);
                expList.add(tag);
            }
            root.put("Expeditions", expList);

            ListTag histList = new ListTag();
            for (Map.Entry<UUID, List<BlockPos>> entry : this.mappedHistoryByOwner.entrySet()) {
                CompoundTag hTag = new CompoundTag();
                hTag.putString("OwnerUUID", entry.getKey().toString());
                ListTag posList = new ListTag();
                for (BlockPos pos : entry.getValue()) {
                    CompoundTag pTag = new CompoundTag();
                    pTag.putInt("X", pos.getX());
                    pTag.putInt("Y", pos.getY());
                    pTag.putInt("Z", pos.getZ());
                    posList.add(pTag);
                }
                hTag.put("Positions", posList);
                histList.add(hTag);
            }
            root.put("MappedHistory", histList);

            NbtIo.writeCompressed(root, savePath);
            this.dirty = false;
        } catch (Exception e) {
            NewColleagueMod.LOGGER.error("Error al guardar expediciones de Exploradoras", e);
        }
    }

    private static Path getSaveFilePath(ServerLevel overworld) {
        return overworld.getServer().getWorldPath(LevelResource.ROOT)
                .resolve("data")
                .resolve("newcolleaguemod_expeditions.dat");
    }
}
