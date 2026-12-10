package com.newcolleague.mod.entity.ai;

import com.newcolleague.mod.entity.KoboldGirlEntity;
import com.newcolleague.mod.entity.AbstractTribalEntity.KoboldProfession;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.Container;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.item.alchemy.PotionContents;

import java.util.EnumSet;
import java.util.List;
import java.util.Objects;

/**
 * Meta: Combate Adaptable según el arma equipada (o Magia Pura para la Reina)
 */
public class KoboldAdaptiveCombatGoal extends Goal {
    private final KoboldGirlEntity mob;
    private int attackCooldown = 0;
    private int leapCooldown = 0;
    private boolean isLeapingForSmash = false;
    private int strafeChangeTimer = 0;
    private boolean strafeClockwise = false;
    private int rangedChargeTicks = 0;
    private int obstructedAngleTimer = 0;
    private int heldBowObstructedTicks = 0;

    // Variables de combate mágico exclusivo de la Reina
    private int queenSpellCooldown = 0;
    private int queenBeamChannelTicks = 0;
    private int queenAbsorptionCooldown = 0;
    private int queenRegenCooldown = 0;
    private int queenFireballBurstRemaining = 0;
    private int queenFireballBurstInterval = 0;

    // Cooldown táctico de lanzamiento de pociones de la Alquimista
    private int alchemistPotionCooldown = 0;

    public KoboldAdaptiveCombatGoal(KoboldGirlEntity mob) {
        this.mob = mob;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (this.mob.isSleeping()) {
            return false;
        }
        LivingEntity target = this.mob.getTarget();
        if (target == null || !target.isAlive()) return false;
        if (target instanceof KoboldGirlEntity otherKobold) {
            return this.mob.canFightKobold(otherKobold);
        }
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        if (this.mob.isSleeping()) {
            return false;
        }
        LivingEntity target = this.mob.getTarget();
        if (target == null || !target.isAlive()) return false;
        if (target instanceof KoboldGirlEntity otherKobold) {
            return this.mob.canFightKobold(otherKobold);
        }
        return true;
    }

    @Override
    public void start() {
        this.attackCooldown = 0;
        this.leapCooldown = 0;
        this.rangedChargeTicks = 0;
        this.obstructedAngleTimer = 0;
        this.heldBowObstructedTicks = 0;
        this.isLeapingForSmash = false;
        this.queenSpellCooldown = 0;
        if (this.queenBeamChannelTicks > 0) {
            this.mob.stopTriggeredAnim("attack", "magic_laser");
        }
        this.queenBeamChannelTicks = 0;
        this.queenFireballBurstRemaining = 0;
        this.queenFireballBurstInterval = 0;

        LivingEntity target = this.mob.getTarget();
        if (this.mob.isMagicUser()) {
            this.mob.unequipHands(); // La reina y la hechicera combaten exclusivamente con magia pura
        } else if (target instanceof Animal) {
            this.mob.equipForCombat(false); // Caza de animales: solo arma, sin escudo
        } else {
            this.mob.equipForCombat(true);  // Amenazas hostiles: arma y escudo
        }
    }

    @Override
    public void stop() {
        this.isLeapingForSmash = false;
        if (this.queenBeamChannelTicks > 0) {
            this.mob.stopTriggeredAnim("attack", "magic_laser");
        }
        this.queenBeamChannelTicks = 0;
        this.queenFireballBurstRemaining = 0;
        this.rangedChargeTicks = 0;
        this.obstructedAngleTimer = 0;
        this.heldBowObstructedTicks = 0;
        if (this.mob.isUsingItem()) {
            this.mob.stopUsingItem();
            this.mob.stopTriggeredAnim("attack", "bowattack");
        }
        this.mob.unequipHands();
        this.mob.getNavigation().stop();
    }

    @Override
    public void tick() {
        LivingEntity target = this.mob.getTarget();
        if (target == null || !target.isAlive() || target.getHealth() <= 0.0F) {
            this.rangedChargeTicks = 0;
            this.obstructedAngleTimer = 0;
            this.heldBowObstructedTicks = 0;
            if (this.mob.isUsingItem()) {
                this.mob.stopUsingItem();
                this.mob.stopTriggeredAnim("attack", "bowattack");
            }
            if (this.queenBeamChannelTicks > 0) {
                this.mob.stopTriggeredAnim("attack", "magic_laser");
                this.queenBeamChannelTicks = 0;
            }
            if (this.mob.level() instanceof ServerLevel serverLevel) {
                this.mob.onSlainTargetDrops(serverLevel, target);
            }
            return;
        }

        if (this.mob.isEating()) {
            this.mob.getNavigation().stop();
            return;
        }

        this.mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
        if (this.mob.isMagicUser() || (isRangedWeapon(this.mob.getMainHandItem()) && this.mob.hasArrows())) {
            this.faceTargetDirectly(target);
        }

        double dist = Math.sqrt(this.mob.distanceToSqr(target));

        if (this.attackCooldown > 0) this.attackCooldown--;
        if (this.leapCooldown > 0) this.leapCooldown--;

        // Si es la Reina o Hechicera: Táctica de combate puramente mágica (sin armas cuerpo a cuerpo ni a distancia)
        if (this.mob.isMagicUser()) {
            this.tickQueenMagicTactic(target, dist);
            return;
        }

        // Si es Alquimista: Comprobación de apoyo táctico arrojadizo (Curación a aliadas críticas o "La Peste" a enemigos)
        if (this.mob.getProfession() == KoboldProfession.ALCHEMIST) {
            this.tickAlchemistCombatSupport(target, dist);
        }

        // Uso defensivo del escudo si está amenazada por un enemigo no animal o Creeper a punto de explotar
        if (!(target instanceof Animal) && KoboldGirlEntity.isShield(this.mob.getOffhandItem())) {
            boolean isCreeperThreat = target instanceof Creeper creeper && (creeper.isIgnited() || creeper.getSwellDir() > 0 || dist <= 5.0D);
            if ((dist <= 3.5D && this.attackCooldown > 4) || isCreeperThreat) {
                if (!this.mob.isUsingItem()) {
                    this.mob.startUsingItem(InteractionHand.OFF_HAND);
                }
            } else if (this.mob.isUsingItem() && this.mob.getUsedItemHand() == InteractionHand.OFF_HAND) {
                this.mob.stopUsingItem();
            }
        } else if (this.mob.isUsingItem() && this.mob.getUsedItemHand() == InteractionHand.OFF_HAND) {
            this.mob.stopUsingItem();
        }

        ItemStack held = this.mob.getMainHandItem();

        // Comportamiento táctico según tipo de arma
        if (isRangedWeapon(held) && this.mob.hasArrows()) {
            this.tickRangedTactic(target, dist, held);
        } else {
            if (this.rangedChargeTicks > 0) {
                this.rangedChargeTicks = 0;
                if (this.mob.isUsingItem() && this.mob.getUsedItemHand() == InteractionHand.MAIN_HAND) {
                    this.mob.stopUsingItem();
                }
                this.mob.stopTriggeredAnim("attack", "bowattack");
            }
            if (isMace(held)) {
                this.tickMaceTactic(target, dist);
            } else if (isTrident(held)) {
                this.tickTridentTactic(target, dist, held);
            } else if (isSpear(held)) {
                this.tickSpearTactic(target, dist);
            } else if (held.is(ItemTags.AXES)) {
                this.tickAxeTactic(target, dist, held);
            } else {
                this.tickSwordTactic(target, dist, held);
            }
        }
    }

