package com.newcolleague.mod.network;

import com.newcolleague.mod.NewColleagueMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * Sincroniza al cliente la lista de entradas desbloqueadas del libro guía.
 */
public record SyncBookProgressionPayload(List<String> unlockedIds) implements CustomPacketPayload {

    public static final Type<SyncBookProgressionPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(NewColleagueMod.MODID, "sync_book_progression"));

    public static final StreamCodec<ByteBuf, SyncBookProgressionPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                List<String> list = payload.unlockedIds() != null ? payload.unlockedIds() : List.of();
                ByteBufCodecs.VAR_INT.encode(buf, list.size());
                for (String id : list) {
                    ByteBufCodecs.STRING_UTF8.encode(buf, id);
                }
            },
            buf -> {
                int size = ByteBufCodecs.VAR_INT.decode(buf);
                List<String> list = new ArrayList<>(Math.max(0, size));
                for (int i = 0; i < size; i++) {
                    list.add(ByteBufCodecs.STRING_UTF8.decode(buf));
                }
                return new SyncBookProgressionPayload(list);
            }
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
