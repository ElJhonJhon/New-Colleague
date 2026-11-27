package com.newcolleague.mod.entity.ai;

import com.newcolleague.mod.entity.AbstractTribalEntity;
import com.newcolleague.mod.entity.KoboldGirlEntity;
import com.newcolleague.mod.entity.AbstractTribalEntity.CommandStance;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.List;

/**
 * Meta de IA exclusiva para la Reina Kobold:
 * Mantiene un desplazamiento regio, pausado y sumamente seguro dentro de su aldea.
 * Se asegura de nunca alejarse de sus súbditas ni arriesgarse cerca de desniveles o peligros,
 * permaneciendo siempre cerca del núcleo de su tribu (súbditas, fogata o su tienda real).
 */
public class KoboldQueenVillageGoal extends Goal {
    private final KoboldGirlEntity queen;
    private final double speedModifier;
    private Vec3 targetPos = null;
    private int observeTimer = 0;
    private int repathTimer = 0;
    private AbstractTribalEntity observedSubject = null;

    public KoboldQueenVillageGoal(KoboldGirlEntity queen, double speedModifier) {
        this.queen = queen;
        this.speedModifier = speedModifier;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (!this.queen.isAlive() || !this.queen.isAnyQueen()) {
            return false;
        }
        if (this.queen.isSleeping() || this.queen.isSleepTime()) {
            return false;
        }
        if (this.queen.getTarget() != null || this.queen.isThreatened() || this.queen.isInQueenDuel() || this.queen.isInPlayerDuel()) {
            return false;
        }
        if (this.queen.isOwned() && this.queen.getCommandStance() != CommandStance.WORK) {
            return false;
        }
        if (KoboldGirlEntity.findNearbyBaculoPlayer(this.queen, 24.0D) != null) {
            return false;
        }
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        return this.canUse();
    }

    @Override
    public void start() {
        this.targetPos = null;
        this.observeTimer = 40 + this.queen.getRandom().nextInt(40);
        this.repathTimer = 0;
    }

    @Override
    public void stop() {
        this.targetPos = null;
        this.queen.getNavigation().stop();
        this.observedSubject = null;
    }

    @Override
    public void tick() {
        Vec3 anchor = this.getTribeAnchorPos();

        // 1. Si la Reina está observando pacíficamente a sus súbditas o el entorno
        if (this.observeTimer > 0) {
            this.observeTimer--;
            if (this.observedSubject != null && this.observedSubject.isAlive()) {
                this.queen.getLookControl().setLookAt(this.observedSubject, 10.0F, 10.0F);
            } else {
                this.findSubjectToObserve();
            }

            // Si durante la observación se alejó por alguna razón fuera de los 14 bloques, abortar pausa
            if (anchor != null && this.queen.position().distanceTo(anchor) > 14.0D) {
                this.observeTimer = 0;
            }
            return;
        }

        // 2. Gestionar navegación hacia el próximo punto seguro
        this.repathTimer--;
        if (this.repathTimer <= 0 || this.targetPos == null || this.queen.getNavigation().isDone()) {
            this.repathTimer = 100 + this.queen.getRandom().nextInt(60);
            this.targetPos = this.findRegalDestination(anchor);

            if (this.targetPos != null) {
                this.queen.getNavigation().moveTo(this.targetPos.x, this.targetPos.y, this.targetPos.z, this.speedModifier);
            } else {
                // Si no hay destino viable, descansar y contemplar a su pueblo
                this.observeTimer = 60 + this.queen.getRandom().nextInt(60);
                this.findSubjectToObserve();
            }
        }

        // 3. Comprobar si ya llegó al destino asignado
        if (this.targetPos != null && this.queen.distanceToSqr(this.targetPos) < 2.5D) {
            this.targetPos = null;
            this.queen.getNavigation().stop();
            // Pausa regia tras llegar: 60 a 120 ticks contemplando a su pueblo
            this.observeTimer = 60 + this.queen.getRandom().nextInt(60);
            this.findSubjectToObserve();
        }
    }

    /**
     * Obtiene el ancla de la tribu: centroide de súbditas vivas cercanas, o la cama/fogata real.
     */
    private Vec3 getTribeAnchorPos() {
        AABB searchBox = this.queen.getBoundingBox().inflate(32.0D, 8.0D, 32.0D);
        List<AbstractTribalEntity> subjects = this.queen.level().getEntitiesOfClass(
                AbstractTribalEntity.class,
                searchBox,
                k -> k != this.queen && k.isAlive() && k.hasTribe() && k.getTribeName().equals(this.queen.getTribeName())
        );

        if (!subjects.isEmpty()) {
            double sumX = 0;
            double sumY = 0;
            double sumZ = 0;
            for (AbstractTribalEntity s : subjects) {
                sumX += s.getX();
                sumY += s.getY();
                sumZ += s.getZ();
            }
            return new Vec3(sumX / subjects.size(), sumY / subjects.size(), sumZ / subjects.size());
        }

        BlockPos bedPos = this.queen.getAssignedBedPos();
        if (bedPos != null) {
            return Vec3.atCenterOf(bedPos);
        }

        return this.queen.position();
    }

