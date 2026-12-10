package com.newcolleague.mod.network;

import com.newcolleague.mod.NewColleagueMod;
import com.newcolleague.mod.entity.KoboldGirlEntity;
import com.newcolleague.mod.entity.scout.ScoutExpeditionTarget;
import com.newcolleague.mod.entity.scout.ScoutExpeditionTracker;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record StartScoutExpeditionPayload(int entityId, int targetOrdinal) implements CustomPacketPayload {

    public static final Type<StartScoutExpeditionPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(NewColleagueMod.MODID, "start_scout_expedition"));

    public static final StreamCodec<ByteBuf, StartScoutExpeditionPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, StartScoutExpeditionPayload::entityId,
                    ByteBufCodecs.VAR_INT, StartScoutExpeditionPayload::targetOrdinal,
                    StartScoutExpeditionPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(StartScoutExpeditionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            Entity entity = player.level().getEntity(payload.entityId());
            if (!(entity instanceof KoboldGirlEntity kobold) || !kobold.isAlive()) return;
            if (!kobold.isOwnedBy(player)) {
                player.sendSystemMessage(Component.translatable("message.newcolleaguemod.expedition.not_owner").withStyle(ChatFormatting.RED));
                return;
            }
            ScoutExpeditionTarget target = ScoutExpeditionTarget.fromOrdinal(payload.targetOrdinal());
            ScoutExpeditionTracker.get().startExpedition(player, kobold, target);
        });
    }
}
