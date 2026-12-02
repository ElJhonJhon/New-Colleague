package com.newcolleague.mod.entity.boss;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.util.GeckoLibUtil;
import com.newcolleague.mod.entity.AbstractTribalEntity;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * Entidad de espina terrenal invocada por Spike durante su ataque especial.
 * Emerge violentamente del suelo en ondas expansivas, permanece erguida en el terreno
 * como zona de espinas infligiendo daño constante a intrusos, y al expirar se retrae
 * hacia el subsuelo repitiendo su animación en reversa antes de desvanecerse.
 */
public class SpecialAttackSpikeEntity extends Entity implements TraceableEntity, GeoEntity {

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private static final RawAnimation SALIR_ANIM = RawAnimation.begin().thenPlayAndHold("salir");
    private static final RawAnimation DESAPARECER_ANIM = RawAnimation.begin().thenPlayAndHold("desaparecer");

    private static final EntityDataAccessor<Boolean> DATA_RETRACTING =
            SynchedEntityData.defineId(SpecialAttackSpikeEntity.class, EntityDataSerializers.BOOLEAN);

    private static final int INITIAL_DAMAGE_TICK = 4;
    private static final int MAX_UPTIME_TICKS = 140; // 7 segundos activa en el terreno como trampa
    private static final int RETRACT_TICKS = 6; // Duración de la animación en reversa (0.25s)

    private @Nullable LivingEntity owner;
    private @Nullable UUID ownerUUID;
    private int lifeTicks = 0;
    private boolean dealtInitialDamage = false;
    private int retractTicks = 0;

