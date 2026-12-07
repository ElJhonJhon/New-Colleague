package com.newcolleague.mod.entity.boss;

import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.animation.object.PlayState;
import com.geckolib.animation.state.AnimationTest;
import com.newcolleague.mod.entity.ModEntities;
import com.newcolleague.mod.sound.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Bestia con Espinas "Spike":
 * Coloso cuadrúpedo/bípedo recubierto de espinas afiladas (estilo Crash Mind Over Mutant).
 * - Reflejo de daño cuerpo a cuerpo por espinas corporales.
 * - Ataque combo "attack1": Doble golpe con deslizamiento frontal de 2 bloques.
 * - Ataque embestida "attack2": Carrera a alta velocidad en línea recta durante 3.42s invulnerable.
 * - Ataque especial "special": Carga telúrica hasta el segundo 1.08 y genera 3 círculos expansivos
 *   de espinas terrenales vivientes (SpecialAttackSpikeEntity).
 * - Ciclo de sueño: "fall_sleep" seguido de "sleep" en bucle durante la noche, "wake_up" en reversa.
 * - Estado aturdido: Reproduce la animación "stun".
 */
public class SpikeBeastEntity extends AbstractBossBeastEntity {

    public enum AttackState {
        NONE(0),
        COMBO1(1),
        CHARGE2(2),
        SPECIAL(3),
        INTIMIDATION(4),
        CHARGE_STUN(5),
        EAT(6);

        private final int id;

        AttackState(int id) {
            this.id = id;
        }

        public int getId() {
            return this.id;
        }

        public static AttackState byId(int id) {
            for (AttackState s : values()) {
                if (s.id == id) return s;
            }
            return NONE;
        }
    }

