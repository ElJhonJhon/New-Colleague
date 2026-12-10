package com.newcolleague.mod.entity.ai;

import com.newcolleague.mod.entity.AbstractTribalEntity.CommandStance;
import com.newcolleague.mod.entity.AbstractTribalEntity.KoboldProfession;
import com.newcolleague.mod.entity.KoboldGirlEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

/**
 * Meta de IA para Granjeras: Compostar excedentes de cosechas y semillas en los compostadores
 * de la granja comunal para liberar inventario y generar Polvo de Hueso (Bone Meal).
 */
public class KoboldFarmerCompostGoal extends Goal {
    private final KoboldGirlEntity kobold;
    private final double speedModifier;

    private @Nullable BlockPos targetComposterPos = null;
    private int actionTicks = 0;
    private int searchCooldown = 0;
    private int interactCooldown = 0;
    private int pathFailTicks = 0;

    public KoboldFarmerCompostGoal(KoboldGirlEntity mob, double speedModifier) {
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
        if (--this.searchCooldown > 0) {
            return false;
        }
        this.searchCooldown = this.kobold.isWorkScheduleTime() ? 3 + this.kobold.getRandom().nextInt(3) : 20 + this.kobold.getRandom().nextInt(15);

        // Buscar compostador objetivo cercano (radio 24 bloques)
        BlockPos composter = this.findBestComposter();
        if (composter != null) {
            this.targetComposterPos = composter;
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
        if (this.targetComposterPos == null) {
            return false;
        }
        BlockState state = this.kobold.level().getBlockState(this.targetComposterPos);
        if (!state.is(Blocks.COMPOSTER)) {
            return false;
        }
        int compLevel = state.getValue(ComposterBlock.LEVEL);
        return compLevel == 8 || this.hasCompostableSurplus();
    }

    @Override
    public void start() {
        this.actionTicks = 0;
        this.interactCooldown = 0;
        this.pathFailTicks = 0;
        if (this.targetComposterPos != null) {
            this.kobold.getNavigation().moveTo(
                    this.targetComposterPos.getX() + 0.5D,
                    this.targetComposterPos.getY(),
                    this.targetComposterPos.getZ() + 0.5D,
                    this.speedModifier
            );
        }
    }

    @Override
    public void stop() {
        this.targetComposterPos = null;
        this.actionTicks = 0;
        this.interactCooldown = 0;
        this.searchCooldown = (this.pathFailTicks > 120) ? 40 : (this.kobold.isWorkScheduleTime() ? 3 : 20);
        this.pathFailTicks = 0;
        this.kobold.getNavigation().stop();
    }

    @Override
    public void tick() {
        if (this.targetComposterPos == null) return;
        Level level = this.kobold.level();
        BlockState state = level.getBlockState(this.targetComposterPos);
        if (!state.is(Blocks.COMPOSTER)) {
            this.stop();
            return;
        }

        this.kobold.getLookControl().setLookAt(
                this.targetComposterPos.getX() + 0.5D,
                this.targetComposterPos.getY() + 0.8D,
                this.targetComposterPos.getZ() + 0.5D,
                30.0F, 30.0F
        );

        double distSqr = this.kobold.distanceToSqr(Vec3.atCenterOf(this.targetComposterPos));
        if (distSqr <= 6.25D) { // A <= 2.5 bloques
            this.pathFailTicks = 0;
            this.kobold.getNavigation().stop();

            if (this.interactCooldown > 0) {
                this.interactCooldown--;
                return;
            }

            int compLevel = state.getValue(ComposterBlock.LEVEL);

            // CASO A: Compostador listo (Nivel 8) -> Extraer Polvo de Hueso (Bone Meal)
            if (compLevel == 8) {
                if (level instanceof ServerLevel serverLevel) {
                    serverLevel.setBlock(this.targetComposterPos, state.setValue(ComposterBlock.LEVEL, 0), 3);
                    serverLevel.playSound(null, this.targetComposterPos, SoundEvents.COMPOSTER_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
                    serverLevel.levelEvent(1500, this.targetComposterPos, 0);
                    this.kobold.triggerActionAnimation();

                    int tier = this.kobold.getProfessionTier();
                    int count = (tier >= 3 && serverLevel.getRandom().nextFloat() < 0.50F) ? 2 : 1;
                    ItemStack boneMeal = new ItemStack(Items.BONE_MEAL, count);
                    ItemStack leftover = this.kobold.getInventory().addItem(boneMeal);
                    if (!leftover.isEmpty()) {
                        Block.popResource(serverLevel, this.targetComposterPos.above(), leftover);
                    }
                    this.kobold.playSound(SoundEvents.ITEM_PICKUP, 0.4F, 1.2F);
                    this.kobold.addProfessionXP(5); // +5 XP por extracción de abono
                }
                this.interactCooldown = 15;
                if (!this.hasCompostableSurplus()) {
                    this.stop();
                }
                return;
            }

            // CASO B: Compostador con espacio (Nivel 0 a 7) -> Insertar excedente
            int slot = this.findNextCompostableSlot();
            if (slot != -1 && level instanceof ServerLevel serverLevel) {
                ItemStack stack = this.kobold.getInventory().getItem(slot);
                Item item = stack.getItem();
                if (stack.get(DataComponents.COMPOSTABLE) != null) {
                    BlockState newState = ComposterBlock.insertItem(this.kobold, state, serverLevel, stack, this.targetComposterPos);
                    this.kobold.recordFarmerCompostUsed(item, 1);
                    int tier = this.kobold.getProfessionTier();
                    boolean levelUp = newState != state;
                    if (levelUp) {
                        if (tier >= 4 && serverLevel.getRandom().nextFloat() < 0.35F) {
                            int curLevel = newState.getValue(ComposterBlock.LEVEL);
                            if (curLevel < 7) {
                                int bonusLevel = Math.min(7, curLevel + 1);
                                serverLevel.setBlock(this.targetComposterPos, newState.setValue(ComposterBlock.LEVEL, bonusLevel), 3);
                                if (bonusLevel == 7) {
                                    serverLevel.scheduleTick(this.targetComposterPos, newState.getBlock(), 20);
                                }
                            }
                        }
                        serverLevel.playSound(null, this.targetComposterPos, SoundEvents.COMPOSTER_FILL_SUCCESS, SoundSource.BLOCKS, 1.0F, 1.0F);
                        serverLevel.levelEvent(1500, this.targetComposterPos, 1);
                    } else {
                        serverLevel.playSound(null, this.targetComposterPos, SoundEvents.COMPOSTER_FILL, SoundSource.BLOCKS, 1.0F, 1.0F);
                        serverLevel.levelEvent(1500, this.targetComposterPos, 0);
                    }
                    this.kobold.triggerActionAnimation();
                    this.kobold.addProfessionXP(1); // +1 XP por reciclar materia orgánica
                    this.interactCooldown = (tier >= 4) ? 5 : ((tier >= 3) ? 7 : 10);
                }

                if (!this.hasCompostableSurplus() && compLevel < 8) {
                    this.stop();
                }
            } else {
                this.stop();
            }
        } else {
            this.pathFailTicks++;
            if (this.kobold.getNavigation().isDone() || this.actionTicks % 20 == 0) {
                this.kobold.getNavigation().moveTo(
                        this.targetComposterPos.getX() + 0.5D,
                        this.targetComposterPos.getY(),
                        this.targetComposterPos.getZ() + 0.5D,
                        this.speedModifier
                );
            }
        }
        this.actionTicks++;
    }

    private @Nullable BlockPos findBestComposter() {
        Level level = this.kobold.level();
        BlockPos center = this.kobold.blockPosition();

        boolean hasCompostables = this.hasCompostableSurplus();
        BlockPos readyComposter = null;
        BlockPos availableComposter = null;
        double bestDistReady = Double.MAX_VALUE;
        double bestDistAvail = Double.MAX_VALUE;

        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();
        int radius = 24;
        int yRadius = 4;

        for (int dy = -yRadius; dy <= yRadius; dy++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    mpos.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                    BlockState state = level.getBlockState(mpos);
                    if (state.is(Blocks.COMPOSTER)) {
                        int compLevel = state.getValue(ComposterBlock.LEVEL);
                        double dist = center.distSqr(mpos);

                        if (compLevel == 8) {
                            if (dist < bestDistReady) {
                                bestDistReady = dist;
                                readyComposter = mpos.immutable();
                            }
                        } else if (compLevel < 8 && hasCompostables) {
                            if (dist < bestDistAvail) {
                                bestDistAvail = dist;
                                availableComposter = mpos.immutable();
                            }
                        }
                    }
                }
            }
        }

        if (readyComposter != null) return readyComposter;
        return availableComposter;
    }

