package com.newcolleague.mod.client;

import com.newcolleague.mod.entity.AbstractTribalEntity;
import com.newcolleague.mod.item.BaculoItem;
import com.newcolleague.mod.network.QueenDialogueActionPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.ArrayList;
import java.util.List;

public class QueenDialogueScreen extends Screen {

    private final int queenEntityId;
    private final String queenTitle;
    private final String tribeName;
    private final boolean pacifistRouteChosen;
    private final boolean isRuler;
    private final boolean playerOwnsAnotherTribe;
    private final boolean isDownedJudgment;
    private final List<String> presentProfessions;

    private enum Stage {
        MAIN_MENU,
        TRIBE_CHANGE_SUBMENU,
        RULER_GOVERNANCE,
        FOLLOW_SELECTION_SUBMENU,
        DOWNED_JUDGMENT
    }

    private Stage stage;

    public QueenDialogueScreen(int queenEntityId, String queenTitle, String tribeName, boolean pacifistRouteChosen, boolean isRuler, boolean playerOwnsAnotherTribe, boolean isDownedJudgment, List<String> presentProfessions) {
        super(Component.literal(queenTitle));
        this.queenEntityId = queenEntityId;
        this.queenTitle = queenTitle;
        this.tribeName = tribeName;
        this.pacifistRouteChosen = pacifistRouteChosen;
        this.isRuler = isRuler;
        this.playerOwnsAnotherTribe = playerOwnsAnotherTribe;
        this.isDownedJudgment = isDownedJudgment;
        this.presentProfessions = presentProfessions != null ? presentProfessions : List.of();
        if (isDownedJudgment) {
            this.stage = Stage.DOWNED_JUDGMENT;
        } else if (isRuler) {
            this.stage = Stage.RULER_GOVERNANCE;
        } else {
            this.stage = Stage.MAIN_MENU;
        }
    }

    public QueenDialogueScreen(int queenEntityId, String queenTitle, String tribeName, boolean pacifistRouteChosen, boolean isRuler, boolean playerOwnsAnotherTribe, boolean isDownedJudgment) {
        this(queenEntityId, queenTitle, tribeName, pacifistRouteChosen, isRuler, playerOwnsAnotherTribe, isDownedJudgment, List.of());
    }

    public QueenDialogueScreen(int queenEntityId, String queenTitle, String tribeName, boolean pacifistRouteChosen, boolean isRuler) {
        this(queenEntityId, queenTitle, tribeName, pacifistRouteChosen, isRuler, false, false, List.of());
    }

    private String getQueenRankBase() {
        if (this.minecraft != null && this.minecraft.level != null) {
            Entity entity = this.minecraft.level.getEntity(this.queenEntityId);
            if (entity instanceof AbstractTribalEntity queen) {
                return queen.getQueenRankBase();
            }
        }
        if (this.queenTitle != null) {
            if (this.queenTitle.startsWith("Emperatriz")) return "Emperatriz";
            if (this.queenTitle.startsWith("Gran Reina")) return "Gran Reina";
            if (this.queenTitle.startsWith("Princesa")) return "Princesa";
        }
        return "Reina";
    }

    private Component getQueenRankComponent() {
        return Component.translatable(BaculoItem.getQueenRankTranslationKey(this.getQueenRankBase()));
    }

    private Component getQueenRankLowerComponent() {
        return Component.translatable(BaculoItem.getQueenRankTranslationKey(this.getQueenRankBase()) + ".lower");
    }

    private Component getQueenTitleComponent() {
        if (this.minecraft != null && this.minecraft.level != null) {
            Entity entity = this.minecraft.level.getEntity(this.queenEntityId);
            if (entity instanceof AbstractTribalEntity queen) {
                return queen.getQueenTitleComponent();
            }
        }
        String rankBase = this.getQueenRankBase();
        String customName = this.queenTitle != null ? this.queenTitle : "";
        if (customName.startsWith(rankBase)) {
            customName = customName.substring(rankBase.length()).trim();
        }
        if (customName.isEmpty()) {
            return Component.translatable(BaculoItem.getQueenRankTranslationKey(rankBase));
        }
        return Component.translatable("queen_soul.newcolleaguemod.rank_and_name",
                Component.translatable(BaculoItem.getQueenRankTranslationKey(rankBase)),
                customName);
    }

