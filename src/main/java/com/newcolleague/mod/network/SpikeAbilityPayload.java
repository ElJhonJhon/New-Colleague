package com.newcolleague.mod.network;

import com.newcolleague.mod.NewColleagueMod;
import com.newcolleague.mod.entity.boss.SpikeBeastEntity;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SpikeAbilityPayload(byte abilityId) implements CustomPacketPayload {

    public static final byte ABILITY_COMBO = 1;
    public static final byte ABILITY_CHARGE = 2;
    public static final byte ABILITY_SPECIAL = 3;

    public static final Type<SpikeAbilityPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(NewColleagueMod.MODID, "spike_ability"));

    public static final StreamCodec<ByteBuf, SpikeAbilityPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.BYTE, SpikeAbilityPayload::abilityId,
                    SpikeAbilityPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SpikeAbilityPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            if (!(player.getVehicle() instanceof SpikeBeastEntity spike)) return;
            if (!spike.isTame() || !spike.isOwnedBy(player)) return;
            if (spike.isSleeping() || spike.isStunned() || spike.getAttackState() != SpikeBeastEntity.AttackState.NONE) return;

            switch (payload.abilityId()) {
                case ABILITY_COMBO -> {
                    if (spike.getComboCooldown() <= 0) {
                        spike.startPlayerComboAttack(player);
                    }
                }
                case ABILITY_CHARGE -> {
                    if (spike.getChargeCooldown() <= 0) {
                        spike.startPlayerChargeRushAttack(player);
                    }
                }
                case ABILITY_SPECIAL -> {
                    if (spike.getSpecialCooldown() <= 0) {
                        spike.startPlayerSpecialAttack(player);
                    }
                }
                default -> {}
            }
        });
    }
}
