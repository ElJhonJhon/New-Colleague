package com.newcolleague.mod.entity.ai;

import com.newcolleague.mod.entity.AbstractTribalEntity.CommandStance;
import com.newcolleague.mod.entity.AbstractTribalEntity.KoboldProfession;
import com.newcolleague.mod.entity.KoboldGirlEntity;
import com.newcolleague.mod.entity.mining.MinerMiningMode;
import com.newcolleague.mod.entity.mining.MinerTargetResource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Queue;
import java.util.Set;

/**
 * Modo 3: Escolta y Minería Quirúrgica ("Radar / Follower")
 * Cuando la Minera está en postura FOLLOW y acompaña al jugador:
 * Escanea periódicamente un radio de 16 bloques buscando el recurso objetivo (o cualquier mineral si es ALL).
 * Al detectarlo, avisa al jugador, va directo a la veta, la extrae completamente,
 * parchea hoyos peligrosos o lava con adoquín y regresa al lado del jugador.
 */
public class KoboldMinerFollowerGoal extends Goal {

    private final KoboldGirlEntity kobold;
    private final double speedModifier;

    private @Nullable BlockPos currentOreTarget = null;
    private final Queue<BlockPos> connectedVeinQueue = new ArrayDeque<>();
    private final Set<BlockPos> minedPositions = new HashSet<>();

    private int scanCooldown = 0;
    private int mineTicks = 0;
    private int announceCooldown = 0;
    private int pathFailTicks = 0;

    public KoboldMinerFollowerGoal(KoboldGirlEntity kobold, double speedModifier) {
        this.kobold = kobold;
        this.speedModifier = speedModifier;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (!this.kobold.isAlive() || this.kobold.isSleeping() || this.kobold.isRebel() || this.kobold.isThreatened()) {
            return false;
        }
        if (!this.kobold.isOwned() || this.kobold.getProfession() != KoboldProfession.MINER) {
            return false;
        }
        if (this.kobold.getCommandStance() != CommandStance.FOLLOW) {
            return false;
        }
        if (!this.kobold.hasPickaxe()) {
            return false;
        }
        Player owner = this.kobold.getOwner();
        if (owner == null || owner.isSpectator()) {
            return false;
        }
        // Si el dueño está demasiado lejos, priorizar seguirlo normalmente
        if (this.kobold.distanceToSqr(owner) > 256.0D) {
            return false;
        }

        if (--this.scanCooldown > 0) {
            return false;
        }
        this.scanCooldown = 20 + this.kobold.getRandom().nextInt(10);

        BlockPos candidate = this.scanNearbyOre(owner);
        if (candidate != null) {
            this.currentOreTarget = candidate;
            this.connectedVeinQueue.clear();
            this.minedPositions.clear();
            this.connectedVeinQueue.add(candidate);
            return true;
        }

        return false;
    }

    @Override
    public boolean canContinueToUse() {
        if (!this.kobold.isAlive() || this.kobold.isSleeping() || !this.kobold.hasPickaxe() || this.kobold.isThreatened()) {
            return false;
        }
        if (this.pathFailTicks > 120) {
            return false;
        }
        if (this.kobold.getCommandStance() != CommandStance.FOLLOW) {
            return false;
        }
        Player owner = this.kobold.getOwner();
        if (owner == null || this.kobold.distanceToSqr(owner) > 400.0D) {
            // Dueño se alejó a más de 20 bloques: cancelar minado y correr hacia él
            return false;
        }
        return this.currentOreTarget != null || !this.connectedVeinQueue.isEmpty();
    }