    // --- Táctica de Arco / Ballesta (Rango y distancia) ---
    private void tickRangedTactic(LivingEntity target, double dist, ItemStack held) {
        this.faceTargetDirectly(target);

        boolean canSee = this.mob.hasLineOfSight(target);
        boolean obstructed = this.isLineOfFireObstructed(target);
        boolean isCrossbow = held.getItem() instanceof CrossbowItem;
        boolean isCreeper = target instanceof Creeper;
        Creeper creeper = isCreeper ? (Creeper) target : null;
        boolean creeperPrimed = creeper != null && (creeper.isIgnited() || creeper.getSwellDir() > 0);

        // Sincronización exacta con la animación bowattack (duración 1.29s = 26 ticks; tensión máxima a 0.96s = 19 ticks)
        int releaseTick = isCrossbow ? 22 : 19;
        int animEndTick = isCrossbow ? 28 : 26;

        // Manejo de movimiento táctico: retroceso encarando, strafing y búsqueda activa de ángulo despejado
        if (isCreeper) {
            // ==================== TÁCTICA ESPECIALIZADA ANTI-CREEPER A DISTANCIA ====================
            // Distancia de seguridad obligatoria: 10 a 18 bloques. NUNCA acercarse a un Creeper.
            this.mob.getNavigation().stop();
            this.faceTargetDirectly(target);

            this.strafeChangeTimer++;
            if (this.strafeChangeTimer > 25) {
                this.strafeClockwise = !this.strafeClockwise;
                this.strafeChangeTimer = 0;
            }
            if (this.mob.horizontalCollision) {
                this.strafeClockwise = !this.strafeClockwise;
            }

            if (creeperPrimed || dist < 10.0D) {
                // Zona Crítica de Peligro: Retroceso de emergencia a máxima velocidad encarando al Creeper
                float sideSpeed = this.strafeClockwise ? 0.35F : -0.35F;
                if (this.mob.horizontalCollision) {
                    sideSpeed = this.strafeClockwise ? 1.0F : -1.0F;
                }
                this.mob.getMoveControl().strafe(-1.0F, sideSpeed);

                // Si está en radio inminente de explosión (< 6.0 bloques o hinchándose), salto evasivo hacia atrás
                if ((creeperPrimed || dist < 6.0D) && this.mob.onGround()) {
                    double dx = target.getX() - this.mob.getX();
                    double dz = target.getZ() - this.mob.getZ();
                    double hDist = Math.max(0.1D, Math.sqrt(dx * dx + dz * dz));
                    this.mob.setDeltaMovement((-dx / hDist) * 0.48D, 0.28D, (-dz / hDist) * 0.48D);
                    this.mob.syncVelocity = true;
                }

                // Si el Creeper se infla a quemarropa (< 4.5 bloques), cancelar tensado del arco y huir de inmediato
                if (creeperPrimed && dist < 4.5D && this.rangedChargeTicks > 0) {
                    if (this.mob.isUsingItem()) {
                        this.mob.stopUsingItem();
                    }
                    this.mob.stopTriggeredAnim("attack", "bowattack");
                    this.rangedChargeTicks = 0;
                    this.heldBowObstructedTicks = 0;
                    this.attackCooldown = 12;
                }
            } else if (dist <= 16.0D) {
                // Zona Óptima de Disparo (10 a 16 bloques): Kiting constante hacia atrás
                // Como el Creeper camina frontalmente hacia ella, la Kobold retrocede continuamente
                // a velocidad controlada (-0.65F) mientras apunta y dispara, manteniendo siempre la brecha segura.
                float sideSpeed = this.strafeClockwise ? 0.45F : -0.45F;
                if (obstructed) {
                    sideSpeed = this.strafeClockwise ? 0.85F : -0.85F;
                }
                this.mob.getMoveControl().strafe(-0.65F, sideSpeed);
            } else if (dist <= 20.0D) {
                // Zona de Contención (16 a 20 bloques): Mantener distancia lateral y disparar
                this.mob.getMoveControl().strafe(0.0F, this.strafeClockwise ? 0.6F : -0.6F);
            } else {
                // Solo si el Creeper está a más de 20 bloques, avanzar con cautela manteniendo la guardia
                this.mob.getNavigation().moveTo(target, 1.15D);
                this.faceTargetDirectly(target);
            }
        } else if (!canSee) {
            // Sin línea de visión (muro/árbol intermedio): avanzar con navegación para rodear el obstáculo
            this.mob.getNavigation().moveTo(target, 1.25D);
            this.faceTargetDirectly(target);
        } else if (obstructed) {
            this.obstructedAngleTimer++;
            if (this.obstructedAngleTimer > 12 && this.obstructedAngleTimer % 12 == 0) {
                this.strafeClockwise = !this.strafeClockwise;
            }
            if (this.mob.horizontalCollision) {
                this.strafeClockwise = !this.strafeClockwise;
            }
            // Si hay un aliado, jugador u otro mob intermedio, detener navegación frontal y
            // maniobrar lateralmente a velocidad rápida para despejar la línea de tiro
            this.mob.getNavigation().stop();
            this.faceTargetDirectly(target);
            this.mob.getMoveControl().strafe(dist < 5.0D ? -0.6F : (dist > 12.0D ? 0.35F : 0.0F), this.strafeClockwise ? 0.85F : -0.85F);
        } else {
            this.obstructedAngleTimer = 0;
            if (dist < 6.0D) {
                // Retroceder de espaldas al movimiento pero de frente al enemigo (backpedal sin darle la espalda)
                this.mob.getNavigation().stop();
                this.faceTargetDirectly(target);
                this.mob.getMoveControl().strafe(-0.75F, this.strafeClockwise ? 0.35F : -0.35F);
            } else if (dist > 14.0D) {
                // Avanzar hacia el objetivo encarando
                double moveSpeed = 1.25D;
                if (this.mob.getProfession() == KoboldProfession.HUNTER && this.mob.getProfessionTier() >= 3 && target instanceof Animal) {
                    moveSpeed += 0.15D;
                }
                this.mob.getNavigation().moveTo(target, moveSpeed);
                this.faceTargetDirectly(target);
            } else {
                // Distancia óptima (6 a 14 bloques): Strafing evasivo
                this.mob.getNavigation().stop();
                this.faceTargetDirectly(target);
                this.strafeChangeTimer++;
                if (this.strafeChangeTimer > 25 || this.mob.horizontalCollision) {
                    this.strafeClockwise = !this.strafeClockwise;
                    this.strafeChangeTimer = 0;
                }
                this.mob.getMoveControl().strafe(0.0F, this.strafeClockwise ? 0.55F : -0.55F);
            }
        }

        // Manejo de tensión del arco / ballesta y disparo sincronizado
        if (this.rangedChargeTicks > 0) {
            this.faceTargetDirectly(target);

            // Si la línea de tiro está obstruida justo al llegar al momento de disparar
            if (this.rangedChargeTicks == releaseTick && obstructed) {
                this.heldBowObstructedTicks++;
                // Mantener el arco tensado al máximo mientras se maniobra buscando el ángulo (hasta 40 ticks / 2s)
                if (this.heldBowObstructedTicks < 40) {
                    if (!this.mob.isUsingItem()) {
                        this.mob.startUsingItem(InteractionHand.MAIN_HAND);
                    }
                    return; // Esperar al siguiente tick mientras se strafea buscando el ángulo despejado
                } else {
                    // Tiempo agotado sin lograr ángulo limpio: abortar disparo y reubicarse
                    if (this.mob.isUsingItem()) {
                        this.mob.stopUsingItem();
                    }
                    this.mob.stopTriggeredAnim("attack", "bowattack");
                    this.rangedChargeTicks = 0;
                    this.heldBowObstructedTicks = 0;
                    this.attackCooldown = 15;
                    return;
                }
            }

            this.rangedChargeTicks++;

            // Mantener item en uso durante la fase de tensado previa al disparo
            if (this.rangedChargeTicks < releaseTick && !this.mob.isUsingItem()) {
                this.mob.startUsingItem(InteractionHand.MAIN_HAND);
            }

            if (!canSee && this.rangedChargeTicks > 60) {
                if (this.mob.isUsingItem()) {
                    this.mob.stopUsingItem();
                }
                this.mob.stopTriggeredAnim("attack", "bowattack");
                this.rangedChargeTicks = 0;
                this.heldBowObstructedTicks = 0;
            } else if (this.rangedChargeTicks == releaseTick) {
                this.heldBowObstructedTicks = 0;
                this.faceTargetDirectly(target);

                // Momento exacto de tensión máxima (0.96s / tick 19) -> Salida de la flecha
                ItemStack arrowStack = this.mob.consumeOneArrow();
                if (arrowStack.isEmpty()) {
                    arrowStack = new ItemStack(Items.ARROW);
                }
                Arrow arrow = new Arrow(this.mob.level(), this.mob, arrowStack, held);
                if (this.mob.getProfession() == KoboldProfession.HUNTER) {
                    int tier = this.mob.getProfessionTier();
                    double mult = switch (tier) {
                        case 4 -> 1.50D;
                        case 3 -> 1.30D;
                        case 2 -> 1.15D;
                        default -> 1.0D;
                    };
                    arrow.setBaseDamage(2.0D * mult);
                    arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
                } else if (this.mob.getProfession() == KoboldProfession.VIGILANT) {
                    int tier = this.mob.getProfessionTier();
                    double mult = switch (tier) {
                        case 4 -> 1.70D;
                        case 3 -> 1.40D;
                        case 2 -> 1.20D;
                        default -> 1.05D;
                    };
                    if (tier >= 4 && this.mob.getRandom().nextFloat() < 0.30F) {
                        mult *= 1.5D;
                        arrow.setCritArrow(true);
                    }
                    if (tier >= 3 && (target instanceof Enemy || target instanceof Monster)) {
                        arrow.igniteForSeconds(5.0F);
                    }
                    arrow.setBaseDamage(2.0D * mult);
                    arrow.pickup = AbstractArrow.Pickup.DISALLOWED;

                    if (target.distanceToSqr(this.mob) > 256.0D) {
                        this.mob.addProfessionXP(4);
                    } else {
                        this.mob.addProfessionXP(2);
                    }
                }
                this.mob.damageRangedWeapon(1);
                double dx = target.getX() - this.mob.getX();
                double dy = target.getY(0.33D) - arrow.getY();
                double dz = target.getZ() - this.mob.getZ();
                double hDist = Math.sqrt(dx * dx + dz * dz);
                float velocity = isCrossbow ? 3.15F : 1.6F;
                double arcCompensation = isCrossbow ? (hDist * 0.08D) : (hDist * 0.18D);
                arrow.shoot(dx, dy + arcCompensation, dz, velocity, 1.2F);
                SoundEvent shootSound = isCrossbow ? SoundEvents.CROSSBOW_SHOOT : SoundEvents.ARROW_SHOOT;
                this.mob.playSound(shootSound, 1.0F, 1.0F / (this.mob.getRandom().nextFloat() * 0.4F + 1.2F) + 0.5F);
                this.mob.level().addFreshEntity(arrow);

                if (this.mob.isUsingItem()) {
                    this.mob.stopUsingItem();
                }
                // La animación continúa reproduciendo los frames de soltado y recuperación (de 0.96s a 1.29s)
            } else if (this.rangedChargeTicks >= animEndTick) {
                // Fin completo de la animación (1.29s / tick 26) -> Reinicio del ciclo y enfriamiento
                this.rangedChargeTicks = 0;
                this.heldBowObstructedTicks = 0;
                if (this.mob.getProfession() == KoboldProfession.VIGILANT) {
                    int tier = this.mob.getProfessionTier();
                    this.attackCooldown = switch (tier) {
                        case 4 -> isCrossbow ? 13 : 9;
                        case 3 -> isCrossbow ? 17 : 12;
                        case 2 -> isCrossbow ? 21 : 15;
                        default -> isCrossbow ? 25 : 18;
                    };
                } else {
                    this.attackCooldown = isCrossbow ? 25 : 18;
                }

                // Si se quedó sin flechas, cambiar de arma de inmediato
                if (!this.mob.hasArrows()) {
                    this.mob.equipBestWeapon();
                }
            }
        } else if (this.attackCooldown <= 0 && canSee && !obstructed) {
            // Iniciar la tensión del arco / ballesta solo cuando la línea de tiro esté despejada
            this.faceTargetDirectly(target);
            this.rangedChargeTicks = 1;
            this.heldBowObstructedTicks = 0;
            this.mob.startUsingItem(InteractionHand.MAIN_HAND);
            this.mob.triggerAnim("attack", "bowattack");
        }
    }