    public boolean hasCompostableSurplus() {
        return findNextCompostableSlot() != -1;
    }

    private int findNextCompostableSlot() {
        Container inv = this.kobold.getInventory();
        int totalSlots = inv.getContainerSize();

        // 1. Patatas venenosas: siempre compostar de inmediato (residuo tóxico)
        for (int i = 0; i < totalSlots; i++) {
            ItemStack stack = inv.getItem(i);
            if (!stack.isEmpty() && stack.is(Items.POISONOUS_POTATO)) {
                return i;
            }
        }

        // 2. Semillas y cosechas excedentes asignadas equitativamente al compostador (por encima del stack objetivo de 64)
        for (int i = 0; i < totalSlots; i++) {
            ItemStack stack = inv.getItem(i);
            if (!stack.isEmpty()) {
                if (isCompostableSeed(stack) || isCompostableCrop(stack)) {
                    if (this.kobold.getFarmerSurplusForCompost(stack.getItem()) > 0) {
                        return i;
                    }
                }
            }
        }

        return -1;
    }

    private static boolean isCompostableSeed(ItemStack stack) {
        if (stack.isEmpty()) return false;
        Item it = stack.getItem();
        return it == Items.WHEAT_SEEDS || it == Items.BEETROOT_SEEDS
                || it == Items.MELON_SEEDS || it == Items.PUMPKIN_SEEDS
                || it == Items.TORCHFLOWER_SEEDS || it == Items.PITCHER_POD;
    }

    private static boolean isCompostableCrop(ItemStack stack) {
        if (stack.isEmpty()) return false;
        Item it = stack.getItem();
        return it == Items.WHEAT || it == Items.CARROT || it == Items.POTATO
                || it == Items.BEETROOT || it == Items.SWEET_BERRIES
                || it == Items.MELON_SLICE || it == Items.MELON || it == Items.PUMPKIN;
    }
}
