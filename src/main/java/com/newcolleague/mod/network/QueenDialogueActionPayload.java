package com.newcolleague.mod.network;

import com.newcolleague.mod.NewColleagueMod;
import com.newcolleague.mod.entity.KoboldGirlEntity;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record QueenDialogueActionPayload(int queenEntityId, int actionId, String extraData) implements CustomPacketPayload {

    public static final int ACTION_JUST_PASSING = 1;
    public static final int ACTION_CHALLENGE_DUEL = 2;
    public static final int ACTION_PASSIVE_PROGRESS = 3;
    public static final int ACTION_RULER_CALL_ALL_FOLLOW = 4;
    public static final int ACTION_RULER_CALL_ALL_WORK = 5;
    public static final int ACTION_RULER_CALL_ALL_GUARD = 6;
    public static final int ACTION_RULER_COLLECT_TRIBUTES = 7;
    public static final int ACTION_RULER_TRIBE_REPORT = 8;
    public static final int ACTION_RULER_EXPANSION_MENU = 9;
    public static final int ACTION_JUDGMENT_EXECUTE = 10;
    public static final int ACTION_JUDGMENT_SPARE = 11;
    public static final int ACTION_RULER_TOGGLE_ATTACK_CREEPERS = 12;
    public static final int ACTION_RULER_TOGGLE_ATTACK_ENDERMANS = 13;
    public static final int ACTION_RULER_TIER_ASCENSION = 14;
    public static final int ACTION_RULER_CALL_HALF_FOLLOW = 15;
    public static final int ACTION_RULER_CALL_PROFESSION_FOLLOW = 16;

    public QueenDialogueActionPayload(int queenEntityId, int actionId) {
        this(queenEntityId, actionId, "");
    }

    public static final Type<QueenDialogueActionPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(NewColleagueMod.MODID, "queen_dialogue_action"));

    public static final StreamCodec<ByteBuf, QueenDialogueActionPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, QueenDialogueActionPayload::queenEntityId,
                    ByteBufCodecs.VAR_INT, QueenDialogueActionPayload::actionId,
                    ByteBufCodecs.STRING_UTF8, QueenDialogueActionPayload::extraData,
                    QueenDialogueActionPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(QueenDialogueActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            Entity entity = player.level().getEntity(payload.queenEntityId());
            if (entity instanceof KoboldGirlEntity queen && (queen.isAnyQueen() || queen.isDownedQueen()) && queen.isAlive()) {
                queen.handleDialogueAction(player, payload.actionId(), payload.extraData());
            }
        });
    }
}
