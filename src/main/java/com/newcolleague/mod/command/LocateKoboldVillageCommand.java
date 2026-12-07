package com.newcolleague.mod.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.datafixers.util.Pair;
import com.newcolleague.mod.NewColleagueMod;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Locale;
import java.util.Optional;

/**
 * Comandos para localizar aldeas Kobold según su variante de bioma:
 * - /locatekobold [bioma]
 * - /kobold locate [bioma]
 * - /locatevillage [bioma]
 */
@EventBusSubscriber(modid = NewColleagueMod.MODID)
public class LocateKoboldVillageCommand {

    public enum VillageTarget {
        ANY("newcolleaguemod.locate.target.any", null, ChatFormatting.AQUA, "cercana", "nearest", "any", "todas", "cualquiera"),
        PLAINS("newcolleaguemod.variant.plains", "kobold_village_plains", ChatFormatting.GREEN, "planicie", "plains", "llanura"),
        BIRCH("newcolleaguemod.variant.birch", "kobold_village_abedul", ChatFormatting.YELLOW, "abedul", "birch", "bosque_abedul"),
        CHERRY("newcolleaguemod.variant.cherry", "kobold_village_cerezos", ChatFormatting.LIGHT_PURPLE, "cerezos", "cherry", "pink", "cerezo"),
        SAVANNA("newcolleaguemod.variant.savanna", "kobold_village_sabana", ChatFormatting.GOLD, "sabana", "savanna"),
        TAIGA("newcolleaguemod.variant.taiga", "kobold_village_taiga", ChatFormatting.DARK_GREEN, "taiga"),
        SPIKE("newcolleaguemod.locate.target.spike", "spike_cave", ChatFormatting.RED, "spike", "cueva_spike", "jefe", "boss");

        private final String translationKey;
        private final String structurePath;
        private final ChatFormatting formatting;
        private final String[] aliases;

        VillageTarget(String translationKey, String structurePath, ChatFormatting formatting, String... aliases) {
            this.translationKey = translationKey;
            this.structurePath = structurePath;
            this.formatting = formatting;
            this.aliases = aliases;
        }

        public Component getDisplayNameComponent() {
            return Component.translatable(this.translationKey);
        }

        public String getDisplayName() {
            return Component.translatable(this.translationKey).getString();
        }

        public String getStructurePath() {
            return structurePath;
        }

        public ChatFormatting getFormatting() {
            return formatting;
        }

        public static VillageTarget fromQuery(String query) {
            if (query == null || query.isBlank()) return ANY;
            String clean = query.trim().toLowerCase(Locale.ROOT);
            for (VillageTarget target : values()) {
                if (target.name().equalsIgnoreCase(clean)) return target;
                for (String alias : target.aliases) {
                    if (alias.equalsIgnoreCase(clean)) return target;
                }
            }
            return null;
        }
    }

    private static final SuggestionProvider<CommandSourceStack> SUGGEST_BIOMES = (context, builder) -> {
        builder.suggest("cercana");
        builder.suggest("planicie");
        builder.suggest("abedul");
        builder.suggest("cerezos");
        builder.suggest("sabana");
        builder.suggest("taiga");
        builder.suggest("spike");
        return builder.buildFuture();
    };

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        // 1. /locatekobold [bioma]
        LiteralArgumentBuilder<CommandSourceStack> locateKoboldCmd = Commands.literal("locatekobold")
                .requires(source -> true)
                .executes(ctx -> executeLocate(ctx, VillageTarget.ANY))
                .then(Commands.argument("bioma", StringArgumentType.word())
                        .suggests(SUGGEST_BIOMES)
                        .executes(ctx -> executeLocate(ctx, VillageTarget.fromQuery(StringArgumentType.getString(ctx, "bioma")))));

        dispatcher.register(locateKoboldCmd);

        // 2. /locatevillage [bioma] (alias conveniente)
        LiteralArgumentBuilder<CommandSourceStack> locateVillageCmd = Commands.literal("locatevillage")
                .requires(source -> true)
                .executes(ctx -> executeLocate(ctx, VillageTarget.ANY))
                .then(Commands.argument("bioma", StringArgumentType.word())
                        .suggests(SUGGEST_BIOMES)
                        .executes(ctx -> executeLocate(ctx, VillageTarget.fromQuery(StringArgumentType.getString(ctx, "bioma")))));

        dispatcher.register(locateVillageCmd);

        // 3. /kobold locate [bioma] (subcomando de /kobold)
        LiteralArgumentBuilder<CommandSourceStack> koboldSubCmd = Commands.literal("kobold")
                .requires(source -> true)
                .then(Commands.literal("locate")
                        .executes(ctx -> executeLocate(ctx, VillageTarget.ANY))
                        .then(Commands.argument("bioma", StringArgumentType.word())
                                .suggests(SUGGEST_BIOMES)
                                .executes(ctx -> executeLocate(ctx, VillageTarget.fromQuery(StringArgumentType.getString(ctx, "bioma"))))));

