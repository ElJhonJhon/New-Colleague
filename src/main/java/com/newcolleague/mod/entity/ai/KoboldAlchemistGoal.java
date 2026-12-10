package com.newcolleague.mod.entity.ai;

import com.newcolleague.mod.entity.KoboldGirlEntity;
import com.newcolleague.mod.entity.AbstractTribalEntity.CommandStance;
import com.newcolleague.mod.entity.AbstractTribalEntity.KoboldProfession;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Container;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;

/**
 * Meta de Alquimia, Botánica y Apoyo Sanador Tribal:
 * Exclusiva para la profesión ALCHEMIST (Alquimista).
 * - Recolecta flores silvestres, hongos e ingredientes alquímicos del entorno (con rango escalado por Tier).
 * - En Tier 4, probabilidad del 10% de extraer raíces de reactivos exóticos (Verruga del Nether, Polvo de Blaze, Lágrima de Ghast).
 * - Brinda auxilio médico activo a aliadas heridas o envenenadas (escalando hasta la Panacea Tribal en Tier 4).
 * - A partir de Tier 3, localiza y utiliza de forma autónoma soportes de pociones (Brewing Stand) colocados en la aldea.
 * - En Tier 4, probabilidad del 35% de duplicar pociones y 25% de mutar a Elixires Legendarios
 *   ("Atlas", "Inmortalidad", "Hermes", "Piel de Diamante", "La Peste").
 * - Almacena excedentes en cofres comunales reservando pociones arrojadizas para autodefensa y emergencias.
 */
public class KoboldAlchemistGoal extends Goal {

    private final KoboldGirlEntity kobold;
    private final double speedModifier;

    private @Nullable BlockPos currentForageTarget = null;
    private @Nullable BlockPos currentBrewingStandPos = null;
    private @Nullable KoboldGirlEntity healTarget = null;
    private int actionTicks = 0;
    private int searchCooldown = 0;
    private int healCooldown = 0;
    private int brewCooldown = 0;
    private int combatSupportCooldown = 0;
    private int pathFailTicks = 0;

    public KoboldAlchemistGoal(KoboldGirlEntity kobold, double speedModifier) {
        this.kobold = kobold;
        this.speedModifier = speedModifier;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (this.healCooldown > 0) this.healCooldown--;
        if (this.brewCooldown > 0) this.brewCooldown--;
        if (this.combatSupportCooldown > 0) this.combatSupportCooldown--;

        if (this.kobold.isSleeping() || this.kobold.isInPowerStruggle()) {
            return false;
        }
        if (this.kobold.getProfession() != KoboldProfession.ALCHEMIST) {
            return false;
        }
        if (this.kobold.isOwned() && this.kobold.getCommandStance() != CommandStance.WORK) {
            return false;
        }
        if (!this.kobold.isWorkScheduleTime() || this.kobold.isSleepTime()) {
            return false;
        }

        if (--this.searchCooldown > 0) {
            return false;
        }
        this.searchCooldown = this.kobold.isWorkScheduleTime() ? 3 + this.kobold.getRandom().nextInt(4) : 20 + this.kobold.getRandom().nextInt(20);

        // 1. Prioridad: Asistir y curar aliadas de la tribu con baja salud o aflicciones
        if (this.healCooldown <= 0) {
            this.healTarget = this.findNearbyInjuredAlly();
            if (this.healTarget != null) {
                return true;
            }
        }

        // 2. Prioridad: Destilación en Soporte de Pociones (Tier 3+)
        if (this.kobold.getProfessionTier() >= 3 && this.brewCooldown <= 0 && this.hasBrewingMaterials()) {
            this.currentBrewingStandPos = this.findNearbyBrewingStand();
            if (this.currentBrewingStandPos != null) {
                return true;
            }
        }

        // 3. Prioridad: Recolección botánica de flores silvestres, hongos o raíces
        if (this.kobold.hasFreeInventorySlot()) {
            this.currentForageTarget = this.findNearbyForageTarget();
            if (this.currentForageTarget != null) {
                return true;
            }
        }

        return false;
    }

    @Override
    public boolean canContinueToUse() {
        if (this.kobold.isSleeping() || this.kobold.isInPowerStruggle() || this.pathFailTicks > 140) return false;
        if (this.kobold.getProfession() != KoboldProfession.ALCHEMIST) return false;
        if (this.kobold.isOwned() && this.kobold.getCommandStance() != CommandStance.WORK) return false;
        if (!this.kobold.isWorkScheduleTime() || this.kobold.isSleepTime()) return false;
        if (this.healTarget != null && this.healTarget.isAlive()
                && (this.healTarget.getHealth() < this.healTarget.getMaxHealth()
                || this.healTarget.hasEffect(MobEffects.POISON)
                || this.healTarget.hasEffect(MobEffects.WITHER))) {
            return true;
        }
        if (this.currentBrewingStandPos != null) {
            return this.kobold.level().getBlockState(this.currentBrewingStandPos).is(Blocks.BREWING_STAND) && this.hasBrewingMaterials();
        }
        return this.currentForageTarget != null && !this.kobold.level().getBlockState(this.currentForageTarget).isAir();
    }

