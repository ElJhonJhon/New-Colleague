package com.newcolleague.mod.client;

import com.newcolleague.mod.entity.KoboldGirlEntity;
import com.newcolleague.mod.entity.scout.ScoutExpeditionCost;
import com.newcolleague.mod.entity.scout.ScoutExpeditionTarget;
import com.newcolleague.mod.entity.scout.ScoutExpeditionTarget.ExpeditionDimension;
import com.newcolleague.mod.network.StartScoutExpeditionPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ScoutExpeditionScreen extends Screen {

    private static final int CARD_W = 368;
    private static final int CARD_H = 218;
    private static final int LIST_W = 172;
    private static final int ROW_H = 22;
    private static final int ROW_GAP = 2;
    private static final int VISIBLE_ROWS = 7;

    private final KoboldGirlEntity kobold;
    private final int scoutTier;
    private final boolean hasSpyglass;
    private final ExpeditionDimension currentDimension;
    private final List<ScoutExpeditionTarget> orderedTargets;

    private int scrollOffset = 0;
    private int selectedIndex = 0;

    private final List<ExpeditionRowButton> rowButtons = new ArrayList<>();
    private Button sendButton;
    private Button scrollUpButton;
    private Button scrollDownButton;

    public ScoutExpeditionScreen(KoboldGirlEntity kobold) {
        super(Component.translatable("screen.newcolleaguemod.scout_expedition.title"));
        this.kobold = kobold;
        this.scoutTier = kobold.getProfessionTier();
        this.hasSpyglass = ScoutExpeditionCost.hasSpyglass(kobold);
        this.currentDimension = ExpeditionDimension.fromLevel(kobold.level());
        this.orderedTargets = ScoutExpeditionTarget.orderedForDimension(this.currentDimension);
    }

    @Override
    protected void init() {
        this.rowButtons.clear();

        int cardLeft = (this.width - CARD_W) / 2;
        int cardTop = (this.height - CARD_H) / 2;

        int listLeft = cardLeft + 10;
        int listTop = cardTop + 36;
        int detailLeft = listLeft + LIST_W + 10;
        int detailW = CARD_W - LIST_W - 30;

        for (int i = 0; i < VISIBLE_ROWS; i++) {
            int rowY = listTop + i * (ROW_H + ROW_GAP);
            ExpeditionRowButton rowBtn = this.addRenderableWidget(new ExpeditionRowButton(i, listLeft, rowY, LIST_W, ROW_H));
            this.rowButtons.add(rowBtn);
        }

        this.scrollUpButton = this.addRenderableWidget(Button.builder(
                Component.literal("▲"),
                b -> adjustScroll(-1)
        ).bounds(listLeft, listTop + VISIBLE_ROWS * (ROW_H + ROW_GAP) + 2, 84, 15).build());

        this.scrollDownButton = this.addRenderableWidget(Button.builder(
                Component.literal("▼"),
                b -> adjustScroll(1)
        ).bounds(listLeft + 88, listTop + VISIBLE_ROWS * (ROW_H + ROW_GAP) + 2, 84, 15).build());

        this.sendButton = this.addRenderableWidget(Button.builder(
                Component.translatable("screen.newcolleaguemod.scout_expedition.send"),
                b -> sendSelectedExpedition()
        ).bounds(detailLeft, cardTop + CARD_H - 46, detailW, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.translatable("screen.newcolleaguemod.common.close").withStyle(ChatFormatting.GRAY),
                b -> this.onClose()
        ).bounds(detailLeft + (detailW - 80) / 2, cardTop + CARD_H - 22, 80, 16).build());

        updateButtonStates();
    }

    private void adjustScroll(int delta) {
        int maxScroll = Math.max(0, this.orderedTargets.size() - VISIBLE_ROWS);
        this.scrollOffset = Math.max(0, Math.min(maxScroll, this.scrollOffset + delta));
        updateButtonStates();
    }

    private void updateButtonStates() {
        for (int i = 0; i < this.rowButtons.size(); i++) {
            int idx = this.scrollOffset + i;
            ExpeditionRowButton btn = this.rowButtons.get(i);
            boolean exists = idx < this.orderedTargets.size();
            btn.visible = exists;
            btn.active = exists;
            if (exists) {
                btn.setMessage(this.orderedTargets.get(idx).getDisplayNameComponent());
            }
        }

        int maxScroll = Math.max(0, this.orderedTargets.size() - VISIBLE_ROWS);
        if (this.scrollUpButton != null) {
            this.scrollUpButton.active = this.scrollOffset > 0;
        }
        if (this.scrollDownButton != null) {
            this.scrollDownButton.active = this.scrollOffset < maxScroll;
        }
        if (this.sendButton != null) {
            ScoutExpeditionTarget target = getSelectedTarget();
            boolean tierOk = this.scoutTier >= target.requiredTier();
            boolean dimOk = this.currentDimension == target.dimension();
            boolean costOk = this.minecraft != null && this.minecraft.player != null
                    && ScoutExpeditionCost.evaluate(this.minecraft.player, this.kobold, target).hasAll();
            this.sendButton.active = tierOk && dimOk && costOk;
        }
    }

    private ScoutExpeditionTarget getSelectedTarget() {
        return this.orderedTargets.get(Math.max(0, Math.min(this.orderedTargets.size() - 1, this.selectedIndex)));
    }

    private void sendSelectedExpedition() {
        ScoutExpeditionTarget target = getSelectedTarget();
        ClientPacketDistributor.sendToServer(new StartScoutExpeditionPayload(this.kobold.getId(), target.ordinal()));
        this.onClose();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY < 0) {
            adjustScroll(1);
            return true;
        } else if (scrollY > 0) {
            adjustScroll(-1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        this.extractTransparentBackground(gui);
        updateButtonStates();

        int cardLeft = (this.width - CARD_W) / 2;
        int cardTop = (this.height - CARD_H) / 2;
        int cardRight = cardLeft + CARD_W;
        int cardBottom = cardTop + CARD_H;

        int borderColor = 0xFF3FD8C0;
        gui.fill(cardLeft, cardTop, cardRight, cardBottom, 0xEE10161B);
        gui.fill(cardLeft, cardTop, cardRight, cardTop + 2, borderColor);
        gui.fill(cardLeft, cardBottom - 2, cardRight, cardBottom, borderColor);
        gui.fill(cardLeft, cardTop, cardLeft + 2, cardBottom, borderColor);
        gui.fill(cardRight - 2, cardTop, cardRight, cardBottom, borderColor);

        // Encabezado
        Component header = Component.translatable("screen.newcolleaguemod.scout_expedition.header");
        gui.text(this.font, header, cardLeft + (CARD_W - this.font.width(header)) / 2, cardTop + 8, borderColor, true);

        Component subtitle = Component.translatable(
                "screen.newcolleaguemod.scout_expedition.subtitle",
                this.kobold.getScoutDisplayNameComponent(),
                this.scoutTier,
                this.kobold.getProfessionRankTitleComponent(),
                this.currentDimension.getDisplayNameComponent()
        );
        gui.text(this.font, subtitle, cardLeft + (CARD_W - this.font.width(subtitle)) / 2, cardTop + 20, 0xFFCCE8E4, true);

        // Panel derecho con detalles del destino seleccionado
        int listLeft = cardLeft + 10;
        int listTop = cardTop + 36;
        int detailLeft = listLeft + LIST_W + 10;
        int detailTop = listTop;
        int detailW = CARD_W - LIST_W - 30;
        int detailBottom = cardBottom - 52;
        gui.fill(detailLeft, detailTop, detailLeft + detailW, detailBottom, 0x880C1217);
        gui.outline(detailLeft, detailTop, detailW, detailBottom - detailTop, 0x663FD8C0);

        renderTargetDetails(gui, getSelectedTarget(), detailLeft + 7, detailTop + 7, detailW - 14);

        super.extractRenderState(gui, mouseX, mouseY, partialTick);
    }

    private void renderTargetDetails(GuiGraphicsExtractor gui, ScoutExpeditionTarget target, int x, int y, int maxW) {
        gui.item(new ItemStack(target.iconItem()), x, y);
        gui.text(this.font, target.getDisplayNameComponent().copy().withStyle(target.nameColor()), x + 20, y + 4, 0xFFFFFFFF, true);

        int cursorY = y + 21;
        boolean tierOk = this.scoutTier >= target.requiredTier();
        boolean dimOk = this.currentDimension == target.dimension();

        Component tierLine = Component.translatable(
                "screen.newcolleaguemod.scout_expedition.req_tier",
                target.requiredTier()
        );
        gui.text(this.font, tierLine, x, cursorY, tierOk ? 0xFF66EE88 : 0xFFFF5555, false);
        cursorY += 10;

        Component dimLine = Component.translatable(
                "screen.newcolleaguemod.scout_expedition.req_dim",
                target.dimension().getDisplayNameComponent()
        );
        gui.text(this.font, dimLine, x, cursorY, dimOk ? 0xFF66EE88 : 0xFFFFAA55, false);
        cursorY += 10;

        double days = target.getEffectiveDays(this.scoutTier, this.hasSpyglass);
        Component timeLine = Component.translatable(
                this.hasSpyglass
                        ? "screen.newcolleaguemod.scout_expedition.duration_spyglass"
                        : "screen.newcolleaguemod.scout_expedition.duration",
                formatDays(days),
                target.xpReward()
        );
        gui.text(this.font, timeLine, x, cursorY, 0xFF88DDFF, false);
        cursorY += 13;

        // Provisiones
        gui.text(this.font, Component.translatable("screen.newcolleaguemod.scout_expedition.provisions"), x, cursorY, 0xFFFFD777, false);
        cursorY += 10;

        if (this.minecraft != null && this.minecraft.player != null) {
            boolean creative = this.minecraft.player.isCreative();
            ScoutExpeditionCost.CostStatus cost = ScoutExpeditionCost.evaluate(this.minecraft.player, this.kobold, target);

            if (creative) {
                gui.text(this.font, Component.translatable("screen.newcolleaguemod.scout_expedition.creative_free"), x + 4, cursorY, 0xFFFFDD66, false);
                cursorY += 12;
            } else {
                cursorY = drawCostLine(gui, x + 4, cursorY,
                        Component.translatable("screen.newcolleaguemod.scout_expedition.cost_map", cost.ownedMaps(), 1),
                        cost.ownedMaps() >= 1);
                cursorY = drawCostLine(gui, x + 4, cursorY,
                        Component.translatable("screen.newcolleaguemod.scout_expedition.cost_food", cost.ownedFood(), target.foodCount()),
                        cost.ownedFood() >= target.foodCount());
                if (target.requiresCompass()) {
                    cursorY = drawCostLine(gui, x + 4, cursorY,
                            Component.translatable("screen.newcolleaguemod.scout_expedition.cost_compass", cost.ownedCompasses(), 1),
                            cost.ownedCompasses() >= 1);
                }
                if (target.extraItem() != null && target.extraCount() > 0) {
                    cursorY = drawCostLine(gui, x + 4, cursorY,
                            Component.translatable("screen.newcolleaguemod.scout_expedition.cost_extra",
                                    new ItemStack(target.extraItem()).getHoverName(),
                                    cost.ownedExtra(),
                                    target.extraCount()),
                            cost.ownedExtra() >= target.extraCount());
                }
            }
        }

        cursorY += 4;
        if (target.hasWarning()) {
            List<FormattedCharSequence> lines = this.font.split(target.getWarningComponent(), maxW);
            for (FormattedCharSequence line : lines) {
                if (cursorY > (this.height + CARD_H) / 2 - 60) break;
                gui.text(this.font, line, x, cursorY, 0xFFFF8855, false);
                cursorY += 9;
            }
        } else if (target.prioritizeDriedGhast()) {
            List<FormattedCharSequence> lines = this.font.split(
                    Component.translatable("screen.newcolleaguemod.scout_expedition.note_dried_ghast"), maxW);
            for (FormattedCharSequence line : lines) {
                gui.text(this.font, line, x, cursorY, 0xFF77EEFF, false);
                cursorY += 9;
            }
        } else if (target.dimension() == ExpeditionDimension.NETHER) {
            List<FormattedCharSequence> lines = this.font.split(
                    Component.translatable("screen.newcolleaguemod.scout_expedition.note_nether"), maxW);
            for (FormattedCharSequence line : lines) {
                gui.text(this.font, line, x, cursorY, 0xFFAAAAAA, false);
                cursorY += 9;
            }
        }
    }

    private int drawCostLine(GuiGraphicsExtractor gui, int x, int y, Component text, boolean ok) {
        String mark = ok ? "✓ " : "✗ ";
        gui.text(this.font, mark + text.getString(), x, y, ok ? 0xFF77EE88 : 0xFFFF6666, false);
        return y + 9;
    }

    private static String formatDays(double days) {
        if (days % 1.0D == 0.0D) {
            return String.valueOf((int) days);
        }
        return String.format(Locale.ROOT, "%.1f", days);
    }

    private final class ExpeditionRowButton extends AbstractButton {
        private final int slotIndex;

        private ExpeditionRowButton(int slotIndex, int x, int y, int width, int height) {
            super(x, y, width, height, Component.empty());
            this.slotIndex = slotIndex;
        }

        @Override
        public void onPress(InputWithModifiers input) {
            int idx = ScoutExpeditionScreen.this.scrollOffset + this.slotIndex;
            if (idx >= 0 && idx < ScoutExpeditionScreen.this.orderedTargets.size()) {
                ScoutExpeditionScreen.this.selectedIndex = idx;
                ScoutExpeditionScreen.this.updateButtonStates();
            }
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
            int idx = ScoutExpeditionScreen.this.scrollOffset + this.slotIndex;
            if (idx < 0 || idx >= ScoutExpeditionScreen.this.orderedTargets.size()) {
                return;
            }

            ScoutExpeditionTarget target = ScoutExpeditionScreen.this.orderedTargets.get(idx);
            boolean selected = idx == ScoutExpeditionScreen.this.selectedIndex;
            boolean hovered = this.isHoveredOrFocused();
            boolean unlocked = ScoutExpeditionScreen.this.scoutTier >= target.requiredTier();
            boolean sameDim = ScoutExpeditionScreen.this.currentDimension == target.dimension();

            int x = this.getX();
            int y = this.getY();
            int w = this.getWidth();
            int h = this.getHeight();
            int borderColor = 0xFF3FD8C0;

            int bg = selected ? 0xCC1E3A3A : (hovered ? 0xAA1F3238 : 0x88131A20);
            gui.fill(x, y, x + w, y + h, bg);
            gui.outline(x, y, w, h, selected ? borderColor : (hovered ? 0xAA66B8AA : 0x55445566));

            gui.item(new ItemStack(target.iconItem()), x + 3, y + 3);

            int nameColor = (unlocked && sameDim) ? 0xFFFFFFFF : 0xFF88949E;
            String rawName = target.getDisplayNameComponent().getString();
            int maxTextW = w - 26;
            String clippedName = ScoutExpeditionScreen.this.font.plainSubstrByWidth(rawName, maxTextW);
            if (!clippedName.equals(rawName)) {
                clippedName = ScoutExpeditionScreen.this.font.plainSubstrByWidth(rawName, maxTextW - 6) + "..";
            }
            gui.text(ScoutExpeditionScreen.this.font, clippedName, x + 22, y + 3, nameColor, true);

            String subBadge;
            int badgeColor;
            if (!sameDim) {
                subBadge = target.dimension().getDisplayNameComponent().getString();
                badgeColor = 0xFFAA7766;
            } else if (!unlocked) {
                subBadge = "Tier " + target.requiredTier();
                badgeColor = 0xFFFF6666;
            } else {
                double days = target.getEffectiveDays(ScoutExpeditionScreen.this.scoutTier, ScoutExpeditionScreen.this.hasSpyglass);
                subBadge = "T" + target.requiredTier() + " · " + formatDays(days) + "d";
                badgeColor = 0xFF77EECC;
            }
            gui.text(ScoutExpeditionScreen.this.font, subBadge, x + 22, y + 12, badgeColor, false);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
            this.defaultButtonNarrationText(narrationElementOutput);
        }
    }
}
