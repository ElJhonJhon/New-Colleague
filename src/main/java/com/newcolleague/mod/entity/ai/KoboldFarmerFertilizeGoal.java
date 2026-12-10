package com.newcolleague.mod.entity.ai;

import com.newcolleague.mod.entity.AbstractTribalEntity.CommandStance;
import com.newcolleague.mod.entity.AbstractTribalEntity.KoboldProfession;
import com.newcolleague.mod.entity.KoboldGirlEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

/**
 * Meta de IA para Granjeras: Utilizar el Polvo de Hueso (Bone Meal) obtenido del compostador
 * en los cultivos inmaduros de la granja para acelerar su crecimiento.
 */
public class KoboldFarmerFertilizeGoal extends Goal {
    private final KoboldGirlEntity kobold;
    private final double speedModifier;

    private @Nullable BlockPos targetCropPos = null;
    private int actionTicks = 0;
    private int searchCooldown = 0;
    private int fertilizeCooldown = 0;
    private int pathFailTicks = 0;

    public KoboldFarmerFertilizeGoal(KoboldGirlEntity mob, double speedModifier) {
        this.kobold = mob;
        this.speedModifier = speedModifier;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (this.kobold.isSleeping() || this.kobold.isThreatened() || this.kobold.isHunting()) {
            return false;
        }
        if (this.kobold.isOwned() && this.kobold.getCommandStance() != CommandStance.WORK) {
            return false;
        }
        if (this.kobold.getProfession() != KoboldProfession.FARMER) {
            return false;
        }
        if (!this.kobold.isWorkScheduleTime() || this.kobold.isSleepTime()) {
            return false;
        }
        if (this.findBoneMealSlot() == -1) {
            return false;
        }
        if (--this.searchCooldown > 0) {
            return false;
        }
        this.searchCooldown = this.kobold.isWorkScheduleTime() ? 3 + this.kobold.getRandom().nextInt(3) : 20 + this.kobold.getRandom().nextInt(15);

        BlockPos target = this.findNearestImmatureCrop();
        if (target != null) {
            this.targetCropPos = target;
            return true;
        }

        return false;
    }

    @Override
    public boolean canContinueToUse() {
        if (this.kobold.isSleeping() || this.kobold.isThreatened() || this.kobold.isHunting() || this.pathFailTicks > 120) {
            return false;
        }
        if (this.kobold.getProfession() != KoboldProfession.FARMER) {
            return false;
        }
        if (!this.kobold.isWorkScheduleTime() || this.kobold.isSleepTime()) {
            return false;
        }
        if (this.kobold.isOwned() && this.kobold.getCommandStance() != CommandStance.WORK) {
            return false;
        }
        if (this.targetCropPos == null) {
            return false;
        }
        if (this.findBoneMealSlot() == -1) {
            return false;
        }
        BlockState state = this.kobold.level().getBlockState(this.targetCropPos);
        return isImmatureBonemealableCrop(this.kobold.level(), this.targetCropPos, state);
    }

    @Override
    public void start() {
        this.actionTicks = 0;
        this.fertilizeCooldown = 0;
        this.pathFailTicks = 0;
        if (this.targetCropPos != null) {
            this.kobold.getNavigation().moveTo(
                    this.targetCropPos.getX() + 0.5D,
                    this.targetCropPos.getY(),
                    this.targetCropPos.getZ() + 0.5D,
                    this.speedModifier
            );
        }
    }

    @Override
    public void stop() {
        this.targetCropPos = null;
        this.actionTicks = 0;
        this.fertilizeCooldown = 0;
        this.searchCooldown = (this.pathFailTicks > 120) ? 40 : (this.kobold.isWorkScheduleTime() ? 3 : 15);
        this.pathFailTicks = 0;
        this.kobold.getNavigation().stop();
    }

