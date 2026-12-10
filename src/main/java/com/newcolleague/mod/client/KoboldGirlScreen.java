package com.newcolleague.mod.client;

import com.newcolleague.mod.NewColleagueMod;
import com.newcolleague.mod.entity.KoboldGirlEntity;
import com.newcolleague.mod.menu.KoboldGirlMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

public class KoboldGirlScreen extends AbstractContainerScreen<KoboldGirlMenu> {

    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(NewColleagueMod.MODID, "textures/gui/container/kobold_girl_inventory.png");

    private float xMouse;
    private float yMouse;

    public KoboldGirlScreen(KoboldGirlMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 176, 236);
        this.titleLabelX = 8;
        this.titleLabelY = 6;
        this.inventoryLabelX = 8;
        this.inventoryLabelY = 138;
    }

    @Override
    protected void init() {
        super.init();
        KoboldGirlEntity kobold = this.menu.getKoboldGirl();
        if (kobold != null && this.minecraft != null && this.minecraft.player != null && kobold.isOwnedBy(this.minecraft.player)) {
            int x = this.leftPos;
            int y = this.topPos;
            if (kobold.getProfession() == com.newcolleague.mod.entity.AbstractTribalEntity.KoboldProfession.GUARD && kobold.getProfessionTier() >= 3) {
                this.addRenderableWidget(Button.builder(
                        Component.literal("✎").withStyle(ChatFormatting.YELLOW),
                        btn -> {
                            String currentName = kobold.getCustomGivenName();
                            if (currentName.isEmpty()) {
                                currentName = kobold.isAnyQueen()
                                        ? kobold.getQueenTitleComponent().getString()
                                        : kobold.getProfession().getDisplayNameComponent().getString();
                            }
                            this.minecraft.setScreenAndShow(new RenameKoboldScreen(kobold.getId(), currentName, false));
                        }
                ).bounds(x + 102, y + 66, 28, 13).tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("screen.newcolleaguemod.kobold.rename.tooltip"))).build());

                this.addRenderableWidget(Button.builder(
                        Component.translatable("screen.newcolleaguemod.kobold.weapon_btn").withStyle(ChatFormatting.AQUA),
                        btn -> {
                            this.minecraft.setScreenAndShow(new GuardSpecialtyScreen(kobold.getId(), kobold.getWeaponSpecialty(), kobold.getCustomGivenName()));
                        }
                ).bounds(x + 132, y + 66, 36, 13).tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("screen.newcolleaguemod.kobold.weapon_btn.tooltip"))).build());
            } else if (kobold.getProfession() == com.newcolleague.mod.entity.AbstractTribalEntity.KoboldProfession.SCOUT) {
                this.addRenderableWidget(Button.builder(
                        Component.literal("✎").withStyle(ChatFormatting.YELLOW),
                        btn -> {
                            String currentName = kobold.getCustomGivenName();
                            if (currentName.isEmpty()) {
                                currentName = kobold.isAnyQueen()
                                        ? kobold.getQueenTitleComponent().getString()
                                        : kobold.getProfession().getDisplayNameComponent().getString();
                            }
                            this.minecraft.setScreenAndShow(new RenameKoboldScreen(kobold.getId(), currentName, false));
                        }
                ).bounds(x + 102, y + 66, 22, 13).tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("screen.newcolleaguemod.kobold.rename.tooltip"))).build());

                this.addRenderableWidget(Button.builder(
                        Component.translatable("screen.newcolleaguemod.kobold.expedition_btn").withStyle(ChatFormatting.AQUA),
                        btn -> {
                            this.minecraft.setScreenAndShow(new ScoutExpeditionScreen(kobold));
                        }
                ).bounds(x + 126, y + 66, 42, 13).tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("screen.newcolleaguemod.kobold.expedition_btn.tooltip"))).build());
            } else {
                this.addRenderableWidget(Button.builder(
                        Component.translatable("screen.newcolleaguemod.kobold.rename_btn").withStyle(ChatFormatting.YELLOW),
                        btn -> {
                            String currentName = kobold.getCustomGivenName();
                            if (currentName.isEmpty()) {
                                currentName = kobold.isAnyQueen()
                                        ? kobold.getQueenTitleComponent().getString()
                                        : kobold.getProfession().getDisplayNameComponent().getString();
                            }
                            this.minecraft.setScreenAndShow(new RenameKoboldScreen(kobold.getId(), currentName, false));
                        }
                ).bounds(x + 102, y + 66, 66, 13).build());
            }
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor guiGraphicsExtractor, int mouseX, int mouseY, float partialTick) {
        this.xMouse = (float) mouseX;
        this.yMouse = (float) mouseY;
        super.extractRenderState(guiGraphicsExtractor, mouseX, mouseY, partialTick);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor guiGraphicsExtractor, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(guiGraphicsExtractor, mouseX, mouseY, partialTick);
        int x = this.leftPos;
        int y = this.topPos;

        // Dibujar textura de fondo
        guiGraphicsExtractor.blit(
                RenderPipelines.GUI_TEXTURED,
                TEXTURE,
                x, y,
                0.0F, 0.0F,
                this.imageWidth, this.imageHeight,
                256, 256
        );

        // Renderizar vista previa 3D de la Kobold Girl en el marco central
        KoboldGirlEntity kobold = this.menu.getKoboldGirl();
        if (kobold != null) {
            InventoryScreen.extractEntityInInventoryFollowsMouse(
                    guiGraphicsExtractor,
                    x + 26, y + 8,
                    x + 77, y + 78,
                    30, 0.0625F,
                    this.xMouse, this.yMouse,
                    kobold
            );
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor guiGraphicsExtractor, int mouseX, int mouseY) {
        super.extractLabels(guiGraphicsExtractor, mouseX, mouseY);

        KoboldGirlEntity kobold = this.menu.getKoboldGirl();
        if (kobold != null) {
            int hp = (int) Math.ceil(kobold.getHealth());
            int maxHp = (int) kobold.getMaxHealth();
            int food = kobold.getFoodLevel();

            // 1. Placa/Distintivo de la Tribu y Profesión
            Component tribeComp = kobold.hasTribe()
                    ? Component.literal(kobold.getTribeName())
                    : Component.translatable("ui.newcolleaguemod.no_tribe");
            int tribeColor;
            if (kobold.isInPowerStruggle()) {
                tribeColor = 0xFFFF4422; // Naranja-rojo intenso de guerra civil
            } else if (kobold.isSurvivorQueen()) {
                tribeColor = 0xFFFFD700; // Dorado resplandeciente para Reina Sobreviviente
            } else if (kobold.isRebel()) {
                tribeColor = 0xFFFF5555; // Rojo para Súbdita Rebelde
            } else if (kobold.isQueen()) {
                tribeColor = 0xFFFFD700; // Dorado para Reina
            } else {
                tribeColor = switch (kobold.getProfession()) {
                    case FARMER -> 0xFF88DD55;   // Verde campo para Granjera
                    case GUARD -> 0xFF55AAFF;    // Azul férreo para Guardia
                    case VIGILANT -> 0xFF55FFFF; // Cian para Vigilante
                    case HUNTER -> 0xFFFFAA44;   // Naranja para Cazadora
                    case BUILDER -> 0xFFFFD700;  // Dorado para Constructora
                    case SCOUT -> 0xFF3FD8C0;    // Turquesa para Exploradora
                    case SORCERESS -> 0xFFFF55FF;// Púrpura / Rosa para Hechicera
                    default -> 0xFFEEDD88;       // Amarillo suave para Súbdita estándar
                };
            }

            // Fondo del distintivo de tribu
            guiGraphicsExtractor.fill(80, 7, 168, 22, 0x33000000);

            // Formato de texto ajustado al ancho disponible (88 px)
            Component labelComp;
            if (kobold.isInPowerStruggle()) {
                labelComp = Component.translatable("screen.newcolleaguemod.kobold.badge.war", tribeComp);
            } else if (kobold.isSurvivorQueen() || kobold.isQueen()) {
                labelComp = Component.translatable("screen.newcolleaguemod.kobold.badge.queen", tribeComp);
            } else if (kobold.isRebel()) {
                labelComp = Component.translatable("screen.newcolleaguemod.kobold.badge.rebel", tribeComp);
            } else if (kobold.getProfession() != KoboldGirlEntity.KoboldProfession.NONE) {
                labelComp = Component.translatable("screen.newcolleaguemod.kobold.badge.profession",
                        kobold.getProfession().getDisplayNameComponent(), tribeComp);
            } else {
                labelComp = Component.translatable("screen.newcolleaguemod.kobold.badge.tribe", tribeComp);
            }
            String labelText = labelComp.getString();
            String tribeText = tribeComp.getString();
            String textToDraw;
            if (this.font.width(labelText) <= 84) {
                textToDraw = labelText;
            } else if (this.font.width(tribeText) <= 84) {
                textToDraw = tribeText;
            } else {
                textToDraw = this.font.plainSubstrByWidth(tribeText, 76) + "...";
            }
            int textX = 80 + (88 - this.font.width(textToDraw)) / 2;
            guiGraphicsExtractor.text(this.font, Component.literal(textToDraw), textX, 11, tribeColor, true);

            // 2. Fondo sutil traslúcido para legibilidad perfecta de HP y Comida
            guiGraphicsExtractor.fill(100, 24, 168, 41, 0x33000000);
            guiGraphicsExtractor.fill(100, 46, 168, 63, 0x33000000);

            // Estadísticas visibles de Salud (Rojo 100% opaco) y Comida (Naranja 100% opaco) con sombra
            guiGraphicsExtractor.text(this.font, Component.translatable("screen.newcolleaguemod.kobold.hp_label", hp, maxHp), 104, 29, 0xFFFF3333, true);
            guiGraphicsExtractor.text(this.font, Component.translatable("screen.newcolleaguemod.kobold.food_label", food), 104, 51, 0xFFFF9900, true);

            // Tooltips informativos al pasar el cursor sobre los indicadores
            int mouseXLocal = mouseX - this.leftPos;
            int mouseYLocal = mouseY - this.topPos;
            if (mouseXLocal >= 80 && mouseXLocal <= 168 && mouseYLocal >= 7 && mouseYLocal <= 22) {
                Component roleLine;
                if (kobold.isInPowerStruggle()) {
                    roleLine = Component.translatable("screen.newcolleaguemod.kobold.status.throne_war").withStyle(ChatFormatting.RED);
                } else if (kobold.isSurvivorQueen()) {
                    roleLine = Component.translatable("screen.newcolleaguemod.kobold.rank.survivor", kobold.getQueenRankComponent()).withStyle(ChatFormatting.GOLD);
                } else if (kobold.isQueen()) {
                    roleLine = Component.translatable("screen.newcolleaguemod.kobold.rank.ruler", kobold.getQueenRankComponent()).withStyle(ChatFormatting.YELLOW);
                } else if (kobold.isRebel()) {
                    roleLine = Component.translatable("screen.newcolleaguemod.kobold.rank.rebel").withStyle(ChatFormatting.RED);
                } else {
                    KoboldGirlEntity.KoboldProfession prof = kobold.getProfession();
                    ChatFormatting profFormat = switch (prof) {
                        case FARMER -> ChatFormatting.GREEN;
                        case GUARD -> ChatFormatting.BLUE;
                        case VIGILANT -> ChatFormatting.AQUA;
                        case HUNTER -> ChatFormatting.GOLD;
                        case BUILDER -> ChatFormatting.YELLOW;
                        case CARPENTER -> ChatFormatting.DARK_GREEN;
                        case MINER -> ChatFormatting.DARK_GRAY;
                        case SCOUT -> ChatFormatting.DARK_AQUA;
                        case ALCHEMIST -> ChatFormatting.DARK_PURPLE;
                        case SORCERESS -> ChatFormatting.LIGHT_PURPLE;
                        default -> ChatFormatting.GRAY;
                    };
                    roleLine = Component.translatable("screen.newcolleaguemod.kobold.profession_line", prof.getDisplayNameComponent()).withStyle(profFormat);
                }

                Component tooltip = Component.translatable("screen.newcolleaguemod.kobold.tribe_line", tribeComp)
                        .withStyle(ChatFormatting.GOLD)
                        .append(Component.literal("\n").append(roleLine));

                if (!kobold.isQueen() && !kobold.isSurvivorQueen() && !kobold.isRebel() && !kobold.isInPowerStruggle()) {
                    KoboldGirlEntity.KoboldProfession prof = kobold.getProfession();
                    if (prof != KoboldGirlEntity.KoboldProfession.NONE) {
                        tooltip = tooltip.copy().append(Component.literal("\n").append(
                                Component.translatable("tooltip.newcolleaguemod.profession." + prof.name().toLowerCase() + ".details")
                                        .withStyle(ChatFormatting.GRAY)));
                    }
                }
                guiGraphicsExtractor.setTooltipForNextFrame(this.font, tooltip, mouseX, mouseY);
            } else if (mouseXLocal >= 100 && mouseXLocal <= 168 && mouseYLocal >= 24 && mouseYLocal <= 41) {
                guiGraphicsExtractor.setTooltipForNextFrame(this.font, Component.translatable("screen.newcolleaguemod.kobold.hp_tooltip", hp, maxHp), mouseX, mouseY);
            } else if (mouseXLocal >= 100 && mouseXLocal <= 168 && mouseYLocal >= 46 && mouseYLocal <= 63) {
                guiGraphicsExtractor.setTooltipForNextFrame(this.font, Component.translatable("screen.newcolleaguemod.kobold.food_tooltip", food), mouseX, mouseY);
            }
        }
    }
}
