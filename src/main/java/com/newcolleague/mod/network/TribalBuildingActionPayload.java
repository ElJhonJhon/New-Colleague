package com.newcolleague.mod.network;

import com.newcolleague.mod.NewColleagueMod;
import com.newcolleague.mod.entity.AbstractTribalEntity;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record TribalBuildingActionPayload(
        int queenEntityId,
        int actionType,
        int structureTypeOrdinal,
        BlockPos targetPos,
        int builderCount,
        int rotationIndex,
        int variantOrdinal
) implements CustomPacketPayload {

    public static final int ACTION_START_BUILD = 1;
    public static final int ACTION_START_BUILD_AT = 2;
    public static final int ACTION_TOGGLE_AUTONOMOUS = 3;
    public static final int ACTION_SET_BUILDER_COUNT = 4;
    public static final int ACTION_CANCEL_PROJECT = 5;
    public static final int ACTION_DISMANTLE_STRUCTURE = 6;
    public static final int ACTION_RELOCATE_STRUCTURE = 7;

    public TribalBuildingActionPayload(int queenEntityId, int actionType, int structureTypeOrdinal) {
        this(queenEntityId, actionType, structureTypeOrdinal, BlockPos.ZERO, 0, 0, 0);
    }

    public TribalBuildingActionPayload(int queenEntityId, int actionType, int structureTypeOrdinal, int variantOrdinal) {
        this(queenEntityId, actionType, structureTypeOrdinal, BlockPos.ZERO, 0, 0, variantOrdinal);
    }

    public TribalBuildingActionPayload(int queenEntityId, int actionType, int structureTypeOrdinal, BlockPos targetPos, int builderCount) {
        this(queenEntityId, actionType, structureTypeOrdinal, targetPos, builderCount, 0, 0);
    }

    public TribalBuildingActionPayload(int queenEntityId, int actionType, int structureTypeOrdinal, BlockPos targetPos, int builderCount, int rotationIndex) {
        this(queenEntityId, actionType, structureTypeOrdinal, targetPos, builderCount, rotationIndex, 0);
    }

    public static final Type<TribalBuildingActionPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(NewColleagueMod.MODID, "tribal_building_action"));

    public static final StreamCodec<ByteBuf, TribalBuildingActionPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeInt(p.queenEntityId());
                buf.writeByte(p.actionType());
                buf.writeByte(p.structureTypeOrdinal());
                BlockPos.STREAM_CODEC.encode(buf, p.targetPos());
                buf.writeByte(p.builderCount());
                buf.writeByte(p.rotationIndex());
                buf.writeByte(p.variantOrdinal());
            },
            buf -> new TribalBuildingActionPayload(
                    buf.readInt(),
                    buf.readByte(),
                    buf.readByte(),
                    BlockPos.STREAM_CODEC.decode(buf),
                    buf.readByte(),
                    buf.readByte(),
                    buf.readByte()
            )
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TribalBuildingActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            Entity entity = player.level().getEntity(payload.queenEntityId());
            if (entity instanceof AbstractTribalEntity queen && queen.isAnyQueen() && queen.isAlive()) {
                queen.handleBuildingAction(player, payload);
            }
        });
    }
}
