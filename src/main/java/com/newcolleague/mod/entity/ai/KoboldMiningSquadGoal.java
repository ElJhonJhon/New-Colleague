package com.newcolleague.mod.entity.ai;

import com.newcolleague.mod.entity.AbstractTribalEntity;
import com.newcolleague.mod.entity.AbstractTribalEntity.CommandStance;
import com.newcolleague.mod.entity.AbstractTribalEntity.KoboldProfession;
import com.newcolleague.mod.entity.KoboldGirlEntity;
import com.newcolleague.mod.entity.mining.MinerMiningMode;
import com.newcolleague.mod.entity.mining.MinerTargetResource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Plan de Minería Optimizado para Minecraft 1.18+ (Caves & Cliffs):
 * 
 * 1. MiningSquad Cooperativo entre Mineras:
 *    - Exclusivo de Mineras (no participan Guardias ni Vigilantes).
 *    - Las mineras se reparten el trabajo coordinadamente (Shaft, Cruz 3x3 y Ramas 1x2)
 *      sin duplicar esfuerzos ni picar el mismo bloque gracias a la reserva compartida de objetivos.
 * 
 * 2. Protección Absoluta de la Infraestructura del Pozo:
 *    - El Pilar de Apoyo (Cobblestone) en (cx, y, cz - 1) y las Escaleras de Mano en (cx, y, cz)
 *      están blindados como infraestructura sagrada: NUNCA se seleccionan como bloques a minar,
 *      evitando bucles infinitos de romper y reemplazar su propio soporte.
 * 
 * 3. Filtrado Riguroso contra Masas de Agua:
 *    - La zona de minería se valida en un perímetro de 7x7 verificando ausencia de agua, ríos, océanos o fluidos.
 *    - Si una zona previa estaba en agua, se descarta y se reubica automáticamente en tierra firme.
 * 
 * 4. Mineras Salvajes:
 *    - Extracción exclusiva en superficie de recursos básicos (Carbón, Hierro y Piedra con cuota baja <= 32).
 *    - NUNCA crean minas, ni pozos de descenso, ni pilares de apoyo, ni escaleras.
 * 
 * 5. Mineras Conquistadas:
 *    - Comportamiento minero avanzado completo:
 *    - Soporte vertical continuo con pilar blindado y escaleras de mano, plataforma de 3x3 al cruzar cuevas.
 *    - Cota óptima según mineral y galería en cruz 3x3 con ramas 1x2 cada 3 bloques.
 */
public class KoboldMiningSquadGoal extends Goal {

    // Reserva compartida de bloques entre todas las mineras de la aldea para repartirse el trabajo
    private static final Set<BlockPos> ACTIVE_MINING_TARGETS = ConcurrentHashMap.newKeySet();

    public static void resetMiningTargets() {
        ACTIVE_MINING_TARGETS.clear();
    }

    private final KoboldGirlEntity kobold;
    private final double speedModifier;

    private @Nullable BlockPos currentMineTarget = null;
    private final Queue<BlockPos> connectedVeinQueue = new ArrayDeque<>();
    private final Set<BlockPos> minedPositions = new HashSet<>();

    private int mineTicks = 0;
    private int torchCooldown = 0;
    private int searchCooldown = 0;
    private int stuckTicks = 0;
    private int pathFailTicks = 0;
    private @Nullable BlockPos lastStuckPos = null;

    // Estado de la mina
    private boolean isCaveExplorationMode = false;
    private @Nullable BlockPos caveAnchorPos = null;

    public KoboldMiningSquadGoal(KoboldGirlEntity kobold, double speedModifier) {
        this.kobold = kobold;
        this.speedModifier = speedModifier;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (this.kobold.isSleeping() || this.kobold.isInPowerStruggle()) {
            return false;
        }
        if (this.kobold.getProfession() != KoboldProfession.MINER) {
            return false;
        }
        if (this.kobold.isOwned() && this.kobold.getCommandStance() != CommandStance.WORK) {
            return false;
        }
        if (!this.kobold.isWorkScheduleTime() || this.kobold.isSleepTime() || this.kobold.isThreatened()) {
            return false;
        }
        if (!this.kobold.hasPickaxe()) {
            return false;
        }
        if (!this.kobold.hasFreeInventorySlot() && this.kobold.needsChestInteraction()) {
            return false;
        }
        if (--this.searchCooldown > 0) {
            return false;
        }
        this.searchCooldown = this.kobold.isWorkScheduleTime() ? 2 + this.kobold.getRandom().nextInt(3) : 20 + this.kobold.getRandom().nextInt(15);

        Level level = this.kobold.level();

        // 1. Mineras Salvajes: Extracción de recursos básicos estrictamente en superficie
        // (Carbón, Hierro y Piedra limitada). Sin crear mina ni alterar el terreno subterráneo.
        if (!this.kobold.isOwned()) {
            BlockPos target = this.findNextWildSurfaceBlock(level);
            if (target != null) {
                if (this.currentMineTarget != null) {
                    ACTIVE_MINING_TARGETS.remove(this.currentMineTarget);
                }
                this.currentMineTarget = target;
                ACTIVE_MINING_TARGETS.add(target);
                return true;
            }
            return false;
        }

        // 2. Mineras Conquistadas: Mina maestra estructurada subterránea
        BlockPos zoneCenter = this.getOrEstablishMiningZone(level);
        if (zoneCenter == null) {
            return false;
        }

        BlockPos target = this.findNextStrategicBlock(level, zoneCenter);
        if (target != null) {
            if (this.currentMineTarget != null) {
                ACTIVE_MINING_TARGETS.remove(this.currentMineTarget);
            }
            this.currentMineTarget = target;
            ACTIVE_MINING_TARGETS.add(target);
            return true;
        }

        return false;
    }

    @Override
    public boolean canContinueToUse() {
        if (this.kobold.isSleeping() || this.kobold.isThreatened() || !this.kobold.hasPickaxe()) {
            return false;
        }
        if (!this.kobold.isWorkScheduleTime() || this.kobold.isSleepTime()) {
            return false;
        }
        if (this.kobold.isOwned() && this.kobold.getCommandStance() != CommandStance.WORK) {
            return false;
        }
        if (!this.kobold.hasFreeInventorySlot() && this.kobold.needsChestInteraction()) {
            return false;
        }
        if (this.currentMineTarget != null) {
            BlockState s = this.kobold.level().getBlockState(this.currentMineTarget);
            if (s.isAir() || isProtectedInfrastructureBlock(s) || isVillageStructureBlock(s)) {
                return false;
            }
            if (!this.kobold.isOwned() && (isSoilOrPath(s) || isSurfaceBlock(s))) {
                return false;
            }
            return true;
        }
        return !this.connectedVeinQueue.isEmpty();
    }

    @Override
    public void start() {
        this.mineTicks = 0;
        this.pathFailTicks = 0;
        this.kobold.equipBestWorkTool();
        // Solo las mineras conquistadas mantienen la infraestructura del pozo subterráneo
        if (this.kobold.isOwned() && this.kobold.level() instanceof ServerLevel sl) {
            BlockPos zoneCenter = this.getOrEstablishMiningZone(sl);
            if (zoneCenter != null) {
                this.ensureShaftAndPillar(sl, zoneCenter);
            }
        }
        if (this.currentMineTarget != null) {
            BlockPos standPos = this.findStandablePosNear(this.kobold.level(), this.currentMineTarget);
            BlockPos navPos = standPos != null ? standPos : this.currentMineTarget;
            this.navigateTowardsTarget(this.kobold.level(), navPos);
        }
    }

    @Override
    public void stop() {
        if (this.currentMineTarget != null) {
            ACTIVE_MINING_TARGETS.remove(this.currentMineTarget);
            this.currentMineTarget = null;
        }
        this.connectedVeinQueue.clear();
        this.minedPositions.clear();
        this.mineTicks = 0;
        this.pathFailTicks = 0;
        this.searchCooldown = this.kobold.isWorkScheduleTime() ? 2 : 20;
        this.isCaveExplorationMode = false;
        this.caveAnchorPos = null;
        this.kobold.setManualTargetY(null);
    }