    private int getCardWidth() {
        return (this.stage == Stage.RULER_GOVERNANCE || this.stage == Stage.FOLLOW_SELECTION_SUBMENU) ? 380 : 340;
    }

    private int getCardHeight() {
        return switch (this.stage) {
            case RULER_GOVERNANCE -> 232;
            case FOLLOW_SELECTION_SUBMENU -> {
                int profRows = Math.max(1, (this.presentProfessions.size() + 1) / 2);
                yield 84 + profRows * 24 + 34;
            }
            case DOWNED_JUDGMENT -> 155;
            case MAIN_MENU -> (this.playerOwnsAnotherTribe ? 165 : 145);
            case TRIBE_CHANGE_SUBMENU -> 150;
        };
    }

    @Override
    protected void init() {
        this.clearWidgets();
        int centerX = this.width / 2;
        int centerY = this.height / 2;

        int cardWidth = this.getCardWidth();
        int cardHeight = this.getCardHeight();
        int cardLeft = centerX - (cardWidth / 2);
        int cardTop = centerY - (cardHeight / 2);
        Component queenRankComp = this.getQueenRankComponent();
        Component queenRankLowerComp = this.getQueenRankLowerComponent();

        if (this.stage == Stage.RULER_GOVERNANCE) {
            int contentLeft = cardLeft + 16;
            int contentWidth = cardWidth - 32; // 348 px

            // Fila 1: Posturas Tribales (3 botones simétricos en una fila)
            int row1Y = cardTop + 46;
            int stanceBtnWidth = (contentWidth - 2 * 6) / 3; // 112 px

            this.addRenderableWidget(Button.builder(
                    Component.translatable("screen.newcolleaguemod.queen_dialogue.follow").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                    btn -> {
                        this.stage = Stage.FOLLOW_SELECTION_SUBMENU;
                        this.init();
                    }
            ).bounds(contentLeft, row1Y, stanceBtnWidth, 20)
             .tooltip(Tooltip.create(Component.translatable("screen.newcolleaguemod.queen_dialogue.follow.tooltip")))
             .build());

            this.addRenderableWidget(Button.builder(
                    Component.translatable("screen.newcolleaguemod.queen_dialogue.routine").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
                    btn -> {
                        ClientPacketDistributor.sendToServer(new QueenDialogueActionPayload(
                                this.queenEntityId,
                                QueenDialogueActionPayload.ACTION_RULER_CALL_ALL_WORK
                        ));
                        this.onClose();
                    }
            ).bounds(contentLeft + stanceBtnWidth + 6, row1Y, stanceBtnWidth, 20)
             .tooltip(Tooltip.create(Component.translatable("screen.newcolleaguemod.queen_dialogue.routine.tooltip")))
             .build());

            this.addRenderableWidget(Button.builder(
                    Component.translatable("screen.newcolleaguemod.queen_dialogue.guard").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD),
                    btn -> {
                        ClientPacketDistributor.sendToServer(new QueenDialogueActionPayload(
                                this.queenEntityId,
                                QueenDialogueActionPayload.ACTION_RULER_CALL_ALL_GUARD
                        ));
                        this.onClose();
                    }
            ).bounds(contentLeft + 2 * (stanceBtnWidth + 6), row1Y, stanceBtnWidth, 20)
             .tooltip(Tooltip.create(Component.translatable("screen.newcolleaguemod.queen_dialogue.guard.tooltip")))
             .build());

            // Fila 2: Economía y Censo de la Aldea (2 botones lado a lado)
            int row2Y = cardTop + 71;
            int halfBtnWidth = (contentWidth - 6) / 2; // 171 px

            this.addRenderableWidget(Button.builder(
                    Component.translatable("screen.newcolleaguemod.queen_dialogue.tributes").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                    btn -> {
                        ClientPacketDistributor.sendToServer(new QueenDialogueActionPayload(
                                this.queenEntityId,
                                QueenDialogueActionPayload.ACTION_RULER_COLLECT_TRIBUTES
                        ));
                        this.onClose();
                    }
            ).bounds(contentLeft, row2Y, halfBtnWidth, 20)
             .tooltip(Tooltip.create(Component.translatable("screen.newcolleaguemod.queen_dialogue.tributes.tooltip")))
             .build());

            this.addRenderableWidget(Button.builder(
                    Component.translatable("screen.newcolleaguemod.queen_dialogue.report").withStyle(ChatFormatting.WHITE),
                    btn -> {
                        ClientPacketDistributor.sendToServer(new QueenDialogueActionPayload(
                                this.queenEntityId,
                                QueenDialogueActionPayload.ACTION_RULER_TRIBE_REPORT
                        ));
                        this.onClose();
                    }
            ).bounds(contentLeft + halfBtnWidth + 6, row2Y, halfBtnWidth, 20)
             .tooltip(Tooltip.create(Component.translatable("screen.newcolleaguemod.queen_dialogue.report.tooltip")))
             .build());

            // Fila 3: Ascensión de Rango Tribal
            int row3Y = cardTop + 95;
            this.addRenderableWidget(Button.builder(
                    Component.translatable("screen.newcolleaguemod.queen_dialogue.tier_ascension").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                    btn -> {
                        ClientPacketDistributor.sendToServer(new QueenDialogueActionPayload(
                                this.queenEntityId,
                                QueenDialogueActionPayload.ACTION_RULER_TIER_ASCENSION
                        ));
                        this.onClose();
                    }
            ).bounds(contentLeft, row3Y, contentWidth, 20)
             .tooltip(Tooltip.create(Component.translatable("screen.newcolleaguemod.queen_dialogue.tier_ascension.tooltip")))
             .build());

            // Fila 4: Obras y Expansión Tribal (Botón principal destacado ancho)
            int row4Y = cardTop + 119;
            this.addRenderableWidget(Button.builder(
                    Component.translatable("screen.newcolleaguemod.queen_dialogue.projects").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD),
                    btn -> {
                        ClientPacketDistributor.sendToServer(new QueenDialogueActionPayload(
                                this.queenEntityId,
                                QueenDialogueActionPayload.ACTION_RULER_EXPANSION_MENU
                        ));
                        this.onClose();
                    }
            ).bounds(contentLeft, row4Y, contentWidth, 20)
             .tooltip(Tooltip.create(Component.translatable("screen.newcolleaguemod.queen_dialogue.projects.tooltip")))
             .build());

