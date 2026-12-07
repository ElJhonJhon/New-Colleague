package com.newcolleague.mod.item;

import com.geckolib.animatable.GeoItem;
import com.geckolib.animatable.SingletonGeoAnimatable;
import com.geckolib.animatable.client.GeoRenderProvider;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.renderer.GeoItemRenderer;
import com.geckolib.util.GeckoLibUtil;
import com.newcolleague.mod.entity.KoboldGirlEntity;
import com.newcolleague.mod.entity.ModItems;
import com.newcolleague.mod.entity.boss.AbstractBossBeastEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

public class BaculoItem extends Item implements GeoItem {

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private static final RawAnimation IDLE_ANIM = RawAnimation.begin().thenLoop("idle");

    public BaculoItem(Properties properties) {
        super(properties);
        SingletonGeoAnimatable.registerSyncedAnimatable(this);
    }

    public static int getStaffLevel(ItemStack stack) {
        if (stack.isEmpty()) return 1;
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData != null) {
            CompoundTag tag = customData.copyTag();
            return Math.max(1, tag.getInt("BaculoLevel").orElse(1));
        }
        return 1;
    }

    public static void setStaffLevel(ItemStack stack, int level) {
        if (stack.isEmpty()) return;
        int clamped = Math.max(1, Math.min(7, level));
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putInt("BaculoLevel", clamped);
        });
    }

    public static BaculoTier getStaffTier(ItemStack stack) {
        return BaculoTier.byLevel(getStaffLevel(stack));
    }

    public static boolean hasQueenSoul(ItemStack stack) {
        if (stack.isEmpty()) return false;
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData != null) {
            CompoundTag tag = customData.copyTag();
            return tag.getBoolean("HasQueenSoul").orElse(false);
        }
        return false;
    }

    public static String getQueenSoulRank(ItemStack stack) {
        if (stack.isEmpty()) return "Princesa";
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData != null) {
            CompoundTag tag = customData.copyTag();
            String rank = tag.getString("QueenSoulRank").orElse("");
            if (!rank.isEmpty()) return rank;
            String legacyName = tag.getString("QueenSoulName").orElse("");
            if (legacyName.startsWith("Emperatriz")) return "Emperatriz";
            if (legacyName.startsWith("Gran Reina")) return "Gran Reina";
            if (legacyName.startsWith("Reina")) return "Reina";
            if (legacyName.startsWith("Princesa")) return "Princesa";
        }
        return "Reina";
    }

    public static int getQueenSoulTier(ItemStack stack) {
        if (stack.isEmpty()) return 1;
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData != null) {
            CompoundTag tag = customData.copyTag();
            return Math.max(1, tag.getInt("QueenSoulTier").orElse(1));
        }
        return 1;
    }

    public static String getQueenSoulName(ItemStack stack) {
        if (stack.isEmpty()) return "";
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData != null) {
            CompoundTag tag = customData.copyTag();
            return tag.getString("QueenSoulName").orElse("");
        }
        return "";
    }

    public static Component rankStringToComponent(String rank) {
        if (rank == null || rank.isEmpty()) return Component.translatable("newcolleaguemod.rank.princess");
        boolean survivor = rank.contains("Sobreviviente") || rank.contains("Survivor");
        Component base;
        if (rank.startsWith("Emperatriz") || rank.startsWith("Empress")) {
            base = Component.translatable("newcolleaguemod.rank.empress");
        } else if (rank.startsWith("Gran Reina") || rank.startsWith("Great Queen")) {
            base = Component.translatable("newcolleaguemod.rank.great_queen");
        } else if (rank.startsWith("Reina") || rank.startsWith("Queen")) {
            base = Component.translatable("newcolleaguemod.rank.queen");
        } else {
            base = Component.translatable("newcolleaguemod.rank.princess");
        }
        return survivor ? Component.translatable("newcolleaguemod.rank.survivor_format", base) : base;
    }

    public static Component getQueenSoulRankComponent(ItemStack stack) {
        return rankStringToComponent(getQueenSoulRank(stack));
    }

    public static Component getQueenSoulDisplayComponent(ItemStack stack) {
        String rank = getQueenSoulRank(stack);
        String name = getQueenSoulName(stack);
        Component rankComp = rankStringToComponent(rank);
        if (name.isEmpty()) return rankComp;
        if ((name.startsWith("Princesa") || name.startsWith("Reina") || name.startsWith("Gran Reina") || name.startsWith("Emperatriz")) && name.contains(" (")) {
            return Component.literal(name);
        }
        return Component.translatable("newcolleaguemod.rank.with_name", rankComp, name);
    }

    public static String getQueenSoulDisplayName(ItemStack stack) {
        String rank = getQueenSoulRank(stack);
        String name = getQueenSoulName(stack);
        if (name.isEmpty()) return rank;
        if ((name.startsWith("Princesa") || name.startsWith("Reina") || name.startsWith("Gran Reina") || name.startsWith("Emperatriz")) && name.contains(" (")) {
            return name;
        }
        return rank + " " + name;
    }

    public static String getQueenSoulTribe(ItemStack stack) {
        if (stack.isEmpty()) return "";
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData != null) {
            CompoundTag tag = customData.copyTag();
            return tag.getString("QueenSoulTribe").orElse("");
        }
        return "";
    }

    public static void setStaffQueenSoul(ItemStack stack, String queenName, String tribeName) {
        setStaffQueenSoul(stack, "Reina", queenName, tribeName, 2);
    }

    public static void setStaffQueenSoul(ItemStack stack, String queenRank, String queenName, String tribeName, int queenTierLevel) {
        if (stack.isEmpty()) return;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putBoolean("HasQueenSoul", true);
            tag.putString("QueenSoulRank", (queenRank != null && !queenRank.isEmpty()) ? queenRank : "Princesa");
            tag.putString("QueenSoulName", queenName != null ? queenName : "");
            tag.putString("QueenSoulTribe", tribeName != null ? tribeName : "");
            tag.putInt("QueenSoulTier", Math.max(1, queenTierLevel));
        });
    }

    public static void clearStaffQueenSoul(ItemStack stack) {
        if (stack.isEmpty()) return;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putBoolean("HasQueenSoul", false);
            tag.putString("QueenSoulRank", "");
            tag.putString("QueenSoulName", "");
            tag.putString("QueenSoulTribe", "");
            tag.remove("QueenSoulTier");
        });
    }

    public static boolean hasCorruptedEssence(ItemStack stack) {
        if (stack.isEmpty()) return false;
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData != null) {
            CompoundTag tag = customData.copyTag();
            return tag.getBoolean("HasCorruptedEssence").orElse(false);
        }
        return false;
    }

    public static @Nullable UUID getCorruptedKoboldUUID(ItemStack stack) {
        if (stack.isEmpty()) return null;
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData != null) {
            CompoundTag tag = customData.copyTag();
            String uuidStr = tag.getStringOr("CorruptedKoboldUUID", "");
            if (!uuidStr.isEmpty()) {
                try {
                    return UUID.fromString(uuidStr);
                } catch (IllegalArgumentException ignored) {}
            }
        }
        return null;
    }

    public static String getCorruptedKoboldName(ItemStack stack) {
        if (stack.isEmpty()) return "";
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData != null) {
            CompoundTag tag = customData.copyTag();
            return tag.getStringOr("CorruptedKoboldName", "");
        }
        return "";
    }

    public static void setStaffCorruptedEssence(ItemStack stack, UUID koboldUUID, String koboldName) {
        if (stack.isEmpty()) return;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putBoolean("HasCorruptedEssence", true);
            tag.putString("CorruptedKoboldUUID", koboldUUID != null ? koboldUUID.toString() : "");
            tag.putString("CorruptedKoboldName", koboldName != null ? koboldName : "");
        });
    }

    public static void clearStaffCorruptedEssence(ItemStack stack) {
        if (stack.isEmpty()) return;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putBoolean("HasCorruptedEssence", false);
            tag.remove("CorruptedKoboldUUID");
            tag.remove("CorruptedKoboldName");
        });
    }

    public static boolean upgradePlayerStaff(Player player, int targetLevel) {
        boolean upgraded = false;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(ModItems.BACULO.get())) {
                int currentLevel = getStaffLevel(stack);
                if (currentLevel < targetLevel) {
                    setStaffLevel(stack, targetLevel);
                    upgraded = true;
                }
            }
        }

        // Registrar progreso persistente en el jugador para auto-sincronizar báculos futuros
        CompoundTag persistent = player.getPersistentData();
        int currentUnlocked = persistent.getInt("UnlockedBaculoLevel").orElse(1);
        boolean unlockedNew = targetLevel > currentUnlocked;
        if (unlockedNew) {
            persistent.putInt("UnlockedBaculoLevel", targetLevel);
        }

        if (upgraded || unlockedNew) {
            BaculoTier tier = BaculoTier.byLevel(targetLevel);
            player.sendSystemMessage(Component.translatable("newcolleaguemod.msg.baculo.upgraded_prefix")
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                    .append(Component.translatable("newcolleaguemod.msg.baculo.upgraded_body",
                            tier.getDisplayNameComponent().copy().withStyle(tier.getFormatting(), ChatFormatting.BOLD),
                            targetLevel)
                            .withStyle(ChatFormatting.YELLOW)));

            if (player.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, player.getX(), player.getY() + 1.2D, player.getZ(), 40, 0.5D, 0.5D, 0.5D, 0.15D);
                sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getY() + 1.4D, player.getZ(), 20, 0.4D, 0.4D, 0.4D, 0.05D);
                sl.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0F, 1.0F);
                sl.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.9F, 1.2F);
            }
        }
        return upgraded || unlockedNew;
    }

    public static boolean isShield(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof ShieldItem;
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity entity, @Nullable EquipmentSlot slot) {
        super.inventoryTick(stack, level, entity, slot);
        if (entity instanceof Player player) {
            CompoundTag persistent = player.getPersistentData();
            int unlocked = persistent.getInt("UnlockedBaculoLevel").orElse(1);
            int current = getStaffLevel(stack);
            if (current < unlocked) {
                setStaffLevel(stack, unlocked);
            }
        }
    }

    @Override
    public Component getName(ItemStack stack) {
        BaculoTier tier = getStaffTier(stack);
        if (tier.getLevel() > 1) {
            return super.getName(stack).copy()
                    .append(Component.literal(" - ").append(tier.getDisplayNameComponent()).withStyle(tier.getFormatting()));
        }
        return super.getName(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltipOutput, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltipOutput, flag);
        BaculoTier tier = getStaffTier(stack);

        tooltipOutput.accept(Component.translatable("newcolleaguemod.tooltip.baculo.level", tier.getLevel(), tier.getDisplayNameComponent())
                .withStyle(tier.getFormatting(), ChatFormatting.BOLD));

        switch (tier.getLevel()) {
            case 1 -> {
                tooltipOutput.accept(Component.translatable("newcolleaguemod.tooltip.baculo.tier1.power")
                        .withStyle(ChatFormatting.GRAY));
                tooltipOutput.accept(Component.translatable("newcolleaguemod.tooltip.baculo.tier1.sync")
                        .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            }
            case 2 -> {
                tooltipOutput.accept(Component.translatable("newcolleaguemod.tooltip.baculo.tier2.power")
                        .withStyle(ChatFormatting.GREEN));
                tooltipOutput.accept(Component.translatable("newcolleaguemod.tooltip.baculo.tier2.sync")
                        .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            }
            case 3 -> {
                tooltipOutput.accept(Component.translatable("newcolleaguemod.tooltip.baculo.tier3.power")
                        .withStyle(ChatFormatting.GOLD));
                tooltipOutput.accept(Component.translatable("newcolleaguemod.tooltip.baculo.tier3.sync")
                        .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            }
            case 4 -> {
                tooltipOutput.accept(Component.translatable("newcolleaguemod.tooltip.baculo.tier4.power")
                        .withStyle(ChatFormatting.WHITE));
                tooltipOutput.accept(Component.translatable("newcolleaguemod.tooltip.baculo.tier4.sync")
                        .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            }
            case 5 -> {
                tooltipOutput.accept(Component.translatable("newcolleaguemod.tooltip.baculo.tier5.power")
                        .withStyle(ChatFormatting.YELLOW));
                tooltipOutput.accept(Component.translatable("newcolleaguemod.tooltip.baculo.tier5.sync")
                        .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            }
            case 6 -> {
                tooltipOutput.accept(Component.translatable("newcolleaguemod.tooltip.baculo.tier6.power")
                        .withStyle(ChatFormatting.AQUA));
                tooltipOutput.accept(Component.translatable("newcolleaguemod.tooltip.baculo.tier6.sync")
                        .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            }
            case 7 -> {
                tooltipOutput.accept(Component.translatable("newcolleaguemod.tooltip.baculo.tier7.power")
                        .withStyle(ChatFormatting.DARK_PURPLE));
                tooltipOutput.accept(Component.translatable("newcolleaguemod.tooltip.baculo.tier7.sync")
                        .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            }
        }

        if (hasQueenSoul(stack)) {
            Component soulDisplay = getQueenSoulDisplayComponent(stack);
            String tName = getQueenSoulTribe(stack);
            tooltipOutput.accept(Component.translatable("newcolleaguemod.tooltip.baculo.queen_soul", soulDisplay, tName)
                    .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
            tooltipOutput.accept(Component.translatable("newcolleaguemod.tooltip.baculo.queen_soul_hint")
                    .withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.ITALIC));
        }

        if (hasCorruptedEssence(stack)) {
            String kName = getCorruptedKoboldName(stack);
            tooltipOutput.accept(Component.translatable("newcolleaguemod.tooltip.baculo.corrupted", kName)
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
            tooltipOutput.accept(Component.translatable("newcolleaguemod.tooltip.baculo.corrupted_hint")
                    .withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC));
        }
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }

        ItemStack offhand = player.getOffhandItem();
        // Si tiene un escudo en la mano secundaria, dejamos pasar para que se active primero el escudo
        if (isShield(offhand)) {
            return InteractionResult.PASS;
        }

        ItemStack mainHand = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(mainHand)) {
            return InteractionResult.FAIL;
        }

        // Si la mano secundaria tiene cualquier otro ítem (bloques, armas, herramientas),
        // el báculo toma prioridad y comienza a cargarse, bloqueando el uso del ítem secundario.
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player != null && context.getHand() == InteractionHand.MAIN_HAND) {
            ItemStack offhand = player.getOffhandItem();
            if (isShield(offhand)) {
                return InteractionResult.PASS;
            }
            return this.use(context.getLevel(), player, context.getHand());
        }
        return super.useOn(context);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 72000;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.SPEAR;
    }

    @Override
    public void onUseTick(Level level, LivingEntity livingEntity, ItemStack stack, int count) {
        int ticksUsed = this.getUseDuration(stack, livingEntity) - count;
        BaculoTier tier = getStaffTier(stack);

        if (level.isClientSide()) {
            if (ticksUsed % 4 == 0) {
                level.addParticle(
                        ParticleTypes.HAPPY_VILLAGER,
                        livingEntity.getX() + (level.getRandom().nextDouble() - 0.5) * 0.8,
                        livingEntity.getY() + 0.5 + level.getRandom().nextDouble() * 0.8,
                        livingEntity.getZ() + (level.getRandom().nextDouble() - 0.5) * 0.8,
                        0, 0.05, 0
                );
                if (tier.getLevel() >= 2) {
                    level.addParticle(
                            ParticleTypes.ENCHANT,
                            livingEntity.getX() + (level.getRandom().nextDouble() - 0.5) * 0.9,
                            livingEntity.getY() + 0.6 + level.getRandom().nextDouble() * 0.9,
                            livingEntity.getZ() + (level.getRandom().nextDouble() - 0.5) * 0.9,
                            0, 0.1, 0
                    );
                }
            }
        }

        if (ticksUsed == 30) {
            if (!level.isClientSide()) {
                int staffLevel = tier.getLevel();
                int amplifier = tier.getRegenAmplifier();

                if (staffLevel >= 2) {
                    double radius = (staffLevel >= 4) ? 18.0D : 14.0D;

                    // 1. Efectos al Líder (Jugador)
                    livingEntity.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, amplifier));
                    if (staffLevel >= 3) {
                        livingEntity.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 200, staffLevel >= 6 ? 1 : 0));
                    }
                    if (staffLevel >= 4) {
                        livingEntity.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 200, staffLevel >= 6 ? 1 : 0));
                    }
                    if (staffLevel >= 5) {
                        livingEntity.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 600, staffLevel >= 7 ? 2 : 1));
                    }
                    if (staffLevel >= 7) {
                        livingEntity.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 1200, 0));
                    }

                    // 2. Efectos en área a súbditas aliadas
                    List<KoboldGirlEntity> nearbyKobolds = level.getEntitiesOfClass(
                            KoboldGirlEntity.class,
                            livingEntity.getBoundingBox().inflate(radius),
                            k -> k.isAlive() && k.isOwnedBy(livingEntity)
                    );
                    for (KoboldGirlEntity kobold : nearbyKobolds) {
                        kobold.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, amplifier));
                        if (staffLevel >= 3) {
                            kobold.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 200, staffLevel >= 6 ? 1 : 0));
                        }
                        if (staffLevel >= 4) {
                            kobold.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 200, staffLevel >= 6 ? 1 : 0));
                        }
                        if (staffLevel >= 5) {
                            kobold.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 600, staffLevel >= 7 ? 2 : 1));
                        }
                        if (staffLevel >= 7) {
                            kobold.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 1200, 0));
                        }

                        if (level instanceof ServerLevel serverLevel) {
                            serverLevel.sendParticles(
                                    ParticleTypes.HEART,
                                    kobold.getX(), kobold.getY() + 1.2D, kobold.getZ(),
                                    8, 0.3D, 0.3D, 0.3D, 0.05D
                            );
                            serverLevel.sendParticles(
                                    ParticleTypes.HAPPY_VILLAGER,
                                    kobold.getX(), kobold.getY() + 1.2D, kobold.getZ(),
                                    6, 0.3D, 0.3D, 0.3D, 0.05D
                            );
                        }
                    }

                    // 3. Nivel 6+ (Diamante): Dominio Titánico - Cura y potencia a Bosses/Bestias domesticadas aliadas (Spike)
                    if (staffLevel >= 6) {
                        List<AbstractBossBeastEntity> nearbyBosses = level.getEntitiesOfClass(
                                AbstractBossBeastEntity.class,
                                livingEntity.getBoundingBox().inflate(radius),
                                b -> b.isAlive() && b.isTame() && b.getOwner() == livingEntity
                        );
                        for (AbstractBossBeastEntity boss : nearbyBosses) {
                            boss.heal(boss.getMaxHealth() * 0.25F);
                            boss.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, amplifier));
                            boss.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 200, 1));
                            boss.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 200, 1));
                            if (staffLevel >= 7) {
                                boss.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 1200, 0));
                            }
                            if (level instanceof ServerLevel serverLevel) {
                                serverLevel.sendParticles(
                                        ParticleTypes.HEART,
                                        boss.getX(), boss.getY() + 2.0D, boss.getZ(),
                                        20, 0.8D, 0.6D, 0.8D, 0.08D
                                );
                                serverLevel.sendParticles(
                                        ParticleTypes.TOTEM_OF_UNDYING,
                                        boss.getX(), boss.getY() + 2.0D, boss.getZ(),
                                        25, 0.9D, 0.7D, 0.9D, 0.1D
                                );
                            }
                        }
                    }
                } else {
                    // Nivel 1 (Adoquín): Regeneración básica personal (Regeneración II)
                    livingEntity.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 1));
                }

                if (level instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(
                            ParticleTypes.HEART,
                            livingEntity.getX(), livingEntity.getY() + 1.2, livingEntity.getZ(),
                            9, 0.4, 0.4, 0.4, 0.1
                    );
                }

                level.playSound(null, livingEntity.getX(), livingEntity.getY(), livingEntity.getZ(),
                        SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8F, 1.4F);

                stack.hurtAndBreak(1, livingEntity, EquipmentSlot.MAINHAND);

                if (livingEntity instanceof Player player) {
                    int cooldown = (staffLevel >= 5) ? 40 : 60; // Nivel 5+ (Oro, Diamante, Netherite): 2 s de recarga
                    player.getCooldowns().addCooldown(stack, cooldown);
                    player.stopUsingItem();
                }
            }
        }
    }

    // Callbacks de cliente desacoplados para evitar cargas de clases cliente en servidores dedicados
    public static java.util.function.Supplier<Float> clientSpeedSupplier = () -> 1.0f;
    public static Consumer<Consumer<GeoRenderProvider>> geoRendererRegistration = consumer -> {};

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>("idle", 0, this::idlePredicate));
    }

    private com.geckolib.animation.object.PlayState idlePredicate(com.geckolib.animation.state.AnimationTest<BaculoItem> state) {
        state.setControllerSpeed(clientSpeedSupplier.get());
        return state.setAndContinue(IDLE_ANIM);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }

    @Override
    public void createGeoRenderer(Consumer<GeoRenderProvider> consumer) {
        geoRendererRegistration.accept(consumer);
    }
}
