package com.newcolleague.mod.item;

import com.newcolleague.mod.NewColleagueMod;
import com.newcolleague.mod.entity.ModItems;
import com.newcolleague.mod.sound.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import com.newcolleague.mod.entity.KoboldGirlEntity;
import com.newcolleague.mod.entity.AbstractTribalEntity;
import com.newcolleague.mod.entity.QueenSoulTracker;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.ServerScoreboard;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.TeamColor;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import com.newcolleague.mod.network.OpenQueenDialoguePayload;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = NewColleagueMod.MODID)
public class BaculoEventHandler {

    // =========================================================================
    // SESIONES DEL HECHIZO DE LENGUAJE DE LA REINA KOBOLD
    // =========================================================================

    public static class KoboldSpellSession {
        private final UUID playerUUID;
        private final UUID queenUUID;
        private final String queenTitle;
        private final String tribeKey;
        private int remainingTicks;

        public KoboldSpellSession(UUID playerUUID, UUID queenUUID, String queenTitle, String tribeKey, int remainingTicks) {
            this.playerUUID = playerUUID;
            this.queenUUID = queenUUID;
            this.queenTitle = queenTitle;
            this.tribeKey = tribeKey;
            this.remainingTicks = remainingTicks;
        }

        public boolean tick() {
            this.remainingTicks--;
            return this.remainingTicks <= 0;
        }

        public int getRemainingTicks() {
            return this.remainingTicks;
        }

        public String getQueenTitle() {
            return this.queenTitle;
        }

        public UUID getQueenUUID() {
            return this.queenUUID;
        }

        public String getTribeKey() {
            return this.tribeKey;
        }
    }

    private static final Map<UUID, KoboldSpellSession> ACTIVE_SPELL_SESSIONS = new ConcurrentHashMap<>();

    public static void startLanguageSpell(Player player, KoboldGirlEntity queen, String queenTitle, int durationTicks) {
        String tribeKey = queen.getTribeOrQueenKey();
        ACTIVE_SPELL_SESSIONS.put(player.getUUID(), new KoboldSpellSession(player.getUUID(), queen.getUUID(), queenTitle, tribeKey, durationTicks));
    }

    public static boolean hasActiveSpell(UUID playerUUID) {
        return ACTIVE_SPELL_SESSIONS.containsKey(playerUUID);
    }

    public static void cancelLanguageSpell(UUID playerUUID) {
        if (playerUUID != null) {
            ACTIVE_SPELL_SESSIONS.remove(playerUUID);
        }
    }

    public static void resetSpellData() {
        ACTIVE_SPELL_SESSIONS.clear();
        PURIFIED_KOBOLDS_MAP.clear();
    }

    // 1. Desactivar ataque cuerpo a cuerpo convencional con el báculo e interceptar clic izquierdo en la Reina
    @SubscribeEvent
    public static void onAttackEntity(AttackEntityEvent event) {
        Player player = event.getEntity();

        // Si el objetivo es una Kobold Girl espectadora de un duelo activo, es invulnerable e intocable
        if (event.getTarget() instanceof KoboldGirlEntity targetKobold && targetKobold.isSpectatingDuel()) {
            event.setCanceled(true);
            if (player.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.ENCHANTED_HIT, targetKobold.getX(), targetKobold.getY() + 0.8D, targetKobold.getZ(), 6, 0.2D, 0.3D, 0.2D, 0.05D);
                sl.sendParticles(ParticleTypes.WITCH, targetKobold.getX(), targetKobold.getY() + 0.5D, targetKobold.getZ(), 4, 0.15D, 0.2D, 0.15D, 0.02D);
                sl.playSound(null, targetKobold.getX(), targetKobold.getY(), targetKobold.getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.5F, 1.7F);
            }
            if (player.tickCount % 10 == 0) {
                player.sendSystemMessage(Component.translatable("newcolleaguemod.msg.duel.spectator_invulnerable").withStyle(ChatFormatting.GOLD));
            }
            return;
        }

        if (!player.getMainHandItem().is(ModItems.BACULO.get())) {
            return;
        }

        // Siempre cancelar ataque cuerpo a cuerpo convencional con el báculo
        event.setCanceled(true);

        // Si el objetivo atacado con clic izquierdo es una Reina Kobold (o Reina Derrotada a 1 HP):
        if (event.getTarget() instanceof KoboldGirlEntity queen && (queen.isAnyQueen() || queen.isDownedQueen())) {
            if (player.level().isClientSide()) return;
            if (player instanceof ServerPlayer serverPlayer) {
                // Caso especial de Reina Derrotada a 1 HP tras duelo:
                if (queen.isDownedQueen()) {
                    if (queen.isMarkedForExecution()) {
                        // Si ya fue sentenciada a muerte, permitir el golpe con el Báculo para rematarla
                        event.setCanceled(false);
                        return;
                    }
                    // Si aún no ha sido sentenciada, el clic con el Báculo abre el menú de juicio
                    PacketDistributor.sendToPlayer(serverPlayer, new OpenQueenDialoguePayload(
                            queen.getId(),
                            queen.getQueenTitle(),
                            queen.getTribeName(),
                            false,
                            false,
                            true,
                            true
                    ));
                    return;
                }

                // Si la reina está en duelo contra este jugador, no abrir menú
                if (queen.isInPlayerDuelWith(serverPlayer)) {
                    return;
                }

                // Si la tribu ya pertenece al jugador
                if (queen.isOwnedBy(serverPlayer)) {
                    queen.speakToPlayer(serverPlayer);
                    return;
                }

                // Si el jugador aún no comprende el idioma Kobold
                if (!KoboldGirlEntity.understandsKoboldLanguage(serverPlayer)) {
                    Component speaker = queen.getQueenSpeakerComponent();
                    Component galacticText = Component.translatable("newcolleaguemod.dialogue.what_do_you_want")
                            .withStyle(style -> style
                                    .withFont(new FontDescription.Resource(Identifier.withDefaultNamespace("alt")))
                                    .withColor(ChatFormatting.LIGHT_PURPLE)
                                    .withHoverEvent(new HoverEvent.ShowText(Component.translatable("newcolleaguemod.dialogue.unknown_language").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC)))
                            );
                    serverPlayer.sendSystemMessage(speaker.copy().append(galacticText));
                    serverPlayer.sendSystemMessage(Component.translatable("newcolleaguemod.msg.spell.right_click_hint")
                            .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
                    queen.playSound(ModSounds.KOBOLD_DENY.get(), 0.8F, 1.0F);
                    return;
                }

                // Determinar si el jugador ya gobierna otra tribu
                boolean playerOwnsAnotherTribe = KoboldGirlEntity.doesPlayerOwnAnyTribe(serverPlayer);

                // Abrir menú de diálogo con la Reina mediante paquete de red
                PacketDistributor.sendToPlayer(serverPlayer, new OpenQueenDialoguePayload(
                        queen.getId(),
                        queen.getQueenTitle(),
                        queen.getTribeName(),
                        queen.isPacifistRouteChosen(),
                        false,
                        playerOwnsAnotherTribe,
                        false
                ));
            }
            return;
        }