    @Override
    public void start() {
        this.mineTicks = 0;
        this.pathFailTicks = 0;
        Player owner = this.kobold.getOwner();
        MinerTargetResource target = this.kobold.getMiningTarget();
        Component targetName = target == MinerTargetResource.ALL
                ? Component.translatable("mining_resource.newcolleaguemod.generic_ore")
                : target.getDisplayNameComponent();

        if (owner != null && this.announceCooldown <= 0) {
            Component kName = !this.kobold.getCustomGivenName().isEmpty()
                    ? Component.literal(this.kobold.getCustomGivenName())
                    : Component.translatable("entity.newcolleaguemod.kobold_girl.miner_default");
            Component msg = Component.literal("§6[")
                    .append(kName)
                    .append("] " + target.getColorCode())
                    .append(Component.translatable("message.newcolleaguemod.miner.vein_detected", targetName));
            if (owner instanceof ServerPlayer sp) {
                sp.sendSystemMessage(msg, true);
            } else {
                owner.sendSystemMessage(msg);
            }
            this.kobold.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0F, 1.3F);
            this.announceCooldown = 100;
        }

        if (this.kobold.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.kobold.getX(), this.kobold.getY() + 1.2D, this.kobold.getZ(), 8, 0.3D, 0.3D, 0.3D, 0.05D);
        }
    }

    @Override
    public void stop() {
        this.currentOreTarget = null;
        this.connectedVeinQueue.clear();
        this.minedPositions.clear();
        this.mineTicks = 0;
        this.pathFailTicks = 0;
        this.kobold.getNavigation().stop();
    }

    @Override
    public void tick() {
        if (this.announceCooldown > 0) this.announceCooldown--;

        if (this.currentOreTarget == null || this.kobold.level().getBlockState(this.currentOreTarget).isAir()) {
            // Siguiente bloque de la veta conectada
            this.currentOreTarget = null;
            while (!this.connectedVeinQueue.isEmpty()) {
                BlockPos next = this.connectedVeinQueue.poll();
                if (next != null && !this.minedPositions.contains(next) && this.isTargetOre(this.kobold.level().getBlockState(next))) {
                    this.currentOreTarget = next;
                    break;
                }
            }
            if (this.currentOreTarget == null) {
                return;
            }
        }

        Level level = this.kobold.level();

        // 1. Resolver qué bloque se debe picar en este instante:
        // Si hay bloques sólidos interponiéndose entre la minera y el mineral,
        // se debe picar primero el bloque obstáculo para abrir camino hasta el mineral.
        BlockPos blockToMine = KoboldMiningSquadGoal.resolveBlockToMine(level, this.kobold, this.currentOreTarget);
        if (blockToMine == null) {
            this.currentOreTarget = null;
            return;
        }

        this.kobold.getLookControl().setLookAt(
                blockToMine.getX() + 0.5D,
                blockToMine.getY() + 0.5D,
                blockToMine.getZ() + 0.5D,
                30.0F, 30.0F
        );

        double distSq = this.kobold.distanceToSqr(
                blockToMine.getX() + 0.5D,
                blockToMine.getY() + 0.5D,
                blockToMine.getZ() + 0.5D
        );

        // Iluminación preventiva en cuevas oscuras durante la escolta
        BlockPos standPos = this.kobold.blockPosition();
        if (level.getMaxLocalRawBrightness(standPos) < 7 && level.getBlockState(standPos).isAir()) {
            if (this.kobold.consumeItem(Items.TORCH, 1) || !level.canSeeSky(standPos)) {
                this.kobold.triggerActionAnimation();
                level.setBlock(standPos, Blocks.TORCH.defaultBlockState(), 3);
                this.kobold.playSound(SoundEvents.WOOD_PLACE, 1.0F, 1.0F);
            }
        }

        if (distSq <= 16.0D || (this.kobold.getNavigation().isDone() && distSq <= 20.0D)) {
            this.pathFailTicks = 0;
            this.kobold.getNavigation().stop();
            this.mineTicks++;

            BlockState state = level.getBlockState(blockToMine);
            boolean isSurface = KoboldMiningSquadGoal.isSurfaceBlock(state);

            if (this.mineTicks == 1) {
                if (isSurface) {
                    if (!this.kobold.equipShovel()) {
                        this.kobold.equipPickaxe();
                    }
                } else {
                    this.kobold.equipPickaxe();
                }
            }

            // Animación "hacer_algo" constante durante la acción de minar y balanceo de mano
            this.kobold.triggerActionAnimation();
            if (this.mineTicks % 4 == 0) {
                this.kobold.swingForAttack(InteractionHand.MAIN_HAND);
                this.kobold.playSound(isSurface ? SoundEvents.GRAVEL_HIT : SoundEvents.STONE_HIT, 0.8F, 1.0F);
            }

            // Duración adaptativa según dureza del bloque y tier de profesión
            int pTier = this.kobold.getProfessionTier();
            int requiredTicks;
            if (isSurface) {
                requiredTicks = pTier >= 4 ? 7 : (pTier == 3 ? 10 : (pTier == 2 ? 12 : 14));
            } else if (state.is(Blocks.DEEPSLATE) || state.is(Blocks.COBBLED_DEEPSLATE)) {
                requiredTicks = pTier >= 4 ? 12 : (pTier == 3 ? 16 : (pTier == 2 ? 20 : 24));
            } else {
                requiredTicks = pTier >= 4 ? 9 : (pTier == 3 ? 12 : (pTier == 2 ? 15 : 18));
            }
            if (this.mineTicks >= requiredTicks) {
                this.mineTicks = 0;
                if (blockToMine.equals(this.currentOreTarget)) {
                    // ¡Llegamos al mineral objetivo! Extraerlo
                    this.harvestOreBlock(level, this.currentOreTarget);
                } else {
                    // ¡Picamos el bloque obstáculo intermedio para despejar el camino hacia el mineral!
                    this.mineObstacleBlock(level, blockToMine);
                }
            }
        } else {
            this.pathFailTicks++;
            if (this.kobold.getNavigation().isDone() || this.pathFailTicks % 15 == 0) {
                this.kobold.getNavigation().moveTo(
                        blockToMine.getX() + 0.5D,
                        blockToMine.getY(),
                        blockToMine.getZ() + 0.5D,
                        this.speedModifier
                );
            }
        }
    }

    private void mineObstacleBlock(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || KoboldMiningSquadGoal.isProtectedInfrastructureBlock(state)
                || KoboldMiningSquadGoal.isVillageStructureBlock(state)) return;

        if (level instanceof ServerLevel sl) {
            sl.levelEvent(2001, pos, Block.getId(state));
            this.kobold.triggerActionAnimation();
            this.kobold.damagePickaxe(1);
            this.kobold.playSound(SoundEvents.STONE_BREAK, 1.0F, 1.0F);

            ItemStack drop;
            if (KoboldMiningSquadGoal.isSurfaceBlock(state)) {
                drop = new ItemStack(state.is(Blocks.GRAVEL) ? Items.GRAVEL : (state.is(Blocks.SAND) ? Items.SAND : Items.DIRT));
            } else {
                drop = this.kobold.getMiningTarget().getRepresentativeDrop(state);
            }
            sl.destroyBlock(pos, false);
            ItemStack leftover = this.kobold.getInventory().addItem(drop);
            if (!leftover.isEmpty()) this.kobold.spawnAtLocation(sl, leftover);

            this.kobold.addProfessionXP(MinerTargetResource.isAnyOreBlock(state) ? 3 : 1);
        }
    }

    private void harvestOreBlock(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!this.isTargetOre(state)) {
            this.currentOreTarget = null;
            return;
        }

        if (level instanceof ServerLevel sl) {
            // Mitigación de riesgos de derrumbe de techo (grava, arena o fluidos)
            BlockPos above = pos.above();
            BlockState aboveState = level.getBlockState(above);
            if (!level.canSeeSky(pos)) {
                if (aboveState.getBlock() instanceof net.minecraft.world.level.block.FallingBlock || aboveState.is(Blocks.GRAVEL) || aboveState.is(Blocks.SAND) || aboveState.is(Blocks.RED_SAND)
                        || aboveState.is(Blocks.LAVA) || aboveState.is(Blocks.WATER) || !aboveState.getFluidState().isEmpty()) {
                    sl.setBlock(above, Blocks.COBBLESTONE.defaultBlockState(), 3);
                }
            }

            sl.levelEvent(2001, pos, Block.getId(state));
            this.kobold.triggerActionAnimation();

            MinerTargetResource target = this.kobold.getMiningTarget();
            ItemStack drop = target.getRepresentativeDrop(state);

            sl.destroyBlock(pos, false);
            this.kobold.damagePickaxe(1);
            this.kobold.playSound(SoundEvents.STONE_BREAK, 1.0F, 1.1F);
            this.minedPositions.add(pos.immutable());

            int xpEarned;
            if (state.is(Blocks.DIAMOND_ORE) || state.is(Blocks.DEEPSLATE_DIAMOND_ORE)
                    || state.is(Blocks.EMERALD_ORE) || state.is(Blocks.DEEPSLATE_EMERALD_ORE)) {
                xpEarned = 15;
            } else if (state.is(Blocks.GOLD_ORE) || state.is(Blocks.DEEPSLATE_GOLD_ORE)
                    || state.is(Blocks.REDSTONE_ORE) || state.is(Blocks.DEEPSLATE_REDSTONE_ORE)
                    || state.is(Blocks.LAPIS_ORE) || state.is(Blocks.DEEPSLATE_LAPIS_ORE)) {
                xpEarned = 8;
            } else if (state.is(Blocks.IRON_ORE) || state.is(Blocks.DEEPSLATE_IRON_ORE)
                    || state.is(Blocks.COPPER_ORE) || state.is(Blocks.DEEPSLATE_COPPER_ORE)
                    || state.is(Blocks.COAL_ORE) || state.is(Blocks.DEEPSLATE_COAL_ORE)) {
                xpEarned = 3;
            } else {
                xpEarned = 1;
            }

            // Fortuna / Duplicación según Tier
            int pTier = this.kobold.getProfessionTier();
            if (pTier >= 3) {
                boolean isCommonOre = state.is(Blocks.COAL_ORE) || state.is(Blocks.DEEPSLATE_COAL_ORE)
                        || state.is(Blocks.IRON_ORE) || state.is(Blocks.DEEPSLATE_IRON_ORE)
                        || state.is(Blocks.COPPER_ORE) || state.is(Blocks.DEEPSLATE_COPPER_ORE)
                        || state.is(Blocks.REDSTONE_ORE) || state.is(Blocks.DEEPSLATE_REDSTONE_ORE)
                        || state.is(Blocks.LAPIS_ORE) || state.is(Blocks.DEEPSLATE_LAPIS_ORE);
                boolean isRareGem = state.is(Blocks.DIAMOND_ORE) || state.is(Blocks.DEEPSLATE_DIAMOND_ORE)
                        || state.is(Blocks.EMERALD_ORE) || state.is(Blocks.DEEPSLATE_EMERALD_ORE)
                        || state.is(Blocks.GOLD_ORE) || state.is(Blocks.DEEPSLATE_GOLD_ORE);

                if (isCommonOre && this.kobold.getRandom().nextFloat() < 0.25F) {
                    drop.grow(1);
                    sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, 5, 0.2D, 0.2D, 0.2D, 0.05D);
                } else if (pTier >= 4 && isRareGem && this.kobold.getRandom().nextFloat() < 0.35F) {
                    drop.grow(1);
                    sl.sendParticles(ParticleTypes.ENCHANTED_HIT, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, 8, 0.2D, 0.2D, 0.2D, 0.1D);
                }
            }

            // Buscar bloques vecinos de la misma veta en 26 direcciones 3D completas (Vein Mining)
            BlockPos.MutableBlockPos npos = new BlockPos.MutableBlockPos();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) continue;
                        npos.set(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz);
                        if (!this.minedPositions.contains(npos) && this.isTargetOre(level.getBlockState(npos))) {
                            this.connectedVeinQueue.add(npos.immutable());
                        }
                    }
                }
            }

            // Guardar ítem en inventario
            ItemStack leftover = this.kobold.getInventory().addItem(drop);
            if (!leftover.isEmpty()) {
                this.kobold.spawnAtLocation(sl, leftover);
            }

            this.kobold.addProfessionXP(xpEarned);

            // Seguridad: Parchear con adoquín si abajo hay lava o caída peligrosa
            BlockPos below = pos.below();
            BlockState belowState = level.getBlockState(below);
            if (belowState.is(Blocks.LAVA) || !belowState.getFluidState().isEmpty() || (level.getBlockState(below).isAir() && level.getBlockState(below.below()).isAir())) {
                sl.setBlock(below, Blocks.COBBLESTONE.defaultBlockState(), 3);
            }

            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.kobold.getX(), this.kobold.getY() + 1.1D, this.kobold.getZ(), 3, 0.2D, 0.2D, 0.2D, 0.05D);
        }

        this.currentOreTarget = null;
    }

    private boolean isTargetOre(BlockState state) {
        if (state.isAir()) return false;
        MinerTargetResource target = this.kobold.getMiningTarget();
        return target.matchesBlock(state);
    }

    private @Nullable BlockPos scanNearbyOre(Player owner) {
        Level level = this.kobold.level();
        BlockPos center = this.kobold.blockPosition();
        int radius = 14;

        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();
        BlockPos bestExposed = null;
        double bestExposedDist = Double.MAX_VALUE;
        BlockPos bestBuried = null;
        double bestBuriedDist = Double.MAX_VALUE;

        for (int dx = -radius; dx <= radius; dx += 2) {
            for (int dy = -8; dy <= 8; dy += 2) {
                for (int dz = -radius; dz <= radius; dz += 2) {
                    mpos.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                    BlockState state = level.getBlockState(mpos);

                    if (this.isTargetOre(state)) {
                        double dist = this.kobold.distanceToSqr(mpos.getX() + 0.5D, mpos.getY() + 0.5D, mpos.getZ() + 0.5D);
                        // Prioridad 1: Mineral ya expuesto a la vista
                        if (isBlockExposed(level, mpos)) {
                            if (dist < bestExposedDist) {
                                bestExposedDist = dist;
                                bestExposed = mpos.immutable();
                            }
                        }
                        // Prioridad 2: Mineral enterrado a poca profundidad (hasta 2 bloques tras la pared)
                        else if (isWithinDepthOfAir(level, mpos, 2)) {
                            if (dist < bestBuriedDist) {
                                bestBuriedDist = dist;
                                bestBuried = mpos.immutable();
                            }
                        }
                    }
                }
            }
        }

        return bestExposed != null ? bestExposed : bestBuried;
    }

    private boolean isBlockExposed(Level level, BlockPos pos) {
        for (Direction dir : Direction.values()) {
            BlockPos adj = pos.relative(dir);
            BlockState adjState = level.getBlockState(adj);
            if (adjState.isAir() || adjState.canBeReplaced() || !adjState.isSolid()) {
                return true;
            }
        }
        return false;
    }

    private boolean isWithinDepthOfAir(Level level, BlockPos pos, int maxDepth) {
        if (isBlockExposed(level, pos)) return true;
        for (Direction dir : Direction.values()) {
            for (int step = 1; step <= maxDepth; step++) {
                BlockPos check = pos.relative(dir, step);
                BlockState s = level.getBlockState(check);
                if (s.isAir() || s.canBeReplaced() || !s.isSolid()) {
                    return true;
                }
            }
        }
        return false;
    }
}
