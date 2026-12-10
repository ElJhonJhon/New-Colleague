package com.newcolleague.mod.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.newcolleague.mod.NewColleagueMod;
import com.newcolleague.mod.entity.AbstractTribalEntity;
import com.newcolleague.mod.entity.AbstractTribalEntity.KoboldProfession;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/**
 * Comando /kobold tier para subir el Tier de profesiones (individual o general)
 * exclusivamente en modo Creativo y solo sobre tribus propiedad del jugador.
 */
@EventBusSubscriber(modid = NewColleagueMod.MODID)
public class KoboldTierCommand {

    private static final double DEFAULT_RADIUS = 128.0D;

    private static final SuggestionProvider<CommandSourceStack> SUGGEST_PROFESSIONS = (ctx, builder) -> {
        for (KoboldProfession prof : KoboldProfession.values()) {
            if (prof != KoboldProfession.NONE) {
                builder.suggest(prof.name().toLowerCase(Locale.ROOT));
            }
        }
        return builder.buildFuture();
    };

    private static final SuggestionProvider<CommandSourceStack> SUGGEST_TIERS = (ctx, builder) -> {
        builder.suggest(2);
        builder.suggest(3);
        builder.suggest(4);
        return builder.buildFuture();
    };

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    private static boolean isCreativePlayer(CommandSourceStack source) {
        return source.getEntity() instanceof ServerPlayer player && player.isCreative();
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("kobold")
                .then(Commands.literal("tier")
                        .requires(KoboldTierCommand::isCreativePlayer)
                        // /kobold tier entity <entidad> [tier]
                        .then(Commands.literal("entity")
                                .then(Commands.argument("target", EntityArgument.entity())
                                        .executes(ctx -> executeEntity(ctx, EntityArgument.getEntity(ctx, "target"), null))
                                        .then(Commands.argument("tier", IntegerArgumentType.integer(2, 4))
                                                .suggests(SUGGEST_TIERS)
                                                .executes(ctx -> executeEntity(ctx, EntityArgument.getEntity(ctx, "target"), IntegerArgumentType.getInteger(ctx, "tier"))))))
                        // /kobold tier profession <profesion> [tier] [radio]
                        .then(Commands.literal("profession")
                                .then(Commands.argument("profesion", StringArgumentType.word())
                                        .suggests(SUGGEST_PROFESSIONS)
                                        .executes(ctx -> executeProfession(ctx, StringArgumentType.getString(ctx, "profesion"), null, DEFAULT_RADIUS))
                                        .then(Commands.argument("tier", IntegerArgumentType.integer(2, 4))
                                                .suggests(SUGGEST_TIERS)
                                                .executes(ctx -> executeProfession(ctx, StringArgumentType.getString(ctx, "profesion"), IntegerArgumentType.getInteger(ctx, "tier"), DEFAULT_RADIUS))
                                                .then(Commands.argument("radio", DoubleArgumentType.doubleArg(8.0D, 512.0D))
                                                        .executes(ctx -> executeProfession(ctx, StringArgumentType.getString(ctx, "profesion"), IntegerArgumentType.getInteger(ctx, "tier"), DoubleArgumentType.getDouble(ctx, "radio")))))))
                        // /kobold tier all [tier] [radio]
                        .then(Commands.literal("all")
                                .executes(ctx -> executeAll(ctx, null, DEFAULT_RADIUS))
                                .then(Commands.argument("tier", IntegerArgumentType.integer(2, 4))
                                        .suggests(SUGGEST_TIERS)
                                        .executes(ctx -> executeAll(ctx, IntegerArgumentType.getInteger(ctx, "tier"), DEFAULT_RADIUS))
                                        .then(Commands.argument("radio", DoubleArgumentType.doubleArg(8.0D, 512.0D))
                                                .executes(ctx -> executeAll(ctx, IntegerArgumentType.getInteger(ctx, "tier"), DoubleArgumentType.getDouble(ctx, "radio"))))))));
    }

    private static @Nullable ServerPlayer requireCreativePlayer(CommandSourceStack source) {
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.translatable("command.newcolleaguemod.player_required").withStyle(ChatFormatting.RED));
            return null;
        }
        if (!player.isCreative()) {
            source.sendFailure(Component.translatable("command.newcolleaguemod.creative_only").withStyle(ChatFormatting.RED));
            return null;
        }
        return player;
    }

    private static int executeEntity(CommandContext<CommandSourceStack> ctx, Entity targetEntity, @Nullable Integer targetTier) {
        CommandSourceStack source = ctx.getSource();
        ServerPlayer player = requireCreativePlayer(source);
        if (player == null) return 0;

        if (!(targetEntity instanceof AbstractTribalEntity kobold) || !kobold.isAlive()) {
            source.sendFailure(Component.translatable("command.newcolleaguemod.tier.not_kobold").withStyle(ChatFormatting.RED));
            return 0;
        }

        if (!kobold.isOwnedBy(player)) {
            source.sendFailure(Component.translatable("command.newcolleaguemod.tier.not_owner").withStyle(ChatFormatting.RED));
            return 0;
        }

        if (kobold.isAnyQueen() || kobold.getProfession() == KoboldProfession.NONE) {
            source.sendFailure(Component.translatable("command.newcolleaguemod.tier.no_profession").withStyle(ChatFormatting.YELLOW));
            return 0;
        }

        int currentTier = kobold.getProfessionTier();
        int desiredTier = targetTier != null ? Math.min(4, targetTier) : Math.min(4, currentTier + 1);
        if (currentTier >= 4 || desiredTier <= currentTier) {
            source.sendFailure(Component.translatable("command.newcolleaguemod.tier.already_tier", currentTier).withStyle(ChatFormatting.YELLOW));
            return 0;
        }

        promoteToTier(kobold, desiredTier);
        Component name = kobold.getScoutDisplayNameComponent();
        source.sendSuccess(() -> Component.translatable(
                "command.newcolleaguemod.tier.entity_success",
                name,
                kobold.getProfessionRankTitleComponent(),
                desiredTier
        ).withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static int executeProfession(CommandContext<CommandSourceStack> ctx, String profInput, @Nullable Integer targetTier, double radius) {
        CommandSourceStack source = ctx.getSource();
        ServerPlayer player = requireCreativePlayer(source);
        if (player == null) return 0;

        KoboldProfession profession = parseProfession(profInput);
        if (profession == null || profession == KoboldProfession.NONE) {
            source.sendFailure(Component.translatable("command.newcolleaguemod.tier.invalid_profession", profInput).withStyle(ChatFormatting.RED));
            return 0;
        }

        AABB box = player.getBoundingBox().inflate(radius);
        List<AbstractTribalEntity> candidates = player.level().getEntitiesOfClass(
                AbstractTribalEntity.class,
                box,
                k -> k.isAlive() && k.isOwnedBy(player) && !k.isAnyQueen() && k.getProfession() == profession
        );

        int upgraded = 0;
        for (AbstractTribalEntity kobold : candidates) {
            int currentTier = kobold.getProfessionTier();
            int desiredTier = targetTier != null ? Math.min(4, targetTier) : Math.min(4, currentTier + 1);
            if (currentTier < 4 && desiredTier > currentTier) {
                promoteToTier(kobold, desiredTier);
                upgraded++;
            }
        }

        if (upgraded == 0) {
            source.sendFailure(Component.translatable("command.newcolleaguemod.tier.none_upgraded", (int) radius).withStyle(ChatFormatting.YELLOW));
            return 0;
        }

        final int count = upgraded;
        source.sendSuccess(() -> Component.translatable(
                "command.newcolleaguemod.tier.profession_success",
                count,
                profession.getDisplayNameComponent()
        ).withStyle(ChatFormatting.GREEN), true);
        return count;
    }

    private static int executeAll(CommandContext<CommandSourceStack> ctx, @Nullable Integer targetTier, double radius) {
        CommandSourceStack source = ctx.getSource();
        ServerPlayer player = requireCreativePlayer(source);
        if (player == null) return 0;

        AABB box = player.getBoundingBox().inflate(radius);
        List<AbstractTribalEntity> candidates = player.level().getEntitiesOfClass(
                AbstractTribalEntity.class,
                box,
                k -> k.isAlive() && k.isOwnedBy(player) && !k.isAnyQueen() && k.getProfession() != KoboldProfession.NONE
        );

        int upgraded = 0;
        for (AbstractTribalEntity kobold : candidates) {
            int currentTier = kobold.getProfessionTier();
            int desiredTier = targetTier != null ? Math.min(4, targetTier) : Math.min(4, currentTier + 1);
            if (currentTier < 4 && desiredTier > currentTier) {
                promoteToTier(kobold, desiredTier);
                upgraded++;
            }
        }

        if (upgraded == 0) {
            source.sendFailure(Component.translatable("command.newcolleaguemod.tier.none_upgraded", (int) radius).withStyle(ChatFormatting.YELLOW));
            return 0;
        }

        final int count = upgraded;
        source.sendSuccess(() -> Component.translatable("command.newcolleaguemod.tier.all_success", count)
                .withStyle(ChatFormatting.GREEN), true);
        return count;
    }

    private static void promoteToTier(AbstractTribalEntity kobold, int targetTier) {
        int current = kobold.getProfessionTier();
        int clamped = Math.max(1, Math.min(4, targetTier));
        for (int t = current + 1; t <= clamped; t++) {
            int reqXp = kobold.getRequiredXPForTier(t);
            if (reqXp < Integer.MAX_VALUE && kobold.getProfessionXP() < reqXp) {
                kobold.setProfessionXP(reqXp);
            }
            kobold.promoteProfessionTier(t);
        }
    }

    private static @Nullable KoboldProfession parseProfession(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String clean = raw.trim().toLowerCase(Locale.ROOT);
        for (KoboldProfession prof : KoboldProfession.values()) {
            if (prof == KoboldProfession.NONE) continue;
            if (prof.name().equalsIgnoreCase(clean) || prof.getDisplayName().equalsIgnoreCase(clean)) {
                return prof;
            }
        }
        return switch (clean) {
            case "exploradora" -> KoboldProfession.SCOUT;
            case "granjera" -> KoboldProfession.FARMER;
            case "guardia" -> KoboldProfession.GUARD;
            case "vigilante" -> KoboldProfession.VIGILANT;
            case "cazadora" -> KoboldProfession.HUNTER;
            case "constructora" -> KoboldProfession.BUILDER;
            case "carpintera" -> KoboldProfession.CARPENTER;
            case "minera" -> KoboldProfession.MINER;
            case "alquimista" -> KoboldProfession.ALCHEMIST;
            case "hechicera" -> KoboldProfession.SORCERESS;
            default -> null;
        };
    }
}