    @Override
    public void tick() {
        Level level = this.kobold.level();

        // Pasiva de Minera Maestra (Tier 4): Resistencia preventiva al fuego / lava
        if (this.kobold.getProfessionTier() >= 4 && (this.kobold.isInLava() || this.kobold.isOnFire())) {
            this.kobold.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 80, 0, false, false, false));
        }

        // 1. Auto-rescate si la minera quedó atrapada en un hoyo ciego (no en escaleras)
        this.checkAndRescueIfTrapped(level);

        // Mantenimiento del pilar de apoyo y escaleras de mano del pozo de descenso (SOLO CONQUISTADAS)
        if (this.kobold.isOwned() && this.mineTicks % 20 == 0 && level instanceof ServerLevel sl) {
            BlockPos zoneCenter = this.getOrEstablishMiningZone(level);
            if (zoneCenter != null) {
                this.ensureShaftAndPillar(sl, zoneCenter);
            }
        }

        // Si tenemos vetas conectadas pendientes de picar
        if (this.currentMineTarget == null || level.getBlockState(this.currentMineTarget).isAir()) {
            if (this.currentMineTarget != null) {
                ACTIVE_MINING_TARGETS.remove(this.currentMineTarget);
                this.currentMineTarget = null;
            }
            while (!this.connectedVeinQueue.isEmpty()) {
                BlockPos next = this.connectedVeinQueue.poll();
                if (next != null && !this.minedPositions.contains(next) && !level.getBlockState(next).isAir() && !ACTIVE_MINING_TARGETS.contains(next)) {
                    this.currentMineTarget = next;
                    ACTIVE_MINING_TARGETS.add(next);
                    break;
                }
            }
            if (this.currentMineTarget == null) return;
        }

        // 2. Iluminación preventiva si el nivel de luz cae por debajo de 7
        if (this.torchCooldown <= 0) {
            BlockPos standPos = this.kobold.blockPosition();
            if (level.getMaxLocalRawBrightness(standPos) < 7 && level.getBlockState(standPos).isAir()) {
                if (this.kobold.consumeItem(Items.TORCH, 1) || (this.kobold.isOwned() && !level.canSeeSky(standPos))) {
                    this.kobold.triggerActionAnimation();
                    level.setBlock(standPos, Blocks.TORCH.defaultBlockState(), 3);
                    this.kobold.playSound(SoundEvents.WOOD_PLACE, 1.0F, 1.0F);
                    this.torchCooldown = 80;
                }
            }
        } else {
            this.torchCooldown--;
        }

        // Mineras salvajes NUNCA buscan picar obstáculos ni caminos; van directo al mineral/roca expuesto
        BlockPos blockToMine = !this.kobold.isOwned() ? this.currentMineTarget : resolveBlockToMine(level, this.kobold, this.currentMineTarget);
        if (blockToMine == null) {
            ACTIVE_MINING_TARGETS.remove(this.currentMineTarget);
            this.currentMineTarget = null;
            return;
        }

        this.kobold.getLookControl().setLookAt(
                blockToMine.getX() + 0.5D,
                blockToMine.getY() + 0.5D,
                blockToMine.getZ() + 0.5D,
                30.0F, 30.0F
        );
        double distSqr = this.kobold.distanceToSqr(
                blockToMine.getX() + 0.5D,
                blockToMine.getY() + 0.5D,
                blockToMine.getZ() + 0.5D
        );

        if (distSqr <= 16.0D || (this.kobold.getNavigation().isDone() && distSqr <= 20.0D)) {
            this.pathFailTicks = 0;
            this.kobold.getNavigation().stop();
            this.mineTicks++;

            BlockState state = level.getBlockState(blockToMine);
            boolean isSurface = isSurfaceBlock(state);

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
                this.kobold.playSound(isSurface ? SoundEvents.GRAVEL_HIT : SoundEvents.STONE_HIT, 0.7F, 1.0F);
            }

            int pTier = this.kobold.getProfessionTier();
            int requiredTicks;
            if (isSurface) {
                requiredTicks = pTier >= 4 ? 8 : (pTier == 3 ? 12 : (pTier == 2 ? 14 : 16));
            } else if (state.is(Blocks.DEEPSLATE) || state.is(Blocks.COBBLED_DEEPSLATE)) {
                requiredTicks = pTier >= 4 ? 14 : (pTier == 3 ? 20 : (pTier == 2 ? 24 : 28));
            } else {
                requiredTicks = pTier >= 4 ? 10 : (pTier == 3 ? 14 : (pTier == 2 ? 17 : 20));
            }
            if (this.mineTicks >= requiredTicks) {
                this.mineTicks = 0;
                if (blockToMine.equals(this.currentMineTarget)) {
                    this.mineTargetBlock(level, this.currentMineTarget);
                    this.currentMineTarget = null;
                } else if (this.kobold.isOwned()) {
                    // Picar primero el bloque obstáculo que se interpone (SOLO MINERAS CONQUISTADAS EN MINA SUBTERRÁNEA)
                    this.mineObstacleBlock(level, blockToMine);
                }
            }
        } else {
            this.pathFailTicks++;
            if (this.pathFailTicks > 180) {
                ACTIVE_MINING_TARGETS.remove(this.currentMineTarget);
                this.currentMineTarget = null;
                this.connectedVeinQueue.clear();
                this.pathFailTicks = 0;
                this.searchCooldown = 40;
                this.kobold.getNavigation().stop();
                return;
            }
            if (this.kobold.getNavigation().isDone() || this.pathFailTicks % 25 == 0) {
                BlockPos standPos = this.findStandablePosNear(level, blockToMine);
                BlockPos navPos = standPos != null ? standPos : blockToMine;
                this.navigateTowardsTarget(level, navPos);
            }
        }
    }

    private void navigateTowardsTarget(Level level, BlockPos navPos) {
        double distSq = this.kobold.distanceToSqr(navPos.getX() + 0.5D, navPos.getY(), navPos.getZ() + 0.5D);
        if (distSq > 26.0D * 26.0D) {
            Vec3 dir = new Vec3(navPos.getX() + 0.5D - this.kobold.getX(), 0.0D, navPos.getZ() + 0.5D - this.kobold.getZ());
            double hLen = dir.horizontalDistance();
            if (hLen > 0.1D) {
                Vec3 step = this.kobold.position().add(dir.scale(22.0D / hLen));
                int wy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(step.x), (int) Math.floor(step.z));
                this.kobold.setManualTargetY((double) wy);
                this.kobold.getNavigation().moveTo(step.x, wy, step.z, this.speedModifier);
                return;
            }
        }
        this.kobold.setManualTargetY((double) navPos.getY());
        this.kobold.getNavigation().moveTo(
                navPos.getX() + 0.5D,
                navPos.getY(),
                navPos.getZ() + 0.5D,
                this.speedModifier
        );
    }

    private void mineObstacleBlock(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || isProtectedInfrastructureBlock(state) || isVillageStructureBlock(state) || isSoilOrPath(state)) return;

        if (level instanceof ServerLevel sl) {
            sl.levelEvent(2001, pos, Block.getId(state));
            this.kobold.triggerActionAnimation();
            this.kobold.damagePickaxe(1);
            this.kobold.playSound(SoundEvents.STONE_BREAK, 1.0F, 1.0F);

            ItemStack drop;
            if (isSurfaceBlock(state)) {
                drop = new ItemStack(state.is(Blocks.GRAVEL) ? Items.GRAVEL : (state.is(Blocks.SAND) ? Items.SAND : Items.DIRT));
            } else {
                drop = this.kobold.getMiningTarget().getRepresentativeDrop(state);
            }

            sl.destroyBlock(pos, false);
            ItemStack leftover = this.kobold.getInventory().addItem(drop);
            if (!leftover.isEmpty()) {
                this.kobold.spawnAtLocation(sl, leftover);
            }

            boolean isOre = MinerTargetResource.isAnyOreBlock(state);
            this.kobold.addProfessionXP(isOre ? 3 : 1);
            if (isOre) {
                this.kobold.addTribeProsperity(2);
            }
            this.autoDiscardJunkBlocks(sl);
            this.tryStoreMinedResourcesInVillageChests(sl);
        }
    }

    private void mineTargetBlock(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || isProtectedInfrastructureBlock(state) || isVillageStructureBlock(state)) {
            ACTIVE_MINING_TARGETS.remove(pos);
            return;
        }

        // Mineras salvajes NUNCA minan tierra, césped, caminos ni arena
        if (!this.kobold.isOwned() && (isSoilOrPath(state) || isSurfaceBlock(state))) {
            ACTIVE_MINING_TARGETS.remove(pos);
            return;
        }

        if (level instanceof ServerLevel sl) {
            // Mitigación de riesgos de derrumbe de techo (grava, arena o fluidos)
            BlockPos above = pos.above();
            BlockState aboveState = level.getBlockState(above);
            if (this.kobold.isOwned() && !level.canSeeSky(pos)) {
                if (aboveState.getBlock() instanceof net.minecraft.world.level.block.FallingBlock || aboveState.is(Blocks.GRAVEL) || aboveState.is(Blocks.SAND) || aboveState.is(Blocks.RED_SAND)
                        || aboveState.is(Blocks.LAVA) || aboveState.is(Blocks.WATER) || !aboveState.getFluidState().isEmpty()) {
                    sl.setBlock(above, Blocks.COBBLESTONE.defaultBlockState(), 3);
                } else if (aboveState.canBeReplaced() && !aboveState.isAir()) {
                    sl.destroyBlock(above, true);
                }
            }

            sl.levelEvent(2001, pos, Block.getId(state));
            this.kobold.triggerActionAnimation();
            this.minedPositions.add(pos.immutable());
            ACTIVE_MINING_TARGETS.remove(pos);

            ItemStack drop;
            int xpEarned;
            if (isSurfaceBlock(state)) {
                if (state.is(Blocks.SAND) || state.is(Blocks.RED_SAND)) drop = new ItemStack(Items.SAND);
                else if (state.is(Blocks.GRAVEL)) drop = new ItemStack(Items.GRAVEL);
                else if (state.is(Blocks.CLAY)) drop = new ItemStack(Items.CLAY_BALL, 4);
                else drop = new ItemStack(Items.DIRT);

                xpEarned = 1;
                this.kobold.damageShovel(1);
                this.kobold.playSound(SoundEvents.GRAVEL_BREAK, 1.0F, 1.0F);
            } else {
                drop = this.kobold.getMiningTarget().getRepresentativeDrop(state);
                this.kobold.damagePickaxe(1);
                this.kobold.playSound(SoundEvents.STONE_BREAK, 1.0F, 1.0F);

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

                // Vein Mining: Vetas en 26 direcciones 3D completas (evita perder bloques diagonales)
                if (MinerTargetResource.isAnyOreBlock(state)) {
                    BlockPos.MutableBlockPos npos = new BlockPos.MutableBlockPos();
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dy = -1; dy <= 1; dy++) {
                            for (int dz = -1; dz <= 1; dz++) {
                                if (dx == 0 && dy == 0 && dz == 0) continue;
                                npos.set(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz);
                                if (!this.minedPositions.contains(npos) && !ACTIVE_MINING_TARGETS.contains(npos) && level.getBlockState(npos).is(state.getBlock())) {
                                    // Para mineras salvajes, solo seguir la veta si sigue estando en superficie expuesta
                                    if (!this.kobold.isOwned()) {
                                        int surfY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, npos.getX(), npos.getZ());
                                        if (npos.getY() < surfY - 1 || !hasExposedAirFace(level, npos)) {
                                            continue;
                                        }
                                    }
                                    this.connectedVeinQueue.add(npos.immutable());
                                }
                            }
                        }
                    }
                }
            }

            sl.destroyBlock(pos, false);

            // Almacenar recurso en inventario
            ItemStack leftover = this.kobold.getInventory().addItem(drop);
            if (!leftover.isEmpty()) {
                this.kobold.spawnAtLocation(sl, leftover);
            }

            this.kobold.addProfessionXP(xpEarned);
            if (MinerTargetResource.isAnyOreBlock(state)) {
                this.kobold.addTribeProsperity(2);
            }

            // Descarte automático seguro de escombros arrojándolos al suelo si el inventario se llena
            this.autoDiscardJunkBlocks(sl);

            // Mantenimiento de pilar de apoyo y escaleras al picar bloques del pozo (SOLO CONQUISTADAS)
            if (this.kobold.isOwned()) {
                BlockPos zoneCenter = this.getOrEstablishMiningZone(level);
                if (zoneCenter != null) {
                    this.ensureShaftAndPillar(sl, zoneCenter);
                }
            }

            // Almacenar recursos en los cofres comunales si acumula buena cantidad
            this.tryStoreMinedResourcesInVillageChests(sl);
        }
    }

    private void autoDiscardJunkBlocks(ServerLevel sl) {
        int occupiedSlots = 0;
        int totalSlots = this.kobold.getInventory().getContainerSize();
        for (int i = 0; i < totalSlots; i++) {
            if (!this.kobold.getInventory().getItem(i).isEmpty()) occupiedSlots++;
        }

        if (occupiedSlots >= totalSlots) {
            for (int i = 0; i < totalSlots; i++) {
                ItemStack stack = this.kobold.getInventory().getItem(i);
                if (stack.is(Items.TUFF) || stack.is(Items.DIORITE) || stack.is(Items.ANDESITE) || stack.is(Items.GRANITE)) {
                    ItemStack dropped = this.kobold.getInventory().removeItem(i, stack.getCount());
                    if (!dropped.isEmpty()) {
                        this.kobold.spawnAtLocation(sl, dropped);
                    }
                    break;
                }
            }
        }
    }

    /**
     * Búsqueda estratégica de bloques a picar para Mineras Conquistadas:
     * 1. Pozo seguro 1x2 con pilar de apoyo y escaleras hasta la cota Y objetivo.
     * 2. Galería en cruz 3x3 en la cota Y objetivo (protegiendo el pilar de apoyo).
     * 3. Ramas laterales de 1x2 cada 3 bloques a los lados (Branch Mining).
     */
    private @Nullable BlockPos findNextStrategicBlock(Level level, BlockPos zoneCenter) {
        int targetOptimalY = this.getTargetOptimalY(level, zoneCenter);

        // Fase A: Descenso seguro en 1x2 hasta targetOptimalY con pilar de apoyo y escaleras
        BlockPos nextShaftBlock = this.findNextShaftBlock(level, zoneCenter, targetOptimalY);
        if (nextShaftBlock != null) {
            return nextShaftBlock;
        }

        // Fase B: Galería en Cruz 3x3 en la cota targetOptimalY
        BlockPos nextCrossBlock = this.findNextCrossTunnelBlock(level, zoneCenter, targetOptimalY, 20);
        if (nextCrossBlock != null) {
            return nextCrossBlock;
        }

        // Fase C: Ramas laterales 1x2 (Branch Mining) a lo largo de la cruz
        BlockPos nextBranchBlock = this.findNextBranchBlock(level, zoneCenter, targetOptimalY, 20, 10);
        if (nextBranchBlock != null) {
            return nextBranchBlock;
        }

        return null;
    }

    private int getTargetOptimalY(Level level, BlockPos zoneCenter) {
        MinerMiningMode mode = this.kobold.getMiningMode();
        MinerTargetResource target = this.kobold.getMiningTarget();

        if (mode == MinerMiningMode.SPECIALIZED || target != MinerTargetResource.ALL) {
            return target.getOptimalY(level, zoneCenter);
        }
        return -58;
    }

    /**
     * Protege el pilar de apoyo y la columna de escaleras para que NUNCA sean seleccionados como bloques a minar.
     */
    public static boolean isPillarOrLadderInfrastructure(int tx, int tz, BlockPos zoneCenter) {
        int cx = zoneCenter.getX();
        int cz = zoneCenter.getZ();
        // Columna del pilar de apoyo: (cx, cz - 1)
        // Columna de escaleras de mano: (cx, cz)
        return tx == cx && (tz == cz - 1 || tz == cz);
    }

    /**
     * Descenso seguro en pozo 1x2:
     * - Pilar de Apoyo (Cobblestone): (cx, y, cz - 1) -> NUNCA se pica
     * - Columna de Escaleras (Ladders): (cx, y, cz)
     * - Columna de Descenso: (cx, y, cz + 1)
     */
    private @Nullable BlockPos findNextShaftBlock(Level level, BlockPos zoneCenter, int targetY) {
        int cx = zoneCenter.getX();
        int cz = zoneCenter.getZ();
        int surfaceGroundY = zoneCenter.getY() - 1;

        // Si estamos explorando una cueva natural interceptada durante la excavación:
        if (this.isCaveExplorationMode && this.caveAnchorPos != null) {
            BlockPos caveOre = this.findNearbyCaveOre(level, this.caveAnchorPos);
            if (caveOre != null && !ACTIVE_MINING_TARGETS.contains(caveOre)) {
                return caveOre;
            }
            this.isCaveExplorationMode = false;
            this.caveAnchorPos = null;
        }

        BlockPos.MutableBlockPos posLadder = new BlockPos.MutableBlockPos(cx, surfaceGroundY, cz);
        BlockPos.MutableBlockPos posDescent = new BlockPos.MutableBlockPos(cx, surfaceGroundY, cz + 1);

        // Recorrer el pozo desde la superficie (surfaceGroundY) hacia abajo hasta targetY
        for (int y = surfaceGroundY; y >= targetY; y--) {
            posLadder.setY(y);
            posDescent.setY(y);

            BlockState stateLadder = level.getBlockState(posLadder);
            BlockState stateDescent = level.getBlockState(posDescent);

            boolean ladderNeedsDig = !stateLadder.isAir() && !isProtectedInfrastructureBlock(stateLadder) && !stateLadder.canBeReplaced();
            boolean descentNeedsDig = !stateDescent.isAir() && !isProtectedInfrastructureBlock(stateDescent) && !stateDescent.canBeReplaced();

            // Si este nivel y todavía tiene roca/tierra sólida sin excavar:
            if (ladderNeedsDig || descentNeedsDig) {
                // 1. Detección y sellado de líquidos peligrosos (agua o lava)
                if (this.handleLiquidHazard(level, posLadder) || this.handleLiquidHazard(level, posDescent)) {
                    return null;
                }

                // 2. Detección de cueva o caída libre de más de 3 bloques (estrictamente bajo tierra: y < surfaceGroundY - 2)
                if (y < surfaceGroundY - 2 && this.detectFallHazard(level, y, cx, cz)) {
                    if (level instanceof ServerLevel sl) {
                        this.handleCaveDropAndBuildPillar(sl, y, cx, cz);
                    }
                    this.isCaveExplorationMode = true;
                    this.caveAnchorPos = new BlockPos(cx, y, cz);
                    BlockPos caveOre = this.findNearbyCaveOre(level, this.caveAnchorPos);
                    if (caveOre != null && !ACTIVE_MINING_TARGETS.contains(caveOre)) {
                        return caveOre;
                    }
                }

                // Seleccionar qué bloque excavar en este nivel y
                BlockPos feetPos = this.kobold.blockPosition().below();

                // Priorizar posDescent (la columna libre) para mantener suelo donde posarse mientras pica
                if (descentNeedsDig && !posDescent.equals(feetPos) && !ACTIVE_MINING_TARGETS.contains(posDescent)) {
                    return posDescent.immutable();
                }
                if (ladderNeedsDig && !posLadder.equals(feetPos) && !ACTIVE_MINING_TARGETS.contains(posLadder)) {
                    return posLadder.immutable();
                }
                if (descentNeedsDig && !ACTIVE_MINING_TARGETS.contains(posDescent)) {
                    return posDescent.immutable();
                }
                if (ladderNeedsDig && !ACTIVE_MINING_TARGETS.contains(posLadder)) {
                    return posLadder.immutable();
                }

                return null;
            }
        }

        return null;
    }

    private boolean handleLiquidHazard(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.is(Blocks.LAVA) || state.is(Blocks.WATER) || !state.getFluidState().isEmpty()) {
            if (level instanceof ServerLevel sl) {
                // Sellar bloques vecinos con fluido sin taponar permanentemente el pozo con Cobblestone
                for (Direction dir : Direction.Plane.HORIZONTAL) {
                    BlockPos adj = pos.relative(dir);
                    BlockState adjState = sl.getBlockState(adj);
                    if (adjState.is(Blocks.LAVA) || adjState.is(Blocks.WATER) || !adjState.getFluidState().isEmpty()) {
                        sl.setBlock(adj, Blocks.COBBLESTONE.defaultBlockState(), 3);
                    }
                }
                BlockPos below = pos.below();
                BlockState belowState = sl.getBlockState(below);
                if (belowState.is(Blocks.LAVA) || belowState.is(Blocks.WATER) || !belowState.getFluidState().isEmpty()) {
                    sl.setBlock(below, Blocks.COBBLESTONE.defaultBlockState(), 3);
                }
                sl.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                this.kobold.playSound(SoundEvents.LAVA_EXTINGUISH, 0.8F, 1.2F);
            }
            return true;
        }
        return false;
    }

    private boolean detectFallHazard(Level level, int currentY, int cx, int cz) {
        int airGap = 0;
        for (int y = currentY - 1; y >= currentY - 5; y--) {
            BlockPos p = new BlockPos(cx, y, cz);
            if (level.getBlockState(p).isAir() || level.getBlockState(p).canBeReplaced()) {
                airGap++;
            } else {
                break;
            }
        }
        return airGap >= 3;
    }

    /**
     * Construye un soporte vertical (Pilar de Cobblestone) con escaleras de mano adosadas
     * a través de una cavidad abierta de cueva hasta tocar el piso seguro, y despliega una plataforma de 3x3.
     */
    private void handleCaveDropAndBuildPillar(ServerLevel sl, int startY, int cx, int cz) {
        int caveFloorY = startY - 1;
        while (caveFloorY > sl.getMinY() + 5) {
            BlockPos check = new BlockPos(cx, caveFloorY, cz);
            if (sl.getBlockState(check).isSolid()) {
                break;
            }
            caveFloorY--;
        }

        // Construir el pilar de apoyo y colocar escaleras a través de la cavidad de aire de la cueva
        for (int y = caveFloorY + 1; y <= startY; y++) {
            BlockPos pillar = new BlockPos(cx, y, cz - 1);
            BlockPos ladder = new BlockPos(cx, y, cz);
            BlockPos access = new BlockPos(cx, y, cz + 1);

            sl.setBlock(pillar, Blocks.COBBLESTONE.defaultBlockState(), 3);
            if (!sl.getBlockState(ladder).is(Blocks.LADDER)) {
                sl.setBlock(ladder, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH), 3);
            }
            BlockState aState = sl.getBlockState(access);
            if (!aState.isAir()) {
                if (!aState.getFluidState().isEmpty() || aState.is(Blocks.WATER) || aState.is(Blocks.LAVA)) {
                    sl.setBlock(access, Blocks.AIR.defaultBlockState(), 3);
                } else {
                    sl.destroyBlock(access, !aState.canBeReplaced());
                }
            }
        }

        // Plataforma de seguridad de 3x3 en el piso de la cueva alrededor del pilar
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 2; dz++) {
                BlockPos floorPos = new BlockPos(cx + dx, caveFloorY, cz + dz);
                BlockState s = sl.getBlockState(floorPos);
                if (s.isAir() || s.is(Blocks.LAVA) || s.is(Blocks.WATER) || !s.getFluidState().isEmpty()) {
                    sl.setBlock(floorPos, Blocks.COBBLESTONE.defaultBlockState(), 3);
                }
            }
        }
        BlockPos caveTorch = new BlockPos(cx + 1, caveFloorY + 1, cz + 1);
        if (sl.getBlockState(caveTorch).isAir()) {
            sl.setBlock(caveTorch, Blocks.TORCH.defaultBlockState(), 3);
        }
    }

    private @Nullable BlockPos findNearbyCaveOre(Level level, BlockPos anchor) {
        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();
        for (int dx = -8; dx <= 8; dx++) {
            for (int dy = -4; dy <= 4; dy++) {
                for (int dz = -8; dz <= 8; dz++) {
                    mpos.set(anchor.getX() + dx, anchor.getY() + dy, anchor.getZ() + dz);
                    if (ACTIVE_MINING_TARGETS.contains(mpos)) continue;
                    BlockState s = level.getBlockState(mpos);
                    if (this.isAllowedOre(s)) {
                        return mpos.immutable();
                    }
                }
            }
        }
        return null;
    }

    /**
     * Galería en Cruz 3x3 en la cota óptima targetY:
     * 4 túneles cardinales (Norte, Sur, Este, Oeste) de 3x3.
     * Excluye expresamente el Pilar de Apoyo (cz - 1) y las Escaleras (cz).
     */
    private @Nullable BlockPos findNextCrossTunnelBlock(Level level, BlockPos center, int targetY, int maxDist) {
        Direction[] cardinals = new Direction[] { Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST };

        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();
        for (int dist = 1; dist <= maxDist; dist++) {
            for (Direction dir : cardinals) {
                int baseX = center.getX() + dir.getStepX() * dist;
                int baseZ = center.getZ() + dir.getStepZ() * dist;

                Direction perp = dir.getClockWise();
                for (int pOffset = -1; pOffset <= 1; pOffset++) {
                    for (int dy = 0; dy <= 2; dy++) {
                        int tx = baseX + perp.getStepX() * pOffset;
                        int ty = targetY + dy;
                        int tz = baseZ + perp.getStepZ() * pOffset;

                        // ¡BLINDAJE TOTAL: NUNCA PICAR EL PILAR DE APOYO NI LA ESCALERA!
                        if (isPillarOrLadderInfrastructure(tx, tz, center)) {
                            continue;
                        }

                        mpos.set(tx, ty, tz);
                        if (ACTIVE_MINING_TARGETS.contains(mpos)) {
                            continue;
                        }
                        BlockState state = level.getBlockState(mpos);
                        if (this.isExcavatableInTunnel(state)) {
                            return mpos.immutable();
                        }
                    }
                }
            }
        }
        return null;
    }

    /**
     * Ramas laterales de 1x2 (Branch Mining) a lo largo de cada brazo de la cruz:
     * Se abren cada 3 bloques de separación a los lados de la cruz 3x3.
     */
    private @Nullable BlockPos findNextBranchBlock(Level level, BlockPos center, int targetY, int maxDist, int branchLen) {
        Direction[] cardinals = new Direction[] { Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST };

        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();
        for (int dist = 4; dist <= maxDist; dist += 4) {
            for (Direction mainDir : cardinals) {
                int branchOriginX = center.getX() + mainDir.getStepX() * dist;
                int branchOriginZ = center.getZ() + mainDir.getStepZ() * dist;

                Direction[] sides = new Direction[] { mainDir.getClockWise(), mainDir.getCounterClockWise() };
                for (Direction side : sides) {
                    for (int bStep = 2; bStep <= branchLen; bStep++) {
                        int tx = branchOriginX + side.getStepX() * bStep;
                        int tz = branchOriginZ + side.getStepZ() * bStep;

                        if (isPillarOrLadderInfrastructure(tx, tz, center)) {
                            continue;
                        }

                        for (int dy = 0; dy <= 1; dy++) {
                            mpos.set(tx, targetY + dy, tz);
                            if (ACTIVE_MINING_TARGETS.contains(mpos)) {
                                continue;
                            }
                            BlockState state = level.getBlockState(mpos);
                            if (this.isExcavatableInTunnel(state)) {
                                return mpos.immutable();
                            }
                        }
                    }
                }
            }
        }
        return null;
    }

    /**
     * Búsqueda para Minera Salvaje:
     * Minería estrictamente de superficie en la periferia exterior de la aldea (afloramientos rocosos y vetas expuestas).
     * Solo extrae Carbón, Hierro y Piedra (esta última con cuota baja < 32 adoquines).
     * NUNCA mina dentro de la aldea (mínimo 42 bloques de la fogata central / parcelas).
     * NUNCA pica tierra, césped, caminos de tierra ni arena.
     * NUNCA crea minas, ni pozos, ni pilares de apoyo, ni escaleras.
     */
    private @Nullable BlockPos findNextWildSurfaceBlock(Level level) {
        BlockPos villageCenter = this.kobold.getCampCenterPos();
        AbstractTribalEntity queen = this.kobold.isAnyQueen() ? this.kobold : this.kobold.getTribeQueen();
        if (queen != null && queen.getCampCenterPos() != null) {
            villageCenter = queen.getCampCenterPos();
        }

        // Si aún no se conoce la fogata central de la aldea, buscarla en el entorno cercano
        if (villageCenter == null || villageCenter.equals(this.kobold.blockPosition())) {
            BlockPos mobPos = this.kobold.blockPosition();
            for (BlockPos cp : BlockPos.betweenClosed(mobPos.offset(-48, -10, -48), mobPos.offset(48, 10, 48))) {
                BlockState bs = level.getBlockState(cp);
                if (bs.is(Blocks.CAMPFIRE) || bs.is(Blocks.SOUL_CAMPFIRE)) {
                    this.kobold.setCampCenterPos(cp.immutable());
                    villageCenter = cp.immutable();
                    break;
                }
            }
        }

        if (villageCenter == null) {
            villageCenter = this.kobold.blockPosition();
        }

        int cobbleCount = 0;
        for (int i = 0; i < this.kobold.getInventory().getContainerSize(); i++) {
            ItemStack stack = this.kobold.getInventory().getItem(i);
            if (stack.is(Items.COBBLESTONE) || stack.is(Items.COBBLED_DEEPSLATE)) {
                cobbleCount += stack.getCount();
            }
        }
        boolean needMoreStone = cobbleCount < 32;

        BlockPos currentFeet = this.kobold.blockPosition().below();
        BlockPos mobPos = this.kobold.blockPosition();

        BlockPos bestIron = null;
        double bestIronDist = Double.MAX_VALUE;
        BlockPos bestCoal = null;
        double bestCoalDist = Double.MAX_VALUE;
        BlockPos bestStone = null;
        double bestStoneDist = Double.MAX_VALUE;

        // Explorar afloramientos en la periferia de la aldea (entre 24 y 56 bloques del centro)
        // sin entrar en parcelas ni dañar estructuras
        int baseAngle = this.kobold.getVillageOrientationAngle();
        int[] distances = new int[] { 24, 32, 40, 48, 56 };
        int[] angleSteps = new int[] { 0, 30, 60, 90, 120, 150, 180, 210, 240, 270, 300, 330 };

        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();

        for (int dist : distances) {
            for (int angleOffset : angleSteps) {
                int angle = (baseAngle + angleOffset) % 360;
                double rad = Math.toRadians(angle);
                int sectorX = villageCenter.getX() + (int) Math.round(dist * Math.sin(rad));
                int sectorZ = villageCenter.getZ() - (int) Math.round(dist * Math.cos(rad));

                // Escanear una pequeña cuadrícula alrededor del punto periférico
                for (int dx = -2; dx <= 2; dx += 2) {
                    for (int dz = -2; dz <= 2; dz += 2) {
                        int cx = sectorX + dx;
                        int cz = sectorZ + dz;

                        // Blindaje absoluto: Fuera del perímetro urbano y de cualquier parcela o edificación
                        double distFromCenterSq = (double) (cx - villageCenter.getX()) * (cx - villageCenter.getX())
                                + (double) (cz - villageCenter.getZ()) * (cz - villageCenter.getZ());
                        if (distFromCenterSq < 22.0D * 22.0D) {
                            continue; // Demasiado cerca del centro de la aldea
                        }

                        if (this.kobold.isPosNearAnyVillagePlot(cx, cz, 12)) {
                            continue; // Cerca de alguna edificación o parcela
                        }
                        if (this.kobold.isPosInsideAnyOccupiedPlot(cx, cz)) {
                            continue;
                        }

                        // Evitar biomas acuáticos
                        mpos.set(cx, 64, cz);
                        if (level.getBiome(mpos).is(BiomeTags.IS_OCEAN) || level.getBiome(mpos).is(BiomeTags.IS_RIVER)) {
                            continue;
                        }

                        int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz);
                        if (surfaceY < level.getMinY() + 10) continue;

                        mpos.set(cx, surfaceY, cz);
                        while (mpos.getY() > level.getMinY() && (level.getBlockState(mpos).isAir()
                                || level.getBlockState(mpos).canBeReplaced()
                                || level.getBlockState(mpos).is(BlockTags.LEAVES))) {
                            mpos.move(Direction.DOWN);
                        }

                        int topSolidY = mpos.getY();
                        if (topSolidY < level.getSeaLevel() - 5 || topSolidY < level.getMinY() + 5) continue;

                        // Evaluar afloramientos rocosos expuestos en superficie o laderas cercanas
                        for (int y = topSolidY; y >= Math.max(level.getMinY() + 5, topSolidY - 4); y--) {
                            mpos.set(cx, y, cz);
                            if (mpos.equals(currentFeet)) continue;
                            if (ACTIVE_MINING_TARGETS.contains(mpos)) continue;

                            BlockState state = level.getBlockState(mpos);

                            // ¡PROHIBIDO TERMINANTEMENTE PICAR TIERRA, CÉSPED, CAMINOS DE TIERRA, ARENA O GRAVA!
                            if (isSoilOrPath(state) || isSurfaceBlock(state)) continue;
                            if (state.isAir() || state.is(Blocks.BEDROCK)) continue;
                            if (!state.getFluidState().isEmpty() || state.is(Blocks.WATER) || state.is(Blocks.LAVA)) continue;
                            if (isProtectedInfrastructureBlock(state) || isVillageStructureBlock(state)) continue;
                            if (hasAdjacentFluid(level, mpos)) continue;

                            double distToMob = mobPos.distSqr(mpos);

                            // Prioridad 1: Hierro (Vetas expuestas al aire)
                            if (state.is(Blocks.IRON_ORE) || state.is(Blocks.DEEPSLATE_IRON_ORE)) {
                                if (hasExposedAirFace(level, mpos) && distToMob < bestIronDist) {
                                    bestIronDist = distToMob;
                                    bestIron = mpos.immutable();
                                    if (bestIronDist <= 256.0D) {
                                        return bestIron; // Salida temprana si está a menos de 16 bloques
                                    }
                                }
                            }
                            // Prioridad 2: Carbón (Vetas expuestas al aire)
                            else if (state.is(Blocks.COAL_ORE) || state.is(Blocks.DEEPSLATE_COAL_ORE)) {
                                if (hasExposedAirFace(level, mpos) && distToMob < bestCoalDist) {
                                    bestCoalDist = distToMob;
                                    bestCoal = mpos.immutable();
                                }
                            }
                            // Prioridad 3: Piedra natural (Afloramientos en acantilados o laderas, solo si necesita adoquín)
                            else if (needMoreStone && isStoneBlock(state)) {
                                if (hasHorizontalAirExposure(level, mpos) && distToMob < bestStoneDist) {
                                    bestStoneDist = distToMob;
                                    bestStone = mpos.immutable();
                                }
                            }
                        }
                    }
                }
            }
        }

        if (bestIron != null) return bestIron;
        if (bestCoal != null) return bestCoal;
        return bestStone;
    }

    private static boolean isStoneBlock(BlockState state) {
        return state.is(Blocks.STONE) || state.is(Blocks.DEEPSLATE)
                || state.is(Blocks.ANDESITE) || state.is(Blocks.DIORITE)
                || state.is(Blocks.GRANITE) || state.is(Blocks.TUFF);
    }

    public static boolean hasHorizontalAirExposure(Level level, BlockPos pos) {
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockState neighbor = level.getBlockState(pos.relative(dir));
            if (neighbor.isAir() || neighbor.canBeReplaced()) {
                return true;
            }
        }
        return false;
    }

    public static boolean hasExposedAirFace(Level level, BlockPos pos) {
        for (Direction dir : Direction.values()) {
            BlockState neighbor = level.getBlockState(pos.relative(dir));
            if (neighbor.isAir() || neighbor.canBeReplaced()) {
                return true;
            }
        }
        return false;
    }

    public static boolean hasAdjacentFluid(Level level, BlockPos pos) {
        for (Direction dir : Direction.values()) {
            BlockState neighbor = level.getBlockState(pos.relative(dir));
            if (!neighbor.getFluidState().isEmpty() || neighbor.is(Blocks.WATER) || neighbor.is(Blocks.LAVA)) {
                return true;
            }
        }
        return false;
    }

    private boolean isExcavatableInTunnel(BlockState state) {
        if (state.isAir() || state.is(Blocks.BEDROCK) || state.is(Blocks.WATER) || state.is(Blocks.LAVA) || !state.getFluidState().isEmpty()) {
            return false;
        }
        if (isProtectedInfrastructureBlock(state)) return false;
        if (isVillageStructureBlock(state)) return false;
        return isStoneOrOreBlock(state) || isSurfaceBlock(state);
    }

    private boolean isAllowedOre(BlockState state) {
        if (state.isAir() || state.is(Blocks.WATER) || state.is(Blocks.LAVA) || !state.getFluidState().isEmpty()) return false;
        if (!this.kobold.isOwned()) {
            return state.is(Blocks.COAL_ORE) || state.is(Blocks.IRON_ORE);
        }
        return this.kobold.getMiningTarget().matchesBlock(state);
    }

    /**
     * Mantiene y garantiza el Pilar de Apoyo (Cobblestone) y las Escaleras de Mano (Ladders)
     * a lo largo de todo el tramo del pozo que ya ha sido excavado, desde el fondo actual
     * hasta la superficie, sin crear pilares en el cielo ni alterar bloques por encima del suelo.
     */
    private void ensureShaftAndPillar(ServerLevel sl, BlockPos zoneCenter) {
        int cx = zoneCenter.getX();
        int cz = zoneCenter.getZ();
        int surfaceGroundY = zoneCenter.getY() - 1;

        // Encontrar la cota excavada más profunda actual
        int lowestExcavatedY = surfaceGroundY;
        BlockPos.MutableBlockPos posLadder = new BlockPos.MutableBlockPos(cx, surfaceGroundY, cz);
        BlockPos.MutableBlockPos posDescent = new BlockPos.MutableBlockPos(cx, surfaceGroundY, cz + 1);

        while (lowestExcavatedY > sl.getMinY() + 5) {
            posLadder.setY(lowestExcavatedY);
            posDescent.setY(lowestExcavatedY);

            BlockState sL = sl.getBlockState(posLadder);
            BlockState sD = sl.getBlockState(posDescent);

            boolean isExcavated = sL.is(BlockTags.CLIMBABLE)
                    || ((sL.isAir() || sL.canBeReplaced()) && (sD.isAir() || sD.canBeReplaced()));

            if (!isExcavated) {
                break;
            }
            lowestExcavatedY--;
        }

        // Si aún no se ha excavado nada bajo la superficie, no hay nada que construir
        if (lowestExcavatedY >= surfaceGroundY) {
            return;
        }

        BlockPos.MutableBlockPos pillarPos = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos ladderPos = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos accessPos = new BlockPos.MutableBlockPos();

        // Construir pilar y escaleras estrictamente en los niveles excavados (desde lowestExcavatedY + 1 hasta surfaceGroundY)
        for (int y = lowestExcavatedY + 1; y <= surfaceGroundY; y++) {
            pillarPos.set(cx, y, cz - 1);
            ladderPos.set(cx, y, cz);
            accessPos.set(cx, y, cz + 1);

            // 1. Pilar de Apoyo sólido continuo
            BlockState pState = sl.getBlockState(pillarPos);
            if (!pState.isSolid() || pState.canBeReplaced() || pState.is(BlockTags.LEAVES)) {
                sl.setBlock(pillarPos, Blocks.COBBLESTONE.defaultBlockState(), 3);
            }

            // 2. Escalera de Mano adosada a la cara SUR del pilar
            BlockState lState = sl.getBlockState(ladderPos);
            if (!lState.is(Blocks.LADDER)) {
                if (lState.is(Blocks.LAVA)) {
                    sl.setBlock(ladderPos, Blocks.AIR.defaultBlockState(), 3);
                } else if (!lState.isAir() && !lState.canBeReplaced()) {
                    sl.destroyBlock(ladderPos, true);
                }
                sl.setBlock(ladderPos, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH), 3);
            }

            // 3. Espacio despejado frente a la escalera para que la kobold transite
            BlockState aState = sl.getBlockState(accessPos);
            if (!aState.isAir()) {
                if (!aState.getFluidState().isEmpty() || aState.is(Blocks.WATER) || aState.is(Blocks.LAVA)) {
                    sl.setBlock(accessPos, Blocks.AIR.defaultBlockState(), 3);
                } else {
                    boolean drop = !aState.canBeReplaced();
                    sl.destroyBlock(accessPos, drop);
                }
            }
        }

        // Iluminación sutil en superficie (a nivel de suelo) junto a la entrada del pozo
        BlockPos surfaceTorch = new BlockPos(cx + 1, surfaceGroundY + 1, cz);
        if (sl.getBlockState(surfaceTorch).isAir() && sl.getBlockState(surfaceTorch.below()).isSolid()) {
            sl.setBlock(surfaceTorch, Blocks.TORCH.defaultBlockState(), 3);
        }
    }

    private void tryStoreMinedResourcesInVillageChests(ServerLevel sl) {
        int mineralAndStoneCount = 0;
        for (int i = 0; i < this.kobold.getInventory().getContainerSize(); i++) {
            ItemStack stack = this.kobold.getInventory().getItem(i);
            if (stack.is(Items.COBBLESTONE) || stack.is(Items.COBBLED_DEEPSLATE) || stack.is(Items.COAL)
                    || stack.is(Items.RAW_IRON) || stack.is(Items.RAW_COPPER) || stack.is(Items.RAW_GOLD)
                    || stack.is(Items.DIAMOND) || stack.is(Items.REDSTONE) || stack.is(Items.LAPIS_LAZULI)
                    || stack.is(Items.EMERALD) || stack.is(Items.GRANITE) || stack.is(Items.DIORITE)
                    || stack.is(Items.ANDESITE) || stack.is(Items.TUFF) || stack.is(Items.CALCITE)) {
                mineralAndStoneCount += stack.getCount();
            }
        }
        if (mineralAndStoneCount < 16) return;

        BlockPos center = this.kobold.getCampCenterPos();
        BlockPos chestPos = this.kobold.findNearbyUniqueChests(sl, center != null ? center : this.kobold.blockPosition(), 48, 12)
                .stream().findFirst().orElse(null);

        if (chestPos != null) {
            double distSq = this.kobold.distanceToSqr(chestPos.getX() + 0.5D, chestPos.getY() + 0.5D, chestPos.getZ() + 0.5D);
            // Solo deposita directamente si ya se encuentra al alcance del cofre.
            // Si está lejos, KoboldChestGoal se encarga de caminar sin interferir ni causar stuttering.
            if (distSq <= 16.0D) {
                Container chest = KoboldGirlEntity.getChestContainer(sl, chestPos);
                if (chest != null) {
                    for (int i = 0; i < this.kobold.getInventory().getContainerSize(); i++) {
                        ItemStack stack = this.kobold.getInventory().getItem(i);
                        if (stack.is(Items.COBBLESTONE) || stack.is(Items.COBBLED_DEEPSLATE) || stack.is(Items.COAL)
                                || stack.is(Items.RAW_IRON) || stack.is(Items.RAW_COPPER) || stack.is(Items.RAW_GOLD)
                                || stack.is(Items.DIAMOND) || stack.is(Items.REDSTONE) || stack.is(Items.LAPIS_LAZULI)
                                || stack.is(Items.EMERALD) || stack.is(Items.GRANITE) || stack.is(Items.DIORITE)
                                || stack.is(Items.ANDESITE) || stack.is(Items.TUFF) || stack.is(Items.CALCITE)) {
                            ItemStack leftover = KoboldGirlEntity.addItemToContainer(chest, stack);
                            this.kobold.getInventory().setItem(i, leftover);
                        }
                    }
                    chest.setChanged();
                    this.kobold.playSound(SoundEvents.CHEST_CLOSE, 0.7F, 1.0F);
                    this.kobold.setManualTargetY(null);
                }
            }
        }
    }

    private void checkAndRescueIfTrapped(Level level) {
        BlockPos feet = this.kobold.blockPosition();

        // Si está en una escalera o inmediatamente encima de una escalera, no está atrapada
        if (level.getBlockState(feet).is(BlockTags.CLIMBABLE) || level.getBlockState(feet.above()).is(BlockTags.CLIMBABLE) || level.getBlockState(feet.below()).is(BlockTags.CLIMBABLE)) {
            this.stuckTicks = 0;
            this.lastStuckPos = null;
            return;
        }

        boolean north = com.newcolleague.mod.NewColleagueMod.blocksMotion(level.getBlockState(feet.north()));
        boolean south = com.newcolleague.mod.NewColleagueMod.blocksMotion(level.getBlockState(feet.south()));
        boolean east = com.newcolleague.mod.NewColleagueMod.blocksMotion(level.getBlockState(feet.east()));
        boolean west = com.newcolleague.mod.NewColleagueMod.blocksMotion(level.getBlockState(feet.west()));

        if (north && south && east && west && com.newcolleague.mod.NewColleagueMod.blocksMotion(level.getBlockState(feet.below()))) {
            if (feet.equals(this.lastStuckPos)) {
                this.stuckTicks++;
            } else {
                this.lastStuckPos = feet;
                this.stuckTicks = 1;
            }

            if (this.stuckTicks >= 40) {
                if (level instanceof ServerLevel sl) {
                    BlockPos aboveHead = feet.above(2);
                    if (sl.getBlockState(aboveHead).isAir()) {
                        this.kobold.setPos(this.kobold.getX(), feet.getY() + 1.0D, this.kobold.getZ());
                        this.kobold.triggerActionAnimation();
                        sl.setBlock(feet, Blocks.COBBLESTONE.defaultBlockState(), 3);
                        this.kobold.playSound(SoundEvents.STONE_PLACE, 1.0F, 1.0F);
                        this.stuckTicks = 0;
                        this.lastStuckPos = null;
                    }
                }
            }
        } else {
            this.stuckTicks = 0;
            this.lastStuckPos = null;
        }
    }

    private @Nullable BlockPos getOrEstablishMiningZone(Level level) {
        BlockPos existing = this.kobold.getMiningZonePos();
        if (existing != null) {
            if (this.isExistingMiningZoneValid(level, existing)) {
                return existing;
            }
            // Si la zona guardada colisionaba con agua o construcciones, descartarla
            this.kobold.setMiningZonePos(null);
        }

        BlockPos center = this.kobold.getCampCenterPos();
        if (center == null) center = this.kobold.blockPosition();

        int baseAngle = this.kobold.getVillageOrientationAngle();
        // Distancias seguras en la periferia exterior de la aldea (fuera del perímetro urbano de 36 a 48 bloques)
        int[] distances = new int[] { 36, 44, 52, 60, 28 };
        int[] angleOffsets = new int[] { 270, 90, 180, 0, 315, 225, 135, 45 };

        for (int dist : distances) {
            for (int offset : angleOffsets) {
                int testAngle = (baseAngle + offset) % 360;
                double rad = Math.toRadians(testAngle);
                int tx = center.getX() + (int) Math.round(dist * Math.sin(rad));
                int tz = center.getZ() - (int) Math.round(dist * Math.cos(rad));

                // Prohibido si está a menos de 16 bloques de cualquier parcela de construcción o del núcleo urbano
                if (this.kobold.isPosNearAnyVillagePlot(tx, tz, 16)) continue;

                int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, tx, tz);
                BlockPos candidate = new BlockPos(tx, surfaceY, tz);

                if (this.isSuitableMiningSite(level, candidate)) {
                    this.kobold.setMiningZonePos(candidate);
                    return candidate;
                }
            }
        }

        return null;
    }

    /**
     * Valida si un pozo de minería ya establecido sigue siendo seguro y utilizable.
     * Solo se descarta si fue inundado deliberadamente o sobreconstruido por una trama de aldea.
     * NUNCA se descarta por contener antorchas, adoquín o escaleras de la propia infraestructura minera.
     */
    private boolean isExistingMiningZoneValid(Level level, BlockPos zonePos) {
        if (level.getBiome(zonePos).is(BiomeTags.IS_OCEAN) || level.getBiome(zonePos).is(BiomeTags.IS_RIVER)) {
            return false;
        }

        BlockState mouthState = level.getBlockState(zonePos);
        if (mouthState.is(Blocks.WATER) || mouthState.is(Blocks.LAVA) || !mouthState.getFluidState().isEmpty()) {
            return false;
        }

        // Si una nueva construcción de la aldea se expandió hasta quedar a menos de 10 bloques de la boca del pozo
        if (this.kobold.isPosNearAnyVillagePlot(zonePos.getX(), zonePos.getZ(), 10)) {
            return false;
        }

        return true;
    }

    /**
     * Valida que la zona de minería esté 100% en tierra firme, fuera de ríos, océanos, lagos o masas de agua,
     * y con un margen de seguridad amplio respecto a cualquier edificación o parcela de la aldea.
     */
    private boolean isSuitableMiningSite(Level level, BlockPos center) {
        // Rechazar si el bioma es acuático
        if (level.getBiome(center).is(BiomeTags.IS_OCEAN) || level.getBiome(center).is(BiomeTags.IS_RIVER)) {
            return false;
        }

        // Prohibido si está a menos de 16 bloques de cualquier parcela o del núcleo urbano
        if (this.kobold.isPosNearAnyVillagePlot(center.getX(), center.getZ(), 16)) {
            return false;
        }

        int radius = 6; // Perímetro de seguridad de 13x13 bloques alrededor del acceso
        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();

        for (int dx = -radius; dx <= radius; dx += 2) {
            for (int dz = -radius; dz <= radius; dz += 2) {
                int cx = center.getX() + dx;
                int cz = center.getZ() + dz;

                if (this.kobold.isPosInsideAnyOccupiedPlot(cx, cz)) {
                    return false;
                }

                int surfY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz);
                if (surfY <= level.getMinY() + 5) {
                    return false;
                }

                // Revisar la columna superficial (desde surfY - 4 hasta surfY + 4)
                for (int y = surfY - 4; y <= surfY + 4; y += 2) {
                    mpos.set(cx, y, cz);
                    BlockState state = level.getBlockState(mpos);

                    // Prohibido agua, lagos, ríos o lava
                    if (state.is(Blocks.WATER) || state.is(Blocks.LAVA) || !state.getFluidState().isEmpty()) {
                        return false;
                    }

                    // Prohibido terminantemente si colisiona con cualquier bloque de estructura de aldea
                    if (isVillageStructureBlock(state)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private @Nullable BlockPos findStandablePosNear(Level level, BlockPos target) {
        if (level.getBlockState(target).is(BlockTags.CLIMBABLE)) return target;
        if (level.getBlockState(target.north()).is(BlockTags.CLIMBABLE)) return target.north();

        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos adj = target.relative(dir);
            BlockPos below = adj.below();
            if ((level.getBlockState(below).isSolid() || level.getBlockState(below).is(BlockTags.CLIMBABLE))
                    && level.getBlockState(adj).isAir() && level.getBlockState(adj.above()).isAir()) {
                return adj;
            }
        }
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos adjAbove = target.relative(dir).above();
            BlockPos below = target.relative(dir);
            if ((level.getBlockState(below).isSolid() || level.getBlockState(below).is(BlockTags.CLIMBABLE))
                    && level.getBlockState(adjAbove).isAir() && level.getBlockState(adjAbove.above()).isAir()) {
                return adjAbove;
            }
        }
        return null;
    }

    public static boolean isSurfaceBlock(BlockState state) {
        return state.is(BlockTags.DIRT) || state.is(Blocks.GRASS_BLOCK)
                || state.is(Blocks.DIRT) || state.is(Blocks.COARSE_DIRT)
                || state.is(BlockTags.SAND) || state.is(Blocks.GRAVEL)
                || state.is(Blocks.CLAY) || state.is(Blocks.MUD)
                || state.is(Blocks.DIRT_PATH) || state.is(Blocks.FARMLAND);
    }

    public static boolean isSoilOrPath(BlockState state) {
        if (state.isAir()) return false;
        return state.is(BlockTags.DIRT)
                || state.is(Blocks.GRASS_BLOCK)
                || state.is(Blocks.DIRT)
                || state.is(Blocks.COARSE_DIRT)
                || state.is(Blocks.ROOTED_DIRT)
                || state.is(Blocks.MUD)
                || state.is(Blocks.DIRT_PATH)
                || state.is(Blocks.FARMLAND)
                || state.is(Blocks.MYCELIUM)
                || state.is(Blocks.PODZOL)
                || state.is(Blocks.MUDDY_MANGROVE_ROOTS);
    }

    /**
     * Resuelve qué bloque se debe picar en el momento actual para mineras en mina subterránea:
     * Si hay un bloque de roca/mineral interponiéndose en la línea de visión hacia el objetivo,
     * se devuelve ese bloque obstáculo para despejar el acceso.
     * NUNCA devuelve tierra, césped, caminos ni bloques de suelo.
     */
    public static @Nullable BlockPos resolveBlockToMine(Level level, PathfinderMob mob, BlockPos targetPos) {
        if (targetPos == null) return null;
        BlockState targetState = level.getBlockState(targetPos);
        if (targetState.isAir()) return null;

        Vec3 eyePos = mob.getEyePosition();
        Vec3 targetCenter = Vec3.atCenterOf(targetPos);

        BlockHitResult hit = level.clip(new ClipContext(
                eyePos,
                targetCenter,
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                mob
        ));

        if (hit.getType() == HitResult.Type.BLOCK) {
            BlockPos hitPos = hit.getBlockPos();
            if (hitPos.equals(targetPos)) {
                return targetPos;
            }

            BlockState hitState = level.getBlockState(hitPos);
            BlockPos feet = mob.blockPosition().below();
            if (!hitPos.equals(feet) && !hitPos.equals(mob.blockPosition())
                    && !isProtectedInfrastructureBlock(hitState)
                    && !isVillageStructureBlock(hitState)
                    && !isSoilOrPath(hitState)
                    && !isSurfaceBlock(hitState)
                    && !hitState.is(Blocks.BEDROCK)) {
                return hitPos;
            }
        }

        return targetPos;
    }

    /**
     * Inmunidad total para la infraestructura:
     * El adoquín, adoquín de pizarra, escaleras de mano, caminos de tierra, cultivos y gravas
     * están terminantemente blindados contra cualquier intento de excavación.
     */
    public static boolean isProtectedInfrastructureBlock(BlockState state) {
        if (state.isAir()) return false;
        return state.is(Blocks.COBBLESTONE)
                || state.is(Blocks.COBBLED_DEEPSLATE)
                || state.is(Blocks.LADDER)
                || state.is(BlockTags.CLIMBABLE)
                || state.is(Blocks.DIRT_PATH)
                || state.is(Blocks.FARMLAND)
                || state.is(Blocks.GRAVEL);
    }

    private boolean isStoneOrOreBlock(BlockState state) {
        return state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(Blocks.STONE)
                || state.is(Blocks.DEEPSLATE) || state.is(Blocks.ANDESITE)
                || state.is(Blocks.DIORITE) || state.is(Blocks.GRANITE) || state.is(Blocks.TUFF)
                || MinerTargetResource.isAnyOreBlock(state);
    }

    /**
     * Identifica cualquier bloque perteneciente a edificaciones o infraestructuras de la aldea
     * (paredes, tejados, puertas, cercas, caminos, campamentos, etc.) para blindarlos contra la minería.
     */
    public static boolean isVillageStructureBlock(BlockState state) {
        if (state.isAir()) return false;
        return state.is(BlockTags.PLANKS)
                || state.is(BlockTags.LOGS)
                || state.is(BlockTags.WOODEN_DOORS)
                || state.is(BlockTags.DOORS)
                || state.is(BlockTags.TRAPDOORS)
                || state.is(BlockTags.WOODEN_FENCES)
                || state.is(BlockTags.FENCES)
                || state.is(BlockTags.FENCE_GATES)
                || state.is(BlockTags.BEDS)
                || state.is(BlockTags.WOOL)
                || state.is(BlockTags.STAIRS)
                || state.is(BlockTags.SLABS)
                || state.is(BlockTags.WALLS)
                || state.is(Blocks.CHEST)
                || state.is(Blocks.BARREL)
                || state.is(Blocks.CRAFTING_TABLE)
                || state.is(Blocks.FURNACE)
                || state.is(Blocks.BLAST_FURNACE)
                || state.is(Blocks.SMOKER)
                || state.is(Blocks.CAMPFIRE)
                || state.is(Blocks.SOUL_CAMPFIRE)
                || state.is(Blocks.LANTERN)
                || state.is(Blocks.STONE_BRICKS)
                || state.is(Blocks.MOSSY_STONE_BRICKS)
                || state.is(Blocks.CRACKED_STONE_BRICKS)
                || state.is(Blocks.CHISELED_STONE_BRICKS)
                || state.is(Blocks.GLASS)
                || state.is(Blocks.GLASS_PANE)
                || state.is(Blocks.FARMLAND)
                || state.is(Blocks.DIRT_PATH)
                || state.is(Blocks.GRAVEL)
                || state.is(Blocks.HAY_BLOCK)
                || state.is(Blocks.BELL);
    }
}