    @Override
    public void start() {
        this.actionTicks = 0;
        this.pathFailTicks = 0;
        if (this.healTarget != null) {
            this.kobold.getNavigation().moveTo(this.healTarget, this.speedModifier);
        } else if (this.currentBrewingStandPos != null) {
            this.navigateToBlock(this.currentBrewingStandPos);
        } else if (this.currentForageTarget != null) {
            this.navigateToBlock(this.currentForageTarget);
        }
    }

    @Override
    public void stop() {
        this.currentForageTarget = null;
        this.currentBrewingStandPos = null;
        this.healTarget = null;
        this.actionTicks = 0;
        this.searchCooldown = (this.pathFailTicks > 140) ? 40 : (this.kobold.isWorkScheduleTime() ? 3 : 20);
        this.pathFailTicks = 0;
        this.kobold.getNavigation().stop();
    }

    private void navigateToBlock(BlockPos targetPos) {
        double distSq = this.kobold.distanceToSqr(targetPos.getX() + 0.5D, targetPos.getY(), targetPos.getZ() + 0.5D);
        if (distSq > 26.0D * 26.0D) {
            net.minecraft.world.phys.Vec3 dir = new net.minecraft.world.phys.Vec3(
                    targetPos.getX() + 0.5D - this.kobold.getX(),
                    0.0D,
                    targetPos.getZ() + 0.5D - this.kobold.getZ()
            );
            double hLen = dir.horizontalDistance();
            if (hLen > 0.1D) {
                net.minecraft.world.phys.Vec3 step = this.kobold.position().add(dir.scale(22.0D / hLen));
                int wy = this.kobold.level().getHeight(
                        net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        (int) Math.floor(step.x),
                        (int) Math.floor(step.z)
                );
                this.kobold.getNavigation().moveTo(step.x, wy, step.z, this.speedModifier);
                return;
            }
        }
        this.kobold.getNavigation().moveTo(targetPos.getX() + 0.5D, targetPos.getY(), targetPos.getZ() + 0.5D, this.speedModifier);
    }

    @Override
    public void tick() {
        if (this.healCooldown > 0) this.healCooldown--;
        if (this.brewCooldown > 0) this.brewCooldown--;
        if (this.combatSupportCooldown > 0) this.combatSupportCooldown--;

        // Comprobación de apoyo arrojadizo de emergencia si hay aliadas en peligro o amenazas
        this.checkEmergencyCombatSplashSupport();

        // Rama A: Auxilio médico a aliada
        if (this.healTarget != null) {
            if (!this.healTarget.isAlive()
                    || (this.healTarget.getHealth() >= this.healTarget.getMaxHealth()
                    && !this.healTarget.hasEffect(MobEffects.POISON)
                    && !this.healTarget.hasEffect(MobEffects.WITHER))) {
                this.healTarget = null;
                this.stop();
                return;
            }

            this.kobold.getLookControl().setLookAt(this.healTarget, 30.0F, 30.0F);
            double distSq = this.kobold.distanceToSqr(this.healTarget);

            if (distSq <= 6.25D) {
                this.pathFailTicks = 0;
                this.kobold.getNavigation().stop();
                this.actionTicks++;
                if (this.actionTicks >= 20) {
                    this.actionTicks = 0;
                    this.administerAid(this.healTarget);
                    this.healTarget = null;
                    this.stop();
                }
            } else {
                this.pathFailTicks++;
                if (this.kobold.getNavigation().isDone() || this.pathFailTicks % 20 == 0) {
                    this.kobold.getNavigation().moveTo(this.healTarget, this.speedModifier);
                }
            }
            return;
        }

        // Rama B: Destilación autónoma en el Soporte de Pociones (Tier 3+)
        if (this.currentBrewingStandPos != null) {
            Level level = this.kobold.level();
            BlockState state = level.getBlockState(this.currentBrewingStandPos);
            if (!state.is(Blocks.BREWING_STAND) || !this.hasBrewingMaterials()) {
                this.currentBrewingStandPos = null;
                this.stop();
                return;
            }

            this.kobold.getLookControl().setLookAt(
                    this.currentBrewingStandPos.getX() + 0.5D,
                    this.currentBrewingStandPos.getY() + 0.5D,
                    this.currentBrewingStandPos.getZ() + 0.5D,
                    30.0F, 30.0F
            );

            double distSq = this.kobold.distanceToSqr(
                    this.currentBrewingStandPos.getX() + 0.5D,
                    this.currentBrewingStandPos.getY() + 0.5D,
                    this.currentBrewingStandPos.getZ() + 0.5D
            );

            if (distSq <= 6.25D) {
                this.pathFailTicks = 0;
                this.kobold.getNavigation().stop();
                this.actionTicks++;

                // Efectos de destilación mientras trabaja en el alambique
                if (this.actionTicks % 10 == 0 && level instanceof ServerLevel sl) {
                    this.kobold.playSound(SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, 0.7F, 1.2F);
                    sl.sendParticles(ParticleTypes.SMOKE,
                            this.currentBrewingStandPos.getX() + 0.5D,
                            this.currentBrewingStandPos.getY() + 0.6D,
                            this.currentBrewingStandPos.getZ() + 0.5D,
                            6, 0.2D, 0.2D, 0.2D, 0.02D);
                }

                if (this.actionTicks >= 30) {
                    this.actionTicks = 0;
                    this.brewAtBrewingStand(level, this.currentBrewingStandPos);
                    this.currentBrewingStandPos = null;
                    this.brewCooldown = 300; // 15s de enfriamiento entre destilaciones
                    this.stop();
                }
            } else {
                this.pathFailTicks++;
                if (this.kobold.getNavigation().isDone() || this.pathFailTicks % 20 == 0) {
                    this.navigateToBlock(this.currentBrewingStandPos);
                }
            }
            return;
        }

        // Rama C: Recolección botánica de flores silvestres y hongos
        if (this.currentForageTarget != null) {
            Level level = this.kobold.level();
            BlockState state = level.getBlockState(this.currentForageTarget);
            if (state.isAir() || !isForageable(state)) {
                this.currentForageTarget = null;
                this.stop();
                return;
            }

            this.kobold.getLookControl().setLookAt(
                    this.currentForageTarget.getX() + 0.5D,
                    this.currentForageTarget.getY() + 0.5D,
                    this.currentForageTarget.getZ() + 0.5D,
                    30.0F, 30.0F
            );

            double distSq = this.kobold.distanceToSqr(
                    this.currentForageTarget.getX() + 0.5D,
                    this.currentForageTarget.getY() + 0.5D,
                    this.currentForageTarget.getZ() + 0.5D
            );

            if (distSq <= 6.25D) {
                this.pathFailTicks = 0;
                this.kobold.getNavigation().stop();
                this.actionTicks++;
                if (this.actionTicks >= 15) {
                    this.actionTicks = 0;
                    this.harvestForageBlock(level, this.currentForageTarget);
                    this.currentForageTarget = null;
                    this.stop();
                }
            } else {
                this.pathFailTicks++;
                if (this.kobold.getNavigation().isDone() || this.pathFailTicks % 20 == 0) {
                    this.navigateToBlock(this.currentForageTarget);
                }
            }
        }
    }