        // Si el objetivo atacado con clic izquierdo es una súbdita ordinaria (no Reina):
        if (event.getTarget() instanceof KoboldGirlEntity targetKobold && !targetKobold.isAnyQueen()) {
            if (player.level().isClientSide()) return;
            if (player instanceof ServerPlayer serverPlayer) {
                ItemStack staff = player.getMainHandItem();
                boolean hasSoul = BaculoItem.hasQueenSoul(staff);
                String soulRank = BaculoItem.getQueenSoulRank(staff);
                String soulName = BaculoItem.getQueenSoulName(staff);
                String soulTribe = BaculoItem.getQueenSoulTribe(staff);
                int soulTier = BaculoItem.getQueenSoulTier(staff);

                // Fallback a datos persistentes del jugador
                if (!hasSoul) {
                    String pTribe = player.getPersistentData().getString("PendingQueenSoulTribe").orElse("");
                    String pName = player.getPersistentData().getString("PendingQueenSoulName").orElse("");
                    String pRank = player.getPersistentData().getString("PendingQueenSoulRank").orElse("Princesa");
                    int pTier = player.getPersistentData().getInt("PendingQueenSoulTier").orElse(1);
                    if (!pTribe.isEmpty()) {
                        hasSoul = true;
                        soulTribe = pTribe;
                        soulName = pName;
                        soulRank = pRank.isEmpty() ? "Princesa" : pRank;
                        soulTier = Math.max(1, pTier);
                    }
                }

                if (!hasSoul) {
                    if (targetKobold.isOwnedBy(serverPlayer)) {
                        targetKobold.speakToPlayer(serverPlayer);
                    }
                    return;
                }

                // 1. Debe pertenecer al jugador
                if (!targetKobold.isOwnedBy(serverPlayer)) {
                    serverPlayer.sendSystemMessage(Component.translatable("newcolleaguemod.msg.reincarnation.not_owned").withStyle(ChatFormatting.RED));
                    targetKobold.playSound(ModSounds.KOBOLD_DENY.get(), 1.0F, 0.9F);
                    return;
                }

                // 2. Debe coincidir con la tribu del alma
                if (!soulTribe.isEmpty() && !soulTribe.equals(targetKobold.getTribeName())) {
                    serverPlayer.sendSystemMessage(Component.translatable("newcolleaguemod.msg.reincarnation.wrong_tribe", soulTribe, targetKobold.getTribeName()).withStyle(ChatFormatting.RED));
                    targetKobold.playSound(ModSounds.KOBOLD_DENY.get(), 1.0F, 0.9F);
                    return;
                }

                // 3. Si ya está en proceso de reencarnación
                if (targetKobold.isReincarnating()) {
                    serverPlayer.sendSystemMessage(Component.translatable("newcolleaguemod.msg.reincarnation.already_in_progress").withStyle(ChatFormatting.YELLOW));
                    return;
                }

                // 4. Regla: Si una Kobold Girl está en proceso de transformación, no permitir usar el báculo con otra
                if (serverPlayer.level() instanceof ServerLevel sl) {
                    final String checkTribe = targetKobold.getTribeName();
                    List<KoboldGirlEntity> activeReincarnations = sl.getEntitiesOfClass(
                            KoboldGirlEntity.class,
                            serverPlayer.getBoundingBox().inflate(96.0D),
                            k -> k.isAlive() && k.isReincarnating() && checkTribe.equals(k.getTribeName())
                    );
                    if (!activeReincarnations.isEmpty()) {
                        serverPlayer.sendSystemMessage(Component.translatable("newcolleaguemod.msg.reincarnation.tribe_busy")
                                .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
                        targetKobold.playSound(ModSounds.KOBOLD_DENY.get(), 1.0F, 0.9F);
                        return;
                    }
                }

                // 5. Iniciar la reencarnación
                Component soulRankComp = BaculoItem.rankStringToComponent(soulRank);
                Component soulDisplayComp = soulName.isEmpty()
                        ? soulRankComp
                        : Component.translatable("newcolleaguemod.rank.with_name", soulRankComp, soulName);
                BaculoItem.clearStaffQueenSoul(staff);
                player.getPersistentData().remove("PendingQueenSoulRank");
                player.getPersistentData().remove("PendingQueenSoulName");
                player.getPersistentData().remove("PendingQueenSoulTribe");
                player.getPersistentData().remove("PendingQueenSoulTier");

                targetKobold.startQueenReincarnation(soulRank, soulName, targetKobold.getTribeName(), soulTier, serverPlayer);

                serverPlayer.sendSystemMessage(Component.translatable("newcolleaguemod.msg.reincarnation.started", soulDisplayComp)
                        .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            }
        }

        // 1.5. Interacción con Kobold Rebelde para extracción mediante golpe con el báculo
        if (event.getTarget() instanceof KoboldGirlEntity targetKobold && targetKobold.isRebel() && !targetKobold.isPurging()) {
            if (player.level().isClientSide()) return;
            if (player instanceof ServerPlayer serverPlayer) {
                ItemStack staff = player.getMainHandItem();
                extractCorruptedEssence(serverPlayer, staff, targetKobold);
            }
            return;
        }

        // 1.6. Transferencia de Esencia de Rencor contenida por golpe (clic izquierdo)
        if (event.getTarget() instanceof LivingEntity livingTarget && livingTarget.isAlive()) {
            if (player.level().isClientSide()) return;
            if (player instanceof ServerPlayer serverPlayer) {
                ItemStack staff = player.getMainHandItem();
                if (BaculoItem.hasCorruptedEssence(staff)) {
                    if (serverPlayer.level() instanceof ServerLevel sl) {
                        tryTransferCorruptedEssence(serverPlayer, staff, livingTarget, sl);
                    }
                    return;
                }
            }
        }
    }

    // 1.7. Interacción de clic derecho con entidades usando el báculo (extracción y transferencia)
    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        Player player = event.getEntity();
        if (player.level().isClientSide()) return;
        ItemStack staff = player.getItemInHand(event.getHand());
        if (!staff.is(ModItems.BACULO.get())) {
            if (event.getHand() == InteractionHand.OFF_HAND && player.getMainHandItem().is(ModItems.BACULO.get())) {
                staff = player.getMainHandItem();
            } else {
                return;
            }
        }

        if (player instanceof ServerPlayer serverPlayer && serverPlayer.level() instanceof ServerLevel sl) {
            // Caso A: Clic derecho a Kobold Rebelde para extraer rencor
            if (event.getTarget() instanceof KoboldGirlEntity targetKobold && targetKobold.isRebel() && !targetKobold.isPurging()) {
                if (extractCorruptedEssence(serverPlayer, staff, targetKobold)) {
                    event.setCanceled(true);
                    event.setCancellationResult(InteractionResult.SUCCESS);
                    return;
                }
            }

            // Caso B: Clic derecho a una criatura para transferir la Esencia de Rencor contenida
            if (BaculoItem.hasCorruptedEssence(staff) && event.getTarget() instanceof LivingEntity livingTarget && livingTarget.isAlive()) {
                if (tryTransferCorruptedEssence(serverPlayer, staff, livingTarget, sl)) {
                    event.setCanceled(true);
                    event.setCancellationResult(InteractionResult.SUCCESS);
                    return;
                }
            }
        }
    }