    @Override
    public void tick() {
        if (this.targetCropPos == null) return;
        Level level = this.kobold.level();
        BlockState state = level.getBlockState(this.targetCropPos);

        if (!isImmatureBonemealableCrop(level, this.targetCropPos, state)) {
            // El cultivo ya creció completamente o fue cosechado, buscar el siguiente cultivo inmaduro
            BlockPos next = this.findNearestImmatureCrop();
            if (next != null && this.findBoneMealSlot() != -1) {
                this.targetCropPos = next;
                this.kobold.getNavigation().moveTo(
                        this.targetCropPos.getX() + 0.5D,
                        this.targetCropPos.getY(),
                        this.targetCropPos.getZ() + 0.5D,
                        this.speedModifier
                );
                return;
            } else {
                this.stop();
                return;
            }
        }

        this.kobold.getLookControl().setLookAt(
                this.targetCropPos.getX() + 0.5D,
                this.targetCropPos.getY() + 0.2D,
                this.targetCropPos.getZ() + 0.5D,
                30.0F, 30.0F
        );

        double distSqr = this.kobold.distanceToSqr(Vec3.atCenterOf(this.targetCropPos));
        if (distSqr <= 6.25D) { // <= 2.5 bloques
            this.pathFailTicks = 0;
            this.kobold.getNavigation().stop();

            if (this.fertilizeCooldown > 0) {
                this.fertilizeCooldown--;
                return;
            }

            int slot = this.findBoneMealSlot();
            if (slot != -1 && level instanceof ServerLevel serverLevel) {
                ItemStack boneMealStack = this.kobold.getInventory().getItem(slot);
                int countBefore = boneMealStack.getCount();
                if (BoneMealItem.growCrop(boneMealStack, serverLevel, this.targetCropPos)) {
                    serverLevel.levelEvent(1505, this.targetCropPos, 15);
                    serverLevel.playSound(null, this.targetCropPos, SoundEvents.BONE_MEAL_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
                    this.kobold.triggerActionAnimation();

                    int tier = this.kobold.getProfessionTier();
                    // Pasiva Fertilizante Eficiente:
                    // Tier 3: 40% de probabilidad de no gastar el polvo de hueso
                    // Tier 4: 60% de probabilidad de no gastar el polvo de hueso
                    float preserveChance = (tier >= 4) ? 0.60F : ((tier >= 3) ? 0.40F : 0.0F);
                    if (preserveChance > 0.0F && serverLevel.getRandom().nextFloat() < preserveChance) {
                        if (boneMealStack.getCount() < countBefore) {
                            boneMealStack.grow(1);
                        }
                    }

                    this.kobold.addProfessionXP(3); // +3 XP por fertilizar cultivo
                    this.fertilizeCooldown = (tier >= 4) ? 6 : ((tier >= 3) ? 8 : 12);
                } else {
                    // Si falló en este bloque específico, buscar otro
                    this.targetCropPos = null;
                }
            } else {
                this.stop();
            }
        } else {
            this.pathFailTicks++;
            if (this.kobold.getNavigation().isDone() || this.actionTicks % 20 == 0) {
                this.kobold.getNavigation().moveTo(
                        this.targetCropPos.getX() + 0.5D,
                        this.targetCropPos.getY(),
                        this.targetCropPos.getZ() + 0.5D,
                        this.speedModifier
                );
            }
        }
        this.actionTicks++;
    }

    private int findBoneMealSlot() {
        Container inv = this.kobold.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (!stack.isEmpty() && stack.is(Items.BONE_MEAL)) {
                return i;
            }
        }
        return -1;
    }

    private @Nullable BlockPos findNearestImmatureCrop() {
        Level level = this.kobold.level();
        BlockPos center = this.kobold.blockPosition();
        BlockPos bestPos = null;
        double bestDistSqr = Double.MAX_VALUE;

        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();
        int radius = 16;
        int yRadius = 3;

        for (int dy = -yRadius; dy <= yRadius; dy++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    mpos.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                    BlockState state = level.getBlockState(mpos);
                    if (isImmatureBonemealableCrop(level, mpos, state)) {
                        double d = center.distSqr(mpos);
                        if (d < bestDistSqr) {
                            bestDistSqr = d;
                            bestPos = mpos.immutable();
                        }
                    }
                }
            }
        }
        return bestPos;
    }

    private static boolean isImmatureBonemealableCrop(Level level, BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof CropBlock crop) {
            return !crop.isMaxAge(state);
        }
        if (state.getBlock() instanceof BonemealableBlock bonemealable) {
            return bonemealable.isValidBonemealTarget(level, pos, state, net.minecraft.world.level.block.BonemealSource.MOB);
        }
        return false;
    }
}
