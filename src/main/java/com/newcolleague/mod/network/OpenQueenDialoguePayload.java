package com.newcolleague.mod.network;

import com.newcolleague.mod.NewColleagueMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

public record OpenQueenDialoguePayload(
        int queenEntityId,
        String queenTitle,
        String tribeName,
        boolean pacifistRouteChosen,
        boolean isRuler,
        boolean playerOwnsAnotherTribe,
        boolean isDownedJudgment,
        List<String> presentProfessions
) implements CustomPacketPayload {

    public OpenQueenDialoguePayload(int queenEntityId, String queenTitle, String tribeName, boolean pacifistRouteChosen, boolean isRuler, boolean playerOwnsAnotherTribe, boolean isDownedJudgment) {
        this(queenEntityId, queenTitle, tribeName, pacifistRouteChosen, isRuler, playerOwnsAnotherTribe, isDownedJudgment, List.of());
    }

    public OpenQueenDialoguePayload(int queenEntityId, String queenTitle, String tribeName, boolean pacifistRouteChosen, boolean isRuler) {
        this(queenEntityId, queenTitle, tribeName, pacifistRouteChosen, isRuler, false, false, List.of());
    }

    public static final Type<OpenQueenDialoguePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(NewColleagueMod.MODID, "open_queen_dialogue"));

    public static final StreamCodec<ByteBuf, OpenQueenDialoguePayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                ByteBufCodecs.VAR_INT.encode(buf, payload.queenEntityId());
                ByteBufCodecs.STRING_UTF8.encode(buf, payload.queenTitle());
                ByteBufCodecs.STRING_UTF8.encode(buf, payload.tribeName());
                ByteBufCodecs.BOOL.encode(buf, payload.pacifistRouteChosen());
                ByteBufCodecs.BOOL.encode(buf, payload.isRuler());
                ByteBufCodecs.BOOL.encode(buf, payload.playerOwnsAnotherTribe());
                ByteBufCodecs.BOOL.encode(buf, payload.isDownedJudgment());
                List<String> profs = payload.presentProfessions() != null ? payload.presentProfessions() : List.of();
                buf.writeInt(profs.size());
                for (String p : profs) {
                    ByteBufCodecs.STRING_UTF8.encode(buf, p);
                }
            },
            buf -> {
                int qId = ByteBufCodecs.VAR_INT.decode(buf);
                String title = ByteBufCodecs.STRING_UTF8.decode(buf);
                String tribe = ByteBufCodecs.STRING_UTF8.decode(buf);
                boolean pacifist = ByteBufCodecs.BOOL.decode(buf);
                boolean ruler = ByteBufCodecs.BOOL.decode(buf);
                boolean ownsOther = ByteBufCodecs.BOOL.decode(buf);
                boolean downed = ByteBufCodecs.BOOL.decode(buf);
                int count = buf.readInt();
                List<String> profs = new ArrayList<>(count);
                for (int i = 0; i < count; i++) {
                    profs.add(ByteBufCodecs.STRING_UTF8.decode(buf));
                }
                return new OpenQueenDialoguePayload(qId, title, tribe, pacifist, ruler, ownsOther, downed, profs);
            }
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