    // --- Táctica de Mazo (Salto aéreo y Smash Attack de impacto) ---
    private void tickMaceTactic(LivingEntity target, double dist) {
        boolean isCreeper = target instanceof Creeper;
        Creeper creeper = isCreeper ? (Creeper) target : null;
        boolean creeperPrimed = creeper != null && (creeper.isIgnited() || creeper.getSwellDir() > 0);

        // Retroceso de precaución contra Creepers hinchándose o durante cooldown
        if (isCreeper && (creeperPrimed || (dist < 4.0D && this.attackCooldown > 0))) {
            this.mob.getNavigation().stop();
            this.faceTargetDirectly(target);
            this.mob.getMoveControl().strafe(-1.0F, this.strafeClockwise ? 0.35F : -0.35F);
            if (creeperPrimed && dist < 5.0D && this.mob.onGround()) {
                double dx = target.getX() - this.mob.getX();
                double dz = target.getZ() - this.mob.getZ();
                double hDist = Math.max(0.1D, Math.sqrt(dx * dx + dz * dz));
                this.mob.setDeltaMovement((-dx / hDist) * 0.5D, 0.28D, (-dz / hDist) * 0.5D);
                this.mob.syncVelocity = true;
            }
            return;
        }

        // Salto acrobático de Mazo desde 4 a 7.5 bloques en el suelo
        if (dist >= 4.0D && dist <= 7.5D && this.mob.onGround() && this.leapCooldown <= 0) {
            double dx = target.getX() - this.mob.getX();
            double dz = target.getZ() - this.mob.getZ();
            double horiz = Math.max(0.1D, Math.sqrt(dx * dx + dz * dz));
            this.mob.setDeltaMovement((dx / horiz) * 0.48D, 0.82D, (dz / horiz) * 0.48D);
            this.mob.syncVelocity = true;
            this.isLeapingForSmash = true;
            this.leapCooldown = 80;
            this.mob.playSound(SoundEvents.WIND_CHARGE_BURST.value(), 1.0F, 1.1F);
        }

        if (this.isLeapingForSmash) {
            this.mob.getNavigation().moveTo(target, 1.4D);
            // Impacto de caída contra el objetivo
            if (dist <= 2.8D && (this.mob.getDeltaMovement().y < 0 || this.mob.onGround())) {
                if (this.mob.level() instanceof ServerLevel serverLevel) {
                    if (this.mob.isUsingItem()) {
                        this.mob.stopUsingItem();
                    }
                    float baseDmg = (float) this.mob.getAttributeValue(Attributes.ATTACK_DAMAGE);
                    if (this.mob.getProfession() == KoboldProfession.GUARD) {
                        baseDmg *= 1.05F;
                    }
                    float fallBonus = (float) Math.max(5.0D, this.mob.fallDistance * 3.5D);
                    boolean wasAlive = target.isAlive();
                    target.hurtServer(serverLevel, this.mob.damageSources().mace(this.mob), baseDmg + fallBonus);
                    if (wasAlive && (!target.isAlive() || target.getHealth() <= 0.0F)) {
                        this.mob.onSlainTargetDrops(serverLevel, target);
                    }

                    // Sonido y partículas de Smash de suelo
                    serverLevel.playSound(null, this.mob.getX(), this.mob.getY(), this.mob.getZ(),
                            SoundEvents.MACE_SMASH_GROUND, this.mob.getSoundSource(), 1.5F, 1.0F);
                    serverLevel.sendParticles(ParticleTypes.EXPLOSION,
                            target.getX(), target.getY() + 0.5D, target.getZ(), 2, 0.2D, 0.2D, 0.2D, 0.0D);
                    serverLevel.sendParticles(ParticleTypes.CRIT,
                            target.getX(), target.getY() + 1.0D, target.getZ(), 16, 0.4D, 0.4D, 0.4D, 0.2D);

                    // Empuje en área alrededor del impacto
                    List<LivingEntity> nearby = serverLevel.getEntitiesOfClass(LivingEntity.class,
                            this.mob.getBoundingBox().inflate(3.5D),
                            e -> e != this.mob && !(e instanceof KoboldGirlEntity) && e.isAlive());
                    for (LivingEntity other : nearby) {
                        double kx = other.getX() - this.mob.getX();
                        double kz = other.getZ() - this.mob.getZ();
                        other.knockback(0.7D, -kx, -kz, this.mob.damageSources().mace(this.mob), 1.0F);
                    }

                    if (isCreeper) {
                        double dx = target.getX() - this.mob.getX();
                        double dz = target.getZ() - this.mob.getZ();
                        double hDist = Math.max(0.1D, Math.sqrt(dx * dx + dz * dz));
                        this.mob.setDeltaMovement((-dx / hDist) * 0.55D, 0.28D, (-dz / hDist) * 0.55D);
                        this.mob.syncVelocity = true;
                    }

                    this.mob.resetFallDistance();
                    this.isLeapingForSmash = false;
                    this.attackCooldown = 22;
                }
            }
            if (this.mob.onGround()) {
                this.isLeapingForSmash = false;
            }
        } else {
            this.mob.getNavigation().moveTo(target, 1.35D);
            if (dist <= 2.2D && this.attackCooldown <= 0) {
                if (this.mob.level() instanceof ServerLevel serverLevel) {
                    if (this.mob.isUsingItem()) {
                        this.mob.stopUsingItem();
                    }
                    boolean wasAlive = target.isAlive();
                    this.mob.swingForAttack(InteractionHand.MAIN_HAND);
                    this.mob.doHurtTarget(serverLevel, target);
                    if (wasAlive && (!target.isAlive() || target.getHealth() <= 0.0F)) {
                        this.mob.onSlainTargetDrops(serverLevel, target);
                    }
                    if (isCreeper) {
                        double dx = target.getX() - this.mob.getX();
                        double dz = target.getZ() - this.mob.getZ();
                        double hDist = Math.max(0.1D, Math.sqrt(dx * dx + dz * dz));
                        this.mob.setDeltaMovement((-dx / hDist) * 0.5D, 0.25D, (-dz / hDist) * 0.5D);
                        this.mob.syncVelocity = true;
                    }
                    this.attackCooldown = 20;
                }
            }
        }
    }

    // --- Táctica de Lanza / Arma Cinética / Tridente (Rango extendido y Spacing) ---
    private void tickSpearTactic(LivingEntity target, double dist) {
        boolean isCreeper = target instanceof Creeper;
        Creeper creeper = isCreeper ? (Creeper) target : null;
        boolean creeperPrimed = creeper != null && (creeper.isIgnited() || creeper.getSwellDir() > 0);

        if (isCreeper && (creeperPrimed || (dist < 4.0D && this.attackCooldown > 0))) {
            this.mob.getNavigation().stop();
            this.faceTargetDirectly(target);
            this.mob.getMoveControl().strafe(-1.0F, this.strafeClockwise ? 0.35F : -0.35F);
            if (creeperPrimed && dist < 5.0D && this.mob.onGround()) {
                double dx = target.getX() - this.mob.getX();
                double dz = target.getZ() - this.mob.getZ();
                double hDist = Math.max(0.1D, Math.sqrt(dx * dx + dz * dz));
                this.mob.setDeltaMovement((-dx / hDist) * 0.5D, 0.28D, (-dz / hDist) * 0.5D);
                this.mob.syncVelocity = true;
            }
            return;
        }

        this.mob.getNavigation().moveTo(target, 1.35D);

        // Ataque con rango extendido de hasta 3.8 bloques
        if (dist <= 3.8D && this.attackCooldown <= 0) {
            if (this.mob.level() instanceof ServerLevel serverLevel) {
                if (this.mob.isUsingItem()) {
                    this.mob.stopUsingItem();
                }
                boolean wasAlive = target.isAlive();
                this.mob.swingForAttack(InteractionHand.MAIN_HAND);
                this.mob.doHurtTarget(serverLevel, target);
                if (wasAlive && (!target.isAlive() || target.getHealth() <= 0.0F)) {
                    this.mob.onSlainTargetDrops(serverLevel, target);
                }
                serverLevel.playSound(null, this.mob.getX(), this.mob.getY(), this.mob.getZ(),
                        SoundEvents.TRIDENT_THROW.value(), this.mob.getSoundSource(), 1.0F, 1.3F);
                serverLevel.sendParticles(ParticleTypes.SWEEP_ATTACK,
                        target.getX(), target.getY() + 1.0D, target.getZ(), 1, 0.0D, 0.0D, 0.0D, 0.0D);

                // Maniobra de Spacing: Pequeño salto evasivo hacia atrás para mantener la ventaja de alcance
                double dx = target.getX() - this.mob.getX();
                double dz = target.getZ() - this.mob.getZ();
                double hDist = Math.max(0.1D, Math.sqrt(dx * dx + dz * dz));
                double retreatFactor = isCreeper ? 0.55D : 0.35D;
                this.mob.setDeltaMovement((-dx / hDist) * retreatFactor, 0.24D, (-dz / hDist) * retreatFactor);
                this.mob.syncVelocity = true;
                this.attackCooldown = 22;
            }
        }
    }

