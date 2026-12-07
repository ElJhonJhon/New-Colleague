package com.newcolleague.mod.network;

import com.newcolleague.mod.NewColleagueMod;
import com.newcolleague.mod.entity.AbstractTribalEntity;
import com.newcolleague.mod.entity.KoboldGirlEntity;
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
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record ChangeWeaponSpecialtyPayload(int entityId, int specialtyOrdinal) implements CustomPacketPayload {

    public static final Type<ChangeWeaponSpecialtyPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(NewColleagueMod.MODID, "change_weapon_specialty"));

    public static final StreamCodec<ByteBuf, ChangeWeaponSpecialtyPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, ChangeWeaponSpecialtyPayload::entityId,
                    ByteBufCodecs.VAR_INT, ChangeWeaponSpecialtyPayload::specialtyOrdinal,
                    ChangeWeaponSpecialtyPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ChangeWeaponSpecialtyPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            Entity entity = player.level().getEntity(payload.entityId());
            if (!(entity instanceof KoboldGirlEntity kobold) || !kobold.isAlive()) return;
            if (!kobold.isOwnedBy(player)) {
                player.sendSystemMessage(Component.translatable("message.newcolleaguemod.guard_specialty.not_owner").withStyle(ChatFormatting.RED));
                return;
            }
            if (kobold.getProfession() != AbstractTribalEntity.KoboldProfession.GUARD || kobold.getProfessionTier() < 3) {
                player.sendSystemMessage(Component.translatable("message.newcolleaguemod.guard_specialty.tier_required").withStyle(ChatFormatting.RED));
                return;
            }

            AbstractTribalEntity.WeaponSpecialty specialty = AbstractTribalEntity.WeaponSpecialty.fromOrdinal(payload.specialtyOrdinal());
            kobold.setWeaponSpecialty(specialty);
            kobold.autoEquipForWorkOrDefense();

            if (player.level() instanceof ServerLevel serverLevel) {
                serverLevel.playSound(null, kobold.getX(), kobold.getY(), kobold.getZ(),
                        SoundEvents.ARMOR_EQUIP_IRON, SoundSource.PLAYERS, 1.0F, 1.2F);
                serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                        kobold.getX(), kobold.getY() + 1.0D, kobold.getZ(), 8, 0.3D, 0.3D, 0.3D, 0.05D);
            }

            Component name = kobold.getCustomGivenName().isEmpty()
                    ? Component.translatable("entity.newcolleaguemod.kobold_girl.guard_default")
                    : Component.literal(kobold.getCustomGivenName());
            player.sendSystemMessage(Component.translatable("message.newcolleaguemod.guard_specialty.changed",
                    name,
                    specialty.getDisplayNameComponent().copy().withStyle(ChatFormatting.YELLOW),
                    specialty.getRoleTitleComponent().copy().withStyle(ChatFormatting.YELLOW))
                    .withStyle(ChatFormatting.AQUA));
        });
    }
}