            // Fila 5: Personalización (Renombrar Tribu y Reina)
            int row5Y = cardTop + 143;
            this.addRenderableWidget(Button.builder(
                    Component.translatable("screen.newcolleaguemod.queen_dialogue.rename_tribe").withStyle(ChatFormatting.GOLD),
                    btn -> {
                        if (this.minecraft != null) {
                            this.minecraft.setScreenAndShow(new RenameKoboldScreen(this.queenEntityId, this.tribeName, true));
                        }
                    }
            ).bounds(contentLeft, row5Y, halfBtnWidth, 20)
             .tooltip(Tooltip.create(Component.translatable("screen.newcolleaguemod.queen_dialogue.rename_tribe.tooltip")))
             .build());

            this.addRenderableWidget(Button.builder(
                    Component.translatable("screen.newcolleaguemod.queen_dialogue.rename_queen", queenRankComp).withStyle(ChatFormatting.YELLOW),
                    btn -> {
                        if (this.minecraft != null) {
                            this.minecraft.setScreenAndShow(new RenameKoboldScreen(this.queenEntityId, this.getQueenTitleComponent().getString(), false));
                        }
                    }
            ).bounds(contentLeft + halfBtnWidth + 6, row5Y, halfBtnWidth, 20)
             .tooltip(Tooltip.create(Component.translatable("screen.newcolleaguemod.queen_dialogue.rename_queen.tooltip", queenRankLowerComp)))
             .build());

