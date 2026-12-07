package com.newcolleague.mod.network;

import com.newcolleague.mod.NewColleagueMod;
import com.newcolleague.mod.entity.KoboldGirlEntity;
import com.newcolleague.mod.sound.ModSounds;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record RenameKoboldPayload(int entityId, String newName, boolean isTribeRename) implements CustomPacketPayload {

    public static final Type<RenameKoboldPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(NewColleagueMod.MODID, "rename_kobold"));

    public static final StreamCodec<ByteBuf, RenameKoboldPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, RenameKoboldPayload::entityId,
                    ByteBufCodecs.STRING_UTF8, RenameKoboldPayload::newName,
                    ByteBufCodecs.BOOL, RenameKoboldPayload::isTribeRename,
                    RenameKoboldPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(RenameKoboldPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            Entity entity = player.level().getEntity(payload.entityId());
            if (!(entity instanceof KoboldGirlEntity kobold) || !kobold.isAlive()) return;
            if (!kobold.isOwnedBy(player)) {
                player.sendSystemMessage(Component.translatable("message.newcolleaguemod.rename.not_owner").withStyle(ChatFormatting.RED));
                return;
            }

            String cleanedName = payload.newName().trim();
            if (cleanedName.length() > 32) {
                cleanedName = cleanedName.substring(0, 32);
            }

            if (payload.isTribeRename()) {
                if (!kobold.isAnyQueen()) {
                    player.sendSystemMessage(Component.translatable("message.newcolleaguemod.rename.only_queen", kobold.getTribeQueenRankLowerComponent())
                            .withStyle(ChatFormatting.RED));
                    return;
                }
                if (cleanedName.isEmpty()) {
                    player.sendSystemMessage(Component.translatable("message.newcolleaguemod.rename.empty_tribe").withStyle(ChatFormatting.RED));
                    return;
                }
                kobold.renameTribe(player, cleanedName);
            } else {
                kobold.setCustomGivenName(cleanedName);
                kobold.updateRulerCustomName();
                kobold.playSound(ModSounds.KOBOLD_ACCEPT.get(), 1.0F, 1.1F);
                if (kobold.level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, kobold.getX(), kobold.getY() + 1.2D, kobold.getZ(), 8, 0.3D, 0.3D, 0.3D, 0.05D);
                }
                if (cleanedName.isEmpty()) {
                    player.sendSystemMessage(Component.translatable("message.newcolleaguemod.rename.reset").withStyle(ChatFormatting.GREEN));
                } else {
                    player.sendSystemMessage(Component.translatable("message.newcolleaguemod.rename.success",
                            Component.literal(cleanedName).withStyle(ChatFormatting.YELLOW)).withStyle(ChatFormatting.GREEN));
                }
            }
        });
    }
}