    private static final EntityDataAccessor<Integer> DATA_ATTACK_STATE =
            SynchedEntityData.defineId(SpikeBeastEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_SLEEPING =
            SynchedEntityData.defineId(SpikeBeastEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_WAKING =
            SynchedEntityData.defineId(SpikeBeastEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_COMBO_COOLDOWN =
            SynchedEntityData.defineId(SpikeBeastEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_CHARGE_COOLDOWN =
            SynchedEntityData.defineId(SpikeBeastEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SPECIAL_COOLDOWN =
            SynchedEntityData.defineId(SpikeBeastEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_INTIMIDATING =
            SynchedEntityData.defineId(SpikeBeastEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<ItemStack> DATA_HELD_FOOD_0 =
            SynchedEntityData.defineId(SpikeBeastEntity.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<ItemStack> DATA_HELD_FOOD_1 =
            SynchedEntityData.defineId(SpikeBeastEntity.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<ItemStack> DATA_HELD_FOOD_2 =
            SynchedEntityData.defineId(SpikeBeastEntity.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<ItemStack> DATA_HELD_FOOD_3 =
            SynchedEntityData.defineId(SpikeBeastEntity.class, EntityDataSerializers.ITEM_STACK);

    // Animaciones registradas en spike.animation.json
    private static final RawAnimation IDLE_ANIM = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK_ANIM = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation ATTACK1_ANIM = RawAnimation.begin().thenPlay("attack1");
    private static final RawAnimation ATTACK2_ANIM = RawAnimation.begin().thenPlay("attack2");
    private static final RawAnimation SPECIAL_ANIM = RawAnimation.begin().thenPlayAndHold("special");
    private static final RawAnimation INTIMIDACION_ANIM = RawAnimation.begin().thenPlayAndHold("intimidacion");
    private static final RawAnimation FALL_SLEEP_ANIM = RawAnimation.begin().thenPlay("fall_sleep").thenLoop("sleep");
    private static final RawAnimation WAKE_UP_ANIM = RawAnimation.begin().thenPlay("fall_sleep");
    private static final RawAnimation STUN_ANIM = RawAnimation.begin().thenLoop("stun");
    private static final RawAnimation CHARGE_STUN_ANIM = RawAnimation.begin().thenPlayAndHold("stun");
    private static final RawAnimation EAT_ANIM = RawAnimation.begin().thenPlay("eat");
    private static final RawAnimation DEATH_ANIM = RawAnimation.begin().thenPlayAndHold("fall_sleep");

    private int attackTickCounter = 0;
    private int attackCooldown = 0;
    private int wakingTickCounter = 0;
    private int sleepCooldownTicks = 0;
    private int recentCombatTicks = 0;
    private int nonPlayerRoarCooldown = 0;
    private int eatCooldown = 0;
    private int heldFoodWaitTicks = 0;
    private boolean clientWakeSeekDone = false;
    private Vec3 dashDirection = Vec3.ZERO;
    private int blockedForwardTicks = 0;
    private final Set<UUID> chargeHitVictims = new HashSet<>();
    private final Map<UUID, Integer> fleeingMobs = new HashMap<>();
    private final Map<UUID, Integer> activeOverlayWarnings = new HashMap<>();
    private final Map<UUID, Integer> warnedPlayerCooldowns = new HashMap<>();
    private int nonPlayerCombatAttackCount = 0;

    public static final Component INTIMIDATION_WARNING_TEXT =
            Component.translatable("message.newcolleaguemod.spike.intimidation_warning")
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD);

    // Comportamiento territorial, de hogar y consumo de bayas
    private static final int MAX_DAYTIME_MEAT_FEEDINGS = 3;
    private static final double MAX_HUNT_DISTANCE_FROM_HOME = 40.0D;
    private static final double MAX_DAYTIME_CHASE_DISTANCE_FROM_HOME = 48.0D;
    private static final double CAVE_ROAM_RETURN_RADIUS = 18.0D;

    private @Nullable BlockPos homePos = null;
    private boolean isSeekingCombatBerries = false;
    private int combatBerriesCollected = 0;
    private int combatBerryCooldown = 0;
    private int combatBerrySearchTicks = 0;
    private @Nullable LivingEntity storedCombatTarget = null;
    private int eveningBerriesEaten = 0;
    private long lastEveningBerryDay = -1;
    private int daytimeMeatFeedings = 0;
    private long lastDaytimeHuntDay = -1L;
    private boolean currentEatConsumedMeat = false;
    private int boneMealCharges = 0;
    private int lootConsumptionLockTicks = 0;

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false; // Al igual que los aldeanos, nunca despawnea por distancia
    }

    @Override
    public boolean requiresCustomPersistence() {
        return true;
    }

    public SpikeBeastEntity(EntityType<? extends AbstractBossBeastEntity> entityType, Level level) {
        super(entityType, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ATTACK_STATE, AttackState.NONE.getId());
        builder.define(DATA_SLEEPING, false);
        builder.define(DATA_WAKING, false);
        builder.define(DATA_COMBO_COOLDOWN, 0);
        builder.define(DATA_CHARGE_COOLDOWN, 0);
        builder.define(DATA_SPECIAL_COOLDOWN, 0);
        builder.define(DATA_INTIMIDATING, false);
        builder.define(DATA_HELD_FOOD_0, ItemStack.EMPTY);
        builder.define(DATA_HELD_FOOD_1, ItemStack.EMPTY);
        builder.define(DATA_HELD_FOOD_2, ItemStack.EMPTY);
        builder.define(DATA_HELD_FOOD_3, ItemStack.EMPTY);
    }

    public ItemStack getHeldFood(int slot) {
        return switch (slot) {
            case 0 -> this.entityData.get(DATA_HELD_FOOD_0);
            case 1 -> this.entityData.get(DATA_HELD_FOOD_1);
            case 2 -> this.entityData.get(DATA_HELD_FOOD_2);
            case 3 -> this.entityData.get(DATA_HELD_FOOD_3);
            default -> ItemStack.EMPTY;
        };
    }

    public void setHeldFood(int slot, ItemStack stack) {
        ItemStack copy = stack == null || stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);
        switch (slot) {
            case 0 -> this.entityData.set(DATA_HELD_FOOD_0, copy);
            case 1 -> this.entityData.set(DATA_HELD_FOOD_1, copy);
            case 2 -> this.entityData.set(DATA_HELD_FOOD_2, copy);
            case 3 -> this.entityData.set(DATA_HELD_FOOD_3, copy);
            default -> {}
        }
    }

    public int getHeldFoodCount() {
        int count = 0;
        for (int i = 0; i < 4; i++) {
            if (!this.getHeldFood(i).isEmpty()) {
                count++;
            }
        }
        return count;
    }

    public boolean addFoodToHand(ItemStack item) {
        if (item == null || item.isEmpty()) return false;
        // Distribución simétrica en manos: 0 (der base), 2 (izq base), 1 (der apilado), 3 (izq apilado)
        int[] slotOrder = new int[]{0, 2, 1, 3};
        for (int slot : slotOrder) {
            if (this.getHeldFood(slot).isEmpty()) {
                this.setHeldFood(slot, item);
                this.heldFoodWaitTicks = 0;
                return true;
            }
        }
        return false;
    }

    public void clearHeldFood() {
        for (int i = 0; i < 4; i++) {
            this.setHeldFood(i, ItemStack.EMPTY);
        }
    }

    public boolean isEating() {
        return this.getAttackState() == AttackState.EAT;
    }

    public int getEatCooldown() {
        return this.eatCooldown;
    }

    public void setEatCooldown(int cooldown) {
        this.eatCooldown = cooldown;
    }

    public boolean isIntimidating() {
        return this.entityData.get(DATA_INTIMIDATING);
    }

    public void setIntimidating(boolean intimidating) {
        this.entityData.set(DATA_INTIMIDATING, intimidating);
    }

    public void addFleeingMob(UUID uuid, int ticks) {
        this.fleeingMobs.put(uuid, ticks);
    }

    public void incrementNonPlayerAttackCount() {
        this.nonPlayerCombatAttackCount++;
    }

    public int getNonPlayerAttackCount() {
        return this.nonPlayerCombatAttackCount;
    }

    public void resetNonPlayerAttackCount() {
        this.nonPlayerCombatAttackCount = 0;
    }

    public AttackState getAttackState() {
        return AttackState.byId(this.entityData.get(DATA_ATTACK_STATE));
    }

    public void setAttackState(AttackState state) {
        this.entityData.set(DATA_ATTACK_STATE, state.getId());
    }

    public boolean isAttackingWithCombo() {
        return this.getAttackState() == AttackState.COMBO1;
    }

    public boolean isChargingRush() {
        return this.getAttackState() == AttackState.CHARGE2;
    }

    public boolean isPerformingSpecial() {
        return this.getAttackState() == AttackState.SPECIAL;
    }

    public boolean isChargeStunned() {
        return this.getAttackState() == AttackState.CHARGE_STUN;
    }

    public boolean isSleeping() {
        return this.entityData.get(DATA_SLEEPING);
    }

    public void setSleeping(boolean sleeping) {
        this.entityData.set(DATA_SLEEPING, sleeping);
    }

    public boolean isWaking() {
        return this.entityData.get(DATA_WAKING);
    }

    public void setWaking(boolean waking) {
        this.entityData.set(DATA_WAKING, waking);
    }

    public int getComboCooldown() {
        return this.entityData.get(DATA_COMBO_COOLDOWN);
    }

    public void setComboCooldown(int ticks) {
        this.entityData.set(DATA_COMBO_COOLDOWN, Math.max(0, ticks));
    }

    public int getChargeCooldown() {
        return this.entityData.get(DATA_CHARGE_COOLDOWN);
    }

    public void setChargeCooldown(int ticks) {
        this.entityData.set(DATA_CHARGE_COOLDOWN, Math.max(0, ticks));
    }

    public int getSpecialCooldown() {
        return this.entityData.get(DATA_SPECIAL_COOLDOWN);
    }

    public void setSpecialCooldown(int ticks) {
        this.entityData.set(DATA_SPECIAL_COOLDOWN, Math.max(0, ticks));
    }

    public @Nullable BlockPos getHomePos() {
        return this.homePos;
    }

    public void setHomePos(@Nullable BlockPos pos) {
        this.homePos = pos;
    }

    public boolean isSeekingCombatBerries() {
        return this.isSeekingCombatBerries;
    }

    public void setSeekingCombatBerries(boolean seeking) {
        this.isSeekingCombatBerries = seeking;
    }

    public int getBoneMealCharges() {
        return this.boneMealCharges;
    }

    public void setBoneMealCharges(int charges) {
        this.boneMealCharges = Math.max(0, charges);
    }

    public static boolean isMeatItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        if (stack.is(ItemTags.MEAT)) return true;
        Item item = stack.getItem();
        return item == Items.BEEF || item == Items.COOKED_BEEF
                || item == Items.PORKCHOP || item == Items.COOKED_PORKCHOP
                || item == Items.CHICKEN || item == Items.COOKED_CHICKEN
                || item == Items.MUTTON || item == Items.COOKED_MUTTON
                || item == Items.RABBIT || item == Items.COOKED_RABBIT;
    }

    public static boolean isConsumableFoodForSpike(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        return isMeatItem(stack) || stack.is(Items.SWEET_BERRIES) || stack.is(Items.GLOW_BERRIES);
    }

    public static boolean isLootForSpike(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        if (isConsumableFoodForSpike(stack)) return true;
        if (stack.is(Items.BONE) || stack.is(Items.BONE_MEAL)) return true;
        return false;
    }

    public boolean canCollectLootEntity(ItemEntity e, boolean handsFull) {
        if (e == null || !e.isAlive() || e.getItem().isEmpty() || !isLootForSpike(e.getItem())) {
            return false;
        }
        if (!this.hasLineOfSight(e)) {
            return false;
        }
        ItemStack stack = e.getItem();
        boolean isBoneLoot = stack.is(Items.BONE) || stack.is(Items.BONE_MEAL);
        if (handsFull && !isBoneLoot) {
            return false;
        }
        if (!this.isTame() && this.isDaytimeHuntSchedule()) {
            if (!this.isWithinHomeRadius(e.blockPosition(), MAX_DAYTIME_CHASE_DISTANCE_FROM_HOME)) {
                return false;
            }
            if (isMeatItem(stack) && !this.canHuntOrEatDaytimeMeat()) {
                return false;
            }
        }
        return true;
    }

    public boolean hasLootToEatOrCollect() {
        if (this.lootConsumptionLockTicks > 0) return true;
        boolean handsFull = this.getHeldFoodCount() >= 4;
        AABB area = this.getBoundingBox().inflate(16.0D, 4.0D, 16.0D);
        List<ItemEntity> items = this.level().getEntitiesOfClass(
                ItemEntity.class, area,
                e -> this.canCollectLootEntity(e, handsFull)
        );
        return !items.isEmpty();
    }

    public long getDayTimeOfDay() {
        long time = this.level().getDefaultClockTime();
        if (time == 0L && this.level().getLevelData() != null) {
            time = this.level().getLevelData().getGameTime();
        }
        long dayTime = time % 24000L;
        if (dayTime < 0) dayTime += 24000L;
        return dayTime;
    }

    public long getCurrentDayNumber() {
        long time = this.level().getDefaultClockTime();
        if (time == 0L && this.level().getLevelData() != null) {
            time = this.level().getLevelData().getGameTime();
        }
        return Math.max(0L, time / 24000L);
    }

    public long getCurrentHuntingCycleDay() {
        long time = this.level().getDefaultClockTime();
        if (time == 0L && this.level().getLevelData() != null) {
            time = this.level().getLevelData().getGameTime();
        }
        // Ciclo continuo desde el amanecer (23000) hasta el atardecer (11000)
        return Math.max(0L, (time + 1000L) / 24000L);
    }

    public boolean isDaytimeHuntSchedule() {
        long dayTime = this.getDayTimeOfDay();
        return dayTime < 11000L || dayTime >= 23000L;
    }

    public boolean isSleepSchedule() {
        long dayTime = this.getDayTimeOfDay();
        return dayTime >= 18000L && dayTime < 23000L;
    }

    public boolean shouldPrepareToSleep() {
        if (this.isTame() || this.isStunned() || this.isVehicle() || this.isSeekingCombatBerries()
                || this.recentCombatTicks > 0 || this.sleepCooldownTicks > 0) {
            return false;
        }
        if (this.getTarget() != null && this.getTarget().isAlive()) {
            return false;
        }
        return this.isSleepSchedule();
    }

    public boolean isAtSleepSpotCenter(@Nullable BlockPos bed, double maxHorizRadius) {
        if (bed == null) return false;
        double dx = (bed.getX() + 0.5D) - this.getX();
        double dz = (bed.getZ() + 0.5D) - this.getZ();
        double dy = Math.abs(this.getY() - bed.getY());
        return (dx * dx + dz * dz) <= (maxHorizRadius * maxHorizRadius) && dy <= 1.6D;
    }

    public void syncDaytimeHuntCycle() {
        long cycleDay = this.getCurrentHuntingCycleDay();
        if (this.lastDaytimeHuntDay != cycleDay) {
            this.lastDaytimeHuntDay = cycleDay;
            this.daytimeMeatFeedings = 0;
        }
    }

    public int getDaytimeMeatFeedings() {
        this.syncDaytimeHuntCycle();
        return this.daytimeMeatFeedings;
    }

    public boolean canHuntOrEatDaytimeMeat() {
        if (this.isTame() || !this.isDaytimeHuntSchedule()) {
            return false;
        }
        this.syncDaytimeHuntCycle();
        return this.daytimeMeatFeedings < MAX_DAYTIME_MEAT_FEEDINGS;
    }

    public boolean isWithinHomeRadius(@Nullable LivingEntity target, double maxRadius) {
        if (this.homePos == null || target == null) return true;
        double dx = target.getX() - (this.homePos.getX() + 0.5D);
        double dz = target.getZ() - (this.homePos.getZ() + 0.5D);
        return (dx * dx + dz * dz) <= (maxRadius * maxRadius);
    }

    public boolean isWithinHomeRadius(@Nullable BlockPos pos, double maxRadius) {
        if (this.homePos == null || pos == null) return true;
        double dx = (pos.getX() + 0.5D) - (this.homePos.getX() + 0.5D);
        double dz = (pos.getZ() + 0.5D) - (this.homePos.getZ() + 0.5D);
        return (dx * dx + dz * dz) <= (maxRadius * maxRadius);
    }

    public void eatBerryAndHeal() {
        float healAmount = (float) (this.getMaxHealth() / 16.0D); // 15.625 HP (4 bayas = 1/4 de la salud total)
        this.heal(healAmount);
        this.playSound(SoundEvents.GENERIC_EAT.value(), 1.2F, 0.9F + this.random.nextFloat() * 0.2F);
        if (this.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.ITEM_SNOWBALL, this.getX(), this.getY() + 1.2D, this.getZ(),
                    8, 0.3D, 0.3D, 0.3D, 0.05D);
        }
    }

    public void startCombatBerryRetreat(LivingEntity target) {
        this.isSeekingCombatBerries = true;
        this.combatBerriesCollected = 0;
        this.combatBerryCooldown = 800; // 40s de cooldown
        this.combatBerrySearchTicks = 0;
        this.storedCombatTarget = target;
        this.stopActiveAttack();
        this.getNavigation().stop();

        if (this.level() instanceof ServerLevel sl) {
            sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                    ModSounds.SPIKE_HURT.get(), SoundSource.HOSTILE, 1.4F, 0.95F);
            sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, this.getX(), this.getY() + 0.8D, this.getZ(),
                    20, 0.6D, 0.4D, 0.6D, 0.05D);
            if (target instanceof Player player) {
                this.sendOverlayMessage(player, Component.translatable("message.newcolleaguemod.spike.retreat_berries")
                        .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            }
        }
    }

    public void finishCombatBerryRetreat(ServerLevel sl) {
        boolean ateBerries = this.combatBerriesCollected > 0;
        this.isSeekingCombatBerries = false;
        this.combatBerriesCollected = 0;
        this.combatBerrySearchTicks = 0;

        if (this.storedCombatTarget != null && this.storedCombatTarget.isAlive()) {
            this.setTarget(this.storedCombatTarget);
            this.faceTargetDirectly(this.storedCombatTarget, 180.0F);
            if (ateBerries && this.storedCombatTarget instanceof Player player) {
                this.sendOverlayMessage(player, Component.translatable("message.newcolleaguemod.spike.resume_attack")
                        .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
            }
        }
        sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                ModSounds.SPIKE_FRENEZY.get(), SoundSource.HOSTILE, 1.8F, 1.0F);
        sl.sendParticles(ParticleTypes.ANGRY_VILLAGER, this.getX(), this.getY() + 2.0D, this.getZ(),
                15, 0.8D, 0.5D, 0.8D, 0.05D);
    }

    public void tickCombatBerrySeek() {
        // Si ya recolectó y está ejecutando la animación de comerlas, esperar a que termine EAT
        if (this.getAttackState() == AttackState.EAT) {
            return;
        }

        this.combatBerrySearchTicks++;

        // Una vez recolectadas 4 bayas reales (o manos llenas con bayas), ejecuta la animación EAT para curarse 1/4
        if (this.combatBerriesCollected >= 4 || (this.getHeldFoodCount() >= 4 && this.combatBerriesCollected > 0)) {
            this.startEatingAnimation();
            return;
        }

        // Límite de búsqueda (15s): solo come lo que haya logrado recolectar; si no encontró bayas, vuelve sin curarse
        if (this.combatBerrySearchTicks > 300) {
            if (this.combatBerriesCollected > 0 || this.getHeldFoodCount() > 0) {
                this.startEatingAnimation();
            } else if (this.level() instanceof ServerLevel sl) {
                this.finishCombatBerryRetreat(sl);
            } else {
                this.isSeekingCombatBerries = false;
            }
            return;
        }

        // 1. Buscar ítems de bayas caídos en el suelo (con línea de visión)
        List<ItemEntity> dropped = this.level().getEntitiesOfClass(ItemEntity.class, this.getBoundingBox().inflate(20.0D),
                item -> item.isAlive() && (item.getItem().is(Items.SWEET_BERRIES) || item.getItem().is(Items.GLOW_BERRIES)) && this.hasLineOfSight(item));
        if (!dropped.isEmpty()) {
            dropped.sort((a, b) -> Double.compare(this.distanceToSqr(a), this.distanceToSqr(b)));
            ItemEntity item = dropped.get(0);
            this.getLookControl().setLookAt(item, 45.0F, 45.0F);
            if (this.getNavigation().isDone() || this.tickCount % 8 == 0) {
                this.getNavigation().moveTo(item, 1.35D);
            }
            if (this.distanceToSqr(item) <= 4.5D) {
                ItemStack single = item.getItem().copyWithCount(1);
                if (this.addFoodToHand(single)) {
                    item.getItem().shrink(1);
                    if (item.getItem().isEmpty()) item.discard();
                    this.combatBerriesCollected++;
                    this.playSound(SoundEvents.ITEM_PICKUP, 1.0F, 1.0F);
                }
            }
            return;
        }

        // 2. Buscar arbustos de bayas dulces o vides de bayas luminosas maduros
        BlockPos bestBush = findNearbyBerryBush(this.blockPosition(), 20);
        if (bestBush == null && this.homePos != null) {
            bestBush = findNearbyBerryBush(this.homePos, 24);
        }

        if (bestBush != null) {
            this.getLookControl().setLookAt(bestBush.getX() + 0.5D, bestBush.getY() + 0.5D, bestBush.getZ() + 0.5D, 45.0F, 45.0F);
            if (this.distanceToSqr(Vec3.atCenterOf(bestBush)) <= this.getBlockInteractionRangeSqr()
                    && this.hasLineOfSightToBlock(bestBush)) {
                this.getNavigation().stop();
                if (this.harvestBerryBush(bestBush)) {
                    this.combatBerriesCollected++;
                }
            } else if (this.getNavigation().isDone() || this.tickCount % 10 == 0) {
                BlockPos navPos = this.getGroundFloorBeneath(bestBush);
                this.getNavigation().moveTo(navPos.getX() + 0.5D, navPos.getY(), navPos.getZ() + 0.5D, 1.35D);
            }
            return;
        }

        // 3. Si no ve arbustos cerca todavía, regresar hacia la cueva (homePos) donde suelen crecer
        if (this.homePos != null && this.distanceToSqr(Vec3.atCenterOf(this.homePos)) > 25.0D) {
            if (this.getNavigation().isDone() || this.tickCount % 10 == 0) {
                this.getNavigation().moveTo(this.homePos.getX() + 0.5D, this.homePos.getY(), this.homePos.getZ() + 0.5D, 1.35D);
            }
        } else {
            // No hay bayas maduras disponibles ni siquiera en su cueva: cancelar retirada rápida sin curación gratuita
            if (this.combatBerrySearchTicks > 60) {
                if (this.combatBerriesCollected > 0 || this.getHeldFoodCount() > 0) {
                    this.startEatingAnimation();
                } else if (this.level() instanceof ServerLevel sl) {
                    this.finishCombatBerryRetreat(sl);
                } else {
                    this.isSeekingCombatBerries = false;
                }
            }
        }
    }

    public double getBlockInteractionRange() {
        if (this.getAttributes().hasAttribute(Attributes.BLOCK_INTERACTION_RANGE)) {
            return this.getAttributeValue(Attributes.BLOCK_INTERACTION_RANGE);
        }
        return 6.0D;
    }

    public double getBlockInteractionRangeSqr() {
        double r = this.getBlockInteractionRange();
        return r * r; // 36.0D
    }

    public BlockPos getGroundFloorBeneath(BlockPos pos) {
        BlockPos.MutableBlockPos mpos = pos.mutable();
        while (mpos.getY() > this.level().getMinY() && !com.newcolleague.mod.NewColleagueMod.blocksMotion(this.level().getBlockState(mpos.below()))) {
            mpos.move(Direction.DOWN);
        }
        return mpos.immutable();
    }

    public boolean hasBerries(BlockPos pos) {
        BlockState state = this.level().getBlockState(pos);
        if (state.getBlock() instanceof SweetBerryBushBlock) {
            return state.getValue(SweetBerryBushBlock.AGE) >= 2;
        }
        if (state.is(Blocks.CAVE_VINES) || state.is(Blocks.CAVE_VINES_PLANT)) {
            return CaveVines.hasGlowBerries(state);
        }
        return false;
    }

    public boolean hasLineOfSightToBlock(BlockPos pos) {
        Vec3 eyePos = this.getEyePosition();
        Vec3 targetVec = Vec3.atCenterOf(pos);
        BlockHitResult hit = this.level().clip(new ClipContext(
                eyePos,
                targetVec,
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                this
        ));
        if (hit.getType() == HitResult.Type.MISS) {
            return true;
        }
        if (hit.getType() == HitResult.Type.BLOCK) {
            BlockPos hitPos = hit.getBlockPos();
            if (hitPos.equals(pos)) {
                return true;
            }
            BlockState hitState = this.level().getBlockState(hitPos);
            return !com.newcolleague.mod.NewColleagueMod.blocksMotion(hitState)
                    || hitState.getBlock() instanceof SweetBerryBushBlock
                    || hitState.is(Blocks.CAVE_VINES)
                    || hitState.is(Blocks.CAVE_VINES_PLANT)
                    || hitState.is(net.minecraft.tags.BlockTags.LEAVES);
        }
        return true;
    }

    public boolean harvestBerryBush(BlockPos pos) {
        if (this.distanceToSqr(Vec3.atCenterOf(pos)) > this.getBlockInteractionRangeSqr()) {
            return false;
        }
        if (!this.hasLineOfSightToBlock(pos)) {
            return false;
        }
        BlockState state = this.level().getBlockState(pos);
        if (state.getBlock() instanceof SweetBerryBushBlock && state.getValue(SweetBerryBushBlock.AGE) >= 2) {
            this.level().setBlock(pos, state.setValue(SweetBerryBushBlock.AGE, 1), 3);
            this.playSound(SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, 1.2F, 1.0F);
            ItemStack berryStack = new ItemStack(Items.SWEET_BERRIES);
            if (!this.addFoodToHand(berryStack)) {
                if (!this.isSeekingCombatBerries) {
                    this.eatBerryAndHeal();
                }
            } else if (this.getHeldFoodCount() >= 4 && !this.isSeekingCombatBerries) {
                this.startEatingAnimation();
            }
            if (this.level() instanceof ServerLevel sl) {
                sl.sendParticles(new net.minecraft.core.particles.ItemParticleOption(
                        ParticleTypes.ITEM, Items.SWEET_BERRIES),
                        pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                        10, 0.25D, 0.25D, 0.25D, 0.05D);
            }
            return true;
        } else if (state.hasProperty(CaveVines.BERRIES) && state.getValue(CaveVines.BERRIES)) {
            this.level().setBlock(pos, state.setValue(CaveVines.BERRIES, false), 3);
            this.playSound(SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, 1.2F, 1.0F);
            ItemStack berryStack = new ItemStack(Items.GLOW_BERRIES);
            if (!this.addFoodToHand(berryStack)) {
                if (!this.isSeekingCombatBerries) {
                    this.eatBerryAndHeal();
                }
            } else if (this.getHeldFoodCount() >= 4 && !this.isSeekingCombatBerries) {
                this.startEatingAnimation();
            }
            if (this.level() instanceof ServerLevel sl) {
                sl.sendParticles(new net.minecraft.core.particles.ItemParticleOption(
                        ParticleTypes.ITEM, Items.GLOW_BERRIES),
                        pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                        10, 0.25D, 0.25D, 0.25D, 0.05D);
            }
            return true;
        }
        return false;
    }

    public @Nullable BlockPos findNearbyBerryBush(BlockPos center, int radius) {
        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();
        BlockPos closest = null;
        double closestDistSq = Double.MAX_VALUE;

        int currentY = this.blockPosition().getY();

        for (int dx = -radius; dx <= radius; dx += 2) {
            for (int dz = -radius; dz <= radius; dz += 2) {
                for (int dy = -2; dy <= 5; dy++) {
                    int checkY = currentY + dy;
                    mpos.set(center.getX() + dx, checkY, center.getZ() + dz);
                    BlockState state = this.level().getBlockState(mpos);
                    boolean isBerry = false;
                    if (state.getBlock() instanceof SweetBerryBushBlock && state.getValue(SweetBerryBushBlock.AGE) >= 2) {
                        isBerry = true;
                    } else if (state.is(Blocks.CAVE_VINES) || state.is(Blocks.CAVE_VINES_PLANT)) {
                        if (CaveVines.hasGlowBerries(state)) {
                            isBerry = true;
                        }
                    }

                    if (isBerry) {
                        BlockPos bushPos = mpos.immutable();
                        BlockPos floor = this.getGroundFloorBeneath(bushPos);

                        // 1. El suelo debajo del arbusto debe estar al mismo nivel vertical accesible (+/- 3 bloques)
                        if (Math.abs(floor.getY() - currentY) > 3) {
                            continue;
                        }

                        // 2. La altura respecto al suelo debajo no debe exceder 5 bloques (alcanzable de pie en el piso)
                        if (bushPos.getY() - floor.getY() > 5) {
                            continue;
                        }

                        // 3. Comprobar que no haya una pared sólida o techo sólido entre el suelo y el fruto
                        boolean obstructed = false;
                        BlockPos.MutableBlockPos columnCheck = floor.mutable();
                        while (columnCheck.getY() < bushPos.getY()) {
                            columnCheck.move(Direction.UP);
                            BlockState intermediate = this.level().getBlockState(columnCheck);
                            if (columnCheck.getY() < bushPos.getY() && com.newcolleague.mod.NewColleagueMod.blocksMotion(intermediate)
                                    && !(intermediate.getBlock() instanceof SweetBerryBushBlock)
                                    && !intermediate.is(Blocks.CAVE_VINES)
                                    && !intermediate.is(Blocks.CAVE_VINES_PLANT)) {
                                obstructed = true;
                                break;
                            }
                        }
                        if (obstructed) continue;

                        double dSq = this.distanceToSqr(bushPos.getX() + 0.5D, bushPos.getY() + 0.5D, bushPos.getZ() + 0.5D);
                        if (dSq < closestDistSq) {
                            closestDistSq = dSq;
                            closest = bushPos;
                        }
                    }
                }
            }
        }
        return closest;
    }

    public @Nullable BlockPos findNearbyBerryBushWithoutBerries(BlockPos center, int radius) {
        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();
        BlockPos closest = null;
        double closestDistSq = Double.MAX_VALUE;

        int currentY = this.blockPosition().getY();

        for (int dx = -radius; dx <= radius; dx += 2) {
            for (int dz = -radius; dz <= radius; dz += 2) {
                for (int dy = -2; dy <= 5; dy++) {
                    int checkY = currentY + dy;
                    mpos.set(center.getX() + dx, checkY, center.getZ() + dz);
                    BlockState state = this.level().getBlockState(mpos);
                    boolean isBush = false;
                    if (state.getBlock() instanceof SweetBerryBushBlock && state.getValue(SweetBerryBushBlock.AGE) < 3) {
                        isBush = true;
                    } else if (state.is(Blocks.CAVE_VINES) || state.is(Blocks.CAVE_VINES_PLANT)) {
                        if (state.hasProperty(CaveVines.BERRIES) && !state.getValue(CaveVines.BERRIES)) {
                            isBush = true;
                        }
                    }

                    if (isBush) {
                        BlockPos bushPos = mpos.immutable();
                        BlockPos floor = this.getGroundFloorBeneath(bushPos);

                        if (Math.abs(floor.getY() - currentY) > 3) {
                            continue;
                        }
                        if (bushPos.getY() - floor.getY() > 5) {
                            continue;
                        }

                        boolean obstructed = false;
                        BlockPos.MutableBlockPos columnCheck = floor.mutable();
                        while (columnCheck.getY() < bushPos.getY()) {
                            columnCheck.move(Direction.UP);
                            BlockState intermediate = this.level().getBlockState(columnCheck);
                            if (columnCheck.getY() < bushPos.getY() && com.newcolleague.mod.NewColleagueMod.blocksMotion(intermediate)
                                    && !(intermediate.getBlock() instanceof SweetBerryBushBlock)
                                    && !intermediate.is(Blocks.CAVE_VINES)
                                    && !intermediate.is(Blocks.CAVE_VINES_PLANT)) {
                                obstructed = true;
                                break;
                            }
                        }
                        if (obstructed) continue;

                        double dSq = this.distanceToSqr(bushPos.getX() + 0.5D, bushPos.getY() + 0.5D, bushPos.getZ() + 0.5D);
                        if (dSq < closestDistSq) {
                            closestDistSq = dSq;
                            closest = bushPos;
                        }
                    }
                }
            }
        }
        return closest;
    }

    public @Nullable BlockPos findNearbyMossBed(BlockPos center, int radius) {
        List<BlockPos> candidates = new ArrayList<>();
        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();
        int currentY = center.getY();

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                for (int dy = -5; dy <= 5; dy++) {
                    mpos.set(center.getX() + dx, currentY + dy, center.getZ() + dz);
                    if (this.level().getBlockState(mpos).is(Blocks.MOSS_CARPET)) {
                        BlockPos pos = mpos.immutable();
                        boolean clear = !this.level().getBlockState(pos.above()).isSuffocating(this.level(), pos.above())
                                && !this.level().getBlockState(pos.above(2)).isSuffocating(this.level(), pos.above(2));
                        if (clear) {
                            candidates.add(pos);
                        }
                    }
                }
            }
        }

        if (candidates.isEmpty()) {
            return null;
        }

        // 1. Semilla más cercana al ancla de búsqueda
        BlockPos seed = candidates.get(0);
        double seedDistSq = Double.MAX_VALUE;
        for (BlockPos pos : candidates) {
            double dSq = pos.distSqr(center);
            if (dSq < seedDistSq) {
                seedDistSq = dSq;
                seed = pos;
            }
        }

        // 2. Filtrar el clúster contiguo de alfombra (<= 8 bloques horizontales del seed) y calcular su centroide
        List<BlockPos> cluster = new ArrayList<>();
        double sumX = 0.0D, sumY = 0.0D, sumZ = 0.0D;
        for (BlockPos pos : candidates) {
            int dx = pos.getX() - seed.getX();
            int dz = pos.getZ() - seed.getZ();
            if (dx * dx + dz * dz <= 64 && Math.abs(pos.getY() - seed.getY()) <= 2) {
                cluster.add(pos);
                sumX += pos.getX();
                sumY += pos.getY();
                sumZ += pos.getZ();
            }
        }

        if (cluster.isEmpty()) {
            return seed;
        }

        double avgX = sumX / cluster.size();
        double avgY = sumY / cluster.size();
        double avgZ = sumZ / cluster.size();

        BlockPos centerBed = cluster.get(0);
        double bestCenterDistSq = Double.MAX_VALUE;
        for (BlockPos pos : cluster) {
            double cx = pos.getX() - avgX;
            double cy = pos.getY() - avgY;
            double cz = pos.getZ() - avgZ;
            double dSq = cx * cx + cy * cy + cz * cz;
            if (dSq < bestCenterDistSq) {
                bestCenterDistSq = dSq;
                centerBed = pos;
            }
        }
        return centerBed;
    }

    public @Nullable BlockPos resolveCenteredMossBed() {
        if (this.homePos == null) {
            BlockPos bed = this.findNearbyMossBed(this.blockPosition(), 32);
            if (bed != null) {
                this.setHomePos(bed);
            }
            return this.homePos;
        }
        // Si homePos no es alfombra o pertenecía a un borde del grupo, recentrar en el centroide local de la alfombra
        BlockPos localCenter = this.findNearbyMossBed(this.homePos, 6);
        if (localCenter != null && !localCenter.equals(this.homePos)) {
            this.setHomePos(localCenter);
        }
        return this.homePos;
    }

    public void beginSleepingAtBed(@Nullable BlockPos bed, boolean alignToCenter) {
        if (alignToCenter && bed != null) {
            double targetX = bed.getX() + 0.5D;
            double targetZ = bed.getZ() + 0.5D;
            double dx = targetX - this.getX();
            double dz = targetZ - this.getZ();
            if ((dx * dx + dz * dz) <= 1.21D && Math.abs(this.getY() - bed.getY()) <= 1.6D) {
                AABB alignedBox = this.getBoundingBox().move(dx, 0.0D, dz);
                if (this.level().noCollision(this, alignedBox)) {
                    this.setPos(targetX, this.getY(), targetZ);
                }
            }
        }
        this.setSleeping(true);
        this.setXRot(0.0F);
        this.yHeadRot = this.yBodyRot;
        this.ambientSoundTime = -40;
        this.getNavigation().stop();
        this.setDeltaMovement(0, Math.min(0.0D, this.getDeltaMovement().y), 0);
    }

    public void fertilizeBush(BlockPos pos) {
        BlockState state = this.level().getBlockState(pos);
        if (state.getBlock() instanceof SweetBerryBushBlock) {
            int currentAge = state.getValue(SweetBerryBushBlock.AGE);
            int newAge = Math.min(3, currentAge + 1);
            this.level().setBlock(pos, state.setValue(SweetBerryBushBlock.AGE, newAge), 3);
            if (this.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, 8, 0.3D, 0.3D, 0.3D, 0.05D);
                sl.playSound(null, pos, SoundEvents.BONE_MEAL_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
            }
        } else if (state.hasProperty(CaveVines.BERRIES)) {
            this.level().setBlock(pos, state.setValue(CaveVines.BERRIES, true), 3);
            if (this.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, 8, 0.3D, 0.3D, 0.3D, 0.05D);
                sl.playSound(null, pos, SoundEvents.BONE_MEAL_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
            }
        }
    }

    // ==========================================
    // SISTEMA DE MONTURA Y CONTROL POR JUGADOR
    // ==========================================

    @Override
    @Nullable
    public LivingEntity getControllingPassenger() {
        Entity first = this.getFirstPassenger();
        if (first instanceof Player player) {
            return player;
        }
        return null;
    }

    @Override
    protected boolean isLocalClientAuthoritative() {
        LivingEntity passenger = this.getControllingPassenger();
        if (passenger instanceof Player player) {
            return player.isLocalPlayer();
        }
        return super.isLocalClientAuthoritative();
    }

    @Override
    public boolean isClientAuthoritative() {
        return this.hasControllingPassenger();
    }

    /**
     * Provee compatibilidad hacia atrás/adelante para consultas de control local en el cliente.
     */
    public boolean isControlledByLocalInstance() {
        LivingEntity passenger = this.getControllingPassenger();
        return passenger instanceof Player player ? player.isLocalPlayer() : this.isLocalInstanceAuthoritative();
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        Vec3 escapeVector = getCollisionHorizontalEscapeVector(
                this.getBbWidth(),
                passenger.getBbWidth(),
                this.getYRot() + (passenger.getMainArm() == HumanoidArm.RIGHT ? 90.0F : -90.0F)
        );
        Vec3 dismountPos = this.getDismountLocationInDirection(escapeVector, passenger);
        if (dismountPos != null) {
            return dismountPos;
        }
        Vec3 oppositeVector = getCollisionHorizontalEscapeVector(
                this.getBbWidth(),
                passenger.getBbWidth(),
                this.getYRot() + (passenger.getMainArm() == HumanoidArm.RIGHT ? -90.0F : 90.0F)
        );
        Vec3 oppositeDismountPos = this.getDismountLocationInDirection(oppositeVector, passenger);
        if (oppositeDismountPos != null) {
            return oppositeDismountPos;
        }
        return this.position();
    }

    @Nullable
    private Vec3 getDismountLocationInDirection(Vec3 direction, LivingEntity passenger) {
        double targetX = this.getX() + direction.x;
        double targetY = this.getBoundingBox().minY;
        double targetZ = this.getZ() + direction.z;
        BlockPos.MutableBlockPos mutablePos = new BlockPos.MutableBlockPos();

        for (net.minecraft.world.entity.Pose pose : passenger.getDismountPoses()) {
            mutablePos.set(targetX, targetY, targetZ);
            double maxY = this.getBoundingBox().maxY + 0.75D;

            while (mutablePos.getY() <= maxY) {
                double floorHeight = this.level().getBlockFloorHeight(mutablePos);
                if (mutablePos.getY() + floorHeight > maxY) {
                    break;
                }

                if (net.minecraft.world.entity.vehicle.DismountHelper.isBlockFloorValid(floorHeight)) {
                    AABB aabb = passenger.getLocalBoundsForPose(pose);
                    Vec3 candidate = new Vec3(targetX, (double) mutablePos.getY() + floorHeight, targetZ);
                    if (net.minecraft.world.entity.vehicle.DismountHelper.canDismountTo(this.level(), passenger, aabb.move(candidate))) {
                        passenger.setPose(pose);
                        return candidate;
                    }
                }
                mutablePos.move(Direction.UP);
            }
        }
        return null;
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        // Punto pivote "playermount" en spike.geo.json [0.5, 21, 1]
        // Factor de escala visual aplicado en SpikeBeastRenderer: 2.8x
        double mountY = (21.0D / 16.0D) * 2.8D;
        double mountZ = (1.0D / 16.0D) * 2.8D;
        double passengerOffset = passenger.getVehicleAttachmentPoint(this).y();
        return new Vec3(0.0D, mountY - passengerOffset, -mountZ)
                .yRot(-this.getYRot() * ((float) Math.PI / 180.0F));
    }

    protected Vec2 getRiddenRotation(LivingEntity passenger) {
        return new Vec2(passenger.getXRot() * 0.5F, passenger.getYRot());
    }

    @Override
    protected Vec3 getRiddenInput(Player player, Vec3 travelVector) {
        if (this.isSleeping() || this.isStunned() || this.isWaking() || this.getAttackState() != AttackState.NONE) {
            return Vec3.ZERO;
        }
        float forward = player.zza;
        float strafe = player.xxa * 0.5F;
        if (forward <= 0.0F) {
            forward *= 0.3F;
        }
        return new Vec3(strafe, 0.0D, forward);
    }

    @Override
    protected float getRiddenSpeed(Player player) {
        float speed = (float) this.getAttributeValue(Attributes.MOVEMENT_SPEED);
        if (player.isSprinting()) {
            speed *= 1.35F;
        }
        return speed * (this.isEnraged() ? 1.05F : 0.95F);
    }

    @Override
    protected void tickRidden(Player player, Vec3 travelVector) {
        super.tickRidden(player, travelVector);
        if (this.getAttackState() == AttackState.CHARGE2 || this.getAttackState() == AttackState.CHARGE_STUN) {
            return; // Mantener orientación fija de la embestida / choque sin que la cámara del jinete la tuerza
        }
        Vec2 rot = this.getRiddenRotation(player);
        this.setRot(rot.y, rot.x);
        this.yHeadRot = rot.y;
        this.yBodyRot = rot.y;
        this.yRotO = rot.y;
    }

    @Override
    protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override
            public void clientTick() {
                // Solo forzar alineación instantánea de cuerpo con cabeza durante combate activo o al ser montado
                boolean inActiveCombat = SpikeBeastEntity.this.getTarget() != null && SpikeBeastEntity.this.getTarget().isAlive();
                boolean isAttacking = SpikeBeastEntity.this.getAttackState() != AttackState.NONE;
                boolean isRidden = SpikeBeastEntity.this.isVehicle();

                if ((inActiveCombat || isAttacking || isRidden) && !SpikeBeastEntity.this.isSleeping() && !SpikeBeastEntity.this.isStunned()) {
                    SpikeBeastEntity.this.yBodyRot = SpikeBeastEntity.this.yHeadRot;
                    return;
                }
                // Fuera de combate (deambulando o siguiendo pacíficamente), rotar el cuerpo de forma natural con la marcha
                super.clientTick();
            }
        };
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMobAttributes()
                .add(Attributes.MAX_HEALTH, 250.0D)
                .add(Attributes.ATTACK_DAMAGE, 12.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.20D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.85D)
                .add(Attributes.ARMOR, 8.0D)
                .add(Attributes.FOLLOW_RANGE, 48.0D)
                .add(Attributes.STEP_HEIGHT, 1.25D)
                .add(Attributes.BLOCK_INTERACTION_RANGE, 10.0D); // Alcance de interacción con bloques de hasta 6 (recolección y fertilización)
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));

        // Metas de entidad domesticada: no operan mientras duerme, se despereza o está montada
        this.goalSelector.addGoal(1, new SitWhenOrderedToGoal(this) {
            @Override
            public boolean canUse() {
                return !SpikeBeastEntity.this.isSleeping() && !SpikeBeastEntity.this.isWaking() && !SpikeBeastEntity.this.isVehicle() && super.canUse();
            }
        });

        // Meta integral de combate de Spike (prioridad 2 para no ser bloqueada por botín o seguimiento)
        this.goalSelector.addGoal(2, new SpikeBossAttackGoal());

        this.goalSelector.addGoal(3, new FollowOwnerGoal(this, 1.0D, 10.0F, 3.0F) {
            @Override
            public boolean canUse() {
                return !SpikeBeastEntity.this.isSleeping() && !SpikeBeastEntity.this.isWaking() && !SpikeBeastEntity.this.isVehicle()
                        && SpikeBeastEntity.this.getTarget() == null && SpikeBeastEntity.this.getAttackState() == AttackState.NONE && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !SpikeBeastEntity.this.isSleeping() && !SpikeBeastEntity.this.isWaking() && !SpikeBeastEntity.this.isVehicle()
                        && SpikeBeastEntity.this.getTarget() == null && SpikeBeastEntity.this.getAttackState() == AttackState.NONE && super.canContinueToUse();
            }
        });

        // Rutina diaria: Dormir dentro de su cueva en el centro de su alfombra de musgo (medianoche 18000 a 23000)
        this.goalSelector.addGoal(3, new SpikeSleepInCaveGoal());

        // Recolectar y comer botín solo fuera de combate activo
        this.goalSelector.addGoal(4, new SpikeConsumeLootGoal());

        // Recolectar huesos de esqueletos, molerlos a polvo de hueso y fertilizar bayas de su cueva
        this.goalSelector.addGoal(4, new SpikeCollectBonesAndFertilizeGoal());

        // Comportamiento territorial: Quedarse observando fijamente al jugador entre 6 y 15 bloques
        this.goalSelector.addGoal(5, new SpikeTerritorialStareGoal());

        // Rutina diaria: Patrullar alrededores exteriores antes de acostarse atacando monstruos (13000 a 18000)
        this.goalSelector.addGoal(5, new SpikeEveningPatrolGoal());

        // Rutina diaria: Al atardecer regresar a la cueva y comer unas pocas bayas (11000 a 13000)
        this.goalSelector.addGoal(5, new SpikeEveningReturnGoal());

        // Rutina diaria: Por las mañanas deambular por las afueras de su cueva buscando animales
        this.goalSelector.addGoal(6, new SpikeDaytimeHuntAndRoamGoal());

        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8D) {
            @Override
            public boolean canUse() {
                return !SpikeBeastEntity.this.isStunned()
                        && !SpikeBeastEntity.this.isSleeping()
                        && !SpikeBeastEntity.this.isWaking()
                        && !SpikeBeastEntity.this.isVehicle()
                        && !SpikeBeastEntity.this.isSeekingCombatBerries()
                        && !SpikeBeastEntity.this.shouldPrepareToSleep()
                        && SpikeBeastEntity.this.getAttackState() == AttackState.NONE
                        && super.canUse();
            }

            @Override
            protected @Nullable Vec3 getPosition() {
                Vec3 pos = super.getPosition();
                if (pos != null && !SpikeBeastEntity.this.isTame() && SpikeBeastEntity.this.homePos != null) {
                    if (!SpikeBeastEntity.this.isWithinHomeRadius(BlockPos.containing(pos), CAVE_ROAM_RETURN_RADIUS + 4.0D)) {
                        return Vec3.atBottomCenterOf(SpikeBeastEntity.this.homePos);
                    }
                }
                return pos;
            }
        });

        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 6.0F, 0.02F) {
            @Override
            public boolean canUse() {
                if (SpikeBeastEntity.this.isSleeping() || SpikeBeastEntity.this.isVehicle()) {
                    return false;
                }
                // Si está deambulando / caminando, no fijar la mirada continuamente en el jugador
                if (SpikeBeastEntity.this.getNavigation().isInProgress()) {
                    return false;
                }
                return super.canUse();
            }
        });

        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this) {
            @Override
            public boolean canUse() {
                return !SpikeBeastEntity.this.isSleeping() && !SpikeBeastEntity.this.isVehicle() && super.canUse();
            }
        });

        // Metas de selección de objetivos (Targets)
        this.targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
        this.targetSelector.addGoal(3, new HurtByTargetGoal(this) {
            @Override
            public boolean canUse() {
                LivingEntity attacker = this.mob.getLastHurtByMob();
                if (attacker != null && SpikeBeastEntity.this.isTame() && SpikeBeastEntity.this.isAlliedTo(attacker)) {
                    return false;
                }
                return !SpikeBeastEntity.this.isStunned() && super.canUse();
            }
        });

        // Comportamiento territorial frente al jugador: solo ataca si entra a < 6 bloques y hay línea de visión
        this.targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, (target, level) -> {
            if (SpikeBeastEntity.this.isTame()
                    || SpikeBeastEntity.this.isStunned()
                    || SpikeBeastEntity.this.isSleeping()
                    || SpikeBeastEntity.this.isSeekingCombatBerries()) {
                return false;
            }
            if (target instanceof Player player) {
                if (player.isCreative() || player.isSpectator() || !player.isAlive()) return false;
                if (!SpikeBeastEntity.this.hasLineOfSight(player)) return false;
                return SpikeBeastEntity.this.distanceToSqr(player) < 36.0D;
            }
            return false;
        }));

        // Atacar monstruos hostiles (excepto Creeper y Enderman) siempre que esté despierto (de día y durante su patrulla)
        this.targetSelector.addGoal(5, new NearestAttackableTargetGoal<>(this, Monster.class, 10, true, false, (target, level) -> {
            if (SpikeBeastEntity.this.isTame()
                    || SpikeBeastEntity.this.isSleeping()
                    || SpikeBeastEntity.this.isStunned()
                    || SpikeBeastEntity.this.isSeekingCombatBerries()
                    || SpikeBeastEntity.this.hasLootToEatOrCollect()) {
                return false;
            }
            if (target instanceof Creeper || target instanceof Enderman) {
                return false;
            }
            if (!SpikeBeastEntity.this.hasLineOfSight(target)) return false;
            return true;
        }));

        this.targetSelector.addGoal(6, new NearestAttackableTargetGoal<>(this, IronGolem.class, true) {
            @Override
            public boolean canUse() {
                return !SpikeBeastEntity.this.isTame()
                        && !SpikeBeastEntity.this.isStunned()
                        && !SpikeBeastEntity.this.isSleeping()
                        && !SpikeBeastEntity.this.isSeekingCombatBerries()
                        && !SpikeBeastEntity.this.hasLootToEatOrCollect()
                        && this.target != null && SpikeBeastEntity.this.hasLineOfSight(this.target)
                        && super.canUse();
            }
        });

        // Rutina matutina: cazar animales silvestres dentro de su radio de cueva hasta completar 3 alimentaciones diarias
        this.targetSelector.addGoal(7, new NearestAttackableTargetGoal<>(this, Animal.class, 10, true, false, (target, level) -> {
            if (SpikeBeastEntity.this.isTame()
                    || SpikeBeastEntity.this.isSleeping()
                    || SpikeBeastEntity.this.isStunned()
                    || SpikeBeastEntity.this.isSeekingCombatBerries()
                    || SpikeBeastEntity.this.hasLootToEatOrCollect()) {
                return false;
            }
            if (target instanceof TamableAnimal ta && ta.isTame()) {
                return false;
            }
            if (!SpikeBeastEntity.this.canHuntOrEatDaytimeMeat()) {
                return false;
            }
            if (!SpikeBeastEntity.this.isWithinHomeRadius(target, MAX_HUNT_DISTANCE_FROM_HOME)) {
                return false;
            }
            return SpikeBeastEntity.this.hasLineOfSight(target);
        }));
    }

    // ==========================================
    // SISTEMA DE CONTROL DE ATAQUES
    // ==========================================

    /**
     * Orienta la cabeza y cuerpo de Spike de manera inmediata o suavizada hacia el objetivo de combate.
     */
    public void faceTargetDirectly(LivingEntity target, float turnSpeed) {
        if (target == null) return;
        double dx = target.getX() - this.getX();
        double dy = target.getEyeY() - this.getEyeY();
        double dz = target.getZ() - this.getZ();
        double horizDist = Math.sqrt(dx * dx + dz * dz);
        if (horizDist > 0.0001D) {
            float targetYaw = (float) (Mth.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F;
            float targetPitch = (float) (-(Mth.atan2(dy, horizDist) * (180.0D / Math.PI)));
            float newYaw = (turnSpeed >= 180.0F) ? targetYaw : Mth.rotateIfNecessary(this.getYRot(), targetYaw, turnSpeed);
            this.setYRot(newYaw);
            this.setYBodyRot(newYaw);
            this.setYHeadRot(newYaw);
            this.setXRot(targetPitch);
        }
        this.getLookControl().setLookAt(target, 180.0F, 180.0F);
    }

    /**
     * Inicia el combo clásico "attack1": Doble golpe y desplazamiento frontal.
     */
    public void startComboAttack(LivingEntity target) {
        if (this.isStunned() || this.getAttackState() != AttackState.NONE || this.isSleeping()) return;

        if (target != null) {
            this.faceTargetDirectly(target, 180.0F);
            if (!(target instanceof Player)) {
                this.incrementNonPlayerAttackCount();
            }
        }

        this.setAttackState(AttackState.COMBO1);
        this.attackTickCounter = 0;
        this.dashDirection = this.calculateDirection(target);
        this.getNavigation().stop();
        this.setComboCooldown(25);
    }

    /**
     * Inicia el ataque en embestida "attack2": Carrera rectilínea a alta velocidad (3.42s invulnerable).
     */
    public void startChargeRushAttack(LivingEntity target) {
        if (this.isStunned() || this.getAttackState() != AttackState.NONE || this.isSleeping()) return;

        if (target != null) {
            this.faceTargetDirectly(target, 180.0F);
            if (!(target instanceof Player)) {
                this.incrementNonPlayerAttackCount();
            }
        }

        this.setAttackState(AttackState.CHARGE2);
        this.attackTickCounter = 0;
        this.blockedForwardTicks = 0;
        this.chargeHitVictims.clear();
        this.dashDirection = this.calculateDirection(target);
        this.getNavigation().stop();
        this.setChargeCooldown(120);

        if (this.level() instanceof ServerLevel sl) {
            sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                    ModSounds.SPIKE_ATTACK2.get(), SoundSource.HOSTILE, 1.8F, 1.0F);
            sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, this.getX(), this.getY() + 0.3D, this.getZ(),
                    15, 0.8D, 0.2D, 0.8D, 0.1D);
        }
    }

    /**
     * Inicia el ataque especial "special": Carga telúrica (1.08s) y 3 ondas concéntricas de espinas.
     */
    public void startSpecialAttack(LivingEntity target) {
        if (this.isStunned() || this.getAttackState() != AttackState.NONE || this.isSleeping()) return;

        if (target != null) {
            this.faceTargetDirectly(target, 180.0F);
            if (!(target instanceof Player)) {
                this.incrementNonPlayerAttackCount();
            }
        }

        this.setAttackState(AttackState.SPECIAL);
        this.attackTickCounter = 0;
        this.dashDirection = this.calculateDirection(target);
        this.getNavigation().stop();
        this.setSpecialCooldown(160);

        if (this.level() instanceof ServerLevel sl) {
            sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                    ModSounds.SPIKE_SPECIAL.get(), SoundSource.HOSTILE, 1.8F, 1.0F);
        }
    }

    // ==========================================
    // ATAQUES ACTIVADOS POR EL JUGADOR MONTADO
    // ==========================================

    public void startPlayerComboAttack(ServerPlayer player) {
        if (this.isStunned() || this.getAttackState() != AttackState.NONE || this.isSleeping()) return;

        Vec3 look = player.getLookAngle();
        Vec3 dir = new Vec3(look.x, 0, look.z);
        dir = dir.lengthSqr() > 1.0E-4D ? dir.normalize() : new Vec3(0, 0, 1);

        float targetYaw = (float) (Mth.atan2(-dir.x, dir.z) * (180.0D / Math.PI));
        this.setYRot(targetYaw);
        this.setYHeadRot(targetYaw);
        this.setYBodyRot(targetYaw);

        this.setAttackState(AttackState.COMBO1);
        this.attackTickCounter = 0;
        this.dashDirection = dir;
        this.getNavigation().stop();
        this.setComboCooldown(25);
    }

    public void startPlayerChargeRushAttack(ServerPlayer player) {
        if (this.isStunned() || this.getAttackState() != AttackState.NONE || this.isSleeping()) return;

        Vec3 look = player.getLookAngle();
        Vec3 dir = new Vec3(look.x, 0, look.z);
        dir = dir.lengthSqr() > 1.0E-4D ? dir.normalize() : new Vec3(0, 0, 1);

        float targetYaw = (float) (Mth.atan2(-dir.x, dir.z) * (180.0D / Math.PI));
        this.setYRot(targetYaw);
        this.setYHeadRot(targetYaw);
        this.setYBodyRot(targetYaw);

        this.setAttackState(AttackState.CHARGE2);
        this.attackTickCounter = 0;
        this.blockedForwardTicks = 0;
        this.chargeHitVictims.clear();
        this.dashDirection = dir;
        this.getNavigation().stop();
        this.setChargeCooldown(120);

        if (this.level() instanceof ServerLevel sl) {
            sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                    ModSounds.SPIKE_ATTACK2.get(), SoundSource.HOSTILE, 1.8F, 1.0F);
            sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, this.getX(), this.getY() + 0.3D, this.getZ(),
                    15, 0.8D, 0.2D, 0.8D, 0.1D);
        }
    }

    public void startPlayerSpecialAttack(ServerPlayer player) {
        if (this.isStunned() || this.getAttackState() != AttackState.NONE || this.isSleeping()) return;

        Vec3 look = player.getLookAngle();
        Vec3 dir = new Vec3(look.x, 0, look.z);
        dir = dir.lengthSqr() > 1.0E-4D ? dir.normalize() : new Vec3(0, 0, 1);

        float targetYaw = (float) (Mth.atan2(-dir.x, dir.z) * (180.0D / Math.PI));
        this.setYRot(targetYaw);
        this.setYHeadRot(targetYaw);
        this.setYBodyRot(targetYaw);

        this.setAttackState(AttackState.SPECIAL);
        this.attackTickCounter = 0;
        this.dashDirection = dir;
        this.getNavigation().stop();
        this.setSpecialCooldown(160);

        if (this.level() instanceof ServerLevel sl) {
            sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                    ModSounds.SPIKE_SPECIAL.get(), SoundSource.HOSTILE, 1.8F, 1.0F);
        }
    }

    public void stopActiveAttack() {
        this.setAttackState(AttackState.NONE);
        this.setIntimidating(false);
        this.attackTickCounter = 0;
        this.blockedForwardTicks = 0;
        this.currentEatConsumedMeat = false;
        this.chargeHitVictims.clear();
        this.attackCooldown = this.isEnraged() ? (18 + this.random.nextInt(12)) : (30 + this.random.nextInt(20));
    }

    @Override
    protected void enterStunnedState() {
        super.enterStunnedState();
        this.stopActiveAttack();
        this.setSleeping(false);
        this.setWaking(false);
        this.isSeekingCombatBerries = false;
        this.combatBerriesCollected = 0;
        this.combatBerrySearchTicks = 0;
        this.recentCombatTicks = 200;
    }

    @Override
    protected void enterEnragedState() {
        super.enterEnragedState();
        this.stopActiveAttack();
        this.setSleeping(false);
        this.setWaking(false);
        this.isSeekingCombatBerries = false;
        this.combatBerriesCollected = 0;
        this.combatBerrySearchTicks = 0;
        this.recentCombatTicks = 200;
        // Evita que tras despertar/enfurecer abandone de inmediato el combate para buscar bayas
        this.combatBerryCooldown = Math.max(this.combatBerryCooldown, 200);
        this.attackCooldown = 10;
    }

    private Vec3 calculateDirection(LivingEntity target) {
        if (target != null) {
            Vec3 diff = target.position().subtract(this.position());
            Vec3 dir = new Vec3(diff.x, 0, diff.z);
            if (dir.lengthSqr() > 1.0E-4D) {
                return dir.normalize();
            }
        }
        Vec3 look = this.getLookAngle();
        Vec3 dir = new Vec3(look.x, 0, look.z);
        return dir.lengthSqr() > 1.0E-4D ? dir.normalize() : new Vec3(0, 0, 1);
    }

    // ==========================================
    // CICLO DE SUEÑO Y DESPERTAR
    // ==========================================

    public void wakeUp() {
        if (this.isSleeping()) {
            this.setSleeping(false);
            this.setWaking(true);
            this.wakingTickCounter = 15; // 0.75s duracion de fall_sleep en reversa
            this.sleepCooldownTicks = 120; // Evita volver a dormirse inmediatamente tras recibir daño
            this.getNavigation().stop();
            this.setDeltaMovement(0, this.getDeltaMovement().y, 0);
            if (this.level() instanceof ServerLevel sl) {
                sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                        ModSounds.SPIKE_IDLE.get(), SoundSource.NEUTRAL, 1.1F, 1.0F);
                sl.sendParticles(ParticleTypes.SMOKE, this.getX(), this.getY() + 1.2D, this.getZ(),
                        8, 0.4D, 0.2D, 0.4D, 0.05D);
            }
        }
    }

    private void handleSleepCycle(ServerLevel sl) {
        if (this.isStunned() || this.getAttackState() != AttackState.NONE || this.isWaking() || this.isSeekingCombatBerries()) {
            return;
        }

        boolean hasCombatTarget = this.getTarget() != null && this.getTarget().isAlive();

        if (this.isTame()) {
            if (this.isOrderedToSit()) {
                if (!this.isSleeping() && this.sleepCooldownTicks <= 0) {
                    this.setSleeping(true);
                    this.setXRot(0.0F);
                    this.yHeadRot = this.yBodyRot;
                    this.ambientSoundTime = -40;
                    this.getNavigation().stop();
                    this.setDeltaMovement(0, this.getDeltaMovement().y, 0);
                }
            } else if (this.isSleeping()) {
                this.wakeUp();
            }
            return;
        }

        // Spike salvaje: Horario de sueño nocturno (medianoche a amanecer: 18000 a 23000 ticks)
        if (this.shouldPrepareToSleep()) {
            BlockPos sleepBed = this.homePos;
            if (sleepBed == null) {
                sleepBed = this.resolveCenteredMossBed();
            }
            if (sleepBed != null) {
                if (!this.isSleeping()) {
                    if (this.isAtSleepSpotCenter(sleepBed, 0.75D)) {
                        this.beginSleepingAtBed(sleepBed, true);
                    }
                } else {
                    this.getNavigation().stop();
                    if (this.tickCount % 50 == 0) {
                        sl.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 2.2D, this.getZ(),
                                2, 0.3D, 0.2D, 0.3D, 0.01D);
                    }
                }
            }
        } else {
            if (this.isSleeping()) {
                this.wakeUp();
            }
        }
    }

    // ==========================================
    // TICK PRINCIPAL
    // ==========================================

    @Override
    public void tick() {
        super.tick();

        if (this.attackCooldown > 0) {
            this.attackCooldown--;
        }

        if (this.eatCooldown > 0) {
            this.eatCooldown--;
        }

        if (this.combatBerryCooldown > 0) {
            this.combatBerryCooldown--;
        }

        if (this.sleepCooldownTicks > 0) {
            this.sleepCooldownTicks--;
        }

        if (this.recentCombatTicks > 0) {
            this.recentCombatTicks--;
        }

        if (this.nonPlayerRoarCooldown > 0) {
            this.nonPlayerRoarCooldown--;
        }

        if (this.lootConsumptionLockTicks > 0) {
            this.lootConsumptionLockTicks--;
        }

        // Contador de despertar
        if (this.isWaking()) {
            if (this.wakingTickCounter > 0) {
                this.wakingTickCounter--;
                this.getNavigation().stop();
            } else {
                this.setWaking(false);
            }
        }

        // Lógica en el servidor
        if (!this.level().isClientSide() && this.level() instanceof ServerLevel sl) {
            if (this.getTarget() != null && this.getTarget().isAlive()) {
                this.recentCombatTicks = 200; // 10s de alerta post-combate antes de poder dormir
            }

            this.handleSleepCycle(sl);
            this.updateFleeingMobs(sl);

            // Consumo de comida acumulada en manos solo fuera de combate activo (durante caza acumula hasta 4 piezas antes de comer)
            if (this.getAttackState() == AttackState.NONE && this.getHeldFoodCount() > 0
                    && this.eatCooldown <= 0 && !this.isSleeping() && !this.isStunned()) {
                if (!this.isSeekingCombatBerries && (this.getTarget() == null || !this.getTarget().isAlive())) {
                    this.heldFoodWaitTicks++;
                    int partialWaitThreshold = this.canHuntOrEatDaytimeMeat() ? 240 : 60;
                    if (this.getHeldFoodCount() >= 4 || this.heldFoodWaitTicks >= partialWaitThreshold) {
                        this.startEatingAnimation();
                    }
                } else {
                    this.heldFoodWaitTicks = 0;
                }
            }

            // Mantenimiento de advertencias visuales en pantalla y enfriamiento para no repetir mensajes
            if (!this.activeOverlayWarnings.isEmpty()) {
                this.activeOverlayWarnings.entrySet().removeIf(entry -> {
                    int ticksLeft = entry.getValue() - 1;
                    if (ticksLeft > 0) {
                        entry.setValue(ticksLeft);
                        // Refrescar cada 20 ticks (1 segundo) para mantener el texto estable en pantalla sin parpadeos
                        if (ticksLeft % 20 == 0) {
                            Entity ent = sl.getEntity(entry.getKey());
                            if (ent instanceof Player p && p.isAlive()) {
                                this.sendOverlayMessage(p, INTIMIDATION_WARNING_TEXT);
                            }
                        }
                        return false;
                    }
                    return true;
                });
            }

            if (!this.warnedPlayerCooldowns.isEmpty()) {
                this.warnedPlayerCooldowns.entrySet().removeIf(entry -> {
                    int ticksLeft = entry.getValue() - 1;
                    if (ticksLeft > 0) {
                        entry.setValue(ticksLeft);
                        return false;
                    }
                    return true;
                });
            }

            if (this.tickCount % 5 == 0) {
                this.updateBossBarVisibility();
            }

            // Reducción de cooldowns sincronizados para el HUD de montura
            int comboCd = this.getComboCooldown();
            if (comboCd > 0) this.setComboCooldown(comboCd - 1);

            int chargeCd = this.getChargeCooldown();
            if (chargeCd > 0) this.setChargeCooldown(chargeCd - 1);

            int specialCd = this.getSpecialCooldown();
            if (specialCd > 0) this.setSpecialCooldown(specialCd - 1);

            // Orientación continua hacia el objetivo durante combate (solo si no está montado por el jugador ni replegándose/comiendo)
            if (!this.isVehicle()) {
                LivingEntity combatTarget = this.getTarget();
                if (combatTarget != null && combatTarget.isAlive() && !this.isSleeping() && !this.isStunned()) {
                    if (this.isTame() && (this.isOwnedBy(combatTarget) || this.isAlliedTo(combatTarget))) {
                        this.setTarget(null);
                    } else if (!this.isSeekingCombatBerries
                            && this.getAttackState() != AttackState.CHARGE2
                            && this.getAttackState() != AttackState.CHARGE_STUN
                            && this.getAttackState() != AttackState.EAT
                            && !(this.getAttackState() == AttackState.SPECIAL && this.attackTickCounter > 20)) {
                        float turnSpeed = (this.isEnraged() || this.getAttackState() == AttackState.SPECIAL) ? 35.0F : 25.0F;
                        this.faceTargetDirectly(combatTarget, turnSpeed);
                    }
                }
            }

            if (this.getAttackState() != AttackState.NONE) {
                if (this.isStunned() || this.isSleeping()) {
                    this.stopActiveAttack();
                    return;
                }

                this.attackTickCounter++;

                switch (this.getAttackState()) {
                    case COMBO1 -> this.tickComboAttack(sl);
                    case CHARGE2 -> this.tickChargeRush(sl);
                    case SPECIAL -> this.tickSpecialAttack(sl);
                    case INTIMIDATION -> this.tickCombatIntimidation(sl);
                    case CHARGE_STUN -> this.tickChargeWallStun(sl);
                    case EAT -> this.tickEatingAnimation(sl);
                    default -> {}
                }
            }
        }
    }

    // ------------------------------------------
    // EJECUCIÓN: ATTACK 1 (COMBO)
    // ------------------------------------------

    private void tickComboAttack(ServerLevel sl) {
        // Re-apuntar ligeramente durante la preparación antes de cada golpe si no está montado
        if (!this.isVehicle() && ((this.attackTickCounter >= 1 && this.attackTickCounter <= 5)
                || (this.attackTickCounter >= 7 && this.attackTickCounter <= 11))) {
            LivingEntity target = this.getTarget();
            if (target != null && target.isAlive()) {
                this.faceTargetDirectly(target, 40.0F);
                this.dashDirection = this.calculateDirection(target);
            }
        }

        // 1. Primer Golpe a los 0.29s (~6 ticks)
        if (this.attackTickCounter == 6) {
            this.executeComboFirstHit(sl);
        }

        // 2. Desplazamiento hacia adelante de 2 bloques (ticks 6 a 12 = 6 ticks)
        if (this.attackTickCounter >= 6 && this.attackTickCounter <= 12) {
            double speed = 0.36D;
            this.setDeltaMovement(this.dashDirection.x * speed, this.getDeltaMovement().y, this.dashDirection.z * speed);
            this.syncVelocity = true;

            sl.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 0.15D, this.getZ(), 2, 0.4D, 0.05D, 0.4D, 0.02D);
            if (this.attackTickCounter % 3 == 0) {
                sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                        SoundEvents.GENERIC_BIG_FALL, SoundSource.HOSTILE, 0.5F, 1.5F);
            }
        }

        // 3. Segundo Golpe pesado a los 0.58s (~12 ticks)
        if (this.attackTickCounter == 12) {
            this.executeComboSecondHit(sl);
        }

        // 4. Fin de la animación (1.25s = 25 ticks)
        if (this.attackTickCounter >= 25) {
            this.stopActiveAttack();
        }
    }

    private void executeComboFirstHit(ServerLevel sl) {
        sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.4F, 1.1F);
        sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.RAVAGER_ATTACK, SoundSource.HOSTILE, 1.0F, 1.2F);

        Vec3 frontPos = this.position().add(this.dashDirection.scale(1.8D)).add(0, 1.2D, 0);
        sl.sendParticles(ParticleTypes.SWEEP_ATTACK, frontPos.x, frontPos.y, frontPos.z, 2, 0.4D, 0.2D, 0.4D, 0.0D);

        AABB hitBox = this.getBoundingBox().inflate(1.35D).move(this.dashDirection.scale(1.35D));
        List<LivingEntity> targets = this.level().getEntitiesOfClass(LivingEntity.class, hitBox, this::canDamageTarget);

        DamageSource source = this.damageSources().mobAttack(this);
        for (LivingEntity victim : targets) {
            if (victim.hurtServer(sl, source, 10.0F)) {
                victim.knockback(0.45D, -this.dashDirection.x, -this.dashDirection.z, source, 10.0F);
                sl.sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getY() + 1.0D, victim.getZ(), 8, 0.3D, 0.3D, 0.3D, 0.1D);
            }
        }
    }

    private void executeComboSecondHit(ServerLevel sl) {
        sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.IRON_GOLEM_ATTACK, SoundSource.HOSTILE, 1.5F, 0.85F);
        sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.RAVAGER_ATTACK, SoundSource.HOSTILE, 1.3F, 0.9F);

        Vec3 frontPos = this.position().add(this.dashDirection.scale(2.2D)).add(0, 1.2D, 0);
        sl.sendParticles(ParticleTypes.SWEEP_ATTACK, frontPos.x, frontPos.y, frontPos.z, 3, 0.5D, 0.2D, 0.5D, 0.0D);
        sl.sendParticles(ParticleTypes.CRIT, frontPos.x, frontPos.y, frontPos.z, 20, 0.6D, 0.4D, 0.6D, 0.15D);

        AABB hitBox = this.getBoundingBox().inflate(1.5D).move(this.dashDirection.scale(1.5D));
        List<LivingEntity> targets = this.level().getEntitiesOfClass(LivingEntity.class, hitBox, this::canDamageTarget);

        DamageSource source = this.damageSources().mobAttack(this);
        for (LivingEntity victim : targets) {
            if (victim.hurtServer(sl, source, 14.0F)) {
                victim.knockback(0.85D, -this.dashDirection.x, -this.dashDirection.z, source, 14.0F);
                sl.sendParticles(ParticleTypes.EXPLOSION, victim.getX(), victim.getY() + 1.2D, victim.getZ(), 1, 0, 0, 0, 0);
            }
        }
    }

    // ------------------------------------------
    // EJECUCIÓN: ATTACK 2 (EMBESTIDA VELOZ - 3.42s INVULNERABLE)
    // ------------------------------------------

    private void tickChargeRush(ServerLevel sl) {
        boolean mountedRush = this.isVehicle() && this.getControllingPassenger() instanceof Player;
        Vec3 activeDir = mountedRush ? Vec3.directionFromRotation(0.0F, this.getYRot()) : this.dashDirection;
        if (activeDir.lengthSqr() <= 1.0E-4D) {
            activeDir = this.getLookAngle();
        } else {
            activeDir = activeDir.normalize();
        }
        this.dashDirection = activeDir;

        // Colisión frontal y daño a entidades en el camino
        AABB rushBox = this.getBoundingBox().inflate(0.8D);
        List<LivingEntity> victims = this.level().getEntitiesOfClass(LivingEntity.class, rushBox, this::canDamageTarget);

        DamageSource source = this.damageSources().mobAttack(this);
        for (LivingEntity victim : victims) {
            if (this.chargeHitVictims.add(victim.getUUID())) {
                if (victim.hurtServer(sl, source, 18.0F)) {
                    // Lanzamiento masivo hacia adelante y arriba por el impacto del coloso
                    victim.knockback(1.5D, -activeDir.x, -activeDir.z, source, 18.0F);
                    victim.push(0, 0.45D, 0);
                    victim.syncVelocity = true;

                    sl.playSound(null, victim.getX(), victim.getY(), victim.getZ(),
                            SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.HOSTILE, 1.8F, 0.8F);
                    sl.sendParticles(ParticleTypes.EXPLOSION, victim.getX(), victim.getY() + 1.0D, victim.getZ(),
                            2, 0.3D, 0.3D, 0.3D, 0.0D);
                }
            }
        }

        // Destruir hojas de árboles en su trayectoria antes de comprobar colisión contra muros sólidos
        boolean brokeLeaves = this.destroyChargePathLeaves(sl, activeDir);
        if (brokeLeaves) {
            this.blockedForwardTicks = 0;
        }

        // Si Spike choca contra un muro o superficie no escalable (> 1.5 bloques), se detiene y queda aturdido
        if (this.isStoppedByUnclimbableWall(brokeLeaves, activeDir)) {
            this.startChargeWallStun(sl);
            return;
        }

        if (!mountedRush) {
            // Cuando no la controla un jugador, el servidor impulsa el desplazamiento y la orientación directamente
            double speed = 0.45D;
            double ySpeed = this.getDeltaMovement().y;
            if (this.horizontalCollision && this.onGround() && !this.hasFrontUpperBlockCollision(activeDir)) {
                ySpeed = Math.max(ySpeed, 0.22D);
            }
            this.setDeltaMovement(activeDir.x * speed, ySpeed, activeDir.z * speed);
            this.syncVelocity = true;

            float targetYaw = (float) (Mth.atan2(-activeDir.x, activeDir.z) * (180.0D / Math.PI));
            this.setYRot(targetYaw);
            this.setYHeadRot(targetYaw);
            this.setYBodyRot(targetYaw);
        }

        // Efectos de estampida y temblor
        if (this.attackTickCounter % 3 == 0) {
            sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.RAVAGER_STEP, SoundSource.HOSTILE, 1.5F, 0.7F);
            sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, this.getX(), this.getY() + 0.2D, this.getZ(),
                    6, 0.6D, 0.2D, 0.6D, 0.05D);
            sl.sendParticles(ParticleTypes.CRIT, this.getX(), this.getY() + 1.0D, this.getZ(),
                    8, 0.5D, 0.5D, 0.5D, 0.1D);
        }

        // Duración total: 3.42 segundos (aprox 68 ticks)
        if (this.attackTickCounter >= 68) {
            this.setDeltaMovement(0, this.getDeltaMovement().y, 0);
            if (mountedRush) {
                this.syncVelocity = true;
            }
            this.stopActiveAttack();
        }
    }

    private boolean destroyChargePathLeaves(ServerLevel sl, Vec3 dir) {
        ServerPlayer rider = this.getControllingPassenger() instanceof ServerPlayer sp ? sp : null;
        if (rider == null && !EventHooks.canEntityGrief(sl, this)) {
            return false;
        }

        AABB clearBox = this.getBoundingBox()
                .inflate(0.35D, 0.0D, 0.35D)
                .expandTowards(dir.x * 0.85D, 0.25D, dir.z * 0.85D);

        int minX = Mth.floor(clearBox.minX);
        int minY = Mth.floor(clearBox.minY);
        int minZ = Mth.floor(clearBox.minZ);
        int maxX = Mth.floor(clearBox.maxX);
        int maxY = Mth.floor(clearBox.maxY);
        int maxZ = Mth.floor(clearBox.maxZ);

        boolean destroyedAny = false;
        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    mpos.set(x, y, z);
                    BlockState state = sl.getBlockState(mpos);
                    if (state.is(BlockTags.LEAVES) || state.getBlock() instanceof LeavesBlock) {
                        if (rider != null && !sl.mayInteract(rider, mpos)) {
                            continue;
                        }
                        if (sl.destroyBlock(mpos, true, this)) {
                            destroyedAny = true;
                        }
                    }
                }
            }
        }
        return destroyedAny;
    }

    private boolean hasFrontBlockCollision(Vec3 dir, double minYOffset, double maxYOffset) {
        double centerOffset = Math.max(0.5D, (this.getBbWidth() * 0.5D) - 0.1D);
        double probeX = this.getX() + dir.x * centerOffset;
        double probeZ = this.getZ() + dir.z * centerOffset;
        AABB checkBox = new AABB(
                probeX - 0.45D, this.getY() + minYOffset, probeZ - 0.45D,
                probeX + 0.45D, this.getY() + maxYOffset, probeZ + 0.45D
        );
        return !this.level().noBlockCollision(this, checkBox);
    }

    private boolean hasFrontUpperBlockCollision(Vec3 dir) {
        return this.hasFrontBlockCollision(dir, 1.55D, 3.3D);
    }

    /**
     * Comprueba si Spike ha chocado contra un muro o superficie que no puede escalar con su step-up (1.5 bloques).
     * Cuando va montada, evalúa directamente colisiones delante de Spike sin depender de horizontalCollision en servidor.
     */
    private boolean isStoppedByUnclimbableWall(boolean brokeLeavesThisTick, Vec3 dir) {
        boolean mountedRush = this.isVehicle();

        // 1. Muro frontal por encima del step-up (1.55 a 3.3 bloques de altura):
        if ((this.horizontalCollision || mountedRush) && this.hasFrontUpperBlockCollision(dir)) {
            return true;
        }

        if (!this.horizontalCollision && !mountedRush) {
            this.blockedForwardTicks = 0;
            return false;
        }

        // 2. Detección por detención sostenida de avance (en montura exige también bloque sólido delante para ignorar lag de red):
        if (!brokeLeavesThisTick && this.attackTickCounter >= 5) {
            double actualForwardDisplacement = (this.getX() - this.xo) * dir.x + (this.getZ() - this.zo) * dir.z;
            boolean physicallyBlocked = this.horizontalCollision || this.hasFrontBlockCollision(dir, 0.2D, 3.3D);
            if (actualForwardDisplacement < 0.08D && physicallyBlocked) {
                this.blockedForwardTicks++;
                if (this.blockedForwardTicks >= 2) {
                    return true;
                }
            } else {
                this.blockedForwardTicks = 0;
            }
        }

        return false;
    }

    /**
     * Inicia el aturdimiento contundente tras estrellarse contra un muro durante la embestida.
     */
    private void startChargeWallStun(ServerLevel sl) {
        this.setAttackState(AttackState.CHARGE_STUN);
        this.attackTickCounter = 0;
        this.getNavigation().stop();

        // Rebote físico leve hacia atrás al impactar contra el muro
        Vec3 bounce = this.dashDirection.lengthSqr() > 1.0E-4D ? this.dashDirection.normalize() : this.getLookAngle();
        this.setDeltaMovement(-bounce.x * 0.22D, 0.18D, -bounce.z * 0.22D);
        this.syncVelocity = true;

        // Sonido personalizado de impacto contundente contra el muro
        sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                ModSounds.SPIKE_ATTACK2_CRASH.get(), SoundSource.HOSTILE, 1.8F, 1.0F);

        // Partículas de impacto en el punto de choque contra el muro
        double impactX = this.getX() + bounce.x * 1.2D;
        double impactY = this.getY() + 1.2D;
        double impactZ = this.getZ() + bounce.z * 1.2D;
        sl.sendParticles(ParticleTypes.EXPLOSION, impactX, impactY, impactZ, 1, 0, 0, 0, 0);
        sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, impactX, impactY, impactZ, 15, 0.6D, 0.4D, 0.6D, 0.08D);
        sl.sendParticles(ParticleTypes.CRIT, impactX, impactY, impactZ, 25, 0.8D, 0.5D, 0.8D, 0.2D);
    }

    /**
     * Mantiene a Spike aturdido reproduciendo una sola vez la animación "stun" (39 ticks ~ 1.96s)
     * para luego reincorporarse automáticamente a la batalla.
     */
    private void tickChargeWallStun(ServerLevel sl) {
        this.getNavigation().stop();
        // Frenar movimiento residual horizontal durante el aturdimiento
        this.setDeltaMovement(this.getDeltaMovement().x * 0.5D, this.getDeltaMovement().y, this.getDeltaMovement().z * 0.5D);

        // Estrellitas/efectos de mareo sobre la cabeza de Spike mientras dura el stun
        if (this.attackTickCounter % 6 == 0) {
            sl.sendParticles(ParticleTypes.CRIT,
                    this.getX(), this.getY() + 2.8D, this.getZ(),
                    4, 0.4D, 0.15D, 0.4D, 0.05D);
        }

        // La animación "stun" dura 1.958s (~39 ticks). Se reproduce exactamente una sola vez
        if (this.attackTickCounter >= 39) {
            this.stopActiveAttack();
            this.attackCooldown = 15; // Breve pausa de recuperación (0.75s) antes de reanudar ataques pesados

            // Sonido de recuperación y reincorporación a la batalla
            sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                    ModSounds.SPIKE_INTIMIDATION.get(), SoundSource.HOSTILE, 1.2F, 1.0F);
            sl.sendParticles(ParticleTypes.ANGRY_VILLAGER,
                    this.getX(), this.getEyeY() + 0.3D, this.getZ(),
                    5, 0.4D, 0.2D, 0.4D, 0.02D);
        }
    }

    // ------------------------------------------
    // EJECUCIÓN: SPECIAL (CÍRCULOS EXPANSIVOS DE ESPINAS)
    // ------------------------------------------

    private void tickSpecialAttack(ServerLevel sl) {
        // Fase de carga: hasta el segundo 1.0 (~20 ticks) Spike canaliza energía telúrica
        this.getNavigation().stop();
        this.setDeltaMovement(0, this.getDeltaMovement().y, 0);

        if (this.attackTickCounter <= 19) {
            if (this.attackTickCounter % 5 == 0) {
                sl.sendParticles(ParticleTypes.PORTAL, this.getX(), this.getY() + 0.4D, this.getZ(),
                        12, 1.0D, 0.3D, 1.0D, 0.1D);
                sl.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 0.2D, this.getZ(),
                        6, 0.8D, 0.2D, 0.8D, 0.02D);
            }
        }

        // Ráfaga 1 al tick 20: Radio 2.5 bloques (8 espinas)
        if (this.attackTickCounter == 20) {
            sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.2F, 0.85F);
            sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, this.getX(), this.getY() + 0.5D, this.getZ(), 1, 0, 0, 0, 0);
            this.spawnSpikeCircle(sl, 2.5D, 8);
        }

        // Ráfaga 2 al tick 26 (+6): Radio 5.0 bloques (14 espinas)
        if (this.attackTickCounter == 26) {
            sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.5F, 1.05F);
            this.spawnSpikeCircle(sl, 5.0D, 14);
        }

        // Ráfaga 3 al tick 33 (+7): Radio 7.8 bloques (20 espinas)
        if (this.attackTickCounter == 33) {
            sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.3F, 1.25F);
            this.spawnSpikeCircle(sl, 7.8D, 20);
        }

        // Ráfaga 4 al tick 41 (+8): Radio 10.8 bloques (26 espinas)
        if (this.attackTickCounter == 41) {
            sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.1F, 1.4F);
            this.spawnSpikeCircle(sl, 10.8D, 26);
        }

        // Finalización del ataque especial
        if (this.attackTickCounter >= 46) {
            this.stopActiveAttack();
        }
    }

    private void spawnSpikeCircle(ServerLevel sl, double radius, int count) {
        double angleStep = (2.0D * Math.PI) / count;
        for (int i = 0; i < count; i++) {
            double angle = i * angleStep;
            double sx = this.getX() + Math.cos(angle) * radius;
            double sz = this.getZ() + Math.sin(angle) * radius;
            double sy = this.findGroundY(sl, sx, this.getY(), sz);

            SpecialAttackSpikeEntity spike = new SpecialAttackSpikeEntity(
                    ModEntities.SPECIAL_ATTACK_SPIKE.get(), sl);
            spike.setOwner(this);
            spike.setPos(sx, sy, sz);
            spike.setYRot((float) (angle * (180.0D / Math.PI)) + 90.0F);
            sl.addFreshEntity(spike);
        }
    }

    private double findGroundY(ServerLevel sl, double x, double startY, double z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, startY + 1.5D, z);
        for (int dy = 0; dy < 9; dy++) {
            var shape = sl.getBlockState(pos).getCollisionShape(sl, pos);
            if (!shape.isEmpty()) {
                BlockPos abovePos = pos.above();
                if (sl.getBlockState(abovePos).getCollisionShape(sl, abovePos).isEmpty()) {
                    return pos.getY() + shape.max(Direction.Axis.Y);
                }
            }
            pos.move(0, -1, 0);
        }
        return startY;
    }

    // ------------------------------------------
    // EJECUCIÓN: INTIMIDACIÓN EN COMBATE
    // ------------------------------------------

    public void startCombatIntimidationRoar(LivingEntity target) {
        if (this.isStunned() || this.getAttackState() != AttackState.NONE || this.isSleeping()) return;

        if (target != null) {
            this.faceTargetDirectly(target, 180.0F);
        }

        this.setAttackState(AttackState.INTIMIDATION);
        this.setIntimidating(true);
        this.attackTickCounter = 0;
        this.getNavigation().stop();
        this.setDeltaMovement(0, this.getDeltaMovement().y, 0);
    }

    private void tickCombatIntimidation(ServerLevel sl) {
        this.getNavigation().stop();
        this.setDeltaMovement(0, this.getDeltaMovement().y, 0);

        LivingEntity target = this.getTarget();
        if (target != null && target.isAlive()) {
            this.faceTargetDirectly(target, 180.0F);
        }

        // Al abrirse la boca tras el impulso inicial (tick 5 = 0.25s, compensando el blend de entrada), reproducir el rugido (1.99s -> termina en tick ~45)
        if (this.attackTickCounter == 5) {
            sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                    ModSounds.SPIKE_INTIMIDATION.get(), SoundSource.HOSTILE, 1.6F, 1.0F);
        }

        // En el tick 8 (~0.40s) se alcanza la apertura del rugido y brota la onda de choque
        if (this.attackTickCounter == 8) {
            this.triggerIntimidationRoar(sl);
        }

        // La animación "intimidacion" (0.20s blend + 2.05s anim = 2.25s = 45 ticks) concluye junto al sonido
        if (this.attackTickCounter >= 45) {
            this.stopActiveAttack();
            this.attackCooldown = 5;
        }
    }

    /**
     * Emite el rugido de intimidación telúrico:
     * - Aplica Lentitud y Debilidad por 30s al jugador (con mensaje de advertencia breve no repetitivo).
     * - Aplica los mismos efectos a cualquier mob (hostil o no hostil) y provoca su huida despavorida.
     */
    public void triggerIntimidationRoar(ServerLevel sl) {
        // Partículas de onda expansiva sónica y humo telúrico
        sl.sendParticles(ParticleTypes.SONIC_BOOM,
                this.getX(), this.getEyeY() - 0.2D, this.getZ(),
                1, 0, 0, 0, 0);
        sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                this.getX(), this.getY() + 1.2D, this.getZ(),
                20, 0.8D, 0.4D, 0.8D, 0.08D);
        sl.sendParticles(ParticleTypes.ANGRY_VILLAGER,
                this.getX(), this.getEyeY() + 0.5D, this.getZ(),
                8, 0.5D, 0.3D, 0.5D, 0.02D);

        // Radio de audición del rugido (22 bloques a la redonda)
        double roarRadius = 22.0D;
        AABB hearingBox = this.getBoundingBox().inflate(roarRadius, 10.0D, roarRadius);
        List<LivingEntity> heardEntities = sl.getEntitiesOfClass(LivingEntity.class, hearingBox, e -> {
            if (!e.isAlive() || e.isInvulnerable()) return false;
            if (e == this || e instanceof SpikeBeastEntity) return false;
            if (this.isTame()) {
                if (this.isOwnedBy(e)) return false;
                if (e instanceof TamableAnimal pet && pet.isTame() && pet.getOwner() == this.getOwner()) return false;
            }
            return true;
        });

        for (LivingEntity heard : heardEntities) {
            // 1. Si es un jugador: aplicar Lentitud y Debilidad por 30 segundos (600 ticks)
            if (heard instanceof Player player) {
                if (player.isCreative() || player.isSpectator()) continue;
                player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 600, 0));
                player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 600, 0));

                // Mensaje breve y limpio en pantalla: no se repite cada vez que ruge y dura 5 segundos
                UUID pUuid = player.getUUID();
                if (!this.warnedPlayerCooldowns.containsKey(pUuid)) {
                    this.sendOverlayMessage(player, INTIMIDATION_WARNING_TEXT);
                    this.activeOverlayWarnings.put(pUuid, 100); // 5 segundos estable en la barra de acción
                    this.warnedPlayerCooldowns.put(pUuid, 600); // 30 segundos de enfriamiento para no repetir
                }
                continue;
            }

            // 2. Si es un mob hostil o no hostil (cualquiera): aplicar efectos por 30s y hacer que huya de Spike
            if (heard instanceof Mob mob) {
                mob.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 600, 0));
                mob.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 600, 0));

                // Cancelar objetivos previos de combate para que no se distraiga y huya
                mob.setTarget(null);
                mob.setLastHurtByMob(null);

                Vec3 diff = mob.position().subtract(this.position());
                Vec3 fleeDir = new Vec3(diff.x, 0, diff.z).normalize();
                if (fleeDir.lengthSqr() < 0.001D) {
                    fleeDir = new Vec3(mob.getRandom().nextDouble() - 0.5D, 0, mob.getRandom().nextDouble() - 0.5D).normalize();
                }

                // Impulso físico de sobresalto lejos de Spike
                mob.setDeltaMovement(fleeDir.x * 0.45D, 0.25D, fleeDir.z * 0.45D);
                mob.syncVelocity = true;

                // Dirección de navegación hacia un punto distante lejos de Spike
                double fleeDist = 18.0D + mob.getRandom().nextDouble() * 8.0D;
                Vec3 targetPos = mob.position().add(fleeDir.scale(fleeDist));
                int tx = (int) targetPos.x;
                int tz = (int) targetPos.z;
                int ty = mob.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, tx, tz);
                mob.getNavigation().moveTo(tx + 0.5D, ty, tz + 0.5D, 1.35D);

                // Registrar para forzar huida activa durante 80 ticks (4 segundos)
                this.addFleeingMob(mob.getUUID(), 80);
            }
        }
    }

    // ------------------------------------------
    // EJECUCIÓN: EAT (ANIMACIÓN Y CONSUMO DE ALIMENTOS)
    // ------------------------------------------

    public void startEatingAnimation() {
        if (this.isSleeping() || this.isStunned() || this.isDeadOrDying()) return;
        this.getNavigation().stop();
        this.setAttackState(AttackState.EAT);
        this.attackTickCounter = 0;
        this.heldFoodWaitTicks = 0;
        this.currentEatConsumedMeat = false;
    }

    private void tickEatingAnimation(ServerLevel sl) {
        this.getNavigation().stop();
        this.setDeltaMovement(0, this.getDeltaMovement().y, 0);

        // 1. Fase brazo derecho a la boca: ~0.6s (tick 12) y ~0.9s (tick 18)
        if (this.attackTickCounter == 12) {
            this.consumeHeldFoodSlot(1, sl); // Ranura 1: Ítem superior mano derecha
        } else if (this.attackTickCounter == 18) {
            this.consumeHeldFoodSlot(0, sl); // Ranura 0: Ítem base mano derecha
        }

        // 2. Fase brazo izquierdo a la boca: ~1.7s (tick 34) y ~2.1s (tick 42)
        if (this.attackTickCounter == 34) {
            this.consumeHeldFoodSlot(3, sl); // Ranura 3: Ítem superior mano izquierda
        } else if (this.attackTickCounter == 42) {
            this.consumeHeldFoodSlot(2, sl); // Ranura 2: Ítem base mano izquierda
        }

        // 3. Finalización de la animación (55 ticks = 2.75s)
        if (this.attackTickCounter >= 55) {
            // Asegurar consumo de cualquier residuo si el mob tenía menos o items restantes
            for (int i = 0; i < 4; i++) {
                this.consumeHeldFoodSlot(i, sl);
            }

            sl.playSound(null, this.getX(), this.getY() + 1.5D, this.getZ(),
                    SoundEvents.PLAYER_BURP, SoundSource.NEUTRAL, 1.2F, 0.9F + this.random.nextFloat() * 0.2F);
            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                    this.getX(), this.getY() + 1.5D, this.getZ(),
                    8, 0.4D, 0.4D, 0.4D, 0.05D);

            this.eatCooldown = 120; // 6 segundos de tiempo de espera entre comidas
            if (this.isSeekingCombatBerries) {
                this.finishCombatBerryRetreat(sl);
            }
            this.stopActiveAttack();
        }
    }

    private void consumeHeldFoodSlot(int slot, ServerLevel sl) {
        ItemStack food = this.getHeldFood(slot);
        if (food.isEmpty()) return;

        sl.playSound(null, this.getX(), this.getY() + 1.4D, this.getZ(),
                SoundEvents.GENERIC_EAT, SoundSource.NEUTRAL, 1.2F, 0.9F + this.random.nextFloat() * 0.2F);

        sl.sendParticles(new net.minecraft.core.particles.ItemParticleOption(ParticleTypes.ITEM, food.getItem()),
                this.getX(), this.getY() + 1.4D, this.getZ(),
                10, 0.25D, 0.25D, 0.25D, 0.05D);

        if (isMeatItem(food)) {
            this.heal(25.0F);
            if (!this.currentEatConsumedMeat) {
                this.currentEatConsumedMeat = true;
                if (!this.isTame() && !this.isSeekingCombatBerries && this.isDaytimeHuntSchedule()) {
                    this.syncDaytimeHuntCycle();
                    this.daytimeMeatFeedings++;
                }
            }
        } else if (food.is(Items.SWEET_BERRIES) || food.is(Items.GLOW_BERRIES)) {
            float healAmount = (float) (this.getMaxHealth() / 16.0D); // 15.625 HP
            this.heal(healAmount);
        } else {
            this.heal(12.0F);
        }

        this.setHeldFood(slot, ItemStack.EMPTY);
    }

    // ==========================================
    // COMBATE, REFLEJO E INVULNERABILIDAD
    // ==========================================

    @Override
    public boolean isInvulnerableTo(ServerLevel serverLevel, DamageSource source) {
        // Inmunidad al daño de arbustos de bayas y de cactus
        if (source.is(DamageTypes.SWEET_BERRY_BUSH) || source.is(DamageTypes.CACTUS)) {
            return true;
        }
        return super.isInvulnerableTo(serverLevel, source);
    }

    @Override
    public boolean isInvulnerable() {
        // Invulnerable durante los 3.42 segundos completos de la embestida (attack2)
        return this.isChargingRush() || super.isInvulnerable();
    }

    @Override
    public boolean hurtServer(ServerLevel serverLevel, DamageSource source, float amount) {
        // Inmunidad completa al daño de arbustos de bayas y de cactus
        if (source.is(DamageTypes.SWEET_BERRY_BUSH) || source.is(DamageTypes.CACTUS)) {
            return false;
        }

        // Bloqueo total e invulnerabilidad durante la embestida
        if (this.isChargingRush()) {
            serverLevel.playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 1.5F, 0.8F);
            serverLevel.sendParticles(ParticleTypes.CRIT, this.getX(), this.getY() + 1.5D, this.getZ(),
                    8, 0.5D, 0.5D, 0.5D, 0.1D);
            return false;
        }

        // Si duerme plácidamente, cualquier daño lo despierta de inmediato
        if (this.isSleeping()) {
            this.wakeUp();
        }

        boolean hurt = super.hurtServer(serverLevel, source, amount);

        if (hurt) {
            this.recentCombatTicks = 200;
        }

        // Si recibe mucho daño en combate contra jugador siendo jefe salvaje, intentar retirada táctica para recolectar 4 bayas reales
        if (hurt && !this.isTame() && !this.isVehicle()
                && !this.isSeekingCombatBerries && this.combatBerryCooldown <= 0
                && this.getHealth() <= this.getMaxHealth() * 0.45F && !this.isStunned()) {
            LivingEntity attacker = source.getEntity() instanceof LivingEntity le ? le : this.getTarget();
            if (attacker instanceof Player) {
                this.startCombatBerryRetreat(attacker);
            }
        }

        // Mecánica pasiva: Reflejo de daño por espinas corporales
        if (hurt && amount > 0.5F && !this.isStunned() && this.isAlive()) {
            this.handleThornsReaction(serverLevel, source, amount);
        }

        return hurt;
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        boolean hurt = super.doHurtTarget(level, target);
        if (hurt) {
            if (target instanceof LivingEntity living && (!living.isAlive() || living.getHealth() <= 0.0F)) {
                // Al abatir a una criatura (animal o monstruo), despejar el objetivo y bloquear nuevos ataques
                // para que Spike recoja y consuma el botín caído antes de lanzarse contra otra entidad
                this.setTarget(null);
                this.lootConsumptionLockTicks = 200; // Prioridad para comer
                this.getNavigation().stop();
                this.attackCooldown = 20;

                if (target instanceof AbstractSkeleton) {
                    this.boneMealCharges += 3;
                    this.playSound(SoundEvents.SKELETON_DEATH, 1.0F, 0.9F);
                    level.playSound(null, this.getX(), this.getY(), this.getZ(),
                            SoundEvents.BONE_BLOCK_BREAK, SoundSource.NEUTRAL, 1.2F, 1.1F);
                    level.sendParticles(ParticleTypes.ITEM_SNOWBALL, this.getX(), this.getY() + 1.2D, this.getZ(),
                            10, 0.3D, 0.3D, 0.3D, 0.05D);
                }
            }
        }
        return hurt;
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);

        // Alimentar / curar con bayas dulces o luminosas
        if (held.is(Items.SWEET_BERRIES) || held.is(Items.GLOW_BERRIES)) {
            if (this.getHealth() < this.getMaxHealth()) {
                if (!player.isCreative()) {
                    held.shrink(1);
                }
                this.eatBerryAndHeal();
                if (this.level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.HEART, this.getX(), this.getY() + 1.8D, this.getZ(),
                            7, 0.5D, 0.4D, 0.5D, 0.05D);
                }
                return InteractionResult.SUCCESS;
            } else if (!this.level().isClientSide()) {
                this.sendOverlayMessage(player, Component.translatable("message.newcolleaguemod.spike.full_health", this.getDisplayName())
                        .withStyle(ChatFormatting.GREEN));
                return InteractionResult.SUCCESS;
            }
        }

        return super.mobInteract(player, hand);
    }

    private void handleThornsReaction(ServerLevel serverLevel, DamageSource source, float incomingDamage) {
        if (source.is(DamageTypeTags.IS_PROJECTILE)
                || source.is(DamageTypes.THORNS)
                || source.is(DamageTypeTags.BYPASSES_ARMOR)) {
            return;
        }

        if (source.getDirectEntity() instanceof LivingEntity attacker && attacker != this) {
            if (this.hasPassenger(attacker)) {
                return;
            }
            if (this.isTame() && this.isOwnedBy(attacker)) {
                return;
            }

            float reflectedDamage = Math.max(2.5F, incomingDamage * 0.35F);
            attacker.hurtServer(serverLevel, this.damageSources().thorns(this), reflectedDamage);

            serverLevel.playSound(null, attacker.getX(), attacker.getY(), attacker.getZ(),
                    SoundEvents.THORNS_HIT, SoundSource.HOSTILE, 1.2F, 0.9F);
            serverLevel.sendParticles(ParticleTypes.CRIT, attacker.getX(), attacker.getY() + 1.0D, attacker.getZ(),
                    10, 0.3D, 0.3D, 0.3D, 0.1D);
        }
    }

    private boolean canDamageTarget(LivingEntity entity) {
        if (entity == this || !entity.isAlive()) return false;
        if (this.hasPassenger(entity)) return false;
        if (this.isTame()) {
            return !this.isOwnedBy(entity) && !this.isAlliedTo(entity);
        }
        return true;
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        if (this.isTame() && (this.isOwnedBy(target) || this.isAlliedTo(target))) {
            return false;
        }
        return super.canAttack(target);
    }

    @Override
    public boolean wantsToAttack(LivingEntity target, LivingEntity owner) {
        if (target == owner || this.isOwnedBy(target)) {
            return false;
        }
        return super.wantsToAttack(target, owner);
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        if (this.isTame() && target != null && (this.isOwnedBy(target) || this.isAlliedTo(target))) {
            return;
        }
        super.setTarget(target);
    }

    // ==========================================
    // INMOVILIDAD Y PROTECCIÓN DE EMPUJE AL DORMIR
    // ==========================================

    @Override
    public boolean isPushable() {
        return !this.isSleeping() && !this.isStunned() && super.isPushable();
    }

    @Override
    public void push(net.minecraft.world.entity.Entity entity) {
        if (this.isSleeping() || this.isStunned()) {
            return;
        }
        super.push(entity);
    }

    @Override
    public void push(double x, double y, double z) {
        if (this.isSleeping() || this.isStunned()) {
            return;
        }
        super.push(x, y, z);
    }

    @Override
    protected void doPush(net.minecraft.world.entity.Entity entity) {
        if (this.isSleeping() || this.isStunned()) {
            return;
        }
        super.doPush(entity);
    }

    @Override
    public float maxUpStep() {
        if (this.isChargingRush()) {
            return 1.5F; // Durante la embestida puede subir obstáculos y desniveles de hasta 1.5 bloques sin frenarse
        }
        return (float) this.getAttributeValue(Attributes.STEP_HEIGHT);
    }

    @Override
    public void makeStuckInBlock(BlockState state, Vec3 motionMultiplier) {
        if (state.is(Blocks.SWEET_BERRY_BUSH) || state.is(Blocks.COBWEB)) {
            return; // Inmune a la ralentización de arbustos de bayas y telarañas
        }
        super.makeStuckInBlock(state, motionMultiplier);
    }

    @Override
    public void travel(Vec3 travelVector) {
        if (this.isSleeping() || this.isStunned() || this.isWaking() || this.isEating()) {
            if (this.getNavigation().isInProgress()) {
                this.getNavigation().stop();
            }
            this.setDeltaMovement(0, Math.min(0, this.getDeltaMovement().y), 0);
            return;
        }
        if (this.isVehicle() && this.getAttackState() == AttackState.CHARGE2) {
            Vec3 dir = Vec3.directionFromRotation(0.0F, this.getYRot());
            double ySpeed = this.getDeltaMovement().y;
            if (this.horizontalCollision && this.onGround() && !this.hasFrontUpperBlockCollision(dir)) {
                ySpeed = Math.max(ySpeed, 0.22D);
            }
            this.setDeltaMovement(dir.x * 0.45D, ySpeed, dir.z * 0.45D);
        } else if (this.isVehicle() && this.getAttackState() == AttackState.CHARGE_STUN) {
            Vec3 vel = this.getDeltaMovement();
            this.setDeltaMovement(vel.x * 0.6D, vel.y, vel.z * 0.6D);
        }
        super.travel(travelVector);
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        if (this.isDeadOrDying() || this.isStunned() || this.isWaking() || this.getAttackState() != AttackState.NONE) {
            return null;
        }
        if (this.isSleeping()) {
            return ModSounds.SPIKE_SLEEP.get();
        }
        return ModSounds.SPIKE_IDLE.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 120;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource damageSource) {
        return ModSounds.SPIKE_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.SPIKE_DEATH.get();
    }

    @Override
    protected void playStunnedSound(ServerLevel sl) {
        sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                ModSounds.SPIKE_HURT.get(), SoundSource.HOSTILE, 1.6F, 0.9F);
    }

    @Override
    protected void playEnragedSound(ServerLevel sl) {
        sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                ModSounds.SPIKE_FRENEZY.get(), SoundSource.HOSTILE, 2.0F, 1.0F);
    }

    @Override
    protected void playFailDeathSound(ServerLevel sl) {
        sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                ModSounds.SPIKE_DEATH.get(), SoundSource.HOSTILE, 2.0F, 1.0F);
    }

    @Override
    protected void playTameResistSound(ServerLevel sl) {
        sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                ModSounds.SPIKE_NO.get(), SoundSource.HOSTILE, 1.4F, 1.0F);
    }

    @Override
    public void die(DamageSource cause) {
        super.die(cause);
        if (!this.level().isClientSide() && this.level() instanceof ServerLevel sl) {
            for (int i = 0; i < 4; i++) {
                ItemStack stack = this.getHeldFood(i);
                if (!stack.isEmpty()) {
                    this.spawnAtLocation(sl, stack);
                    this.setHeldFood(i, ItemStack.EMPTY);
                }
            }
        }
    }

    @Override
    public void aiStep() {
        if (this.isSleeping()) {
            if (this.getNavigation().isInProgress()) {
                this.getNavigation().stop();
            }
            this.setDeltaMovement(0, Math.min(0, this.getDeltaMovement().y), 0);
        }
        super.aiStep();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Sleeping", this.isSleeping());
        output.putInt("BoneMealCharges", this.boneMealCharges);
        output.putInt("EatCooldown", this.eatCooldown);
        output.putInt("DaytimeMeatFeedings", this.daytimeMeatFeedings);
        output.putLong("LastDaytimeHuntDay", this.lastDaytimeHuntDay);
        for (int i = 0; i < 4; i++) {
            ItemStack stack = this.getHeldFood(i);
            if (!stack.isEmpty()) {
                output.store("HeldFood" + i, ItemStack.CODEC, stack);
            }
        }
        if (this.homePos != null) {
            output.putBoolean("HasHomePos", true);
            output.putInt("HomePosX", this.homePos.getX());
            output.putInt("HomePosY", this.homePos.getY());
            output.putInt("HomePosZ", this.homePos.getZ());
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setSleeping(input.getBooleanOr("Sleeping", false));
        this.boneMealCharges = input.getIntOr("BoneMealCharges", 0);
        this.eatCooldown = input.getIntOr("EatCooldown", 0);
        this.daytimeMeatFeedings = input.getIntOr("DaytimeMeatFeedings", 0);
        this.lastDaytimeHuntDay = input.getLongOr("LastDaytimeHuntDay", -1L);
        for (int i = 0; i < 4; i++) {
            final int slot = i;
            this.setHeldFood(slot, input.read("HeldFood" + slot, ItemStack.CODEC).orElse(ItemStack.EMPTY));
        }
        if (input.getBooleanOr("HasHomePos", false)) {
            this.homePos = new BlockPos(
                    input.getIntOr("HomePosX", 0),
                    input.getIntOr("HomePosY", 0),
                    input.getIntOr("HomePosZ", 0)
            );
        }
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        if (this.getTarget() != player && this.distanceToSqr(player) > 576.0D) {
            this.bossEvent.removePlayer(player);
        }
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossEvent.removePlayer(player);
    }

    private void updateBossBarVisibility() {
        if (this.level().isClientSide() || !(this.level() instanceof ServerLevel sl)) return;

        if (this.getBeastState() == BeastState.TAMED || !this.isAlive()) {
            if (!this.bossEvent.getPlayers().isEmpty()) {
                this.bossEvent.removeAllPlayers();
            }
            return;
        }

        // 1. Quitar jugadores fuera de rango (40 bloques en combate activo, 24 bloques en visibilidad normal) o sin visión
        List<ServerPlayer> currentAudience = new ArrayList<>(this.bossEvent.getPlayers());
        for (ServerPlayer player : currentAudience) {
            boolean isCombatTarget = this.getTarget() == player;
            double maxDistSq = isCombatTarget ? 1600.0D : 576.0D;
            if (player.level() != this.level() || !player.isAlive() || player.isSpectator()
                    || this.distanceToSqr(player) > maxDistSq
                    || (!isCombatTarget && !this.hasLineOfSight(player))) {
                this.bossEvent.removePlayer(player);
            }
        }

        // 2. Agregar jugadores dentro del rango con línea de visión o en combate activo
        AABB searchBox = this.getBoundingBox().inflate(40.0D);
        List<ServerPlayer> nearbyPlayers = sl.getEntitiesOfClass(
                ServerPlayer.class, searchBox,
                p -> {
                    if (!p.isAlive() || p.isSpectator()) return false;
                    boolean isCombatTarget = this.getTarget() == p;
                    double maxDistSq = isCombatTarget ? 1600.0D : 576.0D;
                    return this.distanceToSqr(p) <= maxDistSq && (isCombatTarget || this.hasLineOfSight(p));
                }
        );

        for (ServerPlayer player : nearbyPlayers) {
            if (!this.bossEvent.getPlayers().contains(player)) {
                this.bossEvent.addPlayer(player);
            }
        }
    }

    private void updateFleeingMobs(ServerLevel sl) {
        if (this.fleeingMobs.isEmpty()) return;

        this.fleeingMobs.entrySet().removeIf(entry -> {
            Entity ent = sl.getEntity(entry.getKey());
            if (ent instanceof Mob fleeingMob && fleeingMob.isAlive()) {
                int remaining = entry.getValue() - 1;
                if (remaining > 0) {
                    entry.setValue(remaining);
                    if (fleeingMob.getNavigation().isDone() || fleeingMob.tickCount % 12 == 0) {
                        fleeingMob.setTarget(null);
                        fleeingMob.setLastHurtByMob(null);
                        Vec3 diff = fleeingMob.position().subtract(this.position());
                        Vec3 fleeDir = new Vec3(diff.x, 0, diff.z).normalize();
                        if (fleeDir.lengthSqr() > 0.001D) {
                            Vec3 dest = fleeingMob.position().add(fleeDir.scale(18.0D));
                            int dx = (int) dest.x;
                            int dz = (int) dest.z;
                            int dy = fleeingMob.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, dx, dz);
                            fleeingMob.getNavigation().moveTo(dx + 0.5D, dy, dz + 0.5D, 1.35D);
                        }
                    }
                    return false;
                }
            }
            return true;
        });
    }

    // ==========================================
    // GECKOLIB IMPLEMENTATION
    // ==========================================

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<SpikeBeastEntity>("controller", 4, this::spikeAnimPredicate));
    }

    private PlayState spikeAnimPredicate(AnimationTest<SpikeBeastEntity> event) {
        if (this.isDeadOrDying()) {
            this.clientWakeSeekDone = false;
            event.setControllerSpeed(1.0F);
            return event.setAndContinue(DEATH_ANIM);
        }
        if (this.isStunned()) {
            this.clientWakeSeekDone = false;
            event.setControllerSpeed(1.0F);
            return event.setAndContinue(STUN_ANIM);
        }
        if (this.isWaking()) {
            // Reproducir fall_sleep en reversa desde 0.75s hasta 0.0s para simular el despertar
            event.setControllerSpeed(-1.0F);
            PlayState state = event.setAndContinue(WAKE_UP_ANIM);
            if (!this.clientWakeSeekDone
                    && WAKE_UP_ANIM.equals(event.controller().getCurrentRawAnimation())
                    && event.controller().getCurrentAnimationPoint() != null) {
                this.clientWakeSeekDone = true;
                event.controller().setAnimationTime(0.75D);
            }
            return state;
        }

        this.clientWakeSeekDone = false;
        event.setControllerSpeed(1.0F);

        if (this.isSleeping()) {
            return event.setAndContinue(FALL_SLEEP_ANIM);
        }

        switch (this.getAttackState()) {
            case COMBO1 -> {
                return event.setAndContinue(ATTACK1_ANIM);
            }
            case CHARGE2 -> {
                return event.setAndContinue(ATTACK2_ANIM);
            }
            case SPECIAL -> {
                return event.setAndContinue(SPECIAL_ANIM);
            }
            case INTIMIDATION -> {
                return event.setAndContinue(INTIMIDACION_ANIM);
            }
            case CHARGE_STUN -> {
                return event.setAndContinue(CHARGE_STUN_ANIM);
            }
            case EAT -> {
                return event.setAndContinue(EAT_ANIM);
            }
            default -> {}
        }

        if (this.isIntimidating()) {
            return event.setAndContinue(INTIMIDACION_ANIM);
        }

        if (event.isMoving()) {
            return event.setAndContinue(WALK_ANIM);
        }
        return event.setAndContinue(IDLE_ANIM);
    }

    // ==========================================
    // IA GOAL DE JEFE
    // ==========================================

    private class SpikeBossAttackGoal extends Goal {
        private @Nullable UUID lastNonPlayerTargetUUID = null;
        private boolean hasRoaredAtCurrentNonPlayerTarget = false;

        public SpikeBossAttackGoal() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (SpikeBeastEntity.this.isStunned()
                    || SpikeBeastEntity.this.isOrderedToSit()
                    || SpikeBeastEntity.this.isSleeping()
                    || SpikeBeastEntity.this.isWaking()
                    || SpikeBeastEntity.this.isVehicle()
                    || SpikeBeastEntity.this.getAttackState() == AttackState.EAT) {
                return false;
            }
            if (SpikeBeastEntity.this.isSeekingCombatBerries()) {
                return true;
            }
            LivingEntity target = SpikeBeastEntity.this.getTarget();
            if (target == null || !target.isAlive()) {
                return false;
            }
            if (SpikeBeastEntity.this.isTame() && SpikeBeastEntity.this.isOwnedBy(target)) {
                return false;
            }
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            if (SpikeBeastEntity.this.isStunned() || SpikeBeastEntity.this.isSleeping() || SpikeBeastEntity.this.isVehicle()) {
                return false;
            }
            if (SpikeBeastEntity.this.isSeekingCombatBerries()) {
                return true;
            }
            if (SpikeBeastEntity.this.getAttackState() == AttackState.EAT) {
                return false;
            }
            if (SpikeBeastEntity.this.getAttackState() != AttackState.NONE) {
                return true;
            }
            LivingEntity target = SpikeBeastEntity.this.getTarget();
            if (target instanceof Animal && !SpikeBeastEntity.this.isTame()) {
                if (!SpikeBeastEntity.this.canHuntOrEatDaytimeMeat()
                        || !SpikeBeastEntity.this.isWithinHomeRadius(target, MAX_DAYTIME_CHASE_DISTANCE_FROM_HOME)) {
                    SpikeBeastEntity.this.setTarget(null);
                    return false;
                }
            }
            return target != null && target.isAlive();
        }

        @Override
        public void stop() {
            if (SpikeBeastEntity.this.getAttackState() != AttackState.NONE
                    && SpikeBeastEntity.this.getAttackState() != AttackState.EAT) {
                SpikeBeastEntity.this.stopActiveAttack();
            }
            SpikeBeastEntity.this.setIntimidating(false);
            SpikeBeastEntity.this.getNavigation().stop();
            this.lastNonPlayerTargetUUID = null;
            this.hasRoaredAtCurrentNonPlayerTarget = false;
        }

        @Override
        public void tick() {
            if (SpikeBeastEntity.this.isSeekingCombatBerries()) {
                SpikeBeastEntity.this.tickCombatBerrySeek();
                return;
            }

            LivingEntity target = SpikeBeastEntity.this.getTarget();
            if (target == null) return;

            SpikeBeastEntity.this.getLookControl().setLookAt(target, 180.0F, 180.0F);

            // Durante la ejecución de cualquier ataque activo, el control físico manual se encarga
            if (SpikeBeastEntity.this.getAttackState() != AttackState.NONE) {
                return;
            }

            double distSq = SpikeBeastEntity.this.distanceToSqr(target);

            // Control de intimidación para objetivos no-jugador (excluye animales de caza):
            // 1. Antes de atacar a una criatura no-jugador (con enfriamiento global de rugido), emite el rugido intimidatorio.
            // 2. Cada 3 ataques contra esa criatura, vuelve a emitir el rugido si no está en enfriamiento.
            if (!(target instanceof Player) && !(target instanceof Animal)) {
                if (this.lastNonPlayerTargetUUID == null || !this.lastNonPlayerTargetUUID.equals(target.getUUID())) {
                    this.lastNonPlayerTargetUUID = target.getUUID();
                    this.hasRoaredAtCurrentNonPlayerTarget = (SpikeBeastEntity.this.nonPlayerRoarCooldown > 0);
                    SpikeBeastEntity.this.resetNonPlayerAttackCount();
                }

                // 1. Si aún no ha rugido contra este enemigo y no está en enfriamiento global:
                if (!this.hasRoaredAtCurrentNonPlayerTarget) {
                    if (distSq <= 49.0D) { // A 7 bloques o menos (en rango de intimidación)
                        this.hasRoaredAtCurrentNonPlayerTarget = true;
                        SpikeBeastEntity.this.nonPlayerRoarCooldown = 200;
                        SpikeBeastEntity.this.startCombatIntimidationRoar(target);
                        return;
                    } else {
                        // Desplazamiento hacia el objetivo sin atacar hasta alcanzar distancia de rugido
                        if (SpikeBeastEntity.this.getNavigation().isDone() || SpikeBeastEntity.this.tickCount % 10 == 0) {
                            double speed = SpikeBeastEntity.this.isEnraged() ? 1.2D : 1.1D;
                            SpikeBeastEntity.this.getNavigation().moveTo(target, speed);
                        }
                        return;
                    }
                }

                // 2. Cada 3 ataques contra esta entidad, emite nuevamente el rugido intimidatorio:
                if (SpikeBeastEntity.this.getNonPlayerAttackCount() >= 3 && distSq <= 49.0D
                        && SpikeBeastEntity.this.attackCooldown <= 0 && SpikeBeastEntity.this.nonPlayerRoarCooldown <= 0) {
                    SpikeBeastEntity.this.resetNonPlayerAttackCount();
                    SpikeBeastEntity.this.nonPlayerRoarCooldown = 200;
                    SpikeBeastEntity.this.startCombatIntimidationRoar(target);
                    return;
                }
            }

            // Caza de animales silvestres: ÚNICAMENTE usar attack1 (combo attack físico de garras) respetando cooldown
            if (target instanceof Animal) {
                if (distSq <= 16.0D && SpikeBeastEntity.this.attackCooldown <= 0) {
                    SpikeBeastEntity.this.startComboAttack(target);
                } else if (SpikeBeastEntity.this.getNavigation().isDone() || SpikeBeastEntity.this.tickCount % 10 == 0) {
                    SpikeBeastEntity.this.getNavigation().moveTo(target, 1.15D);
                }
                return;
            }

            // Decisión táctica de ataques contra jefes / jugadores cuando no hay enfriamiento
            if (SpikeBeastEntity.this.attackCooldown <= 0) {
                // 1. A media distancia (6 a 18 bloques): Gran probabilidad de lanzar EMBESTIDA (attack2)
                if (distSq >= 25.0D && distSq <= 360.0D && SpikeBeastEntity.this.random.nextFloat() < 0.65F) {
                    SpikeBeastEntity.this.startChargeRushAttack(target);
                    return;
                }

                // 2. A distancia media/corta (3 a 12 bloques): Ataque especial de círculos de espinas (special)
                if (distSq >= 9.0D && distSq <= 144.0D && SpikeBeastEntity.this.random.nextFloat() < 0.50F) {
                    SpikeBeastEntity.this.startSpecialAttack(target);
                    return;
                }

                // 3. A corta distancia (hasta 4.5 bloques): Ataque combo (attack1)
                if (distSq <= 20.25D) {
                    SpikeBeastEntity.this.startComboAttack(target);
                    return;
                }
            }

            // Desplazamiento hacia el objetivo
            if (SpikeBeastEntity.this.getNavigation().isDone() || SpikeBeastEntity.this.tickCount % 12 == 0) {
                double speed = SpikeBeastEntity.this.isEnraged() ? 1.15D : 1.0D;
                SpikeBeastEntity.this.getNavigation().moveTo(target, speed);
            }
        }
    }

    // ==========================================
    // METAS DE COMPORTAMIENTO TERRITORIAL Y RUTINA
    // ==========================================

    /**
     * Recolecta y consume botín caído en el suelo (carne, bayas dulces/luminosas o huesos).
     * Spike camina directamente hacia el ítem y al estar a su alcance lo consume de inmediato sin titubeos.
     */
    public class SpikeConsumeLootGoal extends Goal {
        private @Nullable ItemEntity targetLootItem = null;
        private int lootTimer = 0;

        public SpikeConsumeLootGoal() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (SpikeBeastEntity.this.isTame()
                    || SpikeBeastEntity.this.isSleeping()
                    || SpikeBeastEntity.this.isStunned()
                    || SpikeBeastEntity.this.isVehicle()
                    || SpikeBeastEntity.this.isSeekingCombatBerries()
                    || SpikeBeastEntity.this.shouldPrepareToSleep()
                    || SpikeBeastEntity.this.getAttackState() != AttackState.NONE
                    || (SpikeBeastEntity.this.getTarget() != null && SpikeBeastEntity.this.getTarget().isAlive())
                    || SpikeBeastEntity.this.eatCooldown > 0) {
                return false;
            }

            boolean handsFull = SpikeBeastEntity.this.getHeldFoodCount() >= 4;

            // Buscar botín recolectable (carne dentro del cupo/radio, bayas, huesos) con línea de visión directa
            AABB area = SpikeBeastEntity.this.getBoundingBox().inflate(18.0D, 4.0D, 18.0D);
            List<ItemEntity> items = SpikeBeastEntity.this.level().getEntitiesOfClass(
                    ItemEntity.class, area,
                    e -> SpikeBeastEntity.this.canCollectLootEntity(e, handsFull)
            );

            if (items.isEmpty()) return false;
            items.sort((a, b) -> Double.compare(SpikeBeastEntity.this.distanceToSqr(a), SpikeBeastEntity.this.distanceToSqr(b)));
            this.targetLootItem = items.get(0);
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            if (this.lootTimer > 90) return false;
            return this.targetLootItem != null && this.targetLootItem.isAlive()
                    && !this.targetLootItem.getItem().isEmpty()
                    && SpikeBeastEntity.this.hasLineOfSight(this.targetLootItem)
                    && canUse();
        }

        @Override
        public void start() {
            this.lootTimer = 0;
            if (this.targetLootItem != null) {
                SpikeBeastEntity.this.getNavigation().moveTo(this.targetLootItem, 1.25D);
            }
        }

        @Override
        public void tick() {
            if (this.targetLootItem == null || !this.targetLootItem.isAlive() || !SpikeBeastEntity.this.hasLineOfSight(this.targetLootItem)) {
                this.targetLootItem = null;
                return;
            }
            this.lootTimer++;
            if (this.lootTimer > 90) {
                this.targetLootItem = null;
                return;
            }
            SpikeBeastEntity.this.getLookControl().setLookAt(this.targetLootItem, 30.0F, 30.0F);

            double distSq = SpikeBeastEntity.this.distanceToSqr(this.targetLootItem);
            boolean inReach = distSq <= 12.0D || SpikeBeastEntity.this.getBoundingBox().inflate(1.2D).intersects(this.targetLootItem.getBoundingBox());

            if (inReach) {
                // Al alcanzar el ítem, colocarlo en las manos de Spike (hasta 4)
                SpikeBeastEntity.this.getNavigation().stop();
                ItemStack stack = this.targetLootItem.getItem();

                if (isConsumableFoodForSpike(stack)) {
                    ItemStack singleFood = stack.copyWithCount(1);
                    if (SpikeBeastEntity.this.addFoodToHand(singleFood)) {
                        stack.shrink(1);
                        SpikeBeastEntity.this.playSound(SoundEvents.ITEM_PICKUP, 1.0F, 1.0F + SpikeBeastEntity.this.random.nextFloat() * 0.2F);
                        if (SpikeBeastEntity.this.level() instanceof ServerLevel sl) {
                            sl.sendParticles(ParticleTypes.CRIT,
                                    SpikeBeastEntity.this.getX(), SpikeBeastEntity.this.getY() + 0.8D, SpikeBeastEntity.this.getZ(),
                                    4, 0.2D, 0.2D, 0.2D, 0.05D);
                        }
                        if (SpikeBeastEntity.this.getHeldFoodCount() >= 4) {
                            SpikeBeastEntity.this.startEatingAnimation();
                        }
                    }
                } else if (stack.is(Items.BONE) || stack.is(Items.BONE_MEAL)) {
                    int count = stack.getCount();
                    int addedCharges = (stack.is(Items.BONE) ? 3 : 1) * count;
                    SpikeBeastEntity.this.boneMealCharges += addedCharges;
                    if (SpikeBeastEntity.this.level() instanceof ServerLevel sl) {
                        sl.playSound(null, SpikeBeastEntity.this.getX(), SpikeBeastEntity.this.getY(), SpikeBeastEntity.this.getZ(),
                                SoundEvents.BONE_BLOCK_BREAK, SoundSource.NEUTRAL, 1.2F, 1.1F);
                        sl.sendParticles(ParticleTypes.ITEM_SNOWBALL,
                                SpikeBeastEntity.this.getX(), SpikeBeastEntity.this.getY() + 1.0D, SpikeBeastEntity.this.getZ(),
                                10, 0.3D, 0.3D, 0.3D, 0.05D);
                    }
                    stack.setCount(0);
                }

                if (stack.isEmpty()) {
                    this.targetLootItem.discard();
                    this.targetLootItem = null;
                } else {
                    this.targetLootItem.setItem(stack);
                }

                // Si ya no quedan más ítems cercanos, desbloquear selección de objetivos
                if (!SpikeBeastEntity.this.hasLootToEatOrCollect()) {
                    SpikeBeastEntity.this.lootConsumptionLockTicks = 0;
                }
            } else {
                if (SpikeBeastEntity.this.getNavigation().isDone() || SpikeBeastEntity.this.tickCount % 10 == 0) {
                    SpikeBeastEntity.this.getNavigation().moveTo(this.targetLootItem, 1.25D);
                }
            }
        }
    }

    /**
     * Recolecta huesos de esqueletos, los tritura convirtiéndolos en polvo de hueso y
     * los usa para hacer crecer las bayas de su cueva cuando no posean frutos.
     */
    public class SpikeCollectBonesAndFertilizeGoal extends Goal {
        private @Nullable BlockPos targetBush = null;
        private @Nullable ItemEntity targetBoneItem = null;
        private int actionTimer = 0;

        public SpikeCollectBonesAndFertilizeGoal() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (SpikeBeastEntity.this.isTame()
                    || SpikeBeastEntity.this.isSleeping()
                    || SpikeBeastEntity.this.isStunned()
                    || SpikeBeastEntity.this.isVehicle()
                    || SpikeBeastEntity.this.isSeekingCombatBerries()
                    || SpikeBeastEntity.this.shouldPrepareToSleep()
                    || SpikeBeastEntity.this.getAttackState() != AttackState.NONE) {
                return false;
            }
            if (SpikeBeastEntity.this.getTarget() != null && SpikeBeastEntity.this.getTarget().isAlive()) {
                return false;
            }

            // 1. Revisar si hay huesos o polvo de hueso en el suelo cercanos con visión directa
            AABB area = SpikeBeastEntity.this.getBoundingBox().inflate(16.0D, 4.0D, 16.0D);
            List<ItemEntity> items = SpikeBeastEntity.this.level().getEntitiesOfClass(
                    ItemEntity.class, area,
                    e -> e.isAlive() && (e.getItem().is(Items.BONE) || e.getItem().is(Items.BONE_MEAL)) && SpikeBeastEntity.this.hasLineOfSight(e)
            );
            if (!items.isEmpty()) {
                items.sort((a, b) -> Double.compare(SpikeBeastEntity.this.distanceToSqr(a), SpikeBeastEntity.this.distanceToSqr(b)));
                this.targetBoneItem = items.get(0);
                this.targetBush = null;
                return true;
            }

            // 2. Si ya posee cargas de polvo de hueso acumuladas, fertilizar arbustos sin bayas
            if (SpikeBeastEntity.this.boneMealCharges > 0) {
                BlockPos center = SpikeBeastEntity.this.homePos != null ? SpikeBeastEntity.this.homePos : SpikeBeastEntity.this.blockPosition();
                BlockPos bush = SpikeBeastEntity.this.findNearbyBerryBushWithoutBerries(center, 24);
                if (bush != null) {
                    this.targetBush = bush;
                    this.targetBoneItem = null;
                    return true;
                }
            }

            return false;
        }

        @Override
        public boolean canContinueToUse() {
            if (this.actionTimer > 80) return false;
            if (this.targetBoneItem != null && this.targetBoneItem.isAlive() && !this.targetBoneItem.getItem().isEmpty()) {
                return canUse() && SpikeBeastEntity.this.hasLineOfSight(this.targetBoneItem);
            }
            if (this.targetBush != null && SpikeBeastEntity.this.boneMealCharges > 0) {
                return canUse();
            }
            return false;
        }

        @Override
        public void start() {
            this.actionTimer = 0;
            if (this.targetBoneItem != null) {
                SpikeBeastEntity.this.getNavigation().moveTo(this.targetBoneItem, 1.2D);
            } else if (this.targetBush != null) {
                BlockPos navPos = SpikeBeastEntity.this.getGroundFloorBeneath(this.targetBush);
                SpikeBeastEntity.this.getNavigation().moveTo(navPos.getX() + 0.5D, navPos.getY(), navPos.getZ() + 0.5D, 1.2D);
            }
        }

        @Override
        public void tick() {
            this.actionTimer++;
            // Fase A: Recoger huesos y molerlos en polvo de hueso
            if (this.targetBoneItem != null) {
                if (!this.targetBoneItem.isAlive() || !SpikeBeastEntity.this.hasLineOfSight(this.targetBoneItem)) {
                    this.targetBoneItem = null;
                    return;
                }
                SpikeBeastEntity.this.getLookControl().setLookAt(this.targetBoneItem, 30.0F, 30.0F);
                double dSq = SpikeBeastEntity.this.distanceToSqr(this.targetBoneItem);
                boolean inReach = dSq <= 12.0D || SpikeBeastEntity.this.getBoundingBox().inflate(1.2D).intersects(this.targetBoneItem.getBoundingBox());
                if (inReach) {
                    ItemStack stack = this.targetBoneItem.getItem();
                    int count = stack.getCount();
                    int addedCharges = (stack.is(Items.BONE) ? 3 : 1) * count;
                    SpikeBeastEntity.this.boneMealCharges += addedCharges;

                    if (SpikeBeastEntity.this.level() instanceof ServerLevel sl) {
                        sl.playSound(null, SpikeBeastEntity.this.getX(), SpikeBeastEntity.this.getY(), SpikeBeastEntity.this.getZ(),
                                SoundEvents.BONE_BLOCK_BREAK, SoundSource.NEUTRAL, 1.2F, 1.1F);
                        sl.sendParticles(ParticleTypes.ITEM_SNOWBALL,
                                SpikeBeastEntity.this.getX(), SpikeBeastEntity.this.getY() + 1.0D, SpikeBeastEntity.this.getZ(),
                                10, 0.3D, 0.3D, 0.3D, 0.05D);
                    }

                    this.targetBoneItem.discard();
                    this.targetBoneItem = null;
                    this.actionTimer = 0;

                    BlockPos center = SpikeBeastEntity.this.homePos != null ? SpikeBeastEntity.this.homePos : SpikeBeastEntity.this.blockPosition();
                    this.targetBush = SpikeBeastEntity.this.findNearbyBerryBushWithoutBerries(center, 24);
                } else {
                    if (this.actionTimer > 70 || (SpikeBeastEntity.this.getNavigation().isDone() && this.actionTimer > 20)) {
                        this.targetBoneItem = null;
                    } else if (SpikeBeastEntity.this.getNavigation().isDone() || SpikeBeastEntity.this.tickCount % 15 == 0) {
                        SpikeBeastEntity.this.getNavigation().moveTo(this.targetBoneItem, 1.2D);
                    }
                }
                return;
            }

            // Fase B: Fertilizar arbustos sin bayas en la cueva
            if (this.targetBush != null && SpikeBeastEntity.this.boneMealCharges > 0) {
                SpikeBeastEntity.this.getLookControl().setLookAt(
                        this.targetBush.getX() + 0.5D, this.targetBush.getY() + 0.5D, this.targetBush.getZ() + 0.5D, 30.0F, 30.0F);

                double dSq = SpikeBeastEntity.this.distanceToSqr(Vec3.atCenterOf(this.targetBush));
                if (dSq <= SpikeBeastEntity.this.getBlockInteractionRangeSqr()) {
                    if (SpikeBeastEntity.this.hasLineOfSightToBlock(this.targetBush)) {
                        SpikeBeastEntity.this.getNavigation().stop();
                        SpikeBeastEntity.this.fertilizeBush(this.targetBush);
                        SpikeBeastEntity.this.boneMealCharges--;
                        this.actionTimer = 0;

                        BlockPos center = SpikeBeastEntity.this.homePos != null ? SpikeBeastEntity.this.homePos : SpikeBeastEntity.this.blockPosition();
                        this.targetBush = SpikeBeastEntity.this.findNearbyBerryBushWithoutBerries(center, 24);
                    } else {
                        // Obstruido por pared
                        this.targetBush = null;
                    }
                } else {
                    if (this.actionTimer > 70 || (SpikeBeastEntity.this.getNavigation().isDone() && this.actionTimer > 20)) {
                        this.targetBush = null;
                    } else if (SpikeBeastEntity.this.getNavigation().isDone() || SpikeBeastEntity.this.tickCount % 15 == 0) {
                        BlockPos navPos = SpikeBeastEntity.this.getGroundFloorBeneath(this.targetBush);
                        SpikeBeastEntity.this.getNavigation().moveTo(navPos.getX() + 0.5D, navPos.getY(), navPos.getZ() + 0.5D, 1.2D);
                    }
                }
            }
        }
    }

    /**
     * Rutina de patrulla nocturna antes de acostarse (13000 a 18000):
     * Patrulla los alrededores exteriores de su cueva protegiendo el territorio.
     */
    public class SpikeEveningPatrolGoal extends Goal {
        private @Nullable BlockPos patrolTarget = null;
        private int patrolWaitTicks = 0;

        public SpikeEveningPatrolGoal() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (SpikeBeastEntity.this.isTame()
                    || SpikeBeastEntity.this.isSleeping()
                    || SpikeBeastEntity.this.isStunned()
                    || SpikeBeastEntity.this.isVehicle()
                    || SpikeBeastEntity.this.isSeekingCombatBerries()
                    || SpikeBeastEntity.this.getAttackState() != AttackState.NONE
                    || SpikeBeastEntity.this.getTarget() != null
                    || SpikeBeastEntity.this.recentCombatTicks > 0
                    || SpikeBeastEntity.this.boneMealCharges > 0) {
                return false;
            }
            long dayTime = SpikeBeastEntity.this.getDayTimeOfDay();
            return dayTime >= 13000L && dayTime < 18000L; // Anochecer hasta medianoche
        }

        @Override
        public boolean canContinueToUse() {
            return this.patrolTarget != null
                    && !SpikeBeastEntity.this.getNavigation().isDone()
                    && canUse();
        }

        @Override
        public void start() {
            this.patrolWaitTicks = 0;
            this.chooseNextPatrolPoint();
        }

        @Override
        public void tick() {
            if (this.patrolTarget == null || SpikeBeastEntity.this.distanceToSqr(Vec3.atCenterOf(this.patrolTarget)) <= 9.0D) {
                this.patrolWaitTicks++;
                if (this.patrolWaitTicks >= 60) {
                    this.patrolWaitTicks = 0;
                    this.chooseNextPatrolPoint();
                }
            } else if (SpikeBeastEntity.this.getNavigation().isDone() || SpikeBeastEntity.this.tickCount % 25 == 0) {
                SpikeBeastEntity.this.getNavigation().moveTo(
                        this.patrolTarget.getX() + 0.5D,
                        this.patrolTarget.getY(),
                        this.patrolTarget.getZ() + 0.5D,
                        1.05D
                );
            }
        }

        private void chooseNextPatrolPoint() {
            BlockPos anchor = SpikeBeastEntity.this.homePos != null ? SpikeBeastEntity.this.homePos : SpikeBeastEntity.this.blockPosition();
            double angle = SpikeBeastEntity.this.random.nextDouble() * Math.PI * 2.0D;
            double dist = 18.0D + SpikeBeastEntity.this.random.nextDouble() * 22.0D;
            int tx = (int) (anchor.getX() + Math.cos(angle) * dist);
            int tz = (int) (anchor.getZ() + Math.sin(angle) * dist);
            int ty = SpikeBeastEntity.this.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, tx, tz);
            this.patrolTarget = new BlockPos(tx, ty, tz);
            SpikeBeastEntity.this.getNavigation().moveTo(tx + 0.5D, ty, tz + 0.5D, 1.05D);
        }
    }

    /**
     * Comportamiento territorial frente al jugador:
     * Si el jugador está entre 6 y 15 bloques, Spike realiza su animación de intimidación y ruge.
     * Al rugir, el jugador recibe Lentitud y Debilidad por 30s.
     * Cualquier mob hostil o no hostil que escuche la intimidación recibe los efectos y huye despavorido.
     * Si el jugador se acerca a menos de 6 bloques, Spike ataca de inmediato.
     */
    public class SpikeTerritorialStareGoal extends Goal {
        private Player nearestPlayer;
        private int intimidateTick = 0;

        public SpikeTerritorialStareGoal() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (SpikeBeastEntity.this.isTame()
                    || SpikeBeastEntity.this.isSleeping()
                    || SpikeBeastEntity.this.isStunned()
                    || SpikeBeastEntity.this.isVehicle()
                    || SpikeBeastEntity.this.getTarget() != null
                    || SpikeBeastEntity.this.isSeekingCombatBerries()) {
                return false;
            }

            Player player = SpikeBeastEntity.this.level().getNearestPlayer(
                    SpikeBeastEntity.this.getX(), SpikeBeastEntity.this.getY(), SpikeBeastEntity.this.getZ(),
                    15.0D,
                    p -> p instanceof Player pl && !pl.isSpectator() && !pl.isCreative() && pl.isAlive() && SpikeBeastEntity.this.hasLineOfSight(pl)
            );

            if (player != null) {
                double distSq = SpikeBeastEntity.this.distanceToSqr(player);
                if (distSq >= 36.0D && distSq <= 225.0D) { // Entre 6 y 15 bloques
                    this.nearestPlayer = player;
                    return true;
                }
            }
            return false;
        }

        @Override
        public boolean canContinueToUse() {
            if (SpikeBeastEntity.this.isTame()
                    || SpikeBeastEntity.this.isSleeping()
                    || SpikeBeastEntity.this.isStunned()
                    || SpikeBeastEntity.this.getTarget() != null
                    || SpikeBeastEntity.this.isSeekingCombatBerries()) {
                return false;
            }
            if (this.nearestPlayer == null || !this.nearestPlayer.isAlive() || this.nearestPlayer.isCreative() || this.nearestPlayer.isSpectator()) {
                return false;
            }
            if (!SpikeBeastEntity.this.hasLineOfSight(this.nearestPlayer)) {
                return false;
            }
            double distSq = SpikeBeastEntity.this.distanceToSqr(this.nearestPlayer);
            return distSq >= 36.0D && distSq <= 225.0D;
        }

        @Override
        public void start() {
            this.intimidateTick = 0;
            SpikeBeastEntity.this.getNavigation().stop();
            SpikeBeastEntity.this.setIntimidating(true);
        }

        @Override
        public void stop() {
            SpikeBeastEntity.this.setIntimidating(false);
            this.nearestPlayer = null;
            this.intimidateTick = 0;
        }

        @Override
        public void tick() {
            if (this.nearestPlayer == null || !SpikeBeastEntity.this.hasLineOfSight(this.nearestPlayer)) {
                this.nearestPlayer = null;
                return;
            }
            SpikeBeastEntity.this.getLookControl().setLookAt(this.nearestPlayer, 30.0F, 30.0F);
            SpikeBeastEntity.this.faceTargetDirectly(this.nearestPlayer, 12.0F);
            SpikeBeastEntity.this.getNavigation().stop();

            // Si se acerca a menos de 6 bloques, ataque territorial inmediato
            if (SpikeBeastEntity.this.distanceToSqr(this.nearestPlayer) < 36.0D) {
                SpikeBeastEntity.this.setIntimidating(false);
                SpikeBeastEntity.this.setTarget(this.nearestPlayer);
                return;
            }

            this.intimidateTick++;

            // Al abrirse la pose tras el impulso inicial (tick 5 = 0.25s, compensando los 4 ticks de blend), reproducir el rugido (1.99s -> ~tick 45)
            if (this.intimidateTick == 5 && SpikeBeastEntity.this.level() instanceof ServerLevel sl) {
                sl.playSound(null, SpikeBeastEntity.this.getX(), SpikeBeastEntity.this.getY(), SpikeBeastEntity.this.getZ(),
                        ModSounds.SPIKE_INTIMIDATION.get(), SoundSource.HOSTILE, 1.6F, 1.0F);
            }

            // En el tick 8 (~0.40s) se alcanza la apertura del rugido y brota la onda expansiva
            if (this.intimidateTick == 8) {
                this.performIntimidationRoar();
            }

            // Al cumplirse los 45 ticks (0.20s blend + 2.05s anim = 2.25s), concluye sincronizada con el audio
            if (this.intimidateTick == 45) {
                SpikeBeastEntity.this.setIntimidating(false);
            }

            // Tras una pausa de tensión (a los 70 ticks), si el jugador sigue en la zona, vuelve a rugir
            if (this.intimidateTick >= 70) {
                this.intimidateTick = 0;
                SpikeBeastEntity.this.setIntimidating(true);
            }
        }

        private void performIntimidationRoar() {
            if (!(SpikeBeastEntity.this.level() instanceof ServerLevel sl)) return;
            SpikeBeastEntity.this.triggerIntimidationRoar(sl);
        }
    }

    /**
     * Rutina de atardecer: Regresa a su cueva y cosecha unas pocas bayas (2 o 3 bayas).
     */
    public class SpikeEveningReturnGoal extends Goal {
        private int berryEatTimer = 0;
        private @Nullable BlockPos targetBush = null;
        private int bushReachTicks = 0;

        public SpikeEveningReturnGoal() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (SpikeBeastEntity.this.isTame()
                    || SpikeBeastEntity.this.isSleeping()
                    || SpikeBeastEntity.this.isStunned()
                    || SpikeBeastEntity.this.isVehicle()
                    || SpikeBeastEntity.this.homePos == null) {
                return false;
            }
            if (SpikeBeastEntity.this.getTarget() != null && SpikeBeastEntity.this.getTarget().isAlive()) {
                return false;
            }
            long dayTime = SpikeBeastEntity.this.getDayTimeOfDay();
            return dayTime >= 11000L && dayTime < 13000L; // Atardecer
        }

        @Override
        public void start() {
            this.berryEatTimer = 0;
            this.targetBush = null;
            this.bushReachTicks = 0;
            if (SpikeBeastEntity.this.homePos != null) {
                SpikeBeastEntity.this.getNavigation().moveTo(
                        SpikeBeastEntity.this.homePos.getX() + 0.5D,
                        SpikeBeastEntity.this.homePos.getY(),
                        SpikeBeastEntity.this.homePos.getZ() + 0.5D,
                        1.1D
                );
            }
        }

        @Override
        public void tick() {
            if (SpikeBeastEntity.this.homePos == null) return;
            double distSq = SpikeBeastEntity.this.distanceToSqr(Vec3.atCenterOf(SpikeBeastEntity.this.homePos));

            if (distSq > 25.0D) {
                if (SpikeBeastEntity.this.getNavigation().isDone() || SpikeBeastEntity.this.tickCount % 20 == 0) {
                    SpikeBeastEntity.this.getNavigation().moveTo(
                            SpikeBeastEntity.this.homePos.getX() + 0.5D,
                            SpikeBeastEntity.this.homePos.getY(),
                            SpikeBeastEntity.this.homePos.getZ() + 0.5D,
                            1.1D
                    );
                }
            } else {
                // En la cueva al atardecer: buscar arbustos con frutos y cosechar 2 o 3 bayas
                long currentDay = SpikeBeastEntity.this.getCurrentDayNumber();
                if (SpikeBeastEntity.this.lastEveningBerryDay != currentDay) {
                    if (this.targetBush == null || !SpikeBeastEntity.this.hasBerries(this.targetBush)) {
                        this.targetBush = SpikeBeastEntity.this.findNearbyBerryBush(SpikeBeastEntity.this.homePos, 20);
                        this.bushReachTicks = 0;
                    }

                    if (this.targetBush != null) {
                        this.bushReachTicks++;
                        double dSq = SpikeBeastEntity.this.distanceToSqr(Vec3.atCenterOf(this.targetBush));
                        if (dSq <= SpikeBeastEntity.this.getBlockInteractionRangeSqr()) {
                            SpikeBeastEntity.this.getNavigation().stop();
                            SpikeBeastEntity.this.getLookControl().setLookAt(
                                    this.targetBush.getX() + 0.5D, this.targetBush.getY() + 0.5D, this.targetBush.getZ() + 0.5D, 30.0F, 30.0F);
                            if (SpikeBeastEntity.this.harvestBerryBush(this.targetBush)) {
                                SpikeBeastEntity.this.eveningBerriesEaten++;
                                this.targetBush = null;
                                this.bushReachTicks = 0;
                            } else {
                                // Obstruido por pared o sin línea de visión directa
                                this.targetBush = null;
                                this.bushReachTicks = 0;
                            }
                        } else {
                            // Timeout de 70 ticks o navegación terminada sin estar en rango: no quedarse mirando fijamente
                            if (this.bushReachTicks > 70 || (SpikeBeastEntity.this.getNavigation().isDone() && this.bushReachTicks > 20)) {
                                this.targetBush = null;
                                this.bushReachTicks = 0;
                            } else if (SpikeBeastEntity.this.getNavigation().isDone() || SpikeBeastEntity.this.tickCount % 15 == 0) {
                                BlockPos navPos = SpikeBeastEntity.this.getGroundFloorBeneath(this.targetBush);
                                SpikeBeastEntity.this.getNavigation().moveTo(
                                        navPos.getX() + 0.5D,
                                        navPos.getY(),
                                        navPos.getZ() + 0.5D,
                                        1.1D
                                );
                            }
                        }
                    } else {
                        // Si no hay arbustos maduros alcanzables en la cueva, come de sus reservas internas cada 35 ticks
                        this.berryEatTimer++;
                        if (this.berryEatTimer % 35 == 0 && SpikeBeastEntity.this.eveningBerriesEaten < 3) {
                            SpikeBeastEntity.this.eatBerryAndHeal();
                            SpikeBeastEntity.this.eveningBerriesEaten++;
                        }
                    }

                    if (SpikeBeastEntity.this.eveningBerriesEaten >= 3) {
                        SpikeBeastEntity.this.lastEveningBerryDay = currentDay;
                        SpikeBeastEntity.this.eveningBerriesEaten = 0;
                        this.targetBush = null;
                        this.bushReachTicks = 0;
                        if (SpikeBeastEntity.this.getHeldFoodCount() > 0) {
                            SpikeBeastEntity.this.startEatingAnimation();
                        }
                    }
                }
            }
        }
    }

    /**
     * Rutina nocturna: Dormir dentro de su cueva en su punto de referencia.
     */
    public class SpikeSleepInCaveGoal extends Goal {
        private int closeStuckTicks = 0;
        private double lastCloseDistSq = Double.MAX_VALUE;

        public SpikeSleepInCaveGoal() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (!SpikeBeastEntity.this.shouldPrepareToSleep()
                    || SpikeBeastEntity.this.getAttackState() != AttackState.NONE) {
                return false;
            }
            if (SpikeBeastEntity.this.homePos == null) {
                return SpikeBeastEntity.this.resolveCenteredMossBed() != null;
            }
            return true;
        }

        @Override
        public void start() {
            this.closeStuckTicks = 0;
            this.lastCloseDistSq = Double.MAX_VALUE;
            BlockPos bed = SpikeBeastEntity.this.resolveCenteredMossBed();
            if (!SpikeBeastEntity.this.isSleeping() && bed != null) {
                if (SpikeBeastEntity.this.isAtSleepSpotCenter(bed, 0.65D)) {
                    SpikeBeastEntity.this.beginSleepingAtBed(bed, true);
                } else {
                    SpikeBeastEntity.this.getNavigation().moveTo(
                            bed.getX() + 0.5D,
                            bed.getY(),
                            bed.getZ() + 0.5D,
                            0,
                            1.15D
                    );
                }
            }
        }

        @Override
        public void tick() {
            BlockPos bed = SpikeBeastEntity.this.homePos;
            if (bed == null) {
                bed = SpikeBeastEntity.this.resolveCenteredMossBed();
                if (bed == null) return;
            }
            if (SpikeBeastEntity.this.isSleeping()) {
                SpikeBeastEntity.this.getNavigation().stop();
                return;
            }

            double targetX = bed.getX() + 0.5D;
            double targetY = bed.getY();
            double targetZ = bed.getZ() + 0.5D;
            double dx = targetX - SpikeBeastEntity.this.getX();
            double dz = targetZ - SpikeBeastEntity.this.getZ();
            double horizDistSq = dx * dx + dz * dz;
            double dy = Math.abs(SpikeBeastEntity.this.getY() - targetY);

            // 1. Posicionado en el centro de la alfombra de musgo
            if (horizDistSq <= 0.4225D && dy <= 1.6D) {
                SpikeBeastEntity.this.beginSleepingAtBed(bed, true);
                return;
            }

            // 2. Salvaguarda si queda bloqueada junto a la cama tras intentar acercarse durante ~2.5s
            if (horizDistSq <= 5.29D && dy <= 1.8D) {
                if (horizDistSq < this.lastCloseDistSq - 0.01D) {
                    this.lastCloseDistSq = horizDistSq;
                    this.closeStuckTicks = 0;
                } else {
                    this.closeStuckTicks++;
                }
                if (this.closeStuckTicks >= 50) {
                    SpikeBeastEntity.this.beginSleepingAtBed(bed, false);
                    return;
                }
            } else {
                this.closeStuckTicks = 0;
                this.lastCloseDistSq = horizDistSq;
            }

            // 3. Aproximación fina directa en los últimos 2.5 bloques cuando el pathfinder ya se detuvo o hay línea directa
            if (horizDistSq <= 6.25D && dy <= 1.8D
                    && (SpikeBeastEntity.this.getNavigation().isDone() || SpikeBeastEntity.this.hasLineOfSightToBlock(bed))) {
                SpikeBeastEntity.this.getNavigation().stop();
                SpikeBeastEntity.this.getMoveControl().setWantedPosition(targetX, targetY, targetZ, 1.05D);
            } else if (SpikeBeastEntity.this.getNavigation().isDone() || SpikeBeastEntity.this.tickCount % 20 == 0) {
                SpikeBeastEntity.this.getNavigation().moveTo(targetX, targetY, targetZ, 0, 1.15D);
            }
        }
    }

    /**
     * Rutina matutina / de día: Deambular cerca de su cueva buscando animales hasta completar 3 alimentaciones,
     * o regresar a los alrededores de la cueva si ya completó su cupo o se alejó demasiado.
     */
    public class SpikeDaytimeHuntAndRoamGoal extends Goal {
        private @Nullable BlockPos wanderTarget = null;
        private boolean returningToCave = false;

        public SpikeDaytimeHuntAndRoamGoal() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (SpikeBeastEntity.this.isTame()
                    || SpikeBeastEntity.this.isSleeping()
                    || SpikeBeastEntity.this.isStunned()
                    || SpikeBeastEntity.this.isVehicle()
                    || SpikeBeastEntity.this.isSeekingCombatBerries()
                    || SpikeBeastEntity.this.getAttackState() != AttackState.NONE
                    || SpikeBeastEntity.this.getTarget() != null) {
                return false;
            }
            if (!SpikeBeastEntity.this.isDaytimeHuntSchedule()) {
                return false;
            }
            if (SpikeBeastEntity.this.canHuntOrEatDaytimeMeat()) {
                return true;
            }
            // Si ya completó sus 3 alimentaciones del día, solo actúa para volver cerca de su cueva si quedó lejos
            return SpikeBeastEntity.this.homePos != null
                    && !SpikeBeastEntity.this.isWithinHomeRadius(SpikeBeastEntity.this.blockPosition(), CAVE_ROAM_RETURN_RADIUS);
        }

        @Override
        public boolean canContinueToUse() {
            if (!SpikeBeastEntity.this.isDaytimeHuntSchedule()
                    || SpikeBeastEntity.this.isTame()
                    || SpikeBeastEntity.this.isSleeping()
                    || SpikeBeastEntity.this.isStunned()
                    || SpikeBeastEntity.this.isVehicle()
                    || SpikeBeastEntity.this.isSeekingCombatBerries()
                    || SpikeBeastEntity.this.getAttackState() != AttackState.NONE
                    || SpikeBeastEntity.this.getTarget() != null) {
                return false;
            }
            if (this.returningToCave) {
                return SpikeBeastEntity.this.homePos != null
                        && !SpikeBeastEntity.this.isWithinHomeRadius(SpikeBeastEntity.this.blockPosition(), CAVE_ROAM_RETURN_RADIUS);
            }
            return this.wanderTarget != null && !SpikeBeastEntity.this.getNavigation().isDone()
                    && SpikeBeastEntity.this.canHuntOrEatDaytimeMeat();
        }

        @Override
        public void start() {
            BlockPos anchor = SpikeBeastEntity.this.homePos != null ? SpikeBeastEntity.this.homePos : SpikeBeastEntity.this.blockPosition();
            boolean quotaCompleted = !SpikeBeastEntity.this.canHuntOrEatDaytimeMeat();
            boolean tooFarFromCave = SpikeBeastEntity.this.homePos != null
                    && !SpikeBeastEntity.this.isWithinHomeRadius(SpikeBeastEntity.this.blockPosition(), MAX_HUNT_DISTANCE_FROM_HOME);

            if (SpikeBeastEntity.this.homePos != null && (quotaCompleted || tooFarFromCave)) {
                this.returningToCave = true;
                this.wanderTarget = anchor;
                SpikeBeastEntity.this.getNavigation().moveTo(anchor.getX() + 0.5D, anchor.getY(), anchor.getZ() + 0.5D, 1.05D);
                return;
            }

            this.returningToCave = false;
            double angle = SpikeBeastEntity.this.random.nextDouble() * Math.PI * 2.0D;
            double dist = 12.0D + SpikeBeastEntity.this.random.nextDouble() * 18.0D;
            int tx = (int) (anchor.getX() + Math.cos(angle) * dist);
            int tz = (int) (anchor.getZ() + Math.sin(angle) * dist);
            int ty = SpikeBeastEntity.this.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, tx, tz);

            this.wanderTarget = new BlockPos(tx, ty, tz);
            SpikeBeastEntity.this.getNavigation().moveTo(tx + 0.5D, ty, tz + 0.5D, 0.95D);
        }

        @Override
        public void tick() {
            if (this.returningToCave && SpikeBeastEntity.this.homePos != null) {
                if (SpikeBeastEntity.this.getNavigation().isDone() || SpikeBeastEntity.this.tickCount % 20 == 0) {
                    SpikeBeastEntity.this.getNavigation().moveTo(
                            SpikeBeastEntity.this.homePos.getX() + 0.5D,
                            SpikeBeastEntity.this.homePos.getY(),
                            SpikeBeastEntity.this.homePos.getZ() + 0.5D,
                            1.05D
                    );
                }
            }
        }
    }
}
