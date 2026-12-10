package com.newcolleague.mod.entity.ai;

import com.newcolleague.mod.entity.KoboldGirlEntity;
import com.newcolleague.mod.entity.AbstractTribalEntity.CommandStance;
import com.newcolleague.mod.entity.AbstractTribalEntity.KoboldProfession;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.MoveToBlockGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.List;


/**
 * Meta de IA para Granjeras: Cosechar cultivos maduros, replantar y sembrar tierra arada.
 */
public class HarvestCropGoal extends MoveToBlockGoal {
    private final KoboldGirlEntity kobold;
    private boolean actionCompleted = false;

    public HarvestCropGoal(KoboldGirlEntity mob, double speed) {
        super(mob, speed, 16, 4);
        this.kobold = mob;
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
        if (!this.canHarvestMoreCrops() && !this.kobold.hasPlantableSeeds()) {
            return false;
        }
        return super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        if (this.actionCompleted) {
            return false;
        }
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
        if (!this.canHarvestMoreCrops() && !this.kobold.hasPlantableSeeds()) {
            return false;
        }
        return super.canContinueToUse();
    }

    @Override
    public void start() {
        this.actionCompleted = false;
        super.start();
        this.kobold.setHarvesting(true);
        if (this.kobold.getProfession() == KoboldProfession.FARMER) {
            this.kobold.equipHoeForHarvesting();
        } else {
            this.kobold.unequipHands();
        }
    }

    @Override
    public void stop() {
        this.actionCompleted = false;
        super.stop();
        this.kobold.setHarvesting(false);
        if (!this.kobold.isWorkScheduleTime()) {
            this.kobold.unequipHands();
        }
    }

    @Override
    protected int nextStartTick(PathfinderMob mob) {
        if (this.kobold.isWorkScheduleTime()) {
            return 2 + mob.getRandom().nextInt(3); // 2 a 4 ticks (fluidez continua en horario de trabajo)
        }
        return 20 + mob.getRandom().nextInt(20);
    }

    @Override
    public double acceptedDistance() {
        return 2.2D;
    }