    // --- Táctica de Hacha (Rompe-Líneas / Vanguardia Pesada) ---
    private void tickAxeTactic(LivingEntity target, double dist, ItemStack held) {
        boolean isCreeper = target instanceof Creeper;
        Creeper creeper = isCreeper ? (Creeper) target : null;
        boolean creeperPrimed = creeper != null && (creeper.isIgnited() || creeper.getSwellDir() > 0);

        if (isCreeper && (creeperPrimed || (dist < 3.8D && this.attackCooldown > 0))) {
            this.mob.getNavigation().stop();
            this.faceTargetDirectly(target);
            this.mob.getMoveControl().strafe(-1.0F, this.strafeClockwise ? 0.35F : -0.35F);
            if (creeperPrimed && dist < 5.0D && this.mob.onGround()) {
                double dx = target.getX() - this.mob.getX();
                double dz = target.getZ() - this.mob.getZ();
                double hDist = Math.max(0.1D, Math.sqrt(dx * dx + dz * dz));
                this.mob.setDeltaMovement((-dx / hDist) * 0.5D, 0.28D, (-dz / hDist) * 0.5D);
                this.mob.syncVelocity = true;
            }
            return;
        }

        double meleeSpeed = 1.35D;
        if (this.mob.getProfession() == KoboldProfession.HUNTER && this.mob.getProfessionTier() >= 3 && target instanceof Animal) {
            meleeSpeed += 0.15D;
        }
        this.mob.getNavigation().moveTo(target, meleeSpeed);

        if (dist <= 2.2D && this.attackCooldown <= 0) {
            if (this.mob.level() instanceof ServerLevel serverLevel) {
                if (this.mob.isUsingItem()) {
                    this.mob.stopUsingItem();
                }
                boolean wasAlive = target.isAlive();
                this.mob.swingForAttack(InteractionHand.MAIN_HAND);
                this.mob.doHurtTarget(serverLevel, target);
                if (wasAlive && (!target.isAlive() || target.getHealth() <= 0.0F)) {
                    this.mob.onSlainTargetDrops(serverLevel, target);
                }
                this.mob.damageAxe(1);
                this.attackCooldown = 24;

                double kx = target.getX() - this.mob.getX();
                double kz = target.getZ() - this.mob.getZ();
                target.knockback(0.55D, -kx, -kz, this.mob.damageSources().mobAttack(this.mob), 1.0F);

                if (isCreeper) {
                    double dx = target.getX() - this.mob.getX();
                    double dz = target.getZ() - this.mob.getZ();
                    double hDist = Math.max(0.1D, Math.sqrt(dx * dx + dz * dz));
                    this.mob.setDeltaMovement((-dx / hDist) * 0.5D, 0.25D, (-dz / hDist) * 0.5D);
                    this.mob.syncVelocity = true;
                }
            }
        }
    }

    // --- Táctica de Espada (Duelista / Infantería Ligera con Barrido de Área) ---
    private void tickSwordTactic(LivingEntity target, double dist, ItemStack held) {
        boolean isCreeper = target instanceof Creeper;
        Creeper creeper = isCreeper ? (Creeper) target : null;
        boolean creeperPrimed = creeper != null && (creeper.isIgnited() || creeper.getSwellDir() > 0);

        if (isCreeper && (creeperPrimed || (dist < 3.8D && this.attackCooldown > 0))) {
            this.mob.getNavigation().stop();
            this.faceTargetDirectly(target);
            this.mob.getMoveControl().strafe(-1.0F, this.strafeClockwise ? 0.35F : -0.35F);
            if (creeperPrimed && dist < 5.0D && this.mob.onGround()) {
                double dx = target.getX() - this.mob.getX();
                double dz = target.getZ() - this.mob.getZ();
                double hDist = Math.max(0.1D, Math.sqrt(dx * dx + dz * dz));
                this.mob.setDeltaMovement((-dx / hDist) * 0.5D, 0.28D, (-dz / hDist) * 0.5D);
                this.mob.syncVelocity = true;
            }
            return;
        }

        double meleeSpeed = 1.35D;
        if (this.mob.getProfession() == KoboldProfession.HUNTER && this.mob.getProfessionTier() >= 3 && target instanceof Animal) {
            meleeSpeed += 0.15D;
        }
        this.mob.getNavigation().moveTo(target, meleeSpeed);

        if (dist <= 2.2D && this.attackCooldown <= 0) {
            if (this.mob.level() instanceof ServerLevel serverLevel) {
                if (this.mob.isUsingItem()) {
                    this.mob.stopUsingItem();
                }
                boolean wasAlive = target.isAlive();
                this.mob.swingForAttack(InteractionHand.MAIN_HAND);
                this.mob.doHurtTarget(serverLevel, target);
                if (wasAlive && (!target.isAlive() || target.getHealth() <= 0.0F)) {
                    this.mob.onSlainTargetDrops(serverLevel, target);
                }
                this.mob.damageMeleeWeapon(1);
                this.attackCooldown = 15;

                // Ataque de Barrido (Sweep Attack)
                serverLevel.playSound(null, this.mob.getX(), this.mob.getY(), this.mob.getZ(),
                        SoundEvents.PLAYER_ATTACK_SWEEP, this.mob.getSoundSource(), 0.9F, 1.0F);
                serverLevel.sendParticles(ParticleTypes.SWEEP_ATTACK,
                        target.getX(), target.getY() + 0.9D, target.getZ(), 1, 0.0D, 0.0D, 0.0D, 0.0D);

                List<LivingEntity> nearby = serverLevel.getEntitiesOfClass(LivingEntity.class,
                        target.getBoundingBox().inflate(1.8D, 0.5D, 1.8D),
                        e -> e != this.mob && e != target && !(e instanceof KoboldGirlEntity) && e.isAlive() && !this.mob.isAlliedTo(e));
                for (LivingEntity other : nearby) {
                    other.hurtServer(serverLevel, this.mob.damageSources().mobAttack(this.mob), 2.5F);
                    double sx = other.getX() - this.mob.getX();
                    double sz = other.getZ() - this.mob.getZ();
                    other.knockback(0.35D, -sx, -sz, this.mob.damageSources().mobAttack(this.mob), 1.0F);
                }

                if (isCreeper) {
                    double dx = target.getX() - this.mob.getX();
                    double dz = target.getZ() - this.mob.getZ();
                    double hDist = Math.max(0.1D, Math.sqrt(dx * dx + dz * dz));
                    this.mob.setDeltaMovement((-dx / hDist) * 0.5D, 0.25D, (-dz / hDist) * 0.5D);
                    this.mob.syncVelocity = true;
                }
            }
        }
    }

