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
        ANY("Más cercana", null, ChatFormatting.AQUA, "cercana", "nearest", "any", "todas", "cualquiera"),
        PLAINS("Planicie", "kobold_village_plains", ChatFormatting.GREEN, "planicie", "plains", "llanura"),
        BIRCH("Abedul", "kobold_village_abedul", ChatFormatting.YELLOW, "abedul", "birch", "bosque_abedul"),
        CHERRY("Cerezos", "kobold_village_cerezos", ChatFormatting.LIGHT_PURPLE, "cerezos", "cherry", "pink", "cerezo"),
        SAVANNA("Sabana", "kobold_village_sabana", ChatFormatting.GOLD, "sabana", "savanna"),
        TAIGA("Taiga", "kobold_village_taiga", ChatFormatting.DARK_GREEN, "taiga"),
        SPIKE("Cueva de Spike", "spike_cave", ChatFormatting.RED, "spike", "cueva_spike", "jefe", "boss");

        private final String displayName;
        private final String structurePath;
        private final ChatFormatting formatting;
        private final String[] aliases;

        VillageTarget(String displayName, String structurePath, ChatFormatting formatting, String... aliases) {
            this.displayName = displayName;
            this.structurePath = structurePath;
            this.formatting = formatting;
            this.aliases = aliases;
        }

        public String getDisplayName() {
            return displayName;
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
                source.sendFailure(Component.literal("Este comando solo puede ser ejecutado por jugadores en Modo Creativo.")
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
            source.sendFailure(Component.literal("Bioma no reconocido. Opciones válidas: cercana, planicie, abedul, cerezos, sabana, taiga, spike.")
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
                source.sendFailure(Component.literal("No se encontró la etiqueta de estructuras '#newcolleaguemod:kobold_villages'.")
                        .withStyle(ChatFormatting.RED));
                return 0;
            }
            holderSet = tagHolders.get();
        } else {
            ResourceKey<Structure> structKey = ResourceKey.create(Registries.STRUCTURE, Identifier.fromNamespaceAndPath(NewColleagueMod.MODID, target.getStructurePath()));
            Optional<Holder.Reference<Structure>> structHolder = structLookup.get(structKey);
            if (structHolder.isEmpty()) {
                source.sendFailure(Component.literal("La estructura '" + target.getStructurePath() + "' no está registrada en este mundo.")
                        .withStyle(ChatFormatting.RED));
                return 0;
            }
            holderSet = HolderSet.direct(structHolder.get());
        }

        // Búsqueda en un radio de 150 chunks (~2400 bloques)
        source.sendSuccess(() -> Component.literal("Buscando " + target.getDisplayName().toLowerCase(Locale.ROOT) + " más cercana...")
                .withStyle(ChatFormatting.GRAY), false);

        Pair<BlockPos, Holder<Structure>> result = level.getChunkSource().getGenerator().findNearestMapStructure(level, holderSet, originPos, 150, false);

        if (result == null || result.getFirst() == null) {
            source.sendFailure(Component.literal("No se encontró ninguna " + target.getDisplayName() + " en un radio de 2400 bloques.")
                    .withStyle(ChatFormatting.YELLOW));
            return 0;
        }

        BlockPos targetPos = result.getFirst();
        Holder<Structure> foundStruct = result.getSecond();

        // Determinar nombre del bioma encontrado
        String resolvedName = target.getDisplayName();
        ChatFormatting resolvedColor = target.getFormatting();

        if (target == VillageTarget.ANY && foundStruct != null) {
            Identifier id = structLookup.getKey(foundStruct.value());
            if (id != null) {
                String path = id.getPath();
                if (path.contains("abedul")) {
                    resolvedName = "Abedul";
                    resolvedColor = ChatFormatting.YELLOW;
                } else if (path.contains("cerezos")) {
                    resolvedName = "Cerezos";
                    resolvedColor = ChatFormatting.LIGHT_PURPLE;
                } else if (path.contains("sabana")) {
                    resolvedName = "Sabana";
                    resolvedColor = ChatFormatting.GOLD;
                } else if (path.contains("taiga")) {
                    resolvedName = "Taiga";
                    resolvedColor = ChatFormatting.DARK_GREEN;
                } else if (path.contains("plains") || path.contains("planicie")) {
                    resolvedName = "Planicie";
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
                        .withHoverEvent(new HoverEvent.ShowText(Component.literal("Haz clic para pegar: " + tpCommand))));

        Component tpBtn = Component.literal(" [Teletransportar]")
                .withStyle(style -> style
                        .withColor(ChatFormatting.AQUA)
                        .withBold(true)
                        .withClickEvent(new ClickEvent.RunCommand(tpCommand))
                        .withHoverEvent(new HoverEvent.ShowText(Component.literal("Haz clic para teletransportarte de inmediato"))));

        String prefix = target == VillageTarget.SPIKE ? " " : "Aldea Kobold de ";

        Component responseMsg = Component.literal(prefix)
                .withStyle(ChatFormatting.WHITE)
                .append(Component.literal(resolvedName).withStyle(resolvedColor, ChatFormatting.BOLD))
                .append(Component.literal(" localizada en ").withStyle(ChatFormatting.WHITE))
                .append(coordsComponent)
                .append(Component.literal(" (a " + dist + " bloques). ").withStyle(ChatFormatting.GRAY))
                .append(tpBtn);

        source.sendSuccess(() -> responseMsg, false);
        return 1;
    }
}