    private boolean canHarvestMoreCrops() {
        var inv = this.kobold.getInventory();
        int freeSlots = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i).isEmpty()) {
                freeSlots++;
            }
        }
        if (freeSlots >= 2) {
            return true;
        }
        if (freeSlots == 1) {
            // Si solo queda 1 espacio libre y ya tiene excedentes para almacenar o compostar,
            // priorizar liberar inventario antes de cosechar más
            if (this.kobold.hasExcessFoodToStore() || this.kobold.hasSurplusSeeds()) {
                return false;
            }
            return true;
        }
        return false;
    }

    @Override
    protected boolean isValidTarget(LevelReader level, BlockPos pos) {
        BlockState aboveState = level.getBlockState(pos.above());
        if (isMatureCropOrBerry(aboveState)) {
            return this.canHarvestMoreCrops();
        }
        BlockState state = level.getBlockState(pos);
        if (isMatureCropOrBerry(state)) {
            return this.canHarvestMoreCrops();
        }

        if (this.kobold.hasPlantableSeeds()) {
            if (state.is(Blocks.FARMLAND) && aboveState.isAir()) {
                return true;
            }
            if (level.getBlockState(pos.below()).is(Blocks.FARMLAND) && state.isAir()) {
                return true;
            }
        }

        // Solo arar tierra virgen si pertenece a una tribu conquistada y tiene el permiso asignado por el jugador
        if (this.kobold.isOwned() && this.kobold.canTillWildLand() && this.kobold.hasPlantableSeeds() && isTillableSoilNearWater(level, pos)) {
            return true;
        }

        return false;
    }

    private static boolean isTillableSoilNearWater(LevelReader level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!state.is(Blocks.GRASS_BLOCK) && !state.is(Blocks.DIRT) && !state.is(Blocks.COARSE_DIRT)) {
            return false;
        }
        if (!level.getBlockState(pos.above()).isAir()) {
            return false;
        }
        for (BlockPos checkPos : BlockPos.betweenClosed(pos.offset(-4, 0, -4), pos.offset(4, 1, 4))) {
            if (level.getFluidState(checkPos).is(FluidTags.WATER)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isMatureCropOrBerry(BlockState state) {
        if (state.getBlock() instanceof CropBlock crop) {
            return crop.isMaxAge(state);
        }
        if (state.getBlock() instanceof SweetBerryBushBlock) {
            return state.getValue(SweetBerryBushBlock.AGE) >= 2;
        }
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.isReachedTarget()) {
            if (this.kobold.level() instanceof ServerLevel serverLevel) {
                BlockPos cropPos = this.blockPos.above();
                if (!isMatureCropOrBerry(serverLevel.getBlockState(cropPos))) {
                    cropPos = this.blockPos;
                }
                BlockState cropState = serverLevel.getBlockState(cropPos);

                if (cropState.getBlock() instanceof CropBlock crop && crop.isMaxAge(cropState)) {
                    this.kobold.triggerActionAnimation();
                    serverLevel.destroyBlock(cropPos, true, this.kobold.getMainHandItem().isEmpty() ? null : this.kobold);
                    this.kobold.playSound(SoundEvents.CROP_BREAK, 1.0F, 1.0F);

                    List<ItemEntity> drops = serverLevel.getEntitiesOfClass(
                            ItemEntity.class,
                            new AABB(cropPos).inflate(2.5D),
                            item -> item.isAlive() && this.kobold.wantsToPickUpItem(item.getItem())
                    );
                    for (ItemEntity drop : drops) {
                        this.kobold.pickUpItem(serverLevel, drop);
                    }

                    int tier = this.kobold.getProfessionTier();

                    // Cosecha abundante escalada por Tier
                    float bonusChance = switch (tier) {
                        case 4 -> 0.60F;
                        case 3 -> 0.40F;
                        case 2 -> 0.25F;
                        default -> 0.0F;
                    };
                    if (bonusChance > 0.0F && serverLevel.getRandom().nextFloat() < bonusChance) {
                        ItemStack bonusCrop = getCropItemForBlock(cropState);
                        if (!bonusCrop.isEmpty()) {
                            int count = (tier >= 4 && serverLevel.getRandom().nextFloat() < 0.35F) ? 2 : 1;
                            bonusCrop.setCount(count);
                            ItemStack leftover = this.kobold.getInventory().addItem(bonusCrop);
                            if (!leftover.isEmpty()) {
                                this.kobold.spawnAtLocation(serverLevel, leftover);
                            }
                        }
                    }

                    // Hallazgos agrícolas de Élite en Tier 4 ("Cosecha de Oro")
                    if (tier >= 4) {
                        if (cropState.is(Blocks.CARROTS) && serverLevel.getRandom().nextFloat() < 0.10F) {
                            ItemStack goldenCarrot = new ItemStack(Items.GOLDEN_CARROT);
                            ItemStack leftover = this.kobold.getInventory().addItem(goldenCarrot);
                            if (!leftover.isEmpty()) this.kobold.spawnAtLocation(serverLevel, leftover);
                            serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, cropPos.getX() + 0.5D, cropPos.getY() + 0.5D, cropPos.getZ() + 0.5D, 6, 0.2D, 0.2D, 0.2D, 0.05D);
                        } else if (cropState.is(Blocks.POTATOES) && serverLevel.getRandom().nextFloat() < 0.10F) {
                            ItemStack bakedPotato = new ItemStack(Items.BAKED_POTATO);
                            ItemStack leftover = this.kobold.getInventory().addItem(bakedPotato);
                            if (!leftover.isEmpty()) this.kobold.spawnAtLocation(serverLevel, leftover);
                        }
                    }

                    // Replantación con aceleración de brote
                    BlockPos soilPos = cropPos.below();
                    if (serverLevel.getBlockState(soilPos).is(Blocks.FARMLAND) && serverLevel.getBlockState(cropPos).isAir()) {
                        int startingAge = 0;
                        if (tier >= 4 && serverLevel.getRandom().nextFloat() < 0.25F) {
                            startingAge = Math.min(crop.getMaxAge() - 1, 3); // Toque de Deméter
                        } else if (tier >= 3 && serverLevel.getRandom().nextFloat() < 0.30F) {
                            startingAge = Math.min(crop.getMaxAge() - 1, 1); // Tierra Fértil
                        }
                        serverLevel.setBlock(cropPos, crop.getStateForAge(startingAge), 3);
                        serverLevel.playSound(null, cropPos, SoundEvents.CROP_PLANTED, SoundSource.BLOCKS, 1.0F, 1.0F);
                        if (startingAge > 0) {
                            serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, cropPos.getX() + 0.5D, cropPos.getY() + 0.2D, cropPos.getZ() + 0.5D, 4, 0.2D, 0.1D, 0.2D, 0.02D);
                        }
                    }

                    this.kobold.damageHoe(1);
                    this.kobold.addProfessionXP(2); // +2 XP por cosecha
                    this.kobold.addTribeProsperity(this.kobold.getProfessionTier() >= 3 ? 2 : 1);

                    // PROCESAR: Hornear pan inmediatamente al cosechar trigo para transformar la cosecha en alimento
                    this.kobold.tryCraftBread();

                    this.actionCompleted = true;
                    this.stop();
                } else if (cropState.getBlock() instanceof SweetBerryBushBlock) {
                    this.kobold.triggerActionAnimation();
                    serverLevel.setBlock(cropPos, cropState.setValue(SweetBerryBushBlock.AGE, 1), 3);
                    int tier = this.kobold.getProfessionTier();
                    int berryCount = (tier >= 3) ? (3 + this.kobold.getRandom().nextInt(3)) : (2 + this.kobold.getRandom().nextInt(2));
                    ItemStack berries = new ItemStack(Items.SWEET_BERRIES, berryCount);
                    if (this.kobold.getInventory().canAddItem(berries)) {
                        this.kobold.getInventory().addItem(berries);
                        this.kobold.playSound(SoundEvents.ITEM_PICKUP, 0.25F, 1.2F);
                    } else {
                        Block.popResource(serverLevel, cropPos, berries);
                    }
                    this.kobold.playSound(SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, 1.0F, 1.0F);
                    this.kobold.damageHoe(1);
                    this.kobold.addProfessionXP(2); // +2 XP por bayas
                    this.kobold.addTribeProsperity(1);
                    this.actionCompleted = true;
                    this.stop();
                } else if (serverLevel.getBlockState(this.blockPos).is(Blocks.FARMLAND)
                        || serverLevel.getBlockState(this.blockPos.below()).is(Blocks.FARMLAND)) {
                    BlockPos plantPos = this.blockPos.above();
                    BlockPos soilPos = this.blockPos;
                    if (!serverLevel.getBlockState(soilPos).is(Blocks.FARMLAND)) {
                        soilPos = this.blockPos.below();
                        plantPos = this.blockPos;
                    }

                    if (serverLevel.getBlockState(soilPos).is(Blocks.FARMLAND) && serverLevel.getBlockState(plantPos).isAir()) {
                        ItemStack seed = this.kobold.takeOneSeed();
                        if (!seed.isEmpty()) {
                            BlockState newCrop = this.kobold.getCropForSeed(seed);
                            if (newCrop != null) {
                                this.kobold.triggerActionAnimation();
                                int tier = this.kobold.getProfessionTier();
                                int startAge = 0;
                                if (newCrop.getBlock() instanceof CropBlock cb) {
                                    if (tier >= 4 && serverLevel.getRandom().nextFloat() < 0.25F) {
                                        startAge = Math.min(cb.getMaxAge() - 1, 3);
                                    } else if (tier >= 3 && serverLevel.getRandom().nextFloat() < 0.30F) {
                                        startAge = Math.min(cb.getMaxAge() - 1, 1);
                                    }
                                    newCrop = cb.getStateForAge(startAge);
                                }
                                serverLevel.setBlock(plantPos, newCrop, 3);
                                serverLevel.playSound(null, plantPos, SoundEvents.CROP_PLANTED, SoundSource.BLOCKS, 1.0F, 1.0F);
                                this.kobold.addProfessionXP(1); // +1 XP por siembra
                                if (startAge > 0) {
                                    serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, plantPos.getX() + 0.5D, plantPos.getY() + 0.2D, plantPos.getZ() + 0.5D, 4, 0.2D, 0.1D, 0.2D, 0.02D);
                                }
                            }
                        }
                    }
                    this.actionCompleted = true;
                    this.stop();
                } else {
                    BlockPos targetPos = this.blockPos;
                    if (!isTillableSoilNearWater(serverLevel, targetPos)) {
                        targetPos = this.blockPos.below();
                    }

                    if (this.kobold.isOwned() && this.kobold.canTillWildLand() && isTillableSoilNearWater(serverLevel, targetPos)) {
                        this.kobold.triggerActionAnimation();
                        serverLevel.setBlock(targetPos, Blocks.FARMLAND.defaultBlockState(), 3);
                        serverLevel.playSound(null, targetPos, SoundEvents.HOE_TILL.value(), SoundSource.BLOCKS, 1.0F, 1.0F);
                        serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                                targetPos.getX() + 0.5D, targetPos.getY() + 1.1D, targetPos.getZ() + 0.5D,
                                4, 0.2D, 0.1D, 0.2D, 0.0D);

                        this.kobold.damageHoe(1);
                        this.kobold.addProfessionXP(2); // +2 XP por arar tierra

                        BlockPos plantPos = targetPos.above();
                        if (serverLevel.getBlockState(plantPos).isAir() && this.kobold.hasPlantableSeeds()) {
                            ItemStack seed = this.kobold.takeOneSeed();
                            if (!seed.isEmpty()) {
                                BlockState newCrop = this.kobold.getCropForSeed(seed);
                                if (newCrop != null) {
                                    serverLevel.setBlock(plantPos, newCrop, 3);
                                    serverLevel.playSound(null, plantPos, SoundEvents.CROP_PLANTED, SoundSource.BLOCKS, 1.0F, 1.0F);
                                    this.kobold.addProfessionXP(1); // +1 XP por siembra
                                }
                            }
                        }
                    }
                    this.actionCompleted = true;
                    this.stop();
                }
            }
        }
    }

    public static ItemStack getCropItemForBlock(BlockState state) {
        if (state.is(Blocks.WHEAT)) return new ItemStack(Items.WHEAT);
        if (state.is(Blocks.CARROTS)) return new ItemStack(Items.CARROT);
        if (state.is(Blocks.POTATOES)) return new ItemStack(Items.POTATO);
        if (state.is(Blocks.BEETROOTS)) return new ItemStack(Items.BEETROOT);
        if (state.getBlock() instanceof SweetBerryBushBlock) return new ItemStack(Items.SWEET_BERRIES);
        if (state.is(Blocks.PUMPKIN)) return new ItemStack(Items.PUMPKIN);
        if (state.is(Blocks.MELON)) return new ItemStack(Items.MELON_SLICE, 3);
        return ItemStack.EMPTY;
    }
}