    // 2. Desactivar minado / rotura de bloques con el clic izquierdo al tener el báculo
    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        Player player = event.getEntity();
        if (player.getMainHandItem().is(ModItems.BACULO.get())) {
            event.setCanceled(true);
        }
    }

    // 3. Impedir que la mano secundaria coloque bloques o use ítems si el jugador tiene el báculo (excepto escudos)
    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        if (event.getHand() == InteractionHand.OFF_HAND) {
            ItemStack mainHand = player.getMainHandItem();
            if (mainHand.is(ModItems.BACULO.get())) {
                ItemStack offhand = event.getItemStack();
                if (!(offhand.getItem() instanceof ShieldItem)) {
                    event.setCanceled(true);
                }
            }
        }
    }
    // 4. Combinación Escudo + Báculo:
    // Al mantener activo el escudo en la mano secundaria, a los pocos instantes se activa la carga y cura del báculo

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide()) return;

        // 0. Gestión de almas de reina flotando hacia el jugador gobernante
        if (QueenSoulTracker.hasSoul(player.getUUID())) {
            QueenSoulTracker.ActiveSoul soul = QueenSoulTracker.getSoul(player.getUUID());
            if (soul != null) {
                soul.ticksAlive++;
                Vec3 targetPos = player.position().add(0, 1.2D, 0);
                Vec3 dir = targetPos.subtract(soul.currentPos);
                double dist = dir.length();

                double speed = Math.min(0.4D, Math.max(0.12D, dist * 0.08D));
                if (dist > 0.05D) {
                    soul.currentPos = soul.currentPos.add(dir.normalize().scale(speed));
                }

                if (player.level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.SOUL, soul.currentPos.x, soul.currentPos.y, soul.currentPos.z, 3, 0.1D, 0.1D, 0.1D, 0.02D);
                    sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, soul.currentPos.x, soul.currentPos.y, soul.currentPos.z, 1, 0.05D, 0.05D, 0.05D, 0.01D);
                    if (soul.ticksAlive % 6 == 0) {
                        sl.sendParticles(ParticleTypes.SCULK_SOUL, soul.currentPos.x, soul.currentPos.y, soul.currentPos.z, 1, 0.02D, 0.02D, 0.02D, 0.01D);
                    }
                    if (soul.ticksAlive % 25 == 0) {
                        sl.playSound(null, soul.currentPos.x, soul.currentPos.y, soul.currentPos.z, SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 0.5F, 1.3F);
                    }
                }

                if (dist < 1.8D) {
                    ItemStack main = player.getMainHandItem();
                    ItemStack off = player.getOffhandItem();
                    boolean holdingBaculo = main.is(ModItems.BACULO.get()) || off.is(ModItems.BACULO.get());

                    if (holdingBaculo) {
                        ItemStack staff = main.is(ModItems.BACULO.get()) ? main : off;
                        BaculoItem.setStaffQueenSoul(staff, soul.queenRank, soul.queenName, soul.tribeName, soul.queenTierLevel);

                        player.getPersistentData().putString("PendingQueenSoulRank", soul.queenRank);
                        player.getPersistentData().putString("PendingQueenSoulName", soul.queenName);
                        player.getPersistentData().putString("PendingQueenSoulTribe", soul.tribeName);
                        player.getPersistentData().putInt("PendingQueenSoulTier", soul.queenTierLevel);

                        QueenSoulTracker.removeSoul(player.getUUID());

                        // Mensaje requerido textualmente por el usuario
                        Component rankComp = BaculoItem.rankStringToComponent(soul.queenRank);
                        Component rankAndNameComp = soul.queenName.isEmpty()
                                ? rankComp
                                : Component.translatable("newcolleaguemod.rank.with_name", rankComp, soul.queenName);
                        player.sendSystemMessage(Component.translatable("newcolleaguemod.msg.queen_soul.captured", rankAndNameComp, soul.tribeName)
                                .withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC));

                        if (player.level() instanceof ServerLevel sl) {
                            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, player.getX(), player.getY() + 1.2D, player.getZ(), 25, 0.4D, 0.5D, 0.4D, 0.08D);
                            sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, player.getX(), player.getY() + 1.2D, player.getZ(), 15, 0.3D, 0.4D, 0.3D, 0.1D);
                            sl.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.9F, 1.4F);
                            sl.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 0.8F, 1.0F);
                        }
                    } else {
                        if (soul.ticksAlive % 30 == 0 && player.level() instanceof ServerLevel sl) {
                            sl.sendParticles(ParticleTypes.SOUL, player.getX(), player.getY() + 1.2D, player.getZ(), 4, 0.3D, 0.3D, 0.3D, 0.02D);
                        }
                        if (soul.ticksAlive > 6000) {
                            QueenSoulTracker.removeSoul(player.getUUID());
                        }
                    }
                }
            }
        }

        // Sincronizar nivel de báculos sostenidos con el mayor nivel desbloqueado por el jugador
        if (player.tickCount % 20 == 0) {
            int unlockedLevel = player.getPersistentData().getInt("UnlockedBaculoLevel").orElse(1);
            if (unlockedLevel > 1) {
                ItemStack main = player.getMainHandItem();
                if (main.is(ModItems.BACULO.get()) && BaculoItem.getStaffLevel(main) < unlockedLevel) {
                    BaculoItem.setStaffLevel(main, unlockedLevel);
                }
                ItemStack off = player.getOffhandItem();
                if (off.is(ModItems.BACULO.get()) && BaculoItem.getStaffLevel(off) < unlockedLevel) {
                    BaculoItem.setStaffLevel(off, unlockedLevel);
                }
            }
        }

        // Efecto ambiental de partículas rojizas de rencor si el jugador sostiene un báculo con esencia corrupta
        ItemStack heldStaff = player.getMainHandItem().is(ModItems.BACULO.get()) ? player.getMainHandItem() :
                (player.getOffhandItem().is(ModItems.BACULO.get()) ? player.getOffhandItem() : ItemStack.EMPTY);
        if (!heldStaff.isEmpty() && BaculoItem.hasCorruptedEssence(heldStaff)) {
            if (player.level() instanceof ServerLevel sl) {
                if (player.tickCount % 8 == 0) {
                    sl.sendParticles(new DustParticleOptions(0xD91E36, 1.1F), player.getX(), player.getY() + 1.1D, player.getZ(), 2, 0.25D, 0.3D, 0.25D, 0.02D);
                    sl.sendParticles(ParticleTypes.CRIMSON_SPORE, player.getX(), player.getY() + 1.1D, player.getZ(), 2, 0.2D, 0.25D, 0.2D, 0.01D);
                }
                if (player.tickCount % 35 == 0) {
                    sl.sendParticles(ParticleTypes.SOUL, player.getX(), player.getY() + 1.2D, player.getZ(), 1, 0.15D, 0.2D, 0.15D, 0.01D);
                }
                // Mostrar mensaje flotante sobre la barra de acción cada 40 ticks (~2s) mientras sostiene el báculo
                if (player.tickCount % 40 == 0) {
                    String kName = BaculoItem.getCorruptedKoboldName(heldStaff);
                    sendFloatingMessage(player, (kName.isEmpty()
                            ? Component.translatable("newcolleaguemod.msg.baculo.corrupted_held")
                            : Component.translatable("newcolleaguemod.msg.baculo.corrupted_held_named", kName))
                            .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
                }
            }
        }

        // Confinamiento en el círculo de duelo si el jugador está retando a una Reina Kobold
        KoboldGirlEntity duelQueen = KoboldGirlEntity.getActivePlayerDuelQueen(player);
        if (duelQueen != null && duelQueen.isAlive() && duelQueen.level() == player.level()) {
            Vec3 arenaCenter = duelQueen.getDuelArenaCenter();
            if (arenaCenter != null) {
                double barrierRadius = duelQueen.getDuelArenaBarrierRadius();
                double pdx = player.getX() - arenaCenter.x;
                double pdz = player.getZ() - arenaCenter.z;
                double pDist = Math.sqrt(pdx * pdx + pdz * pdz);

                if (pDist > barrierRadius && pDist > 1.0E-4D) {
                    double pnx = pdx / pDist;
                    double pnz = pdz / pDist;
                    double pClampedX = arenaCenter.x + pnx * barrierRadius;
                    double pClampedZ = arenaCenter.z + pnz * barrierRadius;

                    player.teleportTo(pClampedX, player.getY(), pClampedZ);

                    Vec3 pVel = player.getDeltaMovement();
                    double pOutward = pVel.x * pnx + pVel.z * pnz;
                    if (pOutward > 0.0D) {
                        player.setDeltaMovement(pVel.x - pOutward * pnx, pVel.y, pVel.z - pOutward * pnz);
                        player.hurtMarked = true;
                    }

                    if (player.tickCount % 4 == 0 && player.level() instanceof ServerLevel serverLevel) {
                        serverLevel.sendParticles(ParticleTypes.ENCHANTED_HIT, player.getX(), player.getY() + 1.0D, player.getZ(), 8, 0.25D, 0.4D, 0.25D, 0.05D);
                        serverLevel.sendParticles(ParticleTypes.WITCH, player.getX(), player.getY() + 0.5D, player.getZ(), 4, 0.2D, 0.2D, 0.2D, 0.02D);
                    }
                    if (player.tickCount % 20 == 0) {
                        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.6F, 1.5F);
                        player.sendSystemMessage(Component.translatable("newcolleaguemod.msg.duel.cannot_leave").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
                    }
                }
            }
        }

        // 4. Gestión de la transición del hechizo de comprensión de lengua Kobold
        KoboldSpellSession session = ACTIVE_SPELL_SESSIONS.get(player.getUUID());
        if (session != null) {
            boolean nauseaActive = player.hasEffect(MobEffects.NAUSEA);
            boolean timerFinished = session.tick();

            // Partículas místicas periódicas alrededor del jugador
            if (session.getRemainingTicks() % 20 == 0 && player.level() instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(ParticleTypes.ENCHANT, player.getX(), player.getY() + 1.2D, player.getZ(), 8, 0.3D, 0.3D, 0.3D, 0.1D);
            }

            // Cuando el temporizador finaliza o el efecto de náuseas se disipa:
            if (timerFinished || (!nauseaActive && session.getRemainingTicks() < 130)) {
                ACTIVE_SPELL_SESSIONS.remove(player.getUUID());

                if (nauseaActive) {
                    player.removeEffect(MobEffects.NAUSEA);
                }

                // Otorgar comprensión permanente de la lengua Kobold registrando la tribu tutora
                KoboldGirlEntity.grantKoboldLanguage(player, session.getTribeKey(), session.getQueenUUID());

                // Efectos audiovisuales de despertar y comprensión
                if (player.level() instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getY() + 1.2D, player.getZ(), 25, 0.5D, 0.5D, 0.5D, 0.1D);
                    serverLevel.sendParticles(ParticleTypes.HEART, player.getX(), player.getY() + 1.2D, player.getZ(), 10, 0.4D, 0.4D, 0.4D, 0.1D);
                    serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.9F, 1.2F);

                    // Si la Reina sigue presente en el mundo, hacerla asentir y festejar
                    Entity queenEntity = serverLevel.getEntity(session.getQueenUUID());
                    if (queenEntity instanceof KoboldGirlEntity queen && queen.isAlive()) {
                        queen.triggerMagicIdiomaAnimation();
                        queen.playSound(ModSounds.KOBOLD_ACCEPT.get(), 0.9F, 1.1F);
                        serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, queen.getX(), queen.getY() + 1.2D, queen.getZ(), 12, 0.4D, 0.4D, 0.4D, 0.05D);
                    }
                }

                // Mensaje en el chat de la Reina revelando el idioma
                Component speaker = (player.level() instanceof ServerLevel sl && sl.getEntity(session.getQueenUUID()) instanceof KoboldGirlEntity q)
                        ? q.getQueenSpeakerComponent()
                        : Component.literal("<" + session.getQueenTitle() + "> ").withStyle(ChatFormatting.GOLD);
                Component translation = Component.translatable("newcolleaguemod.msg.spell.awakened")
                        .withStyle(ChatFormatting.YELLOW);

                player.sendSystemMessage(speaker.copy().append(translation));
            }
        }

        // 5. Combinación Escudo + Báculo:
        // Al mantener activo el escudo en la mano secundaria, a los pocos instantes se activa la carga y cura del báculo
        ItemStack mainHand = player.getMainHandItem();
        if (!mainHand.is(ModItems.BACULO.get())) return;

        ItemStack offhand = player.getOffhandItem();
        if (!(offhand.getItem() instanceof ShieldItem)) return;

        // Comprobar si el jugador está bloqueando activamente con el escudo
        if (player.isBlocking() && player.getUsedItemHand() == InteractionHand.OFF_HAND) {
            int ticksUsing = player.getTicksUsingItem();

            // A los 10 ticks (~0.5s) de escudo activo, se empieza a notar la carga mágica
            if (ticksUsing >= 10 && ticksUsing < 30) {
                if (player.level() instanceof ServerLevel serverLevel && ticksUsing % 4 == 0) {
                    serverLevel.sendParticles(
                            ParticleTypes.HAPPY_VILLAGER,
                            player.getX(), player.getY() + 1.0, player.getZ(),
                            2, 0.3, 0.3, 0.3, 0.05
                    );
                }
            }

            // Al mantenerlo 30 ticks (~1.5s), se completa la curación simultánea
            if (ticksUsing == 30) {
                if (!player.getCooldowns().isOnCooldown(mainHand)) {
                    BaculoTier tier = BaculoItem.getStaffTier(mainHand);
                    if (tier.getLevel() >= 2) {
                        int amplifier = tier.getRegenAmplifier(); // 2 = Regeneración III
                        // Otorgar Regeneración III al jugador por 10 segundos
                        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, amplifier));

                        // Curar también a todas las integrantes cercanas de la tribu cuyo propietario es el jugador
                        List<KoboldGirlEntity> nearbyKobolds = player.level().getEntitiesOfClass(
                                KoboldGirlEntity.class,
                                player.getBoundingBox().inflate(14.0D),
                                k -> k.isAlive() && k.isOwnedBy(player)
                        );
                        for (KoboldGirlEntity kobold : nearbyKobolds) {
                            kobold.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, amplifier));
                            if (player.level() instanceof ServerLevel serverLevel) {
                                serverLevel.sendParticles(
                                        ParticleTypes.HEART,
                                        kobold.getX(), kobold.getY() + 1.2D, kobold.getZ(),
                                        6, 0.3D, 0.3D, 0.3D, 0.05D
                                );
                                serverLevel.sendParticles(
                                        ParticleTypes.HAPPY_VILLAGER,
                                        kobold.getX(), kobold.getY() + 1.2D, kobold.getZ(),
                                        6, 0.3D, 0.3D, 0.3D, 0.05D
                                );
                            }
                        }
                    } else {
                        // Nivel 1: Curación básica personal
                        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 1));
                    }

                    if (player.level() instanceof ServerLevel serverLevel) {
                        serverLevel.sendParticles(
                                ParticleTypes.HEART,
                                player.getX(), player.getY() + 1.2, player.getZ(),
                                8, 0.4, 0.4, 0.4, 0.1
                        );
                        if (tier.getLevel() >= 2) {
                            serverLevel.sendParticles(
                                    ParticleTypes.ENCHANT,
                                    player.getX(), player.getY() + 1.4, player.getZ(),
                                    12, 0.5, 0.5, 0.5, 0.1
                            );
                        }
                    }

                    player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                            SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8F, 1.4F);

                    mainHand.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);

                    // 5 segundos de cooldown al efecto curativo del báculo (el escudo puede seguir bloqueando)
                    player.getCooldowns().addCooldown(mainHand, 100);
                }
            }
        }
    }

    // 6. Impedir teletransportación fuera del círculo durante un duelo contra una Reina (Perlas de Ender, Chorus Fruit, comandos, etc.)
    @SubscribeEvent
    public static void onEntityTeleport(EntityTeleportEvent event) {
        if (event.getEntity().level().isClientSide()) return;

        // Caso 1: Jugador en duelo contra una Reina Kobold
        if (event.getEntity() instanceof Player player) {
            KoboldGirlEntity duelQueen = KoboldGirlEntity.getActivePlayerDuelQueen(player);
            if (duelQueen != null && duelQueen.isAlive() && duelQueen.level() == player.level()) {
                Vec3 arenaCenter = duelQueen.getDuelArenaCenter();
                if (arenaCenter != null) {
                    double barrierRadius = duelQueen.getDuelArenaBarrierRadius();
                    double targetX = event.getTargetX();
                    double targetZ = event.getTargetZ();
                    double dx = targetX - arenaCenter.x;
                    double dz = targetZ - arenaCenter.z;
                    double targetDist = Math.sqrt(dx * dx + dz * dz);

                    // Si el destino del teletransporte está fuera de la barrera del círculo de espectadoras, cancelarlo
                    if (targetDist > barrierRadius) {
                        event.setCanceled(true);

                        if (player.level() instanceof ServerLevel serverLevel) {
                            serverLevel.sendParticles(ParticleTypes.WITCH, player.getX(), player.getY() + 1.0D, player.getZ(), 20, 0.4D, 0.6D, 0.4D, 0.1D);
                            serverLevel.sendParticles(ParticleTypes.ENCHANTED_HIT, player.getX(), player.getY() + 1.2D, player.getZ(), 25, 0.5D, 0.5D, 0.5D, 0.1D);
                            serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.9F, 0.8F);
                            serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.6F, 0.5F);
                        }

                        player.sendSystemMessage(Component.translatable("newcolleaguemod.msg.duel.barrier_teleport").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
                        return;
                    }
                }
            }
        }

        // Caso 2: Reina Kobold en duelo intentando teletransportarse fuera del círculo
        if (event.getEntity() instanceof KoboldGirlEntity queen && queen.isAnyQueen() && (queen.isInQueenDuel() || queen.isInPlayerDuel())) {
            Vec3 arenaCenter = queen.getDuelArenaCenter();
            if (arenaCenter != null) {
                double barrierRadius = queen.getDuelArenaBarrierRadius();
                double dx = event.getTargetX() - arenaCenter.x;
                double dz = event.getTargetZ() - arenaCenter.z;
                if (Math.sqrt(dx * dx + dz * dz) > barrierRadius) {
                    event.setCanceled(true);
                }
            }
        }
    }

    // =========================================================================
    // PURIFICACIÓN DE KOBOLDS REBELDES Y TRANSFERENCIA DE RENCOR
    // =========================================================================

    private static final Map<UUID, UUID> PURIFIED_KOBOLDS_MAP = new ConcurrentHashMap<>();

    public static boolean isKoboldPurified(UUID koboldUUID) {
        return koboldUUID != null && PURIFIED_KOBOLDS_MAP.containsKey(koboldUUID);
    }

    public static void applyPurification(AbstractTribalEntity tribal) {
        UUID corruptorUUID = PURIFIED_KOBOLDS_MAP.remove(tribal.getUUID());
        tribal.setRebel(false);
        tribal.setPurging(false);
        tribal.removeEffect(MobEffects.WEAKNESS);
        tribal.removeEffect(MobEffects.SLOWNESS);
        tribal.heal(tribal.getMaxHealth());
        tribal.setTarget(null);
        tribal.setLastHurtByMob(null);

        if (corruptorUUID != null && tribal.level() instanceof ServerLevel sl) {
            Player player = sl.getServer().getPlayerList().getPlayer(corruptorUUID);
            if (player != null) {
                tribal.setOwnerUUID(player.getUUID());
                String primaryTribe = KoboldGirlEntity.getPlayerPrimaryTribe(player);
                if (!primaryTribe.isEmpty()) {
                    tribal.setTribeName(primaryTribe);
                }
            }
        }

        tribal.updateRulerCustomName();

        if (tribal.level() instanceof ServerLevel kLevel) {
            kLevel.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, tribal.getX(), tribal.getY() + 1.2D, tribal.getZ(), 35, 0.4D, 0.5D, 0.4D, 0.1D);
            kLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, tribal.getX(), tribal.getY() + 1.2D, tribal.getZ(), 20, 0.4D, 0.5D, 0.4D, 0.05D);
            kLevel.sendParticles(ParticleTypes.HEART, tribal.getX(), tribal.getY() + 1.3D, tribal.getZ(), 12, 0.3D, 0.4D, 0.3D, 0.05D);
            kLevel.playSound(null, tribal.getX(), tribal.getY(), tribal.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.NEUTRAL, 1.0F, 1.2F);
            kLevel.playSound(null, tribal.getX(), tribal.getY(), tribal.getZ(), ModSounds.KOBOLD_ACCEPT.get(), SoundSource.NEUTRAL, 1.0F, 1.0F);
        }
    }

    public static void sendFloatingMessage(Player player, Component message) {
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.sendSystemMessage(message, true);
        }
    }

    public static boolean extractCorruptedEssence(ServerPlayer player, ItemStack staff, AbstractTribalEntity kobold) {
        if (!kobold.isAlive() || !kobold.isRebel() || kobold.isPurging()) {
            return false;
        }
        if (BaculoItem.hasCorruptedEssence(staff)) {
            sendFloatingMessage(player, Component.translatable("newcolleaguemod.msg.baculo.already_corrupted").withStyle(ChatFormatting.RED));
            return false;
        }
        if (BaculoItem.hasQueenSoul(staff)) {
            Component soulRankComp = BaculoItem.getQueenSoulRankComponent(staff);
            sendFloatingMessage(player, Component.translatable("newcolleaguemod.msg.baculo.contains_queen_soul", soulRankComp).withStyle(ChatFormatting.RED));
            return false;
        }

        String koboldName = kobold.getCustomGivenName().isEmpty() ? kobold.getProfession().getDisplayName() : kobold.getCustomGivenName();
        BaculoItem.setStaffCorruptedEssence(staff, kobold.getUUID(), koboldName);

        kobold.setPurging(true);
        kobold.setTarget(null);
        kobold.setLastHurtByMob(null);
        kobold.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 24000, 2, false, false));
        kobold.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 24000, 2, false, false));

        if (kobold.level() instanceof ServerLevel sl) {
            sl.sendParticles(new DustParticleOptions(0xD91E36, 1.4F), kobold.getX(), kobold.getY() + 1.0D, kobold.getZ(), 35, 0.4D, 0.6D, 0.4D, 0.08D);
            sl.sendParticles(ParticleTypes.SOUL, kobold.getX(), kobold.getY() + 1.0D, kobold.getZ(), 20, 0.3D, 0.5D, 0.3D, 0.04D);
            sl.sendParticles(ParticleTypes.CRIMSON_SPORE, kobold.getX(), kobold.getY() + 1.0D, kobold.getZ(), 30, 0.4D, 0.6D, 0.4D, 0.05D);

            sl.playSound(null, kobold.getX(), kobold.getY(), kobold.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.0F, 0.8F);
            sl.playSound(null, kobold.getX(), kobold.getY(), kobold.getZ(), SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.4F, 1.6F);
        }

        sendFloatingMessage(player, Component.translatable("newcolleaguemod.msg.baculo.corrupted_held_named", koboldName)
                .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));

        return true;
    }

    public static boolean tryTransferCorruptedEssence(ServerPlayer player, ItemStack staff, LivingEntity target, ServerLevel sl) {
        if (!BaculoItem.hasCorruptedEssence(staff)) return false;

        if (target instanceof Player) {
            sendFloatingMessage(player, Component.translatable("newcolleaguemod.msg.corruption.no_player").withStyle(ChatFormatting.RED));
            return false;
        }

        if (target instanceof AbstractTribalEntity tribal && (tribal.isOwnedBy(player) || tribal.isPurging())) {
            sendFloatingMessage(player, Component.translatable("newcolleaguemod.msg.corruption.no_tribe").withStyle(ChatFormatting.RED));
            return false;
        }

        if (!target.getPersistentData().getStringOr("CorruptedKoboldUUID", "").isEmpty()) {
            sendFloatingMessage(player, Component.translatable("newcolleaguemod.msg.corruption.already_possessed").withStyle(ChatFormatting.RED));
            return false;
        }

        UUID koboldUUID = BaculoItem.getCorruptedKoboldUUID(staff);
        String koboldName = BaculoItem.getCorruptedKoboldName(staff);
        if (koboldUUID == null) return false;

        // Limpiar esencia del báculo
        BaculoItem.clearStaffCorruptedEssence(staff);

        // Guardar identificadores persistentes en el huésped
        target.getPersistentData().putString("CorruptedKoboldUUID", koboldUUID.toString());
        target.getPersistentData().putString("CorruptedKoboldName", koboldName);
        target.getPersistentData().putString("CorruptorPlayerUUID", player.getUUID().toString());

        // Atributos del huésped: Vida similar a un Golem de Hierro (100 HP) y Daño base de 4 corazones (8.0 HP)
        AttributeInstance healthAttr = target.getAttribute(Attributes.MAX_HEALTH);
        if (healthAttr != null) {
            healthAttr.setBaseValue(100.0D);
        }
        target.setHealth(target.getMaxHealth());

        AttributeInstance attackAttr = target.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attackAttr != null) {
            attackAttr.setBaseValue(8.0D);
        }

        // Efectos en el huésped: Resplandor (Glowing) 20 minutos + Velocidad III (amplificador 2)
        target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 24000, 0, false, false));
        target.addEffect(new MobEffectInstance(MobEffects.SPEED, 24000, 2, false, true));

        // Asignar al Scoreboard Team "CorruptedHost" con TeamColor.RED para silueta brillante roja
        try {
            ServerScoreboard scoreboard = sl.getServer().getScoreboard();
            PlayerTeam team = scoreboard.getPlayerTeam("CorruptedHost");
            if (team == null) {
                team = scoreboard.addPlayerTeam("CorruptedHost");
            }
            team.setColor(Optional.of(TeamColor.RED));
            team.setDisplayName(Component.translatable("newcolleaguemod.corruption.possessed_name"));
            scoreboard.addPlayerToTeam(target.getScoreboardName(), team);
        } catch (Exception ignored) {}

        // Renombrar a la criatura
        target.setCustomName(Component.translatable("newcolleaguemod.corruption.possessed_tag").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        target.setCustomNameVisible(true);

        // Volver hostil a la criatura (incluso mobs pacíficos como vacas, ovejas, cerdos, aldeanos)
        if (target instanceof Mob mob) {
            mob.setTarget(player);
            mob.setLastHurtByMob(null);

            if (target instanceof PathfinderMob pathfinderMob) {
                pathfinderMob.goalSelector.addGoal(0, new MeleeAttackGoal(pathfinderMob, 1.25D, true));
                pathfinderMob.targetSelector.addGoal(0, new NearestAttackableTargetGoal<>(pathfinderMob, Player.class, true));
            }
        }

        // Partículas rojizas de alma y esporas carmesí
        sl.sendParticles(new DustParticleOptions(0xD91E36, 1.6F), target.getX(), target.getY() + 1.0D, target.getZ(), 45, 0.5D, 0.8D, 0.5D, 0.1D);
        sl.sendParticles(ParticleTypes.SOUL, target.getX(), target.getY() + 1.0D, target.getZ(), 25, 0.4D, 0.6D, 0.4D, 0.05D);
        sl.sendParticles(ParticleTypes.CRIMSON_SPORE, target.getX(), target.getY() + 1.0D, target.getZ(), 35, 0.5D, 0.8D, 0.5D, 0.05D);

        sl.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.ZOMBIE_VILLAGER_CONVERTED, SoundSource.HOSTILE, 1.0F, 0.7F);
        sl.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.WITHER_SHOOT, SoundSource.HOSTILE, 0.8F, 0.6F);

        sendFloatingMessage(player, Component.translatable("newcolleaguemod.msg.corruption.transferred", target.getType().getDescription())
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));

        return true;
    }

    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Post event) {
        if (event.getEntity().level().isClientSide()) return;
        if (event.getEntity() instanceof LivingEntity living && living.isAlive()) {
            String corruptedUUIDStr = living.getPersistentData().getStringOr("CorruptedKoboldUUID", "");
            if (!corruptedUUIDStr.isEmpty()) {
                if (living.level() instanceof ServerLevel sl) {
                    // Partículas rojizas de alma y esporas carmesí
                    if (living.tickCount % 4 == 0) {
                        sl.sendParticles(new DustParticleOptions(0xD91E36, 1.2F), living.getX(), living.getY() + living.getBbHeight() * 0.5D, living.getZ(), 3, 0.3D, 0.3D, 0.3D, 0.02D);
                        sl.sendParticles(ParticleTypes.CRIMSON_SPORE, living.getX(), living.getY() + living.getBbHeight() * 0.5D, living.getZ(), 2, 0.25D, 0.3D, 0.25D, 0.01D);
                    }
                    if (living.tickCount % 20 == 0) {
                        sl.sendParticles(ParticleTypes.SOUL, living.getX(), living.getY() + living.getBbHeight() * 0.5D, living.getZ(), 1, 0.2D, 0.3D, 0.2D, 0.02D);
                    }

                    // Mantener Resplandor (Glowing) y Velocidad III
                    if (living.tickCount % 40 == 0) {
                        if (!living.hasEffect(MobEffects.GLOWING)) {
                            living.addEffect(new MobEffectInstance(MobEffects.GLOWING, 24000, 0, false, false));
                        }
                        if (!living.hasEffect(MobEffects.SPEED)) {
                            living.addEffect(new MobEffectInstance(MobEffects.SPEED, 24000, 2, false, true));
                        }
                    }

                    // IA de agresividad para mobs pacíficos y hostiles por igual
                    if (living instanceof Mob mob) {
                        // Impedir pánico / huida de animales pacíficos para que peleen agresivamente
                        mob.setLastHurtByMob(null);

                        LivingEntity currentTarget = mob.getTarget();
                        if (currentTarget == null || !currentTarget.isAlive()) {
                            Player targetPlayer = null;
                            String corruptorStr = mob.getPersistentData().getStringOr("CorruptorPlayerUUID", "");
                            if (!corruptorStr.isEmpty()) {
                                try {
                                    targetPlayer = sl.getServer().getPlayerList().getPlayer(UUID.fromString(corruptorStr));
                                } catch (Exception ignored) {}
                            }
                            if (targetPlayer == null || !targetPlayer.isAlive() || targetPlayer.level() != mob.level() || mob.distanceToSqr(targetPlayer) > 1024.0D) {
                                targetPlayer = mob.level().getNearestPlayer(mob, 32.0D);
                            }
                            if (targetPlayer != null && targetPlayer.isAlive() && !targetPlayer.isCreative() && !targetPlayer.isSpectator()) {
                                mob.setTarget(targetPlayer);
                                currentTarget = targetPlayer;
                            }
                        }

                        // Persecución y ataque cuerpo a cuerpo activo
                        if (currentTarget != null && currentTarget.isAlive()) {
                            mob.getLookControl().setLookAt(currentTarget, 30.0F, 30.0F);
                            if (mob.tickCount % 10 == 0 || mob.getNavigation().isDone()) {
                                mob.getNavigation().moveTo(currentTarget, 1.35D);
                            }

                            double reachSq = (mob.getBbWidth() * 2.0F * mob.getBbWidth() * 2.0F) + currentTarget.getBbWidth() + 1.8D;
                            if (mob.distanceToSqr(currentTarget) <= reachSq) {
                                int lastAttackTick = mob.getPersistentData().getIntOr("CorruptedLastAttackTick", 0);
                                if (mob.tickCount - lastAttackTick >= 20 || lastAttackTick == 0) {
                                    mob.getPersistentData().putInt("CorruptedLastAttackTick", mob.tickCount);
                                    mob.swing(InteractionHand.MAIN_HAND);
                                    boolean hit = mob.doHurtTarget(sl, currentTarget);
                                    if (!hit) {
                                        currentTarget.hurtServer(sl, mob.damageSources().mobAttack(mob), 8.0F);
                                    }
                                    mob.playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.0F, 0.8F);
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        LivingEntity host = event.getEntity();
        String corruptedUUIDStr = host.getPersistentData().getStringOr("CorruptedKoboldUUID", "");
        if (!corruptedUUIDStr.isEmpty()) {
            host.getPersistentData().putBoolean("WasCorruptedHost", true);
            UUID koboldUUID;
            try {
                koboldUUID = UUID.fromString(corruptedUUIDStr);
            } catch (IllegalArgumentException e) {
                return;
            }

            String corruptorPlayerStr = host.getPersistentData().getStringOr("CorruptorPlayerUUID", "");
            UUID corruptorUUID = null;
            if (!corruptorPlayerStr.isEmpty()) {
                try {
                    corruptorUUID = UUID.fromString(corruptorPlayerStr);
                } catch (IllegalArgumentException ignored) {}
            }

            String koboldName = host.getPersistentData().getStringOr("CorruptedKoboldName", "");

            if (host.level() instanceof ServerLevel sl) {
                // Remover del scoreboard team
                try {
                    ServerScoreboard scoreboard = sl.getServer().getScoreboard();
                    PlayerTeam team = scoreboard.getPlayerTeam("CorruptedHost");
                    if (team != null) {
                        scoreboard.removePlayerFromTeam(host.getScoreboardName(), team);
                    }
                } catch (Exception ignored) {}

                // Partículas y sonido de liberación en el lugar de la muerte del huésped
                sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, host.getX(), host.getY() + 1.0D, host.getZ(), 45, 0.5D, 0.6D, 0.5D, 0.15D);
                sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, host.getX(), host.getY() + 1.0D, host.getZ(), 25, 0.4D, 0.5D, 0.4D, 0.05D);
                sl.playSound(null, host.getX(), host.getY(), host.getZ(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.8F, 1.2F);

                // Registrar en el mapa de purificadas
                if (corruptorUUID != null) {
                    PURIFIED_KOBOLDS_MAP.put(koboldUUID, corruptorUUID);
                }

                // Buscar la Kobold en todos los mundos del servidor
                Entity koboldEntity = null;
                for (ServerLevel level : sl.getServer().getAllLevels()) {
                    koboldEntity = level.getEntity(koboldUUID);
                    if (koboldEntity != null) break;
                }

                if (koboldEntity instanceof AbstractTribalEntity tribal && tribal.isAlive()) {
                    applyPurification(tribal);
                }

                if (corruptorUUID != null) {
                    Player player = sl.getServer().getPlayerList().getPlayer(corruptorUUID);
                    if (player != null) {
                        Component koboldNameComp = koboldName.isEmpty()
                                ? Component.translatable("newcolleaguemod.subject.the_subject")
                                : Component.literal(koboldName);
                        sendFloatingMessage(player, Component.translatable("newcolleaguemod.msg.corruption.purified", koboldNameComp)
                                .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
                        player.playSound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.9F, 1.2F);
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public static void onLivingDrops(LivingDropsEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        LivingEntity host = event.getEntity();
        String corruptedUUIDStr = host.getPersistentData().getStringOr("CorruptedKoboldUUID", "");
        boolean wasCorrupted = !corruptedUUIDStr.isEmpty() || host.getPersistentData().getBooleanOr("WasCorruptedHost", false);
        if (!wasCorrupted) return;

        // Determinar el nivel de Botín (Looting) del atacante
        int lootingLevel = 0;
        Entity attackerEntity = event.getSource().getEntity();
        if (attackerEntity == null) {
            attackerEntity = event.getSource().getDirectEntity();
        }
        if (attackerEntity instanceof LivingEntity livingAttacker) {
            Optional<Holder.Reference<Enchantment>> lootingHolder = livingAttacker.level().registryAccess()
                    .lookup(Registries.ENCHANTMENT)
                    .flatMap(reg -> reg.get(Enchantments.LOOTING));
            if (lootingHolder.isPresent()) {
                lootingLevel = EnchantmentHelper.getEnchantmentLevel(lootingHolder.get(), livingAttacker);
            }
        }

        // Multiplicador: 4 base + 1 por cada nivel del encantamiento Botín
        int multiplier = 4 + lootingLevel;

        // Si el mob no arrojó ningún ítem de manera natural (como aldeanos, murciélagos, etc.),
        // generar una recompensa base de esmeraldas para que la batalla siempre sea gratificante
        if (event.getDrops().isEmpty()) {
            ItemStack baseReward = new ItemStack(Items.EMERALD, Math.min(multiplier, 64));
            ItemEntity rewardDrop = new ItemEntity(
                    host.level(),
                    host.getX(), host.getY() + 0.5D, host.getZ(),
                    baseReward
            );
            rewardDrop.setDefaultPickUpDelay();
            try {
                event.getDrops().add(rewardDrop);
            } catch (UnsupportedOperationException e) {
                host.level().addFreshEntity(rewardDrop);
            }
        }

        List<ItemEntity> extraDrops = new ArrayList<>();
        for (ItemEntity drop : event.getDrops()) {
            ItemStack stack = drop.getItem();
            if (stack.isEmpty()) continue;

            int originalCount = stack.getCount();
            int totalCount = originalCount * multiplier;
            int maxStack = stack.getMaxStackSize();

            if (totalCount <= maxStack) {
                stack.setCount(totalCount);
            } else {
                stack.setCount(maxStack);
                int remaining = totalCount - maxStack;
                while (remaining > 0) {
                    int countToAdd = Math.min(remaining, maxStack);
                    ItemStack extraStack = stack.copyWithCount(countToAdd);
                    ItemEntity extraEntity = new ItemEntity(
                            host.level(),
                            drop.getX(), drop.getY(), drop.getZ(),
                            extraStack
                    );
                    extraEntity.setDefaultPickUpDelay();
                    extraDrops.add(extraEntity);
                    remaining -= countToAdd;
                }
            }
        }

        try {
            event.getDrops().addAll(extraDrops);
        } catch (UnsupportedOperationException e) {
            for (ItemEntity extra : extraDrops) {
                host.level().addFreshEntity(extra);
            }
        }

        // Mensaje flotante al jugador sobre la barra de acción (evita saturar el chat)
        if (attackerEntity instanceof Player player) {
            Component msg = lootingLevel > 0
                    ? Component.translatable("newcolleaguemod.msg.corruption.purified_loot_looting", multiplier, lootingLevel)
                    : Component.translatable("newcolleaguemod.msg.corruption.purified_loot", multiplier);
            sendFloatingMessage(player, msg.copy().withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
            if (host.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, host.getX(), host.getY() + 0.8D, host.getZ(), 16, 0.4D, 0.4D, 0.4D, 0.05D);
            }
        }
    }
}
