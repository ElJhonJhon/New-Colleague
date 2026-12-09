package com.newcolleague.mod.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.newcolleague.mod.NewColleagueMod;
import com.newcolleague.mod.book.BookProgressionData;
import com.newcolleague.mod.book.BookProgressionEvents;
import com.newcolleague.mod.entity.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Comando /libro para entregar el códice o gestionar entradas en Modo Progresivo.
 */
@EventBusSubscriber(modid = NewColleagueMod.MODID)
public class BookCommand {

    private static final SuggestionProvider<CommandSourceStack> SUGGEST_ENTRIES = (ctx, builder) -> {
        builder.suggest("all");
        for (String id : BookProgressionData.ALL_UNLOCK_IDS) {
            if (!BookProgressionData.INTRO.equals(id)) {
                builder.suggest(id);
            }
        }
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
        dispatcher.register(Commands.literal("libro")
                .requires(source -> source.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER) || isCreativePlayer(source))
                .then(Commands.literal("give")
                        .requires(source -> source.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER))
                        .executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            ItemStack stack = new ItemStack(ModItems.LAS_OTRAS_RAZAS_LIBRO.get());
                            if (!player.getInventory().add(stack)) {
                                player.drop(stack, false, net.minecraft.util.Prediction.SERVER_ONLY);
                            }
                            ctx.getSource().sendSuccess(() -> Component.translatable("command.newcolleaguemod.libro.given").withStyle(ChatFormatting.GREEN), false);
                            return 1;
                        }))
                .then(Commands.literal("unlockall")
                        .requires(BookCommand::isCreativePlayer)
                        .executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            if (!player.isCreative()) {
                                ctx.getSource().sendFailure(Component.translatable("command.newcolleaguemod.libro.creative_only"));
                                return 0;
                            }
                            BookProgressionEvents.unlockAll(player);
                            ctx.getSource().sendSuccess(() -> Component.translatable("command.newcolleaguemod.libro.unlocked_all").withStyle(ChatFormatting.GOLD), false);
                            return 1;
                        }))
                .then(Commands.literal("unlock")
                        .requires(BookCommand::isCreativePlayer)
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(SUGGEST_ENTRIES)
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    if (!player.isCreative()) {
                                        ctx.getSource().sendFailure(Component.translatable("command.newcolleaguemod.libro.creative_only"));
                                        return 0;
                                    }
                                    String id = StringArgumentType.getString(ctx, "id");
                                    if ("all".equalsIgnoreCase(id)) {
                                        BookProgressionEvents.unlockAll(player);
                                        ctx.getSource().sendSuccess(() -> Component.translatable("command.newcolleaguemod.libro.unlocked_all").withStyle(ChatFormatting.GOLD), false);
                                    } else if (BookProgressionData.ALL_UNLOCK_IDS.contains(id)) {
                                        BookProgressionEvents.unlockEntry(player, id);
                                        ctx.getSource().sendSuccess(() -> Component.translatable("command.newcolleaguemod.libro.unlocked_one", id).withStyle(ChatFormatting.GREEN), false);
                                    } else {
                                        ctx.getSource().sendFailure(Component.translatable("command.newcolleaguemod.libro.unknown_id", id));
                                        return 0;
                                    }
                                    return 1;
                                })))
                .then(Commands.literal("reset")
                        .requires(source -> source.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER))
                        .executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            BookProgressionEvents.resetAll(player);
                            ctx.getSource().sendSuccess(() -> Component.translatable("command.newcolleaguemod.libro.reset").withStyle(ChatFormatting.YELLOW), false);
                            return 1;
                        }))
        );
    }
}
