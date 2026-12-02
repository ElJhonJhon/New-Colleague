package com.newcolleague.mod.entity.boss;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.animation.object.PlayState;
import com.geckolib.animation.state.AnimationTest;
import com.geckolib.util.GeckoLibUtil;
import com.newcolleague.mod.entity.AbstractTribalEntity;
import com.newcolleague.mod.entity.ModItems;
import com.newcolleague.mod.item.BaculoItem;
import com.newcolleague.mod.item.BaculoTier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * Base colosal para jefes tipo bestia.
 * Incluye barra de jefe, estado de aturdimiento al ser derrotado,
 * mecanica de domesticacion con el Baculo segun su nivel y estado de furia.
 */
public abstract class AbstractBossBeastEntity extends TamableAnimal implements GeoEntity {

    public enum BeastState {
        COMBAT(0, "En Combate"),
        STUNNED(1, "Aturdido"),
        ENRAGED(2, "Enfurecido"),
        TAMED(3, "Domesticado");

        private final int id;
        private final String displayName;

        BeastState(int id, String displayName) {
            this.id = id;
            this.displayName = displayName;
        }

        public int getId() {
            return this.id;
        }

        public String getDisplayName() {
            return this.displayName;
        }

        public static BeastState byId(int id) {
            for (BeastState state : values()) {
                if (state.id == id) return state;
            }
            return COMBAT;
        }
    }

