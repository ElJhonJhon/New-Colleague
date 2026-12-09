package com.newcolleague.mod.book;

import com.newcolleague.mod.NewColleagueMod;
import com.newcolleague.mod.entity.AbstractTribalEntity;
import com.newcolleague.mod.entity.ModItems;
import com.newcolleague.mod.entity.boss.SpikeBeastEntity;
import com.newcolleague.mod.network.SyncBookProgressionPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Gestiona el desbloqueo automático (Modo Progresivo) y la entrega inicial del libro guía.
 */
@EventBusSubscriber(modid = NewColleagueMod.MODID)
public class BookProgressionEvents {

    private static final Map<UUID, Boolean> LAST_CREATIVE_STATE = new ConcurrentHashMap<>();

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        LAST_CREATIVE_STATE.put(player.getUUID(), player.isCreative());

        BookProgressionData data = player.getData(ModAttachments.BOOK_PROGRESSION);
        if (!data.starterBookGiven()) {
            ItemStack bookStack = new ItemStack(ModItems.LAS_OTRAS_RAZAS_LIBRO.get());
            if (!player.getInventory().add(bookStack)) {
                player.drop(bookStack, false, net.minecraft.util.Prediction.SERVER_ONLY);
            }
            data = data.withStarterBookGiven(true);
            player.setData(ModAttachments.BOOK_PROGRESSION, data);
        }
        syncToClient(player, data);
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            LAST_CREATIVE_STATE.remove(player.getUUID());
        }
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            syncToClient(player, player.getData(ModAttachments.BOOK_PROGRESSION));
        }
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            syncToClient(player, player.getData(ModAttachments.BOOK_PROGRESSION));
        }
    }

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        inspectEntityForUnlocks(player, event.getTarget());
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        boolean nowCreative = player.isCreative();
        Boolean prevCreative = LAST_CREATIVE_STATE.put(player.getUUID(), nowCreative);
        if (prevCreative != null && prevCreative != nowCreative && player.level().getServer() != null) {
            player.level().getServer().getCommands().sendCommands(player);
        }

        if (player.tickCount % 40 != 0) return;

        // Verificar si tiene el Báculo en el inventario
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty() && stack.is(ModItems.BACULO.get())) {
                unlockEntry(player, BookProgressionData.BACULO);
                break;
            }
        }

        // Escanear entidades cercanas (tribus, reinas, oficios y bestias)
        List<Entity> nearby = player.level().getEntities(player, player.getBoundingBox().inflate(20.0D));
        for (Entity entity : nearby) {
            inspectEntityForUnlocks(player, entity);
        }
    }

    private static void inspectEntityForUnlocks(ServerPlayer player, Entity entity) {
        if (entity instanceof AbstractTribalEntity kobold && kobold.isAlive()) {
            unlockEntry(player, BookProgressionData.TRIBUS_KOBOLDS);
            unlockEntry(player, BookProgressionData.PROFESSIONS);
            if (kobold.isAnyQueen()) {
                unlockEntry(player, BookProgressionData.QUEEN_DIPLOMACY);
            }
        } else if (entity instanceof SpikeBeastEntity spike && spike.isAlive()) {
            unlockEntry(player, BookProgressionData.BEAST_SPIKE);
        }
    }

    public static boolean unlockEntry(ServerPlayer player, String unlockId) {
        if (unlockId == null || unlockId.isBlank()) return false;
        BookProgressionData current = player.getData(ModAttachments.BOOK_PROGRESSION);
        if (current.isUnlocked(unlockId)) {
            return false;
        }
        BookProgressionData updated = current.withUnlocked(unlockId);
        player.setData(ModAttachments.BOOK_PROGRESSION, updated);
        syncToClient(player, updated);

        player.level().playSound(
                null,
                player.getX(),
                player.getY(),
                player.getZ(),
                SoundEvents.BOOK_PAGE_TURN,
                SoundSource.PLAYERS,
                0.75F,
                1.15F
        );
        player.sendSystemMessage(
                Component.translatable(
                        "book.newcolleaguemod.unlocked_toast",
                        Component.translatable("book.newcolleaguemod.entry." + unlockId)
                ).withStyle(ChatFormatting.GOLD)
        );
        return true;
    }

    public static void unlockAll(ServerPlayer player) {
        BookProgressionData updated = player.getData(ModAttachments.BOOK_PROGRESSION).withAllUnlocked();
        player.setData(ModAttachments.BOOK_PROGRESSION, updated);
        syncToClient(player, updated);
    }

    public static void resetAll(ServerPlayer player) {
        BookProgressionData updated = player.getData(ModAttachments.BOOK_PROGRESSION).withReset();
        player.setData(ModAttachments.BOOK_PROGRESSION, updated);
        syncToClient(player, updated);
    }

    public static void syncToClient(ServerPlayer player, BookProgressionData data) {
        PacketDistributor.sendToPlayer(player, new SyncBookProgressionPayload(new ArrayList<>(data.unlockedIds())));
    }

    public static void resetServerCache() {
        LAST_CREATIVE_STATE.clear();
    }
}