    // --- Táctica de Tridente (Empaladora Marina / Tempestad) ---
    private void tickTridentTactic(LivingEntity target, double dist, ItemStack held) {
        boolean isCreeper = target instanceof Creeper;
        Creeper creeper = isCreeper ? (Creeper) target : null;
        boolean creeperPrimed = creeper != null && (creeper.isIgnited() || creeper.getSwellDir() > 0);

        if (isCreeper && (creeperPrimed || (dist < 3.8D && this.attackCooldown > 0))) {
            this.mob.getNavigation().stop();
            this.faceTargetDirectly(target);
            this.mob.getMoveControl().strafe(-1.0F, this.strafeClockwise ? 0.35F : -0.35F);
            if (creeperPrimed && dist < 5.0D && this.mob.onGround()) {
                double dx = target.getX() - this.mob.getX();
                double dz = target.getZ() - this.mob.getZ();
                double hDist = Math.max(0.1D, Math.sqrt(dx * dx + dz * dz));
                this.mob.setDeltaMovement((-dx / hDist) * 0.5D, 0.28D, (-dz / hDist) * 0.5D);
                this.mob.syncVelocity = true;
            }
            return;
        }

        double tridentSpeed = this.mob.isInWaterOrRain() ? 1.55D : 1.35D;
        this.mob.getNavigation().moveTo(target, tridentSpeed);

        if (dist <= 2.8D && this.attackCooldown <= 0) {
            if (this.mob.level() instanceof ServerLevel serverLevel) {
                if (this.mob.isUsingItem()) {
                    this.mob.stopUsingItem();
                }
                boolean wasAlive = target.isAlive();
                this.mob.swingForAttack(InteractionHand.MAIN_HAND);
                this.mob.doHurtTarget(serverLevel, target);
                if (wasAlive && (!target.isAlive() || target.getHealth() <= 0.0F)) {
                    this.mob.onSlainTargetDrops(serverLevel, target);
                }
                this.mob.damageMeleeWeapon(1);
                this.attackCooldown = 18;

                serverLevel.playSound(null, this.mob.getX(), this.mob.getY(), this.mob.getZ(),
                        SoundEvents.TRIDENT_THROW.value(), this.mob.getSoundSource(), 1.0F, 1.2F);

                if (this.mob.isInWaterOrRain()) {
                    serverLevel.sendParticles(ParticleTypes.SPLASH,
                            target.getX(), target.getY() + 0.8D, target.getZ(), 8, 0.2D, 0.2D, 0.2D, 0.05D);
                }

                if (isCreeper) {
                    double dx = target.getX() - this.mob.getX();
                    double dz = target.getZ() - this.mob.getZ();
                    double hDist = Math.max(0.1D, Math.sqrt(dx * dx + dz * dz));
                    this.mob.setDeltaMovement((-dx / hDist) * 0.5D, 0.25D, (-dz / hDist) * 0.5D);
                    this.mob.syncVelocity = true;
                }
            }
        }
    }

    // --- Táctica de Magia Pura de la Reina y Hechicera (Escalada por Tiers) ---
    private void tickQueenMagicTactic(LivingEntity target, double dist) {
        Level level = this.mob.level();
        if (!(level instanceof ServerLevel serverLevel)) return;

        boolean isCreeper = target instanceof Creeper;
        Creeper creeper = isCreeper ? (Creeper) target : null;
        boolean creeperPrimed = creeper != null && (creeper.isIgnited() || creeper.getSwellDir() > 0);

        boolean isQueen = this.mob.isAnyQueen();
        int magicTier = isQueen
                ? (this.mob.getVillageTier() != null ? this.mob.getVillageTier().getLevel() : 1)
                : this.mob.getProfessionTier();

        // 1. GESTIÓN DE BUFFS PROPIOS Y AURAS EN COMBATE
        if (this.queenAbsorptionCooldown > 0) this.queenAbsorptionCooldown--;
        if (this.queenRegenCooldown > 0) this.queenRegenCooldown--;

        if (magicTier >= 2) {
            // Absorción escalada: T2 = +4 HP (amp 0), T3 = +8 HP (amp 1), T4 = +12/+16 HP (amp 2/3)
            if (this.queenAbsorptionCooldown <= 0 && !this.mob.hasEffect(MobEffects.ABSORPTION)) {
                int amp = magicTier >= 4 ? (isQueen ? 3 : 2) : (magicTier == 3 ? 1 : 0);
                this.mob.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 600, amp, false, true));
                this.queenAbsorptionCooldown = magicTier >= 4 ? 300 : (magicTier == 3 ? 400 : 500);
                serverLevel.sendParticles(ParticleTypes.TOTEM_OF_UNDYING,
                        this.mob.getX(), this.mob.getY() + 1.0D, this.mob.getZ(),
                        20, 0.4D, 0.5D, 0.4D, 0.15D);
                serverLevel.playSound(null, this.mob.getX(), this.mob.getY(), this.mob.getZ(),
                        SoundEvents.EVOKER_CAST_SPELL, this.mob.getSoundSource(), 1.0F, 1.2F);
            }