    private static final EntityDataAccessor<Integer> DATA_BEAST_STATE =
            SynchedEntityData.defineId(AbstractBossBeastEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_STUN_TICKS =
            SynchedEntityData.defineId(AbstractBossBeastEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_KNOCKOUT_COUNT =
            SynchedEntityData.defineId(AbstractBossBeastEntity.class, EntityDataSerializers.INT);

    protected final ServerBossEvent bossEvent;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    // Animaciones base estándar para bestias
    protected static final RawAnimation IDLE_ANIM = RawAnimation.begin().thenLoop("idle");
    protected static final RawAnimation WALK_ANIM = RawAnimation.begin().thenLoop("walk");
    protected static final RawAnimation ATTACK_ANIM = RawAnimation.begin().thenPlay("attack");
    protected static final RawAnimation STUN_ANIM = RawAnimation.begin().thenLoop("stun");

    public AbstractBossBeastEntity(EntityType<? extends TamableAnimal> entityType, Level level) {
        super(entityType, level);
        this.bossEvent = (ServerBossEvent) new ServerBossEvent(
                UUID.randomUUID(),
                this.getDisplayName(),
                BossEvent.BossBarColor.RED,
                BossEvent.BossBarOverlay.PROGRESS
        ).setDarkenScreen(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_BEAST_STATE, BeastState.COMBAT.getId());
        builder.define(DATA_STUN_TICKS, 0);
        builder.define(DATA_KNOCKOUT_COUNT, 0);
    }

    public BeastState getBeastState() {
        return BeastState.byId(this.entityData.get(DATA_BEAST_STATE));
    }

    public void setBeastState(BeastState state) {
        this.entityData.set(DATA_BEAST_STATE, state.getId());
        this.updateBossBarState();
    }

    public int getStunTicks() {
        return this.entityData.get(DATA_STUN_TICKS);
    }

    public void setStunTicks(int ticks) {
        this.entityData.set(DATA_STUN_TICKS, Math.max(0, ticks));
    }

    public int getKnockoutCount() {
        return this.entityData.get(DATA_KNOCKOUT_COUNT);
    }

    public void setKnockoutCount(int count) {
        this.entityData.set(DATA_KNOCKOUT_COUNT, Math.max(0, count));
    }

    public boolean isStunned() {
        return this.getBeastState() == BeastState.STUNNED;
    }

    public boolean isEnraged() {
        return this.getBeastState() == BeastState.ENRAGED;
    }

    @Override
    public boolean isTame() {
        return this.getBeastState() == BeastState.TAMED || super.isTame();
    }

    @Override
    protected boolean considersEntityAsAlly(Entity other) {
        if (this.isTame()) {
            EntityReference<LivingEntity> ownerRef = this.getOwnerReference();
            if (other instanceof AbstractTribalEntity kobold && ownerRef != null && kobold.getOwnerUUID() != null) {
                if (ownerRef.getUUID().equals(kobold.getOwnerUUID())) {
                    return true;
                }
            }
        }
        return super.considersEntityAsAlly(other);
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return false;
    }

    /**
     * Probabilidad de domesticación según el nivel del Báculo (1 a 7).
     */
    public float getTameChanceForStaffLevel(int staffLevel) {
        return switch (staffLevel) {
            case 1 -> 0.05F; // Adoquín: 5%
            case 2 -> 0.05F; // Pizarra Profunda: 5%
            case 3 -> 0.08F; // Cobre: 8%
            case 4 -> 0.10F; // Hierro: 10%
            case 5 -> 0.60F; // Oro: 60%
            case 6 -> 0.80F; // Diamante: 80%
            case 7 -> 1.00F; // Netherita: 100%
            default -> staffLevel > 7 ? 1.00F : 0.05F;
        };
    }

    @Override
    public boolean hurtServer(ServerLevel serverLevel, DamageSource source, float amount) {
        return super.hurtServer(serverLevel, source, amount);
    }

    @Override
    protected void actuallyHurt(ServerLevel serverLevel, DamageSource source, float amount) {
        float preHealth = this.getHealth();
        BeastState preState = this.getBeastState();

        super.actuallyHurt(serverLevel, source, amount);

        // Si el daño no ignora invulnerabilidad (/kill, vacío), gestionar aturdimiento y penalización por golpes en STUN
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }

        // 1. Interceptar golpe letal tras reducciones de armadura/magia para pasar a estado ATURDIDO (hasta 2 intentos)
        if (!this.isTame() && preState != BeastState.STUNNED && this.getHealth() <= 0.0F) {
            int currentKo = this.getKnockoutCount();
            if (currentKo < 2) {
                this.setKnockoutCount(currentKo + 1);
                this.enterStunnedState();
            }
            return;
        }

        // 2. Mientras está ATURDIDO sigue siendo vulnerable, pero cada golpe real reduce mucho su tiempo restante de stun
        float actualDamage = Math.max(0.0F, preHealth - this.getHealth());
        if (preState == BeastState.STUNNED && this.getHealth() > 0.0F && actualDamage > 0.1F) {
            int penaltyTicks = Math.max(160, (int) (actualDamage * 22.0F));
            int newTicks = Math.max(0, this.getStunTicks() - penaltyTicks);
            this.setStunTicks(newTicks);
            this.updateBossBarProgress();

            if (source.getEntity() instanceof Player player) {
                this.sendOverlayMessage(player, Component.literal("⚠ ¡Golpear a la bestia aturdida acelera su recuperación!")
                        .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
            }

            if (newTicks <= 0) {
                if (this.getKnockoutCount() >= 2) {
                    this.failAndDie();
                } else {
                    this.enterEnragedState();
                }
            }
        }
    }

    /**
     * Entra en estado de aturdimiento tras ser derrotado en combate.
     */
    protected void enterStunnedState() {
        this.setBeastState(BeastState.STUNNED);
        this.setStunTicks(1200); // 60 segundos de aturdimiento
        // Mayor reserva de vida durante el aturdimiento para evitar muertes accidentales rápidas sin volverla inmune
        this.setHealth(Math.max(80.0F, this.getMaxHealth() * 0.35F));
        this.setTarget(null);
        this.getNavigation().stop();
        this.setXRot(0.0F);
        this.yHeadRot = this.yBodyRot;

        if (this.level() instanceof ServerLevel sl) {
            this.playStunnedSound(sl);
            sl.sendParticles(ParticleTypes.CRIT, this.getX(), this.getY() + 1.5D, this.getZ(),
                    40, 0.8D, 0.5D, 0.8D, 0.2D);

            int ko = this.getKnockoutCount();
            Component alert;
            if (ko == 1) {
                alert = Component.literal("⚔ ¡")
                        .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                        .append(this.getDisplayName().copy().withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD))
                        .append(Component.literal(" colapsó aturdido! (1/2) - ¡Usa tu Báculo de Mando!")
                                .withStyle(ChatFormatting.GOLD));
            } else {
                alert = Component.literal("⚠ ¡")
                        .withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
                        .append(this.getDisplayName().copy().withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD))
                        .append(Component.literal(" colapsó aturdido! (¡ÚLTIMA OPORTUNIDAD 2/2! - Somételo o morirá)")
                                .withStyle(ChatFormatting.RED));
            }

            this.broadcastOverlayMessage(sl, 2500.0D, alert);
        }
    }