    private @Nullable KoboldGirlEntity findNearbyInjuredAlly() {
        List<KoboldGirlEntity> allies = this.kobold.level().getEntitiesOfClass(
                KoboldGirlEntity.class,
                this.kobold.getBoundingBox().inflate(16.0D, 6.0D, 16.0D),
                k -> k != this.kobold && k.isAlive()
                        && (this.kobold.getTribeName().equals(k.getTribeName()) || (this.kobold.isOwned() && k.isOwned()))
                        && (k.getHealth() <= k.getMaxHealth() * 0.65F || k.hasEffect(MobEffects.POISON) || k.hasEffect(MobEffects.WITHER))
        );
        return allies.isEmpty() ? null : allies.get(0);
    }

    private void administerAid(KoboldGirlEntity patient) {
        if (this.kobold.level() instanceof ServerLevel sl) {
            int tier = this.kobold.getProfessionTier();
            float healAmount;

            if (tier >= 4) {
                // Tier 4: Panacea Tribal (Gran Maestra Alquimista)
                healAmount = 14.0F;

                // Elimina todos los efectos negativos del paciente
                List<Holder<MobEffect>> negativeEffects = new ArrayList<>();
                for (MobEffectInstance effectInst : patient.getActiveEffects()) {
                    if (!effectInst.getEffect().value().isBeneficial()) {
                        negativeEffects.add(effectInst.getEffect());
                    }
                }
                for (Holder<MobEffect> neg : negativeEffects) {
                    patient.removeEffect(neg);
                }

                // Otorga Regeneración II y Resistencia I por 15 segundos (300 ticks) + Absorción
                patient.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 300, 1));
                patient.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 300, 0));
                patient.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 300, 1));

                this.healCooldown = 80; // 4s cooldown
                sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, patient.getX(), patient.getY() + 1.2D, patient.getZ(), 14, 0.4D, 0.5D, 0.4D, 0.06D);
            } else if (tier == 3) {
                // Tier 3: Alquimista Veterana
                healAmount = 10.0F;
                patient.removeEffect(MobEffects.POISON);
                patient.removeEffect(MobEffects.WITHER);
                patient.removeEffect(MobEffects.HUNGER);
                patient.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 160, 1)); // 8s
                patient.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 160, 0)); // 8s
                this.healCooldown = 100; // 5s cooldown
            } else if (tier == 2) {
                // Tier 2: Boticaria Tribal
                healAmount = 8.0F;
                patient.removeEffect(MobEffects.POISON);
                patient.removeEffect(MobEffects.WITHER);
                patient.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 0)); // 5s
                this.healCooldown = 120; // 6s cooldown
            } else {
                // Tier 1: Alquimista Novata
                healAmount = 4.0F;
                patient.removeEffect(MobEffects.POISON);
                this.healCooldown = 200; // 10s cooldown
            }

            patient.heal(healAmount);
            this.kobold.addProfessionXP(4);
            this.kobold.addTribeProsperity(2);

            this.kobold.playSound(SoundEvents.BREWING_STAND_BREW, 0.9F, 1.2F);
            patient.playSound(SoundEvents.PLAYER_BURP, 0.8F, 1.0F);

            sl.sendParticles(ParticleTypes.HEART, patient.getX(), patient.getY() + 1.2D, patient.getZ(), 8, 0.3D, 0.3D, 0.3D, 0.05D);
            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.kobold.getX(), this.kobold.getY() + 1.2D, this.kobold.getZ(), 6, 0.2D, 0.2D, 0.2D, 0.05D);
        }
    }

    private @Nullable BlockPos findNearbyBrewingStand() {
        Level level = this.kobold.level();
        BlockPos center = this.kobold.getCampCenterPos();
        if (center == null) center = this.kobold.blockPosition();

        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        int radius = 24;

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                for (int dy = -3; dy <= 4; dy++) {
                    mpos.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                    if (level.getBlockState(mpos).is(Blocks.BREWING_STAND)) {
                        double dist = this.kobold.distanceToSqr(mpos.getX() + 0.5D, mpos.getY(), mpos.getZ() + 0.5D);
                        if (dist < bestDist) {
                            bestDist = dist;
                            best = mpos.immutable();
                        }
                    }
                }
            }
        }
        return best;
    }

    private boolean hasBrewingMaterials() {
        Container inv = this.kobold.getInventory();
        boolean hasBottle = false;
        boolean hasReagent = false;

        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.is(Items.GLASS_BOTTLE) || stack.is(Items.POTION)) {
                hasBottle = true;
            }
            if (isBrewingReagent(stack.getItem())) {
                hasReagent = true;
            }
            if (hasBottle && hasReagent) return true;
        }
        return false;
    }

    private static boolean isBrewingReagent(Item item) {
        return item == Items.NETHER_WART
                || item == Items.BLAZE_POWDER
                || item == Items.SUGAR
                || item == Items.MAGMA_CREAM
                || item == Items.GOLDEN_CARROT
                || item == Items.GLISTERING_MELON_SLICE
                || item == Items.GHAST_TEAR
                || item == Items.FERMENTED_SPIDER_EYE
                || item == Items.SPIDER_EYE
                || item == Items.RED_MUSHROOM
                || item == Items.BROWN_MUSHROOM
                || item == Items.REDSTONE
                || item == Items.GLOWSTONE_DUST;
    }

    private void brewAtBrewingStand(Level level, BlockPos standPos) {
        if (!(level instanceof ServerLevel sl)) return;

        Container inv = this.kobold.getInventory();
        int bottleSlot = -1;
        int reagentSlot = -1;

        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (bottleSlot == -1 && (stack.is(Items.POTION) || stack.is(Items.GLASS_BOTTLE))) {
                bottleSlot = i;
            }
            if (reagentSlot == -1 && isBrewingReagent(stack.getItem())) {
                reagentSlot = i;
            }
        }

        if (bottleSlot == -1 || reagentSlot == -1) return;

        ItemStack bottleStack = inv.getItem(bottleSlot);
        ItemStack reagentStack = inv.getItem(reagentSlot);
        Item reagentItem = reagentStack.getItem();

        // Consumir 1 frasco y 1 reactivo del inventario
        this.kobold.shrinkItemInInventory(bottleStack.getItem(), 1);
        this.kobold.shrinkItemInInventory(reagentItem, 1);

        int tier = this.kobold.getProfessionTier();
        boolean rollLegendary = (tier >= 4 && this.kobold.getRandom().nextFloat() < 0.25F);
        boolean rollDuplicate = (tier >= 4 && this.kobold.getRandom().nextFloat() < 0.35F);

        ItemStack resultPotion;

        if (rollLegendary) {
            resultPotion = createLegendaryElixir(reagentItem);
            this.kobold.addProfessionXP(25);
            this.kobold.addTribeProsperity(6);

            sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, standPos.getX() + 0.5D, standPos.getY() + 1.0D, standPos.getZ() + 0.5D, 24, 0.4D, 0.5D, 0.4D, 0.08D);
            sl.sendParticles(ParticleTypes.WITCH, standPos.getX() + 0.5D, standPos.getY() + 1.0D, standPos.getZ() + 0.5D, 16, 0.3D, 0.4D, 0.3D, 0.03D);
            this.kobold.playSound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.9F, 1.2F);
            this.kobold.playSound(SoundEvents.TOTEM_USE, 0.7F, 1.4F);

            Component legendName = resultPotion.getHoverName();
            Component koboldName = !this.kobold.getCustomGivenName().isEmpty()
                    ? Component.literal(this.kobold.getCustomGivenName())
                    : Component.translatable("entity.newcolleaguemod.kobold_girl.alchemist_default");
            Component msg = Component.translatable("message.newcolleaguemod.alchemist.legendary_brewed", koboldName, legendName)
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);

            ServerPlayer owner = this.kobold.getOwner() instanceof ServerPlayer sp ? sp : null;
            if (owner != null) {
                owner.sendSystemMessage(msg);
            } else {
                for (ServerPlayer player : sl.players()) {
                    if (player.distanceToSqr(this.kobold) < 2500.0D) {
                        player.sendSystemMessage(msg);
                    }
                }
            }
        } else {
            resultPotion = createStandardTierPotion(reagentItem);
            this.kobold.addProfessionXP(8);
            this.kobold.addTribeProsperity(3);

            this.kobold.playSound(SoundEvents.BREWING_STAND_BREW, 1.0F, 1.0F);
            sl.sendParticles(ParticleTypes.WITCH, standPos.getX() + 0.5D, standPos.getY() + 0.8D, standPos.getZ() + 0.5D, 12, 0.3D, 0.3D, 0.3D, 0.05D);
            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.kobold.getX(), this.kobold.getY() + 1.2D, this.kobold.getZ(), 6, 0.2D, 0.2D, 0.2D, 0.04D);
        }

        // En Tier 4: Probabilidad del 35% de duplicar la poción resultante
        if (rollDuplicate) {
            resultPotion.setCount(2);
            this.kobold.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, 1.6F);
            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, standPos.getX() + 0.5D, standPos.getY() + 1.2D, standPos.getZ() + 0.5D, 10, 0.3D, 0.3D, 0.3D, 0.05D);
        }

        ItemStack leftover = this.kobold.getInventory().addItem(resultPotion);
        if (!leftover.isEmpty()) {
            this.kobold.spawnAtLocation(sl, leftover);
        }

        // Almacenar en cofres comunales si acumula suficientes suministros
        this.tryStoreExcessSupplies(sl);
    }

    public static ItemStack createLegendaryElixir(@Nullable Item reagent) {
        int pick;
        if (reagent == Items.BLAZE_POWDER) pick = 0; // Atlas
        else if (reagent == Items.GHAST_TEAR) pick = 1; // Inmortalidad
        else if (reagent == Items.SUGAR) pick = 2; // Hermes
        else if (reagent == Items.MAGMA_CREAM) pick = 3; // Piel de Diamante
        else if (reagent == Items.SPIDER_EYE || reagent == Items.FERMENTED_SPIDER_EYE) pick = 4; // La Peste
        else pick = (int)(Math.random() * 5.0);

        return switch (pick) {
            case 0 -> {
                // "Atlas" (Fuerza IV por 6:00 min + Resistencia II por 6:00 min)
                ItemStack stack = new ItemStack(Items.POTION);
                List<MobEffectInstance> effects = List.of(
                        new MobEffectInstance(MobEffects.STRENGTH, 7200, 3), // Fuerza IV (amp 3)
                        new MobEffectInstance(MobEffects.RESISTANCE, 7200, 1)  // Resistencia II (amp 1)
                );
                PotionContents contents = new PotionContents(Optional.empty(), Optional.of(0xC0392B), effects, Optional.empty());
                stack.set(DataComponents.POTION_CONTENTS, contents);
                stack.set(DataComponents.CUSTOM_NAME, Component.translatable("item.newcolleaguemod.elixir.atlas").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
                yield stack;
            }
            case 1 -> {
                // "Inmortalidad" (Regeneración IV por 3:00 min + Absorción III por 3:00 min)
                ItemStack stack = new ItemStack(Items.POTION);
                List<MobEffectInstance> effects = List.of(
                        new MobEffectInstance(MobEffects.REGENERATION, 3600, 3), // Regen IV (amp 3)
                        new MobEffectInstance(MobEffects.ABSORPTION, 3600, 2)    // Absorción III (amp 2)
                );
                PotionContents contents = new PotionContents(Optional.empty(), Optional.of(0xFF69B4), effects, Optional.empty());
                stack.set(DataComponents.POTION_CONTENTS, contents);
                stack.set(DataComponents.CUSTOM_NAME, Component.translatable("item.newcolleaguemod.elixir.immortality").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
                yield stack;
            }
            case 2 -> {
                // "Hermes" (Velocidad IV por 8:00 min + Salto III por 8:00 min)
                ItemStack stack = new ItemStack(Items.POTION);
                List<MobEffectInstance> effects = List.of(
                        new MobEffectInstance(MobEffects.SPEED, 9600, 3),     // Velocidad IV (amp 3)
                        new MobEffectInstance(MobEffects.JUMP_BOOST, 9600, 2) // Salto III (amp 2)
                );
                PotionContents contents = new PotionContents(Optional.empty(), Optional.of(0x00FFFF), effects, Optional.empty());
                stack.set(DataComponents.POTION_CONTENTS, contents);
                stack.set(DataComponents.CUSTOM_NAME, Component.translatable("item.newcolleaguemod.elixir.hermes").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
                yield stack;
            }
            case 3 -> {
                // "Piel de Diamante" (Resistencia III por 5:00 min + Resistencia Fuego por 5:00 min)
                ItemStack stack = new ItemStack(Items.POTION);
                List<MobEffectInstance> effects = List.of(
                        new MobEffectInstance(MobEffects.RESISTANCE, 6000, 2),     // Resistencia III (amp 2)
                        new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 6000, 0) // Inmunidad a fuego/lava
                );
                PotionContents contents = new PotionContents(Optional.empty(), Optional.of(0x5DADE2), effects, Optional.empty());
                stack.set(DataComponents.POTION_CONTENTS, contents);
                stack.set(DataComponents.CUSTOM_NAME, Component.translatable("item.newcolleaguemod.elixir.diamond_skin").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
                yield stack;
            }
            default -> {
                // "La Peste" (Arrojadiza! Veneno IV + Debilidad III + Lentitud III por 45s)
                ItemStack stack = new ItemStack(Items.SPLASH_POTION);
                List<MobEffectInstance> effects = List.of(
                        new MobEffectInstance(MobEffects.POISON, 900, 3),   // Veneno IV (amp 3)
                        new MobEffectInstance(MobEffects.WEAKNESS, 900, 2), // Debilidad III (amp 2)
                        new MobEffectInstance(MobEffects.SLOWNESS, 900, 2)  // Lentitud III (amp 2)
                );
                PotionContents contents = new PotionContents(Optional.empty(), Optional.of(0x196F3D), effects, Optional.empty());
                stack.set(DataComponents.POTION_CONTENTS, contents);
                stack.set(DataComponents.CUSTOM_NAME, Component.translatable("item.newcolleaguemod.elixir.plague").withStyle(ChatFormatting.DARK_GREEN, ChatFormatting.BOLD));
                yield stack;
            }
        };
    }

    private ItemStack createStandardTierPotion(Item reagent) {
        if (reagent == Items.BLAZE_POWDER) {
            ItemStack stack = new ItemStack(Items.POTION);
            List<MobEffectInstance> effects = List.of(new MobEffectInstance(MobEffects.STRENGTH, 3600, 1));
            stack.set(DataComponents.POTION_CONTENTS, new PotionContents(Optional.empty(), Optional.of(0x960606), effects, Optional.empty()));
            stack.set(DataComponents.CUSTOM_NAME, Component.translatable("item.newcolleaguemod.potion.strength_2").withStyle(ChatFormatting.RED));
            return stack;
        } else if (reagent == Items.SUGAR) {
            ItemStack stack = new ItemStack(Items.POTION);
            List<MobEffectInstance> effects = List.of(new MobEffectInstance(MobEffects.SPEED, 3600, 1));
            stack.set(DataComponents.POTION_CONTENTS, new PotionContents(Optional.empty(), Optional.of(0x33EBFF), effects, Optional.empty()));
            stack.set(DataComponents.CUSTOM_NAME, Component.translatable("item.newcolleaguemod.potion.speed_2").withStyle(ChatFormatting.AQUA));
            return stack;
        } else if (reagent == Items.MAGMA_CREAM) {
            ItemStack stack = new ItemStack(Items.POTION);
            List<MobEffectInstance> effects = List.of(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 9600, 0));
            stack.set(DataComponents.POTION_CONTENTS, new PotionContents(Optional.empty(), Optional.of(0xEAA426), effects, Optional.empty()));
            stack.set(DataComponents.CUSTOM_NAME, Component.translatable("item.newcolleaguemod.potion.fire_resistance").withStyle(ChatFormatting.GOLD));
            return stack;
        } else if (reagent == Items.GOLDEN_CARROT) {
            ItemStack stack = new ItemStack(Items.POTION);
            List<MobEffectInstance> effects = List.of(new MobEffectInstance(MobEffects.NIGHT_VISION, 9600, 0));
            stack.set(DataComponents.POTION_CONTENTS, new PotionContents(Optional.empty(), Optional.of(0x1F1FA1), effects, Optional.empty()));
            stack.set(DataComponents.CUSTOM_NAME, Component.translatable("item.newcolleaguemod.potion.night_vision").withStyle(ChatFormatting.BLUE));
            return stack;
        } else if (reagent == Items.GLISTERING_MELON_SLICE) {
            ItemStack stack = new ItemStack(Items.SPLASH_POTION);
            List<MobEffectInstance> effects = List.of(new MobEffectInstance(MobEffects.INSTANT_HEALTH, 1, 1));
            stack.set(DataComponents.POTION_CONTENTS, new PotionContents(Optional.empty(), Optional.of(0xF82423), effects, Optional.empty()));
            stack.set(DataComponents.CUSTOM_NAME, Component.translatable("item.newcolleaguemod.potion.splash_healing_2").withStyle(ChatFormatting.LIGHT_PURPLE));
            return stack;
        } else if (reagent == Items.SPIDER_EYE || reagent == Items.FERMENTED_SPIDER_EYE) {
            ItemStack stack = new ItemStack(Items.SPLASH_POTION);
            List<MobEffectInstance> effects = List.of(new MobEffectInstance(MobEffects.POISON, 432, 1));
            stack.set(DataComponents.POTION_CONTENTS, new PotionContents(Optional.empty(), Optional.of(0x4E9331), effects, Optional.empty()));
            stack.set(DataComponents.CUSTOM_NAME, Component.translatable("item.newcolleaguemod.potion.splash_poison_2").withStyle(ChatFormatting.DARK_GREEN));
            return stack;
        } else {
            ItemStack stack = new ItemStack(Items.POTION);
            List<MobEffectInstance> effects = List.of(new MobEffectInstance(MobEffects.REGENERATION, 900, 1));
            stack.set(DataComponents.POTION_CONTENTS, new PotionContents(Optional.empty(), Optional.of(0xCD5CAB), effects, Optional.empty()));
            stack.set(DataComponents.CUSTOM_NAME, Component.translatable("item.newcolleaguemod.potion.regeneration_2").withStyle(ChatFormatting.LIGHT_PURPLE));
            return stack;
        }
    }

    private @Nullable BlockPos findNearbyForageTarget() {
        Level level = this.kobold.level();
        BlockPos center = this.kobold.getCampCenterPos();
        if (center == null) center = this.kobold.blockPosition();

        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;

        int tier = this.kobold.getProfessionTier();
        int radius = switch (tier) {
            case 2 -> 20;
            case 3 -> 24;
            case 4 -> 32;
            default -> 16;
        };

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                for (int dy = -3; dy <= 4; dy++) {
                    mpos.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                    if (this.kobold.isPosInsideAnyOccupiedPlot(mpos.getX(), mpos.getZ())) continue;

                    BlockState state = level.getBlockState(mpos);
                    if (isForageable(state)) {
                        double dist = this.kobold.distanceToSqr(mpos.getX() + 0.5D, mpos.getY(), mpos.getZ() + 0.5D);
                        if (dist < bestDist) {
                            bestDist = dist;
                            best = mpos.immutable();
                        }
                    }
                }
            }
        }
        return best;
    }

    private static boolean isForageable(BlockState state) {
        return state.is(BlockTags.FLOWERS)
                || state.is(Blocks.BROWN_MUSHROOM)
                || state.is(Blocks.RED_MUSHROOM)
                || state.is(Blocks.NETHER_WART);
    }

    private void harvestForageBlock(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (level instanceof ServerLevel sl) {
            sl.levelEvent(2001, pos, Block.getId(state));
            sl.destroyBlock(pos, true, this.kobold);
            this.kobold.playSound(SoundEvents.GRASS_BREAK, 1.0F, 1.0F);

            // Conceder XP por botánica
            this.kobold.addProfessionXP(1);

            // En Tier 4 (Gran Maestra Alquimista): 10% de probabilidad de extraer raíces de reactivos exóticos
            if (this.kobold.getProfessionTier() >= 4 && this.kobold.getRandom().nextFloat() < 0.10F) {
                float r = this.kobold.getRandom().nextFloat();
                ItemStack exotic;
                if (r < 0.50F) {
                    exotic = new ItemStack(Items.NETHER_WART, 1 + this.kobold.getRandom().nextInt(2));
                } else if (r < 0.80F) {
                    exotic = new ItemStack(Items.BLAZE_POWDER, 1);
                } else {
                    exotic = new ItemStack(Items.GHAST_TEAR, 1);
                }

                ItemStack left = this.kobold.getInventory().addItem(exotic);
                if (!left.isEmpty()) {
                    this.kobold.spawnAtLocation(sl, left);
                }

                sl.sendParticles(ParticleTypes.ENCHANT, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, 8, 0.2D, 0.2D, 0.2D, 0.05D);
                this.kobold.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.8F, 1.4F);
            }

            // Intentar crafteo alquímico tras recolectar
            this.kobold.tryCraftAlchemySupplies();

            // Almacenar insumos si acumula buena cantidad
            this.tryStoreExcessSupplies(sl);
        }
    }

    private void tryStoreExcessSupplies(ServerLevel sl) {
        int potionOrHerbCount = 0;
        for (int i = 0; i < this.kobold.getInventory().getContainerSize(); i++) {
            ItemStack s = this.kobold.getInventory().getItem(i);
            if (s.is(Items.GLASS_BOTTLE) || s.is(Items.POTION) || s.is(Items.SPLASH_POTION)
                    || s.is(Items.GOLDEN_CARROT) || s.is(Items.GLISTERING_MELON_SLICE)
                    || s.is(Items.GOLDEN_APPLE) || s.is(Items.BROWN_MUSHROOM) || s.is(Items.RED_MUSHROOM)) {
                potionOrHerbCount += s.getCount();
            }
        }
        if (potionOrHerbCount < 8) return;

        BlockPos center = this.kobold.getCampCenterPos();
        BlockPos chestPos = this.kobold.findNearbyUniqueChests(sl, center != null ? center : this.kobold.blockPosition(), 36, 1)
                .stream().findFirst().orElse(null);

        if (chestPos != null) {
            Container chest = KoboldGirlEntity.getChestContainer(sl, chestPos);
            if (chest != null) {
                boolean keptSplash = false;
                for (int i = 0; i < this.kobold.getInventory().getContainerSize(); i++) {
                    ItemStack s = this.kobold.getInventory().getItem(i);
                    // Reservar al menos 1 poción arrojadiza para autodefensa y emergencias médicas
                    if (s.is(Items.SPLASH_POTION)) {
                        if (!keptSplash) {
                            keptSplash = true;
                            if (s.getCount() > 1) {
                                ItemStack toDeposit = s.copyWithCount(s.getCount() - 1);
                                ItemStack leftover = KoboldGirlEntity.addItemToContainer(chest, toDeposit);
                                s.setCount(1 + leftover.getCount());
                            }
                            continue;
                        }
                    }
                    if (s.is(Items.POTION) || s.is(Items.SPLASH_POTION) || s.is(Items.GOLDEN_CARROT)
                            || s.is(Items.GLISTERING_MELON_SLICE) || s.is(Items.GOLDEN_APPLE)) {
                        ItemStack leftover = KoboldGirlEntity.addItemToContainer(chest, s);
                        this.kobold.getInventory().setItem(i, leftover);
                    }
                }
                this.kobold.playSound(SoundEvents.CHEST_CLOSE, 0.7F, 1.0F);
            }
        }
    }

    private void checkEmergencyCombatSplashSupport() {
        if (this.combatSupportCooldown > 0) return;
        Level level = this.kobold.level();
        if (!(level instanceof ServerLevel)) return;

        // 1. Apoyo curativo a aliada en peligro crítico (< 40% vida)
        List<KoboldGirlEntity> allies = level.getEntitiesOfClass(
                KoboldGirlEntity.class,
                this.kobold.getBoundingBox().inflate(12.0D, 4.0D, 12.0D),
                k -> k != this.kobold && k.isAlive()
                        && (this.kobold.getTribeName().equals(k.getTribeName()) || (this.kobold.isOwned() && k.isOwned()))
                        && k.getHealth() <= k.getMaxHealth() * 0.40F
        );

        if (!allies.isEmpty()) {
            KoboldGirlEntity targetAlly = allies.get(0);
            int splashSlot = findSplashPotionInInventory(true);
            if (splashSlot != -1) {
                ItemStack potionStack = this.kobold.getInventory().removeItem(splashSlot, 1);
                ThrownSplashPotion thrown = new ThrownSplashPotion(level, this.kobold, potionStack);
                double dx = targetAlly.getX() - this.kobold.getX();
                double dy = targetAlly.getY(0.5D) - this.kobold.getEyeY();
                double dz = targetAlly.getZ() - this.kobold.getZ();
                thrown.shoot(dx, dy + 0.3D, dz, 0.75F, 1.0F);
                level.addFreshEntity(thrown);

                this.kobold.playSound(SoundEvents.SPLASH_POTION_THROW, 1.0F, 1.0F);
                this.combatSupportCooldown = 100; // 5s
                return;
            }
        }

        // 2. Apoyo ofensivo arrojadizo si un enemigo hostil amenaza a la alquimista
        if (this.kobold.getTarget() != null && this.kobold.getTarget().isAlive()) {
            double distSq = this.kobold.distanceToSqr(this.kobold.getTarget());
            if (distSq >= 16.0D && distSq <= 144.0D) { // Entre 4 y 12 bloques
                int splashSlot = findSplashPotionInInventory(false);
                if (splashSlot != -1) {
                    ItemStack potionStack = this.kobold.getInventory().removeItem(splashSlot, 1);
                    ThrownSplashPotion thrown = new ThrownSplashPotion(level, this.kobold, potionStack);
                    double dx = this.kobold.getTarget().getX() - this.kobold.getX();
                    double dy = this.kobold.getTarget().getY(0.5D) - this.kobold.getEyeY();
                    double dz = this.kobold.getTarget().getZ() - this.kobold.getZ();
                    thrown.shoot(dx, dy + 0.3D, dz, 0.75F, 1.0F);
                    level.addFreshEntity(thrown);

                    this.kobold.playSound(SoundEvents.SPLASH_POTION_THROW, 1.0F, 1.0F);
                    this.combatSupportCooldown = 120; // 6s
                }
            }
        }
    }

    private int findSplashPotionInInventory(boolean beneficial) {
        Container inv = this.kobold.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.is(Items.SPLASH_POTION)) {
                PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
                if (contents != null) {
                    boolean hasBeneficial = false;
                    boolean hasHarmful = false;
                    for (MobEffectInstance inst : contents.getAllEffects()) {
                        if (inst.getEffect().value().isBeneficial()) {
                            hasBeneficial = true;
                        } else {
                            hasHarmful = true;
                        }
                    }
                    if (beneficial && hasBeneficial) return i;
                    if (!beneficial && hasHarmful) return i;
                }
            }
        }
        return -1;
    }
}