            // Fila 6: Directivas Militares (Creepers y Endermans)
            int row6Y = cardTop + 167;
            this.addRenderableWidget(Button.builder(
                    Component.translatable("screen.newcolleaguemod.queen_dialogue.creeper_directive").withStyle(ChatFormatting.DARK_GREEN),
                    btn -> {
                        ClientPacketDistributor.sendToServer(new QueenDialogueActionPayload(
                                this.queenEntityId,
                                QueenDialogueActionPayload.ACTION_RULER_TOGGLE_ATTACK_CREEPERS
                        ));
                        this.onClose();
                    }
            ).bounds(contentLeft, row6Y, halfBtnWidth, 20)
             .tooltip(Tooltip.create(Component.translatable("screen.newcolleaguemod.queen_dialogue.creeper_directive.tooltip")))
             .build());

            this.addRenderableWidget(Button.builder(
                    Component.translatable("screen.newcolleaguemod.queen_dialogue.enderman_directive").withStyle(ChatFormatting.DARK_PURPLE),
                    btn -> {
                        ClientPacketDistributor.sendToServer(new QueenDialogueActionPayload(
                                this.queenEntityId,
                                QueenDialogueActionPayload.ACTION_RULER_TOGGLE_ATTACK_ENDERMANS
                        ));
                        this.onClose();
                    }
            ).bounds(contentLeft + halfBtnWidth + 6, row6Y, halfBtnWidth, 20)
             .tooltip(Tooltip.create(Component.translatable("screen.newcolleaguemod.queen_dialogue.enderman_directive.tooltip")))
             .build());

