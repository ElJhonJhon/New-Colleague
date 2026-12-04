package com.newcolleague.mod.entity.ai;

import com.newcolleague.mod.entity.KoboldGirlEntity;
import com.newcolleague.mod.entity.AbstractTribalEntity.CommandStance;
import com.newcolleague.mod.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/**
 * Meta: Acudir a la nueva estructura completada, formar un corro festivo y celebrar con
 * vítores, saludos (hi_player), banquetes (eat), fuegos artificiales y notas musicales.
 */
public class KoboldInaugurationFestivalGoal extends Goal {
    private final KoboldGirlEntity mob;
    private BlockPos festiveSpot;
    private int celebrationTick = 0;

    public KoboldInaugurationFestivalGoal(KoboldGirlEntity mob) {
        this.mob = mob;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (this.mob.isAnyQueen() || !this.mob.isAlive()) return false;
        if (this.mob.isSleeping() || this.mob.isThreatened() || this.mob.isInPowerStruggle() || this.mob.isRebel()) {
            return false;
        }
        if (this.mob.isOwned() && this.mob.getCommandStance() != CommandStance.WORK) {
            return false;
        }
        if (!this.mob.isFestivalActive()) {
            return false;
        }
        BlockPos center = this.mob.getInaugurationCenter();
        if (center == null) {
            return false;
        }
        // Acudir si se encuentra dentro de la zona de influencia de la aldea (hasta 48 bloques)
        return this.mob.distanceToSqr(Vec3.atCenterOf(center)) <= 48.0D * 48.0D;
    }

    @Override
    public boolean canContinueToUse() {
        if (this.mob.isAnyQueen() || !this.mob.isAlive()) return false;
        if (this.mob.isSleeping() || this.mob.isThreatened() || this.mob.isInPowerStruggle() || this.mob.isRebel()) {
            return false;
        }
        if (this.mob.isOwned() && this.mob.getCommandStance() != CommandStance.WORK) {
            return false;
        }
        return this.mob.isFestivalActive() && this.mob.getInaugurationCenter() != null;
    }

    @Override
    public void start() {
        this.celebrationTick = 0;
        this.calculateFestiveSpot();
        if (this.festiveSpot != null) {
            this.mob.getNavigation().moveTo(
                    this.festiveSpot.getX() + 0.5D,
                    this.festiveSpot.getY(),
                    this.festiveSpot.getZ() + 0.5D,
                    1.25D
            );
        }
    }

    private void calculateFestiveSpot() {
        BlockPos center = this.mob.getInaugurationCenter();
        if (center == null) return;

        // Distribución en corro circular según el ID de la kobold para formar una audiencia festiva uniforme
        double angle = ((this.mob.getId() * 67) % 360) * (Math.PI / 180.0D);
        double dist = 3.2D + ((this.mob.getId() % 3) * 0.9D);
        int targetX = center.getX() + (int) Math.round(Math.cos(angle) * dist);
        int targetZ = center.getZ() + (int) Math.round(Math.sin(angle) * dist);
        int targetY = this.mob.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, targetX, targetZ);

        this.festiveSpot = new BlockPos(targetX, targetY, targetZ);
    }

    @Override
    public void tick() {
        BlockPos center = this.mob.getInaugurationCenter();
        if (center == null) return;

        this.celebrationTick++;

        double distToSpotSq = this.festiveSpot != null ? this.mob.distanceToSqr(Vec3.atCenterOf(this.festiveSpot)) : 999.0D;

        if (distToSpotSq > 4.5D) {
            // Aún aproximándose a la estructura para el festejo
            if (this.mob.getNavigation().isDone() || this.celebrationTick % 30 == 0) {
                if (this.festiveSpot != null) {
                    this.mob.getNavigation().moveTo(
                            this.festiveSpot.getX() + 0.5D,
                            this.festiveSpot.getY(),
                            this.festiveSpot.getZ() + 0.5D,
                            1.25D
                    );
                }
            }
        } else {
            // En posición frente a la nueva obra
            this.mob.getNavigation().stop();
            this.mob.getLookControl().setLookAt(center.getX() + 0.5D, center.getY() + 1.2D, center.getZ() + 0.5D, 30.0F, 30.0F);

            // Animaciones de celebración continuas
            if (this.celebrationTick % 28 == 0) {
                if ((this.celebrationTick / 28) % 2 == 0) {
                    this.mob.triggerHiPlayerAnimation(); // Saludo jubiloso con la mano
                } else {
                    this.mob.triggerEatAnimation(); // Degustación festiva de bocados
                }
            }

            // Exclamaciones y vítores
            if (this.celebrationTick % 36 == 0) {
                this.mob.playSound(ModSounds.KOBOLD_ACCEPT.get(), 0.85F, 0.95F + this.mob.getRandom().nextFloat() * 0.15F);
            }

            // Saltos de alegría ocasionales
            if (this.celebrationTick % 24 == 0 && this.mob.getRandom().nextFloat() < 0.25F && this.mob.onGround()) {
                this.mob.getJumpControl().jump();
            }

            // Partículas festivas
            if (this.celebrationTick % 16 == 0 && this.mob.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.mob.getX(), this.mob.getY() + 1.2D, this.mob.getZ(), 3, 0.25D, 0.25D, 0.25D, 0.05D);
                if (this.mob.getRandom().nextFloat() < 0.4F) {
                    sl.sendParticles(ParticleTypes.NOTE, this.mob.getX(), this.mob.getY() + 1.5D, this.mob.getZ(), 1, 0.2D, 0.2D, 0.2D, 0.05D);
                }
            }
        }
    }

    @Override
    public void stop() {
        this.festiveSpot = null;
        this.celebrationTick = 0;
        this.mob.getNavigation().stop();
        this.mob.autoEquipForWorkOrDefense();
    }
}