            // Regeneración propia cuando su vida baja del 75%
            if (this.queenRegenCooldown <= 0 && this.mob.getHealth() < this.mob.getMaxHealth() * 0.75F && !this.mob.hasEffect(MobEffects.REGENERATION)) {
                int regenAmp = magicTier >= 3 ? 1 : 0;
                int regenDur = magicTier >= 3 ? 240 : 160;
                this.mob.addEffect(new MobEffectInstance(MobEffects.REGENERATION, regenDur, regenAmp, false, true));
                this.queenRegenCooldown = magicTier >= 3 ? 360 : 500;
                serverLevel.sendParticles(ParticleTypes.HEART,
                        this.mob.getX(), this.mob.getY() + 1.2D, this.mob.getZ(),
                        8, 0.3D, 0.4D, 0.3D, 0.05D);
                serverLevel.playSound(null, this.mob.getX(), this.mob.getY(), this.mob.getZ(),
                        SoundEvents.BEACON_POWER_SELECT, this.mob.getSoundSource(), 1.0F, 1.4F);
            }
        }

        // Aura Arcana / Soberana aliada en combate para maestras Tier 4
        if (magicTier >= 4 && this.mob.tickCount % 40 == 0) {
            List<com.newcolleague.mod.entity.AbstractTribalEntity> allies = serverLevel.getEntitiesOfClass(
                    com.newcolleague.mod.entity.AbstractTribalEntity.class,
                    this.mob.getBoundingBox().inflate(10.0D),
                    a -> a != this.mob && a.isAlive() && (Objects.equals(a.getTribeName(), this.mob.getTribeName()) || a.getOwner() == this.mob.getOwner())
            );
            for (com.newcolleague.mod.entity.AbstractTribalEntity ally : allies) {
                ally.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 80, 0, false, false));
                ally.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 80, 0, false, false));
            }
            if (!allies.isEmpty()) {
                serverLevel.sendParticles(ParticleTypes.ENCHANT, this.mob.getX(), this.mob.getY() + 1.0D, this.mob.getZ(), 6, 0.3D, 0.3D, 0.3D, 0.05D);
            }
        }

        // 2. POSICIONAMIENTO Y MANIOBRA TÁCTICA DE MAGA
        this.faceTargetDirectly(target);

        boolean canSee = this.mob.hasLineOfSight(target);
        boolean obstructed = this.isLineOfFireObstructed(target);

        if (obstructed) {
            this.obstructedAngleTimer++;
            if (this.obstructedAngleTimer > 12 && this.obstructedAngleTimer % 12 == 0) {
                this.strafeClockwise = !this.strafeClockwise;
            }
        } else {
            this.obstructedAngleTimer = 0;
        }

        if (!canSee && this.queenBeamChannelTicks <= 0) {
            if (isCreeper && dist <= 20.0D) {
                this.mob.getNavigation().stop();
                this.faceTargetDirectly(target);
                this.mob.getMoveControl().strafe(-0.3F, this.strafeClockwise ? 0.85F : -0.85F);
            } else {
                this.mob.getNavigation().moveTo(target, 1.25D);
                this.faceTargetDirectly(target);
            }
        } else if (this.queenBeamChannelTicks > 0) {
            // Durante la canalización del rayo de guardián se queda concentrada mirando fijamente al objetivo
            this.mob.getNavigation().stop();
            this.faceTargetDirectly(target);
            if (isCreeper) {
                // Retroceder durante la canalización si el Creeper se aproxima
                this.mob.getMoveControl().strafe(dist < 12.0D ? -0.85F : -0.4F, this.strafeClockwise ? 0.25F : -0.25F);
            }
        } else if (this.mob.isInQueenDuel() || this.mob.isInPlayerDuel()) {
            // Posicionamiento táctico en duelo: Mantener distancia suficiente (5.0 a 7.5 bloques)
            // para permitir el uso dinámico y constante de toda la variedad de ataques mágicos
            Vec3 arenaCenter = this.mob.getDuelArenaCenter();
            double barrierRadius = this.mob.getDuelArenaBarrierRadius();
            double myDistFromCenter = arenaCenter != null ? Math.sqrt(Math.pow(this.mob.getX() - arenaCenter.x, 2) + Math.pow(this.mob.getZ() - arenaCenter.z, 2)) : 0.0D;

            if (obstructed) {
                // En duelo: buscar un ángulo de ataque despejado strafeando en arco circular encarando al objetivo
                this.mob.getNavigation().stop();
                this.faceTargetDirectly(target);
                this.mob.getMoveControl().strafe(0.0F, this.strafeClockwise ? 0.8F : -0.8F);
            } else if (dist < 5.0D) {
                // Demasiado cerca: Retroceder activamente encarando al oponente (backpedal con strafe sin darle la espalda)
                this.mob.getNavigation().stop();
                this.faceTargetDirectly(target);
                if (arenaCenter != null && myDistFromCenter > barrierRadius - 1.2D) {
                    this.mob.getMoveControl().strafe(0.0F, this.strafeClockwise ? 0.75F : -0.75F);
                } else {
                    this.mob.getMoveControl().strafe(-0.75F, this.strafeClockwise ? 0.35F : -0.35F);
                }
            } else if (dist > 8.0D) {
                // Si está más lejos del rango ideal de la arena, avanzar suavemente encarando
                this.mob.getNavigation().moveTo(target, 1.15D);
                this.faceTargetDirectly(target);
            } else {
                // Distancia ideal de combate (5.0 a 8.0 bloques): Detener navegación frontal y realizar evasión lateral encarando
                this.mob.getNavigation().stop();
                this.faceTargetDirectly(target);
                this.strafeChangeTimer++;
                if (this.strafeChangeTimer > 25) {
                    this.strafeClockwise = !this.strafeClockwise;
                    this.strafeChangeTimer = 0;
                }
                this.mob.getMoveControl().strafe(0.0F, this.strafeClockwise ? 0.45F : -0.45F);
            }
        } else if (isCreeper) {
            // ==================== TÁCTICA ESPECIALIZADA ANTI-CREEPER DE MAGIA PURA ====================
            // Distancia de seguridad obligatoria: 10 a 18 bloques. NUNCA acercarse a un Creeper.
            this.mob.getNavigation().stop();
            this.faceTargetDirectly(target);

            this.strafeChangeTimer++;
            if (this.strafeChangeTimer > 25) {
                this.strafeClockwise = !this.strafeClockwise;
                this.strafeChangeTimer = 0;
            }
            if (this.mob.horizontalCollision) {
                this.strafeClockwise = !this.strafeClockwise;
            }

            if (creeperPrimed || dist < 10.0D) {
                // Zona Crítica de Peligro: Retroceso a máxima velocidad encarando al Creeper
                float sideSpeed = this.strafeClockwise ? 0.35F : -0.35F;
                if (this.mob.horizontalCollision) {
                    sideSpeed = this.strafeClockwise ? 1.0F : -1.0F;
                }
                this.mob.getMoveControl().strafe(-1.0F, sideSpeed);

                // Salto evasivo hacia atrás si está en radio inminente de explosión (< 6.0 bloques o hinchándose)
                if ((creeperPrimed || dist < 6.0D) && this.mob.onGround()) {
                    double dx = target.getX() - this.mob.getX();
                    double dz = target.getZ() - this.mob.getZ();
                    double hDist = Math.max(0.1D, Math.sqrt(dx * dx + dz * dz));
                    this.mob.setDeltaMovement((-dx / hDist) * 0.48D, 0.28D, (-dz / hDist) * 0.48D);
                    this.mob.syncVelocity = true;
                }
            } else if (dist <= 16.0D) {
                // Zona Óptima de Magia (10 a 16 bloques): Kiting activo hacia atrás a juego con el avance del Creeper
                float sideSpeed = this.strafeClockwise ? 0.45F : -0.45F;
                if (obstructed) {
                    sideSpeed = this.strafeClockwise ? 0.85F : -0.85F;
                }
                this.mob.getMoveControl().strafe(-0.65F, sideSpeed);
            } else if (dist <= 20.0D) {
                // Zona de Contención (16 a 20 bloques): Mantener distancia lateral
                this.mob.getMoveControl().strafe(0.0F, this.strafeClockwise ? 0.55F : -0.55F);
            } else {
                // Rango lejano (> 20 bloques): Acercarse con cautela
                this.mob.getNavigation().moveTo(target, 1.15D);
                this.faceTargetDirectly(target);
            }
        } else {
            // Distancia óptima de combate mágico (fuera de duelo en campo abierto: 5.5 a 14 bloques)
            if (obstructed) {
                this.mob.getNavigation().stop();
                this.faceTargetDirectly(target);
                this.mob.getMoveControl().strafe(dist < 5.0D ? -0.5F : (dist > 12.0D ? 0.35F : 0.0F), this.strafeClockwise ? 0.8F : -0.8F);
            } else if (dist < 5.5D) {
                this.mob.getNavigation().stop();
                this.faceTargetDirectly(target);
                this.mob.getMoveControl().strafe(-0.75F, this.strafeClockwise ? 0.4F : -0.4F);
            } else if (dist > 15.0D) {
                this.mob.getNavigation().moveTo(target, 1.25D);
                this.faceTargetDirectly(target);
            } else {
                this.mob.getNavigation().stop();
                this.faceTargetDirectly(target);
                this.strafeChangeTimer++;
                if (this.strafeChangeTimer > 25) {
                    this.strafeClockwise = !this.strafeClockwise;
                    this.strafeChangeTimer = 0;
                }
                this.mob.getMoveControl().strafe(0.0F, this.strafeClockwise ? 0.45F : -0.45F);
            }
        }

        // 3. CONTINUACIÓN DE RÁFAGA DE FUEGO (SmallFireball burst)
        if (this.queenFireballBurstRemaining > 0) {
            this.faceTargetDirectly(target);
            this.queenFireballBurstInterval--;
            if (this.queenFireballBurstInterval <= 0) {
                if (!obstructed) {
                    this.queenFireballBurstInterval = 6;
                    this.queenFireballBurstRemaining--;
                    this.castSingleBlazeFireball(serverLevel, target);
                } else {
                    // Si la línea se obstruyó durante la ráfaga, strafea para despejar el tiro antes de soltar la siguiente bola
                    this.mob.getNavigation().stop();
                    this.faceTargetDirectly(target);
                    this.mob.getMoveControl().strafe(0.0F, this.strafeClockwise ? 0.8F : -0.8F);
                }
            }
            return;
        }

        // 4. CANALIZACIÓN DEL RAYO DEL GUARDIÁN DEL OCÉANO
        if (this.queenBeamChannelTicks > 0) {
            this.queenBeamChannelTicks++;
            this.faceTargetDirectly(target);
            if (isCreeper) {
                this.mob.getMoveControl().strafe(dist < 12.0D ? -0.85F : -0.35F, this.strafeClockwise ? 0.25F : -0.25F);
            }

            // Efecto visual y sonoro denso del rayo del guardián
            Vec3 from = this.mob.getEyePosition().add(0.0D, -0.2D, 0.0D);
            Vec3 to = target.getBoundingBox().getCenter();
            Vec3 beamVec = to.subtract(from);
            double beamLen = beamVec.length();
            Vec3 beamDir = beamVec.normalize();

            int steps = (int) (beamLen * 3.5D);
            for (int i = 0; i <= steps; i++) {
                double progress = (double) i / (double) steps;
                double px = from.x + beamDir.x * (progress * beamLen);
                double py = from.y + beamDir.y * (progress * beamLen);
                double pz = from.z + beamDir.z * (progress * beamLen);
                serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, px, py, pz, 1, 0.02D, 0.02D, 0.02D, 0.0D);
                if (i % 3 == 0) {
                    serverLevel.sendParticles(ParticleTypes.GLOW, px, py, pz, 1, 0.03D, 0.03D, 0.03D, 0.0D);
                }
                if (i % 5 == 0) {
                    serverLevel.sendParticles(ParticleTypes.NAUTILUS, px, py, pz, 1, 0.05D, 0.05D, 0.05D, 0.0D);
                }
            }

            if (this.queenBeamChannelTicks % 5 == 0) {
                float pitch = 0.85F + (this.queenBeamChannelTicks / 20.0F) * 0.75F;
                serverLevel.playSound(null, this.mob.getX(), this.mob.getY(), this.mob.getZ(),
                        SoundEvents.GUARDIAN_ATTACK, this.mob.getSoundSource(), 1.0F, pitch);
            }

            // Culminación del rayo: Impacto y explosión mágica sincronizada al finalizar la animación (20 ticks / 1.0 segundo)
            if (this.queenBeamChannelTicks >= 20) {
                this.mob.stopTriggeredAnim("attack", "magic_laser");
                this.queenBeamChannelTicks = 0;
                this.queenSpellCooldown = 25; // Cooldown post-rayo más dinámico

                boolean isEmpress = isQueen && magicTier >= 4;
                float laserDamage = isEmpress ? 14.0F : 9.0F;

                boolean wasAlive = target.isAlive();
                target.hurtServer(serverLevel, this.mob.damageSources().indirectMagic(this.mob, this.mob), laserDamage);
                if (isEmpress) {
                    target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 2, false, true));
                }
                if (wasAlive && (!target.isAlive() || target.getHealth() <= 0.0F)) {
                    this.mob.onSlainTargetDrops(serverLevel, target);
                }

                serverLevel.playSound(null, target.getX(), target.getY(), target.getZ(),
                        SoundEvents.ELDER_GUARDIAN_CURSE, this.mob.getSoundSource(), 1.2F, 1.3F);
                serverLevel.playSound(null, target.getX(), target.getY(), target.getZ(),
                        SoundEvents.TRIDENT_THUNDER.value(), this.mob.getSoundSource(), 1.0F, 1.4F);
                serverLevel.sendParticles(ParticleTypes.EXPLOSION, target.getX(), target.getY() + 1.0D, target.getZ(), isEmpress ? 4 : 2, 0.2D, 0.2D, 0.2D, 0.0D);
                serverLevel.sendParticles(ParticleTypes.SONIC_BOOM, target.getX(), target.getY() + 1.0D, target.getZ(), isEmpress ? 2 : 1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
            return;
        }

        // 5. SELECCIÓN Y LANZAMIENTO DE HECHIZOS OFENSIVOS
        if (this.queenSpellCooldown > 0) {
            this.queenSpellCooldown--;
            return;
        }

        if (!canSee) {
            if (isCreeper && dist <= 20.0D) {
                this.mob.getNavigation().stop();
                this.faceTargetDirectly(target);
                this.mob.getMoveControl().strafe(-0.3F, this.strafeClockwise ? 0.85F : -0.85F);
            } else {
                this.mob.getNavigation().moveTo(target, 1.25D);
                this.faceTargetDirectly(target);
            }
            return;
        }

        // A. Defensa ante invasión de distancia cercana (< 4.0 bloques, o si es Creeper a <= 6.0 bloques)
        if (dist <= 4.0D || (isCreeper && dist <= 6.0D)) {
            this.faceTargetDirectly(target);
            if (magicTier >= 3) {
                this.castEvokerFangsRing(serverLevel, magicTier >= 4 ? 12 : 8);
                this.queenSpellCooldown = 26;
            } else if (magicTier == 2) {
                this.castBlazeFireAttack(serverLevel, target, dist);
                this.queenSpellCooldown = 28;
            } else {
                this.castArcanePush(serverLevel, target);
                this.queenSpellCooldown = 28;
            }
            return;
        }

        // Si la línea de tiro está obstruida, no lanzar hechizos direccionales; buscar ángulo despejado primero
        if (obstructed) {
            return;
        }

        // B. Rango de combate medio/largo con ángulo despejado según Tier mágico
        this.faceTargetDirectly(target);
        if (magicTier == 1) {
            // Tier 1 (Novicia / Princesa): Disparo individual certero de bola de fuego mágica
            this.castSingleBlazeFireball(serverLevel, target);
            this.queenSpellCooldown = 32;
        } else if (magicTier == 2) {
            // Tier 2 (Maga / Reina): Ráfaga de fuego Blaze y disparo rápido
            if (this.mob.getRandom().nextFloat() < 0.65F) {
                this.castBlazeFireAttack(serverLevel, target, dist);
            } else {
                this.castSingleBlazeFireball(serverLevel, target);
            }
            this.queenSpellCooldown = 28;
        } else if (magicTier == 3) {
            // Tier 3 (Bruja / Gran Reina): Colmillos en hilera, ráfagas ígneas y maleficios arcanos
            float roll = this.mob.getRandom().nextFloat();
            if (roll < 0.40F && dist <= 16.0D) {
                this.castEvokerFangsLine(serverLevel, target, dist);
            } else if (roll < 0.75F) {
                this.castBlazeFireAttack(serverLevel, target, dist);
            } else {
                this.castArcaneCurse(serverLevel, target);
            }
            this.queenSpellCooldown = 26;
        } else {
            // Tier 4 (Hechicera / Emperatriz): Arsenal completo con Rayo del Guardián del Océano
            float roll = this.mob.getRandom().nextFloat();
            if (roll < 0.35F && dist >= 4.0D && dist <= 22.0D) {
                this.queenBeamChannelTicks = 1;
                this.mob.triggerMagicLaserAnimation();
                serverLevel.playSound(null, this.mob.getX(), this.mob.getY(), this.mob.getZ(),
                        SoundEvents.GUARDIAN_ATTACK, this.mob.getSoundSource(), 1.0F, 0.8F);
            } else if (roll < 0.70F && dist <= 16.0D) {
                this.castEvokerFangsLine(serverLevel, target, dist);
                this.queenSpellCooldown = 24;
            } else {
                this.castBlazeFireAttack(serverLevel, target, dist);
                this.queenSpellCooldown = 26;
            }
        }
    }

    private void castArcanePush(ServerLevel serverLevel, LivingEntity target) {
        this.faceTargetDirectly(target);
        Vec3 dir = target.position().subtract(this.mob.position()).normalize();
        target.push(dir.x * 0.9D, 0.32D, dir.z * 0.9D);
        target.syncVelocity = true;
        boolean wasAlive = target.isAlive();
        target.hurtServer(serverLevel, this.mob.damageSources().indirectMagic(this.mob, this.mob), 2.5F);
        if (wasAlive && (!target.isAlive() || target.getHealth() <= 0.0F)) {
            this.mob.onSlainTargetDrops(serverLevel, target);
        }
        serverLevel.playSound(null, this.mob.getX(), this.mob.getY(), this.mob.getZ(),
                SoundEvents.WIND_CHARGE_BURST.value(), this.mob.getSoundSource(), 1.0F, 1.2F);
        serverLevel.sendParticles(ParticleTypes.CLOUD,
                this.mob.getX() + dir.x * 0.6D, this.mob.getY() + 0.8D, this.mob.getZ() + dir.z * 0.6D,
                12, dir.x * 0.3D, 0.1D, dir.z * 0.3D, 0.1D);
        serverLevel.sendParticles(ParticleTypes.ENCHANT,
                target.getX(), target.getY() + 0.8D, target.getZ(),
                10, 0.3D, 0.3D, 0.3D, 0.05D);
    }

    private void castArcaneCurse(ServerLevel serverLevel, LivingEntity target) {
        this.faceTargetDirectly(target);
        this.mob.triggerMagicFangLineaAnimation();
        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 0, false, true));
        target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 120, 0, false, true));
        boolean wasAlive = target.isAlive();
        target.hurtServer(serverLevel, this.mob.damageSources().indirectMagic(this.mob, this.mob), 3.5F);
        if (wasAlive && (!target.isAlive() || target.getHealth() <= 0.0F)) {
            this.mob.onSlainTargetDrops(serverLevel, target);
        }
        serverLevel.playSound(null, target.getX(), target.getY(), target.getZ(),
                SoundEvents.ELDER_GUARDIAN_CURSE, this.mob.getSoundSource(), 0.6F, 1.6F);
        serverLevel.sendParticles(ParticleTypes.WITCH,
                target.getX(), target.getY() + 1.0D, target.getZ(),
                18, 0.4D, 0.4D, 0.4D, 0.05D);
    }

    private void castEvokerFangsRing(ServerLevel serverLevel, int fangCount) {
        LivingEntity target = this.mob.getTarget();
        if (target != null && target.isAlive()) {
            this.faceTargetDirectly(target);
        }
        this.mob.triggerMagicFangCirculoAnimation();
        serverLevel.playSound(null, this.mob.getX(), this.mob.getY(), this.mob.getZ(),
                SoundEvents.EVOKER_PREPARE_ATTACK, this.mob.getSoundSource(), 1.0F, 1.2F);
        serverLevel.sendParticles(ParticleTypes.ENCHANT,
                this.mob.getX(), this.mob.getY() + 0.8D, this.mob.getZ(),
                16, 0.4D, 0.4D, 0.4D, 0.2D);

        for (int i = 0; i < fangCount; i++) {
            float angle = (float) (i * 2.0D * Math.PI / fangCount);
            double fx = this.mob.getX() + Math.cos(angle) * (fangCount > 8 ? 2.5D : 2.2D);
            double fz = this.mob.getZ() + Math.sin(angle) * (fangCount > 8 ? 2.5D : 2.2D);
            BlockPos targetGround = serverLevel.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(fx, this.mob.getY(), fz));
            double fy = targetGround.getY();
            EvokerFangs fangs = new EvokerFangs(serverLevel, fx, fy, fz, (float) Math.toDegrees(angle), 1, this.mob);
            serverLevel.addFreshEntity(fangs);
        }
    }

    private void castEvokerFangsLine(ServerLevel serverLevel, LivingEntity target, double dist) {
        this.faceTargetDirectly(target);
        this.mob.triggerMagicFangLineaAnimation();
        serverLevel.playSound(null, this.mob.getX(), this.mob.getY(), this.mob.getZ(),
                SoundEvents.EVOKER_PREPARE_ATTACK, this.mob.getSoundSource(), 1.0F, 1.0F);
        serverLevel.sendParticles(ParticleTypes.WITCH,
                this.mob.getX(), this.mob.getY() + 1.2D, this.mob.getZ(),
                14, 0.3D, 0.4D, 0.3D, 0.1D);

        double dx = target.getX() - this.mob.getX();
        double dz = target.getZ() - this.mob.getZ();
        double length = Math.max(0.1D, Math.sqrt(dx * dx + dz * dz));
        double nx = dx / length;
        double nz = dz / length;
        float yaw = (float) (Mth.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F;

        int fangCount = Math.min(12, Math.max(4, (int) dist + 2));
        for (int i = 1; i <= fangCount; i++) {
            double fx = this.mob.getX() + nx * (i * 1.35D);
            double fz = this.mob.getZ() + nz * (i * 1.35D);
            BlockPos targetGround = serverLevel.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(fx, this.mob.getY(), fz));
            double fy = targetGround.getY();
            EvokerFangs fangs = new EvokerFangs(serverLevel, fx, fy, fz, yaw, i, this.mob);
            serverLevel.addFreshEntity(fangs);
        }
    }

    private void castBlazeFireAttack(ServerLevel serverLevel, LivingEntity target, double dist) {
        this.faceTargetDirectly(target);
        this.mob.triggerMagicFireAnimation();
        // Exhalación de llamarada frontal con sonido de Blaze
        serverLevel.playSound(null, this.mob.getX(), this.mob.getY(), this.mob.getZ(),
                SoundEvents.BLAZE_SHOOT, this.mob.getSoundSource(), 1.0F, 1.0F / (this.mob.getRandom().nextFloat() * 0.4F + 0.8F));

        Vec3 eye = this.mob.getEyePosition().add(0.0D, -0.1D, 0.0D);
        Vec3 dir = target.getBoundingBox().getCenter().subtract(eye).normalize();

        // Partículas cónicas de fuego exhalado
        for (int i = 0; i < 15; i++) {
            double spreadX = (this.mob.getRandom().nextDouble() - 0.5D) * 0.3D;
            double spreadY = (this.mob.getRandom().nextDouble() - 0.5D) * 0.3D;
            double spreadZ = (this.mob.getRandom().nextDouble() - 0.5D) * 0.3D;
            serverLevel.sendParticles(ParticleTypes.FLAME,
                    eye.x + dir.x * 0.5D, eye.y + dir.y * 0.5D, eye.z + dir.z * 0.5D,
                    1, dir.x * 0.4D + spreadX, dir.y * 0.4D + spreadY, dir.z * 0.4D + spreadZ, 0.05D);
        }

        // Si está a corta distancia (< 6 bloques), la llamarada prende fuego al enemigo y daña inmediatamente
        if (dist < 6.0D) {
            target.igniteForSeconds(4.0F);
            boolean wasAlive = target.isAlive();
            target.hurtServer(serverLevel, this.mob.damageSources().inFire(), 4.0F);
            if (wasAlive && (!target.isAlive() || target.getHealth() <= 0.0F)) {
                this.mob.onSlainTargetDrops(serverLevel, target);
            }
        }

        // Iniciar ráfaga de 3 SmallFireball (estilo Blaze)
        this.queenFireballBurstRemaining = 3;
        this.queenFireballBurstInterval = 0; // El primero sale de inmediato
    }

    private void castSingleBlazeFireball(ServerLevel serverLevel, LivingEntity target) {
        this.faceTargetDirectly(target);
        Vec3 eye = this.mob.getEyePosition().add(0.0D, -0.15D, 0.0D);
        Vec3 targetPos = target.getBoundingBox().getCenter();
        Vec3 dir = targetPos.subtract(eye).normalize().scale(0.75D);

        // Pequeña dispersión para naturalidad
        double sx = (this.mob.getRandom().nextDouble() - 0.5D) * 0.06D;
        double sy = (this.mob.getRandom().nextDouble() - 0.5D) * 0.06D;
        double sz = (this.mob.getRandom().nextDouble() - 0.5D) * 0.06D;
        Vec3 motion = dir.add(sx, sy, sz);

        SmallFireball fireball = new SmallFireball(serverLevel, this.mob, motion);
        fireball.setPos(eye.x + dir.x * 0.5D, eye.y, eye.z + dir.z * 0.5D);
        serverLevel.addFreshEntity(fireball);

        serverLevel.playSound(null, this.mob.getX(), this.mob.getY(), this.mob.getZ(),
                SoundEvents.BLAZE_SHOOT, this.mob.getSoundSource(), 0.9F, 1.1F);
        serverLevel.sendParticles(ParticleTypes.FLAME, eye.x, eye.y, eye.z, 6, 0.1D, 0.1D, 0.1D, 0.05D);
    }

    private void faceTargetDirectly(LivingEntity target) {
        double dx = target.getX() - this.mob.getX();
        double dy = target.getEyeY() - this.mob.getEyeY();
        double dz = target.getZ() - this.mob.getZ();
        double horizDist = Math.sqrt(dx * dx + dz * dz);
        if (horizDist > 0.0001D) {
            float targetYaw = (float) (Mth.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F;
            float targetPitch = (float) (-(Mth.atan2(dy, horizDist) * (180.0D / Math.PI)));
            this.mob.setYRot(targetYaw);
            this.mob.setYBodyRot(targetYaw);
            this.mob.setYHeadRot(targetYaw);
            this.mob.setXRot(targetPitch);
        }
        this.mob.getLookControl().setLookAt(target, 100.0F, 100.0F);
    }

    private boolean isLineOfFireObstructed(LivingEntity target) {
        Vec3 eyePos = this.mob.getEyePosition();
        Vec3 targetCenter = target.getBoundingBox().getCenter();
        Vec3 ray = targetCenter.subtract(eyePos);
        double rayDist = ray.length();
        if (rayDist < 1.2D) {
            return false;
        }

        double minX = Math.min(eyePos.x, targetCenter.x) - 1.2D;
        double minY = Math.min(eyePos.y, targetCenter.y) - 1.2D;
        double minZ = Math.min(eyePos.z, targetCenter.z) - 1.2D;
        double maxX = Math.max(eyePos.x, targetCenter.x) + 1.2D;
        double maxY = Math.max(eyePos.y, targetCenter.y) + 1.2D;
        double maxZ = Math.max(eyePos.z, targetCenter.z) + 1.2D;
        AABB searchBox = new AABB(minX, minY, minZ, maxX, maxY, maxZ);

        List<LivingEntity> potentialBlockers = this.mob.level().getEntitiesOfClass(LivingEntity.class, searchBox,
                e -> e != this.mob && e != target && e.isAlive() && e.getHealth() > 0.0F && !e.isSpectator() && !e.isPassengerOfSameVehicle(this.mob));

        double rayDistSq = rayDist * rayDist;

        for (LivingEntity blocker : potentialBlockers) {
            AABB blockerBox = blocker.getBoundingBox().inflate(0.25D);
            if (blockerBox.clip(eyePos, targetCenter).isPresent()) {
                return true;
            }

            Vec3 bCenter = blocker.getBoundingBox().getCenter();
            Vec3 toBlocker = bCenter.subtract(eyePos);
            double dot = toBlocker.x * ray.x + toBlocker.y * ray.y + toBlocker.z * ray.z;
            double t = dot / rayDistSq;
            if (t > 0.06D && t < 0.94D) {
                Vec3 projection = eyePos.add(ray.scale(t));
                double distSq = bCenter.distanceToSqr(projection);
                double halfW = blocker.getBbWidth() * 0.5D + 0.35D;
                if (distSq <= halfW * halfW) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isRangedWeapon(ItemStack stack) {
        if (stack.isEmpty()) return false;
        return stack.getItem() instanceof BowItem || stack.getItem() instanceof CrossbowItem;
    }

    private static boolean isMace(ItemStack stack) {
        if (stack.isEmpty()) return false;
        return stack.getItem() instanceof MaceItem || stack.is(ItemTags.MACE_ENCHANTABLE);
    }

    private static boolean isTrident(ItemStack stack) {
        if (stack.isEmpty()) return false;
        return stack.getItem() instanceof TridentItem || stack.getItem().getDescriptionId().toLowerCase().contains("trident");
    }

    private static boolean isSpear(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.has(DataComponents.KINETIC_WEAPON) || stack.is(ItemTags.SPEARS)) {
            return true;
        }
        String id = stack.getItem().getDescriptionId().toLowerCase();
        return id.contains("spear") || id.contains("lance") || id.contains("lanza");
    }

    private void tickAlchemistCombatSupport(LivingEntity target, double dist) {
        if (this.alchemistPotionCooldown > 0) {
            this.alchemistPotionCooldown--;
            return;
        }

        Level level = this.mob.level();
        if (!(level instanceof ServerLevel)) return;

        // 1. Prioridad: Sanar aliada cercana en peligro crítico (< 40% HP)
        List<KoboldGirlEntity> woundedAllies = level.getEntitiesOfClass(
                KoboldGirlEntity.class,
                this.mob.getBoundingBox().inflate(12.0D, 4.0D, 12.0D),
                k -> k != this.mob && k.isAlive()
                        && (this.mob.getTribeName().equals(k.getTribeName()) || (this.mob.isOwned() && k.isOwned()))
                        && k.getHealth() <= k.getMaxHealth() * 0.40F
        );

        if (!woundedAllies.isEmpty()) {
            KoboldGirlEntity ally = woundedAllies.get(0);
            int healSlot = this.findSplashPotionInInventory(true);
            if (healSlot != -1) {
                ItemStack potionStack = this.mob.getInventory().removeItem(healSlot, 1);
                ThrownSplashPotion thrown = new ThrownSplashPotion(level, this.mob, potionStack);
                double dx = ally.getX() - this.mob.getX();
                double dy = ally.getY(0.5D) - this.mob.getEyeY();
                double dz = ally.getZ() - this.mob.getZ();
                thrown.shoot(dx, dy + 0.3D, dz, 0.75F, 1.0F);
                level.addFreshEntity(thrown);

                this.mob.playSound(SoundEvents.SPLASH_POTION_THROW, 1.0F, 1.0F);
                this.alchemistPotionCooldown = 80; // 4s cooldown
                return;
            }
        }

        // 2. Apoyo ofensivo si el enemigo está a distancia media (4m a 12m)
        if (dist >= 4.0D && dist <= 12.0D) {
            int harmSlot = this.findSplashPotionInInventory(false);
            if (harmSlot != -1) {
                ItemStack potionStack = this.mob.getInventory().removeItem(harmSlot, 1);
                ThrownSplashPotion thrown = new ThrownSplashPotion(level, this.mob, potionStack);
                double dx = target.getX() - this.mob.getX();
                double dy = target.getY(0.5D) - this.mob.getEyeY();
                double dz = target.getZ() - this.mob.getZ();
                thrown.shoot(dx, dy + 0.3D, dz, 0.75F, 1.0F);
                level.addFreshEntity(thrown);

                this.mob.playSound(SoundEvents.SPLASH_POTION_THROW, 1.0F, 1.0F);
                this.alchemistPotionCooldown = 100; // 5s cooldown
            }
        }
    }

    private int findSplashPotionInInventory(boolean beneficial) {
        Container inv = this.mob.getInventory();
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