    /**
     * Se recupera del aturdimiento y entra en estado enfurecido si no fue domesticado a tiempo (tras el 1er noqueo).
     */
    protected void enterEnragedState() {
        this.setBeastState(BeastState.ENRAGED);
        this.setHealth(this.getMaxHealth() * 0.4F);

        if (this.level() instanceof ServerLevel sl) {
            this.playEnragedSound(sl);
            sl.sendParticles(ParticleTypes.ANGRY_VILLAGER, this.getX(), this.getY() + 2.0D, this.getZ(),
                    25, 1.0D, 0.5D, 1.0D, 0.1D);

            Component alert = Component.literal("☠ ¡")
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
                    .append(this.getDisplayName().copy().withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD))
                    .append(Component.literal(" se recuperó y entra en un frenesí de furia!")
                            .withStyle(ChatFormatting.RED));

            this.broadcastOverlayMessage(sl, 2500.0D, alert);
        }
    }

    protected void playStunnedSound(ServerLevel sl) {
        sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.RAVAGER_STUNNED, SoundSource.HOSTILE, 1.5F, 0.8F);
    }

    protected void playEnragedSound(ServerLevel sl) {
        sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 2.0F, 0.7F);
    }

    protected void playFailDeathSound(ServerLevel sl) {
        sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.RAVAGER_DEATH, SoundSource.HOSTILE, 2.0F, 0.7F);
    }

    protected void playTameResistSound(ServerLevel sl) {
        sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 1.0F, 1.2F);
    }

    /**
     * Falla definitiva tras expirar la segunda oportunidad de noqueo: la bestia muere.
     */
    protected void failAndDie() {
        if (this.isDeadOrDying()) return;
        if (this.level() instanceof ServerLevel sl) {
            this.playFailDeathSound(sl);
            sl.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 1.5D, this.getZ(),
                    45, 1.0D, 0.8D, 1.0D, 0.1D);

            Component deathMsg = Component.literal("☠ ¡")
                    .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)
                    .append(this.getDisplayName().copy().withStyle(ChatFormatting.RED, ChatFormatting.BOLD))
                    .append(Component.literal(" sucumbió definitivamente tras agotarse su segunda oportunidad!")
                            .withStyle(ChatFormatting.DARK_RED));

            this.broadcastOverlayMessage(sl, 2500.0D, deathMsg);
        }
        this.bossEvent.setVisible(false);
        this.setHealth(0.0F);
        this.die(this.damageSources().generic());
    }

    /**
     * Envía un aviso flotante (en la barra de acción / encima del inventario)
     * para no entorpecer la vista del jugador ni llenar el chat.
     */
    protected void sendOverlayMessage(Player player, Component message) {
        if (player instanceof ServerPlayer sp) {
            sp.sendSystemMessage(message, true);
        } else {
            player.sendSystemMessage(message);
        }
    }

    /**
     * Envía un aviso flotante en la barra de acción a todos los jugadores cercanos a la bestia.
     */
    protected void broadcastOverlayMessage(ServerLevel sl, double radiusSq, Component message) {
        for (ServerPlayer player : sl.getPlayers(p -> p.distanceToSqr(this) <= radiusSq)) {
            player.sendSystemMessage(message, true);
        }
    }

    @Override
    public void tick() {
        super.tick();

        if (!this.level().isClientSide()) {
            if (this.isStunned()) {
                this.getNavigation().stop();
                int ticks = this.getStunTicks();
                if (ticks > 0) {
                    this.setStunTicks(ticks - 1);
                    if (ticks % 25 == 0 && this.level() instanceof ServerLevel sl) {
                        sl.sendParticles(ParticleTypes.SMOKE, this.getX(), this.getY() + 1.2D, this.getZ(),
                                4, 0.4D, 0.3D, 0.4D, 0.02D);
                    }
                } else {
                    // El tiempo de aturdimiento expiró
                    if (this.getKnockoutCount() >= 2) {
                        this.failAndDie();
                    } else {
                        this.enterEnragedState();
                    }
                }
            }

            this.updateBossBarProgress();
        }
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);

        // Fase 1: Intentar domesticar con el Báculo mientras está aturdido
        if (this.isStunned()) {
            if (held.is(ModItems.BACULO.get())) {
                if (!this.level().isClientSide() && this.level() instanceof ServerLevel sl) {
                    int staffLevel = BaculoItem.getStaffLevel(held);
                    BaculoTier tier = BaculoTier.byLevel(staffLevel);
                    float chance = this.getTameChanceForStaffLevel(staffLevel);

                    float roll = this.random.nextFloat();
                    if (roll <= chance) {
                        // ¡Domesticación Exitosa!
                        this.tame(player);
                        this.setBeastState(BeastState.TAMED);
                        this.setStunTicks(0);
                        this.setKnockoutCount(0);
                        this.setHealth(this.getMaxHealth() * 0.5F);

                        sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                                SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.NEUTRAL, 1.2F, 1.0F);
                        sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                                SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0F, 1.2F);
                        sl.sendParticles(ParticleTypes.HEART, this.getX(), this.getY() + 2.0D, this.getZ(),
                                30, 1.0D, 0.8D, 1.0D, 0.1D);
                        sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, this.getX(), this.getY() + 2.0D, this.getZ(),
                                40, 1.2D, 1.0D, 1.2D, 0.15D);

                        Component msg = Component.literal("✨ ¡Voluntad sometida! ")
                                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                                .append(Component.literal("Domesticado con éxito usando tu Báculo de ")
                                        .withStyle(ChatFormatting.YELLOW))
                                .append(Component.literal(tier.getDisplayName()).withStyle(tier.getFormatting(), ChatFormatting.BOLD));
                        this.sendOverlayMessage(player, msg);

                        // Ascenso legendario del Báculo de Mando al Nivel 6 (Diamante) por doblegar a un Boss titánico
                        BaculoItem.upgradePlayerStaff(player, 6);
                        player.sendSystemMessage(Component.literal("👑 ¡Hazaña Legendaria! Has sometido a una bestia titánica. Tu Báculo de Mando ha absorbido su esencia primordial y asciende al rango de ")
                                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                                .append(Component.literal("💎 Diamante (Nivel 6)").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD))
                                .append(Component.literal(".").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
                    } else {
                        // Intento Fallido: Resistencia y retroceso
                        this.playTameResistSound(sl);
                        sl.sendParticles(ParticleTypes.ANGRY_VILLAGER, this.getX(), this.getY() + 1.8D, this.getZ(),
                                12, 0.6D, 0.4D, 0.6D, 0.05D);

                        // Reducir tiempo de aturdimiento en 150 ticks (~7.5s) por la conmoción
                        int newTicks = this.getStunTicks() - 150;
                        this.setStunTicks(newTicks);

                        // Empujar al jugador hacia atrás
                        Vec3 push = player.position().subtract(this.position()).normalize().scale(0.8D);
                        player.setDeltaMovement(push.x, 0.35D, push.z);
                        player.syncVelocity = true;

                        Component failMsg = Component.literal("✖ ¡Se resistió a la energía! ")
                                .withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
                                .append(Component.literal("(" + (int)(chance * 100) + "% con " + tier.getDisplayName() + ") - ¡Tiempo reducido!")
                                        .withStyle(ChatFormatting.YELLOW));
                        this.sendOverlayMessage(player, failMsg);

                        // Si el tiempo llega a cero por los fallos consecutivos:
                        if (newTicks <= 0) {
                            if (this.getKnockoutCount() >= 2) {
                                this.failAndDie();
                            } else {
                                this.enterEnragedState();
                            }
                        }
                    }
                }
                return InteractionResult.SUCCESS;
            } else {
                if (!this.level().isClientSide()) {
                    this.sendOverlayMessage(player, Component.literal("✦ ¡La bestia está aturdida! Usa el Báculo de Mando para someterla.")
                            .withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD));
                }
                return InteractionResult.SUCCESS;
            }
        }

        // Fase 2: Comandos de domesticada (Sentarse / Seguir)
        if (this.isTame() && this.isOwnedBy(player)) {
            // Si la bestia está durmiendo, el dueño debe despertarla primero con clic derecho para que empiece a seguirlo
            if (this instanceof SpikeBeastEntity spike && spike.isSleeping()) {
                if (!this.level().isClientSide()) {
                    spike.wakeUp();
                    this.setOrderedToSit(false);
                    this.sendOverlayMessage(player, Component.literal("✨ ¡Has despertado a " + this.getDisplayName().getString() + "! Ahora te seguirá lealmente.")
                            .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
                }
                return InteractionResult.SUCCESS;
            }

            // Si se está desperezando en su animación de despertar
            if (this instanceof SpikeBeastEntity spike && spike.isWaking()) {
                if (!this.level().isClientSide()) {
                    this.sendOverlayMessage(player, Component.literal("✦ " + this.getDisplayName().getString() + " se está desperezando...")
                            .withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD));
                }
                return InteractionResult.SUCCESS;
            }

            if (player.isSecondaryUseActive()) {
                if (!this.level().isClientSide()) {
                    boolean nowSitting = !this.isOrderedToSit();
                    this.setOrderedToSit(nowSitting);
                    Component stanceMsg = nowSitting
                            ? Component.literal("🛡 Modo Guardia: La bestia monta guardia aquí.").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)
                            : Component.literal("🐾 Siguiendo lealmente a su amo.").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);
                    this.sendOverlayMessage(player, stanceMsg);
                }
                return InteractionResult.SUCCESS;
            } else {
                // Montar a la bestia si el jugador no está agachado
                if (!this.level().isClientSide()) {
                    if (!this.isVehicle()) {
                        player.startRiding(this);
                    }
                }
                return InteractionResult.SUCCESS;
            }
        }

        return super.mobInteract(player, hand);
    }

    protected void updateBossBarState() {
        BeastState state = this.getBeastState();
        switch (state) {
            case COMBAT -> {
                this.bossEvent.setName(this.getDisplayName());
                this.bossEvent.setColor(BossEvent.BossBarColor.RED);
                this.bossEvent.setVisible(true);
            }
            case STUNNED -> {
                int secLeft = Math.max(0, this.getStunTicks() / 20);
                int ko = this.getKnockoutCount();
                String chanceStr = ko <= 1 ? "Intento 1/2" : "¡ÚLTIMA OPORTUNIDAD 2/2!";
                this.bossEvent.setName(Component.literal("✦ ")
                        .append(this.getDisplayName())
                        .append(Component.literal(" [¡ATURDIDO! - " + secLeft + "s (" + chanceStr + ")]"))
                        .withStyle(ko <= 1 ? ChatFormatting.YELLOW : ChatFormatting.RED, ChatFormatting.BOLD));
                this.bossEvent.setColor(ko <= 1 ? BossEvent.BossBarColor.YELLOW : BossEvent.BossBarColor.RED);
                this.bossEvent.setVisible(true);
            }
            case ENRAGED -> {
                this.bossEvent.setName(Component.literal("☠ ")
                        .append(this.getDisplayName())
                        .append(Component.literal(" [¡FRENESÍ DE FURIA!]"))
                        .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
                this.bossEvent.setColor(BossEvent.BossBarColor.PURPLE);
                this.bossEvent.setVisible(true);
            }
            case TAMED -> {
                this.bossEvent.setVisible(false);
            }
        }
    }

    protected void updateBossBarProgress() {
        if (this.getBeastState() == BeastState.TAMED) {
            if (this.bossEvent.isVisible()) this.bossEvent.setVisible(false);
            return;
        }

        if (this.isStunned()) {
            this.bossEvent.setProgress((float) this.getStunTicks() / 1200.0F);
            int secLeft = Math.max(0, this.getStunTicks() / 20);
            int ko = this.getKnockoutCount();
            String chanceStr = ko <= 1 ? "Intento 1/2" : "¡ÚLTIMA OPORTUNIDAD 2/2!";
            this.bossEvent.setName(Component.literal("✦ ")
                    .append(this.getDisplayName())
                    .append(Component.literal(" [¡ATURDIDO! - " + secLeft + "s (" + chanceStr + ")]"))
                    .withStyle(ko <= 1 ? ChatFormatting.YELLOW : ChatFormatting.RED, ChatFormatting.BOLD));
        } else {
            this.bossEvent.setProgress(this.getHealth() / this.getMaxHealth());
        }
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        if (this.getBeastState() != BeastState.TAMED) {
            this.bossEvent.addPlayer(player);
        }
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossEvent.removePlayer(player);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("BeastState", this.getBeastState().getId());
        output.putInt("StunTicks", this.getStunTicks());
        output.putInt("KnockoutCount", this.getKnockoutCount());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setBeastState(BeastState.byId(input.getIntOr("BeastState", BeastState.COMBAT.getId())));
        this.setStunTicks(input.getIntOr("StunTicks", 0));
        this.setKnockoutCount(input.getIntOr("KnockoutCount", 0));
        this.updateBossBarState();
    }

    @Override
    public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob otherParent) {
        return null;
    }

    // GeckoLib Implementation
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<AbstractBossBeastEntity>("controller", 5, this::animPredicate));
    }

    protected PlayState animPredicate(AnimationTest<AbstractBossBeastEntity> event) {
        if (this.isStunned()) {
            return event.setAndContinue(STUN_ANIM);
        }
        if (event.isMoving()) {
            return event.setAndContinue(WALK_ANIM);
        }
        return event.setAndContinue(IDLE_ANIM);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }
}
