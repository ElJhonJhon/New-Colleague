package com.newcolleague.mod.client;

import com.newcolleague.mod.entity.AbstractTribalEntity;
import com.newcolleague.mod.network.ChangeWeaponSpecialtyPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.ArrayList;
import java.util.List;

public class GuardSpecialtyScreen extends Screen {

    private final int entityId;
    private final AbstractTribalEntity.WeaponSpecialty currentSpecialty;
    private final String guardName;

    private static final record SpecialtyEntry(
            AbstractTribalEntity.WeaponSpecialty specialty,
            ItemStack iconStack,
            String title,
            String subTitle
    ) {}

    private final List<SpecialtyEntry> entries = new ArrayList<>();

    public GuardSpecialtyScreen(int entityId, AbstractTribalEntity.WeaponSpecialty currentSpecialty, String guardName) {
        super(Component.literal("Especialización de Guardia"));
        this.entityId = entityId;
        this.currentSpecialty = currentSpecialty != null ? currentSpecialty : AbstractTribalEntity.WeaponSpecialty.SWORD;
        this.guardName = guardName != null ? guardName : "";

        this.entries.add(new SpecialtyEntry(
                AbstractTribalEntity.WeaponSpecialty.SWORD,
                new ItemStack(Items.DIAMOND_SWORD),
                "Espada (Infantería Ligera)",
                "Ataques rápidos, barrido de área a grupos y guardia con escudo ágil."
        ));
        this.entries.add(new SpecialtyEntry(
                AbstractTribalEntity.WeaponSpecialty.AXE,
                new ItemStack(Items.DIAMOND_AXE),
                "Hacha (Vanguardia Pesada)",
                "+20% Daño contundente, quiebre forzado de escudos enemigos y alto empuje."
        ));
        this.entries.add(new SpecialtyEntry(
                AbstractTribalEntity.WeaponSpecialty.SPEAR,
                new ItemStack(Items.POINTED_DRIPSTONE),
                "Lanza (Falange Centinela)",
                "Rango extendido de 3.8m, spacing táctico hacia atrás y contención de Creepers."
        ));
        this.entries.add(new SpecialtyEntry(
                AbstractTribalEntity.WeaponSpecialty.MACE,
                new ItemStack(Items.MACE),
                "Mazo (Martillo Sísmico)",
                "Salto propulsado por viento y smash attack con onda de choque en 3.5m."
        ));
        this.entries.add(new SpecialtyEntry(
                AbstractTribalEntity.WeaponSpecialty.TRIDENT,
                new ItemStack(Items.TRIDENT),
                "Tridente (Empaladora Marina)",
                "Ignora 30% de armadura. +20% velocidad y +25% daño en agua o lluvia."
        ));
    }

    @Override
    protected void init() {
        int centerX = this.width / 2;
        int centerY = this.height / 2;

        int startY = centerY - 55;
        int buttonWidth = 230;
        int buttonHeight = 22;

        for (int i = 0; i < this.entries.size(); i++) {
            SpecialtyEntry entry = this.entries.get(i);
            int y = startY + i * 26;
            boolean isActive = entry.specialty() == this.currentSpecialty;

            String label = "     " + entry.title();
            if (isActive) {
                label += "  §a[✔ ACTIVA]";
            }

            Button btn = Button.builder(
                    Component.literal(label).withStyle(isActive ? ChatFormatting.GOLD : ChatFormatting.WHITE),
                    b -> this.selectSpecialty(entry.specialty())
            ).bounds(centerX - 115, y, buttonWidth, buttonHeight).build();

            btn.setTooltip(Tooltip.create(Component.literal(entry.subTitle())));
            this.addRenderableWidget(btn);
        }

        // Botón Cancelar / Cerrar
        this.addRenderableWidget(Button.builder(
                Component.literal("Cerrar").withStyle(ChatFormatting.GRAY),
                b -> this.onClose()
        ).bounds(centerX - 40, centerY + 80, 80, 18).build());
    }

    private void selectSpecialty(AbstractTribalEntity.WeaponSpecialty specialty) {
        ClientPacketDistributor.sendToServer(new ChangeWeaponSpecialtyPayload(this.entityId, specialty.ordinal()));
        this.onClose();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor guiGraphicsExtractor, int mouseX, int mouseY, float partialTick) {
        this.extractTransparentBackground(guiGraphicsExtractor);

        int centerX = this.width / 2;
        int centerY = this.height / 2;
        int cardLeft = centerX - 125;
        int cardRight = centerX + 125;
        int cardTop = centerY - 95;
        int cardBottom = centerY + 104;

        // Fondo y borde azul férreo de la guardia
        guiGraphicsExtractor.fill(cardLeft, cardTop, cardRight, cardBottom, 0xEE12141A);
        int borderColor = 0xFF55AAFF;
        guiGraphicsExtractor.fill(cardLeft, cardTop, cardRight, cardTop + 2, borderColor);
        guiGraphicsExtractor.fill(cardLeft, cardBottom - 2, cardRight, cardBottom, borderColor);
        guiGraphicsExtractor.fill(cardLeft, cardTop, cardLeft + 2, cardBottom, borderColor);
        guiGraphicsExtractor.fill(cardRight - 2, cardTop, cardRight, cardBottom, borderColor);

        // Título
        String title = "⚔ Especialización de Guardia";
        int titleWidth = this.font.width(title);
        guiGraphicsExtractor.text(this.font, Component.literal(title), centerX - titleWidth / 2, cardTop + 10, borderColor, true);

        // Subtítulo
        String subtitle = this.guardName.isEmpty() ? "Selecciona la disciplina militar preferida:" : "Disciplina para " + this.guardName + ":";
        int subWidth = this.font.width(subtitle);
        guiGraphicsExtractor.text(this.font, Component.literal(subtitle), centerX - subWidth / 2, cardTop + 23, 0xFFFFFFAA, true);

        super.extractRenderState(guiGraphicsExtractor, mouseX, mouseY, partialTick);

        // Renderizar iconos de armas en 3D encima de los botones
        int startY = centerY - 55;
        for (int i = 0; i < this.entries.size(); i++) {
            SpecialtyEntry entry = this.entries.get(i);
            int y = startY + i * 26;
            guiGraphicsExtractor.item(entry.iconStack(), centerX - 111, y + 3);

            if (entry.specialty() == this.currentSpecialty) {
                guiGraphicsExtractor.outline(centerX - 116, y - 1, 232, 24, 0xFFFFD700);
            }
        }
    }
}