    public SpecialAttackSpikeEntity(EntityType<? extends SpecialAttackSpikeEntity> entityType, Level level) {
        super(entityType, level);
        this.noPhysics = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_RETRACTING, false);
    }

    public boolean isRetracting() {
        return this.entityData.get(DATA_RETRACTING);
    }

    public void setRetracting(boolean retracting) {
        this.entityData.set(DATA_RETRACTING, retracting);
    }

    public void setOwner(@Nullable LivingEntity owner) {
        this.owner = owner;
        this.ownerUUID = owner == null ? null : owner.getUUID();
    }

    @Override
    public @Nullable LivingEntity getOwner() {
        if (this.owner == null && this.ownerUUID != null && this.level() instanceof ServerLevel sl) {
            Entity found = sl.getEntity(this.ownerUUID);
            if (found instanceof LivingEntity living) {
                this.owner = living;
            }
        }
        return this.owner;
    }

    @Override
    public void tick() {
        super.tick();

        this.lifeTicks++;

        if (this.level() instanceof ServerLevel sl) {
            // 1. Sonido y partículas en el tick inicial de emergencia telúrica
            if (this.lifeTicks == 1) {
                sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                        SoundEvents.EVOKER_FANGS_ATTACK, SoundSource.HOSTILE, 1.2F, 0.85F);

                BlockState below = sl.getBlockState(this.blockPosition().below());
                if (below.isAir()) {
                    below = Blocks.STONE.defaultBlockState();
                }
                sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, below),
                        this.getX(), this.getY() + 0.1D, this.getZ(), 14, 0.35D, 0.1D, 0.35D, 0.15D);
            }

            // 2. En el ápice de la animación "salir" (tick 4, ~0.2s): inflige daño inicial contundente y empuje
            if (this.lifeTicks == INITIAL_DAMAGE_TICK && !this.dealtInitialDamage) {
                this.dealtInitialDamage = true;
                this.dealInitialSpikeDamage(sl);
            }

            // 3. Permanencia activa en el terreno: cada 4 ticks comprueba contacto de intrusos (optimizado y acorde a i-frames)
            if (this.lifeTicks > INITIAL_DAMAGE_TICK && !this.isRetracting()
                    && (this.lifeTicks - INITIAL_DAMAGE_TICK) % 4 == 0) {
                this.dealContinuousHazardDamage(sl);
            }

            // 4. Al expirar su tiempo erguida en el terreno, inicia la animación de salida en reversa
            if (this.lifeTicks >= MAX_UPTIME_TICKS && !this.isRetracting()) {
                this.setRetracting(true);
                this.retractTicks = 0;

                sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                        SoundEvents.ROOTED_DIRT_BREAK, SoundSource.HOSTILE, 0.9F, 1.2F);

                BlockState below = sl.getBlockState(this.blockPosition().below());
                if (below.isAir()) {
                    below = Blocks.STONE.defaultBlockState();
                }
                sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, below),
                        this.getX(), this.getY() + 0.1D, this.getZ(), 8, 0.25D, 0.1D, 0.25D, 0.1D);
            }

            // 5. Conteo de la animación de reversa y eliminación al completar la retracción subterránea
            if (this.isRetracting()) {
                this.retractTicks++;
                if (this.retractTicks >= RETRACT_TICKS) {
                    this.discard();
                }
            }
        }
    }

    @Override
    public boolean hurtServer(ServerLevel serverLevel, DamageSource damageSource, float amount) {
        return false;
    }

    private boolean isValidSpikeVictim(LivingEntity target, @Nullable LivingEntity bossOwner) {
        if (!target.isAlive() || target.isInvulnerable()) {
            return false;
        }
        // Spike nunca se hace daño a sí mismo ni a otros Spikes
        if (target == bossOwner || target instanceof SpikeBeastEntity) {
            return false;
        }
        if (bossOwner instanceof TamableAnimal tamable && tamable.isTame()) {
            if (tamable.isOwnedBy(target) || tamable.isAlliedTo(target)) {
                return false;
            }
            if (target instanceof TamableAnimal otherPet && otherPet.isTame() && otherPet.getOwner() == tamable.getOwner()) {
                return false;
            }
            if (target instanceof AbstractTribalEntity kobold && tamable.getOwnerReference() != null
                    && kobold.getOwnerUUID() != null && tamable.getOwnerReference().getUUID().equals(kobold.getOwnerUUID())) {
                return false;
            }
        }
        return true;
    }

    /**
     * Daño y elevación violenta inicial cuando la espina brota desde abajo.
     */
    private void dealInitialSpikeDamage(ServerLevel sl) {
        AABB hitBox = new AABB(this.getX() - 1.1D, this.getY(), this.getZ() - 1.1D,
                this.getX() + 1.1D, this.getY() + 2.0D, this.getZ() + 1.1D);

        LivingEntity bossOwner = this.getOwner();

        List<LivingEntity> targets = sl.getEntitiesOfClass(LivingEntity.class, hitBox,
                target -> this.isValidSpikeVictim(target, bossOwner));

        DamageSource source = bossOwner != null
                ? this.damageSources().mobAttack(bossOwner)
                : this.damageSources().generic();

        for (LivingEntity victim : targets) {
            boolean hurt = victim.hurtServer(sl, source, 13.0F);
            if (!hurt) {
                continue;
            }

            // Impulso hacia arriba al ser ensartado por la espina emergente
            victim.setDeltaMovement(victim.getDeltaMovement().add(0, 0.45D, 0));
            victim.syncVelocity = true;

            sl.sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getY() + 0.8D, victim.getZ(),
                    10, 0.3D, 0.3D, 0.3D, 0.1D);
        }
    }

    /**
     * Daño constante de contacto mientras las espinas permanecen erguidas en el terreno.
     * Si el jugador u otra criatura se acerca a ellas, recibe daño continuo y fricción punzante.
     */
    private void dealContinuousHazardDamage(ServerLevel sl) {
        AABB hazardBox = this.getBoundingBox().inflate(0.35D, 0.2D, 0.35D);
        LivingEntity bossOwner = this.getOwner();

        List<LivingEntity> targets = sl.getEntitiesOfClass(LivingEntity.class, hazardBox,
                target -> this.isValidSpikeVictim(target, bossOwner));

        DamageSource source = bossOwner != null
                ? this.damageSources().mobAttack(bossOwner)
                : this.damageSources().generic();

        for (LivingEntity victim : targets) {
            boolean hurt = victim.hurtServer(sl, source, 3.5F);
            if (hurt) {
                sl.playSound(null, victim.getX(), victim.getY(), victim.getZ(),
                        SoundEvents.THORNS_HIT, SoundSource.HOSTILE, 0.75F, 1.2F);
                sl.sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getY() + 0.6D, victim.getZ(),
                        4, 0.2D, 0.2D, 0.2D, 0.05D);
                // Fricción física al recibir impacto de espinas erguidas
                victim.setDeltaMovement(victim.getDeltaMovement().multiply(0.85D, 1.0D, 0.85D));
                victim.syncVelocity = true;
            }
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.lifeTicks = input.getIntOr("LifeTicks", 0);
        this.dealtInitialDamage = input.getBooleanOr("DealtInitialDamage", false);
        this.retractTicks = input.getIntOr("RetractTicks", 0);
        this.setRetracting(input.getBooleanOr("Retracting", false));
        input.getString("Owner").ifPresent(str -> {
            try {
                this.ownerUUID = UUID.fromString(str);
            } catch (Exception ignored) {
            }
        });
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putInt("LifeTicks", this.lifeTicks);
        output.putBoolean("DealtInitialDamage", this.dealtInitialDamage);
        output.putInt("RetractTicks", this.retractTicks);
        output.putBoolean("Retracting", this.isRetracting());
        if (this.ownerUUID != null) {
            output.putString("Owner", this.ownerUUID.toString());
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<SpecialAttackSpikeEntity>("controller", 0, event -> {
            if (this.isRetracting()) {
                return event.setAndContinue(DESAPARECER_ANIM);
            }
            return event.setAndContinue(SALIR_ANIM);
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }
}