    /**
     * Busca una súbdita cercana para mirarla con aprecio regio mientras descansa.
     */
    private void findSubjectToObserve() {
        AABB box = this.queen.getBoundingBox().inflate(12.0D, 4.0D, 12.0D);
        List<AbstractTribalEntity> subjects = this.queen.level().getEntitiesOfClass(
                AbstractTribalEntity.class,
                box,
                k -> k != this.queen && k.isAlive() && k.hasTribe() && k.getTribeName().equals(this.queen.getTribeName())
        );
        if (!subjects.isEmpty()) {
            this.observedSubject = subjects.get(this.queen.getRandom().nextInt(subjects.size()));
        } else {
            this.observedSubject = null;
        }
    }

    /**
     * Encuentra una posición de desplazamiento digna, segura y cercana a la tribu.
     */
    private Vec3 findRegalDestination(Vec3 anchor) {
        if (anchor == null) {
            anchor = this.queen.position();
        }

        double distToAnchor = this.queen.position().distanceTo(anchor);

        // Si la Reina está a más de 12 bloques del centro de sus súbditas, retornar hacia ellas de inmediato
        if (distToAnchor > 12.0D) {
            Vec3 dirToAnchor = anchor.subtract(this.queen.position()).normalize();
            for (double step = 4.0D; step <= 8.0D; step += 2.0D) {
                Vec3 testVec = this.queen.position().add(dirToAnchor.scale(step));
                BlockPos targetBlock = this.queen.level().getHeightmapPos(
                        Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        BlockPos.containing(testVec)
                );
                if (isRegalSafePosition(targetBlock)) {
                    return Vec3.atBottomCenterOf(targetBlock);
                }
            }
        }

        // Deambular seguro alrededor del ancla de la aldea (radio entre 3 y 10 bloques)
        Vec3 bestCandidate = null;
        double bestScore = Double.NEGATIVE_INFINITY;

        for (int i = 0; i < 12; i++) {
            double angle = this.queen.getRandom().nextDouble() * Math.PI * 2.0D;
            double radius = 3.0D + this.queen.getRandom().nextDouble() * 7.0D; // Radio 3 a 10 bloques
            double cx = anchor.x + Math.cos(angle) * radius;
            double cz = anchor.z + Math.sin(angle) * radius;

            BlockPos candidateBlock = this.queen.level().getHeightmapPos(
                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    BlockPos.containing(cx, anchor.y, cz)
            );

            if (isRegalSafePosition(candidateBlock)) {
                // Comprobar que no esté demasiado lejos del ancla
                Vec3 candVec = Vec3.atBottomCenterOf(candidateBlock);
                if (candVec.distanceTo(anchor) <= 12.0D) {
                    double score = KoboldGirlEntity.isDirtPath(this.queen.level(), candidateBlock) ? 100.0D : 10.0D;
                    // Preferir posiciones que tengan súbditas a la vista
                    score += this.countNearbySubjects(candidateBlock) * 15.0D;

                    if (score > bestScore) {
                        bestScore = score;
                        bestCandidate = candVec;
                        if (score >= 100.0D) {
                            break;
                        }
                    }
                }
            }
        }

        return bestCandidate;
    }

    private int countNearbySubjects(BlockPos pos) {
        AABB box = new AABB(pos).inflate(6.0D, 3.0D, 6.0D);
        return this.queen.level().getEntitiesOfClass(
                AbstractTribalEntity.class,
                box,
                k -> k != this.queen && k.isAlive() && k.hasTribe() && k.getTribeName().equals(this.queen.getTribeName())
        ).size();
    }

    /**
     * Valida con rigor absoluto que la posición sea segura para la Reina:
     * - Cero agua o líquidos
     * - Cero desniveles de más de 1 bloque
     * - Cero peligros (fuego, magma, cactus, etc.)
     * - Superficie sólida y transitable
     */
    private boolean isRegalSafePosition(BlockPos pos) {
        if (!this.queen.level().isLoaded(pos)) return false;

        // Si hay agua o lava en el bloque o inmediatamente debajo
        if (this.queen.level().getFluidState(pos).is(FluidTags.WATER) || this.queen.level().getFluidState(pos.below()).is(FluidTags.WATER)) {
            return false;
        }
        if (this.queen.level().getFluidState(pos).is(FluidTags.LAVA) || this.queen.level().getFluidState(pos.below()).is(FluidTags.LAVA)) {
            return false;
        }

        BlockState belowState = this.queen.level().getBlockState(pos.below());
        if (!belowState.isSolid() && !belowState.is(Blocks.DIRT_PATH)) {
            return false;
        }

        // Desnivel máximo permitido para la Reina: 1 bloque (nunca saltar de repisas o laderas)
        if (Math.abs(pos.getY() - this.queen.getBlockY()) > 1) {
            return false;
        }

        // No permitir estar cerca de desniveles de más de 1 bloque
        if (KoboldGirlEntity.isNearDangerousDrop(this.queen.level(), pos, 1)) {
            return false;
        }

        // Cero bloques peligrosos
        if (KoboldGirlEntity.isNearHazard(this.queen.level(), pos, 2)) {
            return false;
        }

        return true;
    }
}