        dispatcher.register(koboldSubCmd);
    }

    private static boolean checkCreativeOrOp(CommandSourceStack source) {
        Entity entity = source.getEntity();
        if (entity instanceof Player player) {
            if (!player.isCreative()) {
                source.sendFailure(Component.translatable("newcolleaguemod.cmd.creative_only")
                        .withStyle(ChatFormatting.RED));
                return false;
            }
        }
        return true;
    }

    private static int executeLocate(CommandContext<CommandSourceStack> ctx, VillageTarget target) {
        CommandSourceStack source = ctx.getSource();
        if (!checkCreativeOrOp(source)) return 0;

        if (target == null) {
            source.sendFailure(Component.translatable("newcolleaguemod.cmd.locate.invalid_biome")
                    .withStyle(ChatFormatting.RED));
            return 0;
        }

        ServerLevel level = source.getLevel();
        BlockPos originPos = BlockPos.containing(source.getPosition());
        var structLookup = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);

        HolderSet<Structure> holderSet;
        if (target == VillageTarget.ANY) {
            TagKey<Structure> tag = TagKey.create(Registries.STRUCTURE, Identifier.fromNamespaceAndPath(NewColleagueMod.MODID, "kobold_villages"));
            Optional<HolderSet.Named<Structure>> tagHolders = structLookup.get(tag);
            if (tagHolders.isEmpty()) {
                source.sendFailure(Component.translatable("newcolleaguemod.cmd.locate.no_tag")
                        .withStyle(ChatFormatting.RED));
                return 0;
            }
            holderSet = tagHolders.get();
        } else {
            ResourceKey<Structure> structKey = ResourceKey.create(Registries.STRUCTURE, Identifier.fromNamespaceAndPath(NewColleagueMod.MODID, target.getStructurePath()));
            Optional<Holder.Reference<Structure>> structHolder = structLookup.get(structKey);
            if (structHolder.isEmpty()) {
                source.sendFailure(Component.translatable("newcolleaguemod.cmd.locate.not_registered", target.getStructurePath())
                        .withStyle(ChatFormatting.RED));
                return 0;
            }
            holderSet = HolderSet.direct(structHolder.get());
        }

        // Búsqueda en un radio de 150 chunks (~2400 bloques)
        source.sendSuccess(() -> Component.translatable("newcolleaguemod.cmd.locate.searching", target.getDisplayNameComponent())
                .withStyle(ChatFormatting.GRAY), false);

        Pair<BlockPos, Holder<Structure>> result = level.getChunkSource().getGenerator().findNearestMapStructure(level, holderSet, originPos, 150, false);

        if (result == null || result.getFirst() == null) {
            source.sendFailure(Component.translatable("newcolleaguemod.cmd.locate.not_found", target.getDisplayNameComponent())
                    .withStyle(ChatFormatting.YELLOW));
            return 0;
        }

        BlockPos targetPos = result.getFirst();
        Holder<Structure> foundStruct = result.getSecond();

        // Determinar nombre del bioma encontrado
        Component resolvedComp = target.getDisplayNameComponent();
        ChatFormatting resolvedColor = target.getFormatting();

        if (target == VillageTarget.ANY && foundStruct != null) {
            Identifier id = structLookup.getKey(foundStruct.value());
            if (id != null) {
                String path = id.getPath();
                if (path.contains("abedul")) {
                    resolvedComp = Component.translatable("newcolleaguemod.variant.birch");
                    resolvedColor = ChatFormatting.YELLOW;
                } else if (path.contains("cerezos")) {
                    resolvedComp = Component.translatable("newcolleaguemod.variant.cherry");
                    resolvedColor = ChatFormatting.LIGHT_PURPLE;
                } else if (path.contains("sabana")) {
                    resolvedComp = Component.translatable("newcolleaguemod.variant.savanna");
                    resolvedColor = ChatFormatting.GOLD;
                } else if (path.contains("taiga")) {
                    resolvedComp = Component.translatable("newcolleaguemod.variant.taiga");
                    resolvedColor = ChatFormatting.DARK_GREEN;
                } else if (path.contains("plains") || path.contains("planicie")) {
                    resolvedComp = Component.translatable("newcolleaguemod.variant.plains");
                    resolvedColor = ChatFormatting.GREEN;
                }
            }
        }

        int dx = originPos.getX() - targetPos.getX();
        int dz = originPos.getZ() - targetPos.getZ();
        int dist = (int) Math.round(Math.sqrt(dx * dx + dz * dz));

        String tpCommand = "/tp @s " + targetPos.getX() + " ~ " + targetPos.getZ();

        Component coordsComponent = Component.literal("[" + targetPos.getX() + ", ~, " + targetPos.getZ() + "]")
                .withStyle(style -> style
                        .withColor(ChatFormatting.GREEN)
                        .withUnderlined(true)
                        .withClickEvent(new ClickEvent.SuggestCommand(tpCommand))
                        .withHoverEvent(new HoverEvent.ShowText(Component.translatable("newcolleaguemod.cmd.locate.paste_hover", tpCommand))));

        Component tpBtn = Component.translatable("newcolleaguemod.cmd.locate.tp_button")
                .withStyle(style -> style
                        .withColor(ChatFormatting.AQUA)
                        .withBold(true)
                        .withClickEvent(new ClickEvent.RunCommand(tpCommand))
                        .withHoverEvent(new HoverEvent.ShowText(Component.translatable("newcolleaguemod.cmd.locate.tp_hover"))));

        String msgKey = target == VillageTarget.SPIKE ? "newcolleaguemod.cmd.locate.found_spike" : "newcolleaguemod.cmd.locate.found_village";

        Component responseMsg = Component.translatable(msgKey,
                        resolvedComp.copy().withStyle(resolvedColor, ChatFormatting.BOLD),
                        coordsComponent,
                        dist)
                .withStyle(ChatFormatting.WHITE)
                .append(tpBtn);

        source.sendSuccess(() -> responseMsg, false);
        return 1;
    }
}