            // Fila 7: Botón Cerrar centrado
            int row7Y = cardTop + 198;
            this.addRenderableWidget(Button.builder(
                    Component.translatable("screen.newcolleaguemod.common.close").withStyle(ChatFormatting.GRAY),
                    btn -> this.onClose()
            ).bounds(centerX - 60, row7Y, 120, 20).build());

        } else if (this.stage == Stage.FOLLOW_SELECTION_SUBMENU) {
            int contentLeft = cardLeft + 16;
            int contentWidth = cardWidth - 32; // 348 px
            int halfBtnWidth = (contentWidth - 6) / 2; // 171 px

            // Fila 1: Opciones Principales (Toda la tribu vs La mitad)
            int row1Y = cardTop + 44;

            this.addRenderableWidget(Button.builder(
                    Component.translatable("screen.newcolleaguemod.queen_dialogue.follow_all").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                    btn -> {
                        ClientPacketDistributor.sendToServer(new QueenDialogueActionPayload(
                                this.queenEntityId,
                                QueenDialogueActionPayload.ACTION_RULER_CALL_ALL_FOLLOW,
                                "ALL"
                        ));
                        this.onClose();
                    }
            ).bounds(contentLeft, row1Y, halfBtnWidth, 20)
             .tooltip(Tooltip.create(Component.translatable("screen.newcolleaguemod.queen_dialogue.follow_all.tooltip", queenRankLowerComp)))
             .build());

            this.addRenderableWidget(Button.builder(
                    Component.translatable("screen.newcolleaguemod.queen_dialogue.follow_half").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD),
                    btn -> {
                        ClientPacketDistributor.sendToServer(new QueenDialogueActionPayload(
                                this.queenEntityId,
                                QueenDialogueActionPayload.ACTION_RULER_CALL_HALF_FOLLOW,
                                "HALF"
                        ));
                        this.onClose();
                    }
            ).bounds(contentLeft + halfBtnWidth + 6, row1Y, halfBtnWidth, 20)
             .tooltip(Tooltip.create(Component.translatable("screen.newcolleaguemod.queen_dialogue.follow_half.tooltip")))
             .build());

            // Fila 2+: Profesiones presentes en la aldea
            int profStartY = cardTop + 84;
            int btnIdx = 0;

            for (String profData : this.presentProfessions) {
                String[] parts = profData.split(":");
                String profKey = parts[0];
                int count = parts.length > 1 ? Integer.parseInt(parts[1]) : 1;

                AbstractTribalEntity.KoboldProfession prof = AbstractTribalEntity.KoboldProfession.fromString(profKey);
                String icon = getProfessionIcon(prof);
                Component plural = prof.getPluralDisplayNameComponent();

                int col = btnIdx % 2;
                int row = btnIdx / 2;
                int bx = contentLeft + col * (halfBtnWidth + 6);
                int by = profStartY + row * 24;

                this.addRenderableWidget(Button.builder(
                        Component.translatable("screen.newcolleaguemod.queen_dialogue.follow_profession", icon, plural, count).withStyle(ChatFormatting.WHITE),
                        btn -> {
                            ClientPacketDistributor.sendToServer(new QueenDialogueActionPayload(
                                    this.queenEntityId,
                                    QueenDialogueActionPayload.ACTION_RULER_CALL_PROFESSION_FOLLOW,
                                    profKey
                            ));
                            this.onClose();
                        }
                ).bounds(bx, by, halfBtnWidth, 20)
                 .tooltip(Tooltip.create(Component.translatable("screen.newcolleaguemod.queen_dialogue.follow_profession.tooltip", plural, count)))
                 .build());

                btnIdx++;
            }

            // Fila Final: Botón Volver
            int rowsCount = Math.max(1, (this.presentProfessions.size() + 1) / 2);
            int backBtnY = profStartY + rowsCount * 24 + 4;

            this.addRenderableWidget(Button.builder(
                    Component.translatable("screen.newcolleaguemod.common.back_menu").withStyle(ChatFormatting.GRAY),
                    btn -> {
                        this.stage = Stage.RULER_GOVERNANCE;
                        this.init();
                    }
            ).bounds(centerX - 70, backBtnY, 140, 20).build());

        } else if (this.stage == Stage.DOWNED_JUDGMENT) {
            int startY = cardTop + 48;
            int btnWidth = 260;

            // Opción 1: Matar / Ejecutar
            this.addRenderableWidget(Button.builder(
                    Component.translatable("screen.newcolleaguemod.queen_dialogue.execute", queenRankComp).withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                    btn -> {
                        ClientPacketDistributor.sendToServer(new QueenDialogueActionPayload(
                                this.queenEntityId,
                                QueenDialogueActionPayload.ACTION_JUDGMENT_EXECUTE
                        ));
                        this.onClose();
                    }
            ).bounds(centerX - btnWidth / 2, startY, btnWidth, 20)
             .tooltip(Tooltip.create(Component.translatable("screen.newcolleaguemod.queen_dialogue.execute.tooltip")))
             .build());

            // Opción 2: Perdonar / Nombrar Hechicera
            this.addRenderableWidget(Button.builder(
                    Component.translatable("screen.newcolleaguemod.queen_dialogue.spare").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                    btn -> {
                        ClientPacketDistributor.sendToServer(new QueenDialogueActionPayload(
                                this.queenEntityId,
                                QueenDialogueActionPayload.ACTION_JUDGMENT_SPARE
                        ));
                        this.onClose();
                    }
            ).bounds(centerX - btnWidth / 2, startY + 24, btnWidth, 20)
             .tooltip(Tooltip.create(Component.translatable("screen.newcolleaguemod.queen_dialogue.spare.tooltip")))
             .build());

            // Opción 3: Cerrar
            this.addRenderableWidget(Button.builder(
                    Component.translatable("screen.newcolleaguemod.queen_dialogue.decide_later").withStyle(ChatFormatting.GRAY),
                    btn -> this.onClose()
            ).bounds(centerX - 70, cardTop + 114, 140, 20).build());

        } else if (this.stage == Stage.MAIN_MENU) {
            int btnWidth = 260;
            int promptExtraY = this.playerOwnsAnotherTribe ? 14 : 0;
            int startY = cardTop + 48 + promptExtraY;

            // Opción 1: "Solo estoy de paso"
            this.addRenderableWidget(Button.builder(
                    Component.translatable("screen.newcolleaguemod.queen_dialogue.just_passing").withStyle(ChatFormatting.WHITE),
                    btn -> {
                        ClientPacketDistributor.sendToServer(new QueenDialogueActionPayload(
                                this.queenEntityId,
                                QueenDialogueActionPayload.ACTION_JUST_PASSING
                        ));
                        this.onClose();
                    }
            ).bounds(centerX - btnWidth / 2, startY, btnWidth, 20).build());

            // Opción 2: Si ya eligió la ruta pacifista, ingresar directamente a los tradeos
            if (this.pacifistRouteChosen) {
                this.addRenderableWidget(Button.builder(
                        Component.translatable("screen.newcolleaguemod.queen_dialogue.passive_offerings").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
                        btn -> {
                            ClientPacketDistributor.sendToServer(new QueenDialogueActionPayload(
                                    this.queenEntityId,
                                    QueenDialogueActionPayload.ACTION_PASSIVE_PROGRESS
                            ));
                            this.onClose();
                        }
                ).bounds(centerX - btnWidth / 2, startY + 26, btnWidth, 20)
                 .tooltip(Tooltip.create(Component.translatable("screen.newcolleaguemod.queen_dialogue.passive_offerings.tooltip")))
                 .build());
            } else {
                this.addRenderableWidget(Button.builder(
                        Component.translatable("screen.newcolleaguemod.queen_dialogue.needs_change").withStyle(ChatFormatting.GOLD),
                        btn -> {
                            this.stage = Stage.TRIBE_CHANGE_SUBMENU;
                            this.init();
                        }
                ).bounds(centerX - btnWidth / 2, startY + 26, btnWidth, 20).build());
            }

            // Botón Cerrar
            this.addRenderableWidget(Button.builder(
                    Component.translatable("screen.newcolleaguemod.common.close").withStyle(ChatFormatting.GRAY),
                    btn -> this.onClose()
            ).bounds(centerX - 50, startY + 54, 100, 20).build());

        } else {
            int btnWidth = 260;
            int startY = cardTop + 48;

            if (!this.pacifistRouteChosen) {
                // Opción A: "Te reto por el dominio" (Ruta Agresiva)
                this.addRenderableWidget(Button.builder(
                        Component.translatable("screen.newcolleaguemod.queen_dialogue.challenge_duel").withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                        btn -> {
                            ClientPacketDistributor.sendToServer(new QueenDialogueActionPayload(
                                    this.queenEntityId,
                                    QueenDialogueActionPayload.ACTION_CHALLENGE_DUEL
                            ));
                            this.onClose();
                        }
                ).bounds(centerX - btnWidth / 2, startY, btnWidth, 20)
                 .tooltip(Tooltip.create(Component.translatable("screen.newcolleaguemod.queen_dialogue.challenge_duel.tooltip", queenRankLowerComp)))
                 .build());

                // Opción B: Ruta Pacífica adaptada
                Component pacifistOption = this.playerOwnsAnotherTribe
                        ? Component.translatable("screen.newcolleaguemod.queen_dialogue.pacifist_another_tribe").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD)
                        : Component.translatable("screen.newcolleaguemod.queen_dialogue.pacifist_new_player").withStyle(ChatFormatting.GREEN);

                this.addRenderableWidget(Button.builder(
                        pacifistOption,
                        btn -> {
                            ClientPacketDistributor.sendToServer(new QueenDialogueActionPayload(
                                    this.queenEntityId,
                                    QueenDialogueActionPayload.ACTION_PASSIVE_PROGRESS
                            ));
                            this.onClose();
                        }
                ).bounds(centerX - btnWidth / 2, startY + 26, btnWidth, 20)
                 .tooltip(Tooltip.create(Component.translatable("screen.newcolleaguemod.queen_dialogue.pacifist.tooltip")))
                 .build());

                // Botón Volver
                this.addRenderableWidget(Button.builder(
                        Component.translatable("screen.newcolleaguemod.common.back").withStyle(ChatFormatting.GRAY),
                        btn -> {
                            this.stage = Stage.MAIN_MENU;
                            this.init();
                        }
                ).bounds(centerX - 50, startY + 54, 100, 20).build());
            } else {
                this.addRenderableWidget(Button.builder(
                        Component.translatable("screen.newcolleaguemod.queen_dialogue.trade_offerings").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
                        btn -> {
                            ClientPacketDistributor.sendToServer(new QueenDialogueActionPayload(
                                    this.queenEntityId,
                                    QueenDialogueActionPayload.ACTION_PASSIVE_PROGRESS
                            ));
                            this.onClose();
                        }
                ).bounds(centerX - btnWidth / 2, startY + 26, btnWidth, 20).build());

                // Botón Volver
                this.addRenderableWidget(Button.builder(
                        Component.translatable("screen.newcolleaguemod.common.back").withStyle(ChatFormatting.GRAY),
                        btn -> {
                            this.stage = Stage.MAIN_MENU;
                            this.init();
                        }
                ).bounds(centerX - 50, startY + 28, 100, 20).build());
            }
        }
    }

    private static String getProfessionIcon(AbstractTribalEntity.KoboldProfession prof) {
        if (prof == null) return "👗";
        return switch (prof) {
            case GUARD -> "🛡";
            case HUNTER -> "🏹";
            case MINER -> "⛏";
            case CARPENTER -> "🪓";
            case FARMER -> "🌾";
            case ALCHEMIST -> "🧪";
            case SORCERESS -> "✨";
            case BUILDER -> "🏗";
            case VIGILANT -> "🔭";
            case SCOUT -> "🧭";
            case NONE -> "👗";
        };
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor guiGraphicsExtractor, int mouseX, int mouseY, float partialTick) {
        // Fondo translúcido general
        guiGraphicsExtractor.fill(0, 0, this.width, this.height, 0x66000000);

        int centerX = this.width / 2;
        int centerY = this.height / 2;
        int cardWidth = this.getCardWidth();
        int cardHeight = this.getCardHeight();
        int cardLeft = centerX - (cardWidth / 2);
        int cardTop = centerY - (cardHeight / 2);
        int cardRight = cardLeft + cardWidth;
        int cardBottom = cardTop + cardHeight;

        // 1. Sombra de fondo oscura y translúcida
        guiGraphicsExtractor.fill(cardLeft - 4, cardTop - 4, cardRight + 4, cardBottom + 4, 0x88000000);

        // 2. Fondo principal de la tarjeta (gris oscuro / pizarra elegante)
        guiGraphicsExtractor.fill(cardLeft, cardTop, cardRight, cardBottom, 0xF018181C);

        // 3. Barra de cabecera con ligero tinte dorado/bronce
        guiGraphicsExtractor.fill(cardLeft + 2, cardTop + 2, cardRight - 2, cardTop + 36, 0x22D4AF37);

        // 4. Borde exterior dorado fino
        guiGraphicsExtractor.fill(cardLeft, cardTop, cardRight, cardTop + 1, 0xFFD4AF37);
        guiGraphicsExtractor.fill(cardLeft, cardBottom - 1, cardRight, cardBottom, 0xFFD4AF37);
        guiGraphicsExtractor.fill(cardLeft, cardTop, cardLeft + 1, cardBottom, 0xFFD4AF37);
        guiGraphicsExtractor.fill(cardRight - 1, cardTop, cardRight, cardBottom, 0xFFD4AF37);

        // 5. Marco interior sutil
        guiGraphicsExtractor.fill(cardLeft + 2, cardTop + 2, cardRight - 2, cardTop + 3, 0x44D4AF37);
        guiGraphicsExtractor.fill(cardLeft + 2, cardBottom - 3, cardRight - 2, cardBottom - 2, 0x44D4AF37);
        guiGraphicsExtractor.fill(cardLeft + 2, cardTop + 2, cardLeft + 3, cardBottom - 2, 0x44D4AF37);
        guiGraphicsExtractor.fill(cardRight - 3, cardTop + 2, cardRight - 2, cardBottom - 2, 0x44D4AF37);

        // Línea divisoria bajo el título
        guiGraphicsExtractor.fill(cardLeft + 16, cardTop + 36, cardRight - 16, cardTop + 37, 0x55D4AF37);

        // Título de la Reina
        Component queenRankComp = this.getQueenRankComponent();
        Component queenRankLowerComp = this.getQueenRankLowerComponent();
        Component queenTitleComp = this.getQueenTitleComponent();
        Component headerComp;
        if (this.stage == Stage.RULER_GOVERNANCE) {
            headerComp = Component.translatable("screen.newcolleaguemod.queen_dialogue.header.ruler", queenTitleComp, this.tribeName);
        } else if (this.stage == Stage.FOLLOW_SELECTION_SUBMENU) {
            headerComp = Component.translatable("screen.newcolleaguemod.queen_dialogue.header.follow", queenTitleComp);
        } else if (this.stage == Stage.DOWNED_JUDGMENT) {
            headerComp = Component.translatable("screen.newcolleaguemod.queen_dialogue.header.judgment", queenRankLowerComp, queenTitleComp);
        } else {
            headerComp = Component.translatable("screen.newcolleaguemod.queen_dialogue.header.default", queenTitleComp);
        }
        int headerWidth = this.font.width(headerComp);
        guiGraphicsExtractor.text(this.font, headerComp, centerX - headerWidth / 2, cardTop + 10, 0xFFFFD700, true);

        // Subtítulo / Pregunta de la Reina
        Component promptComp;
        if (this.stage == Stage.DOWNED_JUDGMENT) {
            promptComp = Component.translatable("screen.newcolleaguemod.queen_dialogue.prompt.judgment", queenRankLowerComp);
        } else if (this.stage == Stage.FOLLOW_SELECTION_SUBMENU) {
            promptComp = Component.translatable("screen.newcolleaguemod.queen_dialogue.prompt.follow");
        } else if (this.stage == Stage.RULER_GOVERNANCE) {
            promptComp = Component.translatable("screen.newcolleaguemod.queen_dialogue.prompt.ruler");
        } else if (this.stage == Stage.MAIN_MENU) {
            if (this.playerOwnsAnotherTribe) {
                promptComp = Component.translatable("screen.newcolleaguemod.queen_dialogue.prompt.main.aura");
            } else {
                promptComp = Component.translatable(this.pacifistRouteChosen
                        ? "screen.newcolleaguemod.queen_dialogue.prompt.main.ally"
                        : "screen.newcolleaguemod.queen_dialogue.prompt.main.stranger");
            }
        } else {
            if (this.playerOwnsAnotherTribe) {
                promptComp = Component.translatable("screen.newcolleaguemod.queen_dialogue.prompt.change.foreign");
            } else {
                promptComp = Component.translatable(this.pacifistRouteChosen
                        ? "screen.newcolleaguemod.queen_dialogue.prompt.change.ally"
                        : "screen.newcolleaguemod.queen_dialogue.prompt.change.stranger");
            }
        }

        // Renderizado multilínea protegido contra desbordamiento
        String prompt = promptComp.getString();
        List<String> promptLines = new ArrayList<>();
        if (this.font.width(prompt) > cardWidth - 32) {
            String[] words = prompt.split(" ");
            StringBuilder sb = new StringBuilder();
            for (String w : words) {
                if (sb.length() > 0 && this.font.width(sb + " " + w) > cardWidth - 32) {
                    promptLines.add(sb.toString());
                    sb = new StringBuilder(w);
                } else {
                    if (sb.length() > 0) sb.append(" ");
                    sb.append(w);
                }
            }
            if (sb.length() > 0) promptLines.add(sb.toString());
        } else {
            promptLines.add(prompt);
        }

        for (int i = 0; i < promptLines.size(); i++) {
            String line = promptLines.get(i);
            int promptWidth = this.font.width(line);
            guiGraphicsExtractor.text(this.font, Component.literal(line), centerX - promptWidth / 2, cardTop + 24 + (i * 10), 0xFFDDDDDD, true);
        }

        // Subtítulo de profesiones y separadores
        if (this.stage == Stage.FOLLOW_SELECTION_SUBMENU) {
            Component subHead = Component.translatable(this.presentProfessions.isEmpty()
                    ? "screen.newcolleaguemod.queen_dialogue.professions.empty"
                    : "screen.newcolleaguemod.queen_dialogue.professions.header");
            int subHeadW = this.font.width(subHead);
            guiGraphicsExtractor.text(this.font, subHead, centerX - subHeadW / 2, cardTop + 70, 0xFFAAAAAA, true);
            guiGraphicsExtractor.fill(cardLeft + 24, cardBottom - 30, cardRight - 24, cardBottom - 29, 0x33D4AF37);
        } else if (this.stage == Stage.RULER_GOVERNANCE) {
            guiGraphicsExtractor.fill(cardLeft + 24, cardTop + 192, cardRight - 24, cardTop + 193, 0x33D4AF37);
        }

        super.extractRenderState(guiGraphicsExtractor, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
