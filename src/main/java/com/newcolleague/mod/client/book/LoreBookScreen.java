package com.newcolleague.mod.client.book;

import com.mojang.blaze3d.platform.InputConstants;
import com.newcolleague.mod.NewColleagueMod;
import com.newcolleague.mod.book.BookDefinition;
import com.newcolleague.mod.book.BookDefinition.*;
import com.newcolleague.mod.book.BookProgressionData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Pantalla interactiva del libro guía con doble página, animaciones de apertura y portada,
 * enlaces internos, ilustraciones PNG 2D, recetas y soporte para Modo Progresivo.
 */
public class LoreBookScreen extends Screen {

    private static final Identifier BOOK_TEXTURE =
            Identifier.fromNamespaceAndPath(NewColleagueMod.MODID, "textures/gui/book/book_background.png");

    private static final int BOOK_WIDTH = 320;
    private static final int BOOK_HEIGHT = 200;
    private static final int LEFT_PAGE_X = 18;
    private static final int RIGHT_PAGE_X = 174;
    private static final int PAGE_TOP_Y = 16;
    private static final int PAGE_CONTENT_WIDTH = 128;

    private static final int INK_COLOR = 0xFF3B2818;
    private static final int MUTED_INK_COLOR = 0xFF7A6348;
    private static final int LINK_COLOR = 0xFF1A4F96;
    private static final int LINK_HOVER_COLOR = 0xFF2874D4;
    private static final int LOCKED_COLOR = 0xFF8C7862;

    private static final long OPEN_ANIM_MS = 240L;
    private static final long COVER_TRANSITION_MS = 750L;

    private record HistoryEntry(String chapterId, int spreadIndex) {}

    private record LinkHitbox(int x, int y, int width, int height, String targetChapter, int targetPage, boolean locked, String lockedHint) {}

    private record ItemTooltipHitbox(int x, int y, int width, int height, ItemStack stack) {}

    private record TextTooltipHitbox(int x, int y, int width, int height, Component text) {}

    private record NavButtonHitbox(int x, int y, int width, int height, String action) {}

    private record StyledSegment(String text, @Nullable String targetChapter, int targetPage) {}

    private record WrappedLine(List<StyledSegment> segments, int totalWidth) {}

    private final BookDefinition book;
    private String currentChapterId = "intro";
    private int currentSpread = 0; // 0 => páginas 0 y 1, 1 => páginas 2 y 3
    private final Deque<HistoryEntry> history = new ArrayDeque<>();

    private final long openTimestampMs;
    private long coverStartTimestampMs = 0L;
    private @Nullable Chapter activeCoverChapter = null;

    private @Nullable String statusMessage = null;
    private long statusMessageUntilMs = 0L;

    private final List<LinkHitbox> linkHitboxes = new ArrayList<>();
    private final List<ItemTooltipHitbox> itemTooltips = new ArrayList<>();
    private final List<TextTooltipHitbox> textTooltips = new ArrayList<>();
    private final List<NavButtonHitbox> navButtons = new ArrayList<>();

    public LoreBookScreen() {
        super(Component.translatable("item.newcolleaguemod.las_otras_razas_libro"));
        this.book = BookDataLoader.getBook();
        this.openTimestampMs = System.currentTimeMillis();
        if (!this.book.chapters().isEmpty() && this.book.findChapter(this.currentChapterId) == null) {
            this.currentChapterId = this.book.chapters().get(0).id();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        this.extractTransparentBackground(gui);

        this.linkHitboxes.clear();
        this.itemTooltips.clear();
        this.textTooltips.clear();
        this.navButtons.clear();

        long now = System.currentTimeMillis();
        int centerX = this.width / 2;
        int centerY = this.height / 2;

        // 1. Transición de portada de capítulo (si está activa)
        if (this.activeCoverChapter != null) {
            long elapsed = now - this.coverStartTimestampMs;
            if (elapsed < COVER_TRANSITION_MS && this.activeCoverChapter.coverImage() != null) {
                float progress = Math.min(1.0F, elapsed / (float) COVER_TRANSITION_MS);
                float scale = progress < 0.25F
                        ? 0.72F + (0.28F * (progress / 0.25F))
                        : 1.0F;
                renderCoverTransition(gui, this.activeCoverChapter, centerX, centerY, scale);
                super.extractRenderState(gui, mouseX, mouseY, partialTick);
                return;
            } else {
                this.activeCoverChapter = null;
            }
        }

        // 2. Animación de apertura del libro
        float openProgress = Math.min(1.0F, (now - this.openTimestampMs) / (float) OPEN_ANIM_MS);
        float ease = 1.0F - (float) Math.pow(1.0F - openProgress, 3.0);
        float bookScale = 0.45F + 0.55F * ease;

        int bookLeft = centerX - BOOK_WIDTH / 2;
        int bookTop = centerY - BOOK_HEIGHT / 2;

        gui.pose().pushMatrix();
        gui.pose().translate(centerX, centerY);
        gui.pose().scale(bookScale, bookScale);
        gui.pose().translate(-centerX, -centerY);

        // Fondo de doble página
        gui.blit(
                RenderPipelines.GUI_TEXTURED,
                BOOK_TEXTURE,
                bookLeft, bookTop,
                0.0F, 0.0F,
                BOOK_WIDTH, BOOK_HEIGHT,
                BOOK_WIDTH, BOOK_HEIGHT
        );

        Chapter chapter = this.book.findChapter(this.currentChapterId);
        if (chapter != null && openProgress >= 0.85F) {
            int leftPageIndex = this.currentSpread * 2;
            int rightPageIndex = leftPageIndex + 1;

            if (leftPageIndex < chapter.pages().size()) {
                renderPage(gui, chapter, chapter.pages().get(leftPageIndex), leftPageIndex, bookLeft + LEFT_PAGE_X, bookTop + PAGE_TOP_Y, mouseX, mouseY);
            }
            if (rightPageIndex < chapter.pages().size()) {
                renderPage(gui, chapter, chapter.pages().get(rightPageIndex), rightPageIndex, bookLeft + RIGHT_PAGE_X, bookTop + PAGE_TOP_Y, mouseX, mouseY);
            }

            // Números de página
            if (leftPageIndex < chapter.pages().size()) {
                String pNum = String.valueOf(leftPageIndex + 1);
                gui.text(this.font, pNum, bookLeft + LEFT_PAGE_X + (PAGE_CONTENT_WIDTH - this.font.width(pNum)) / 2, bookTop + 181, MUTED_INK_COLOR, false);
            }
            if (rightPageIndex < chapter.pages().size()) {
                String pNum = String.valueOf(rightPageIndex + 1);
                gui.text(this.font, pNum, bookLeft + RIGHT_PAGE_X + (PAGE_CONTENT_WIDTH - this.font.width(pNum)) / 2, bookTop + 181, MUTED_INK_COLOR, false);
            }

            // Controles de navegación
            renderNavigationControls(gui, chapter, bookLeft, bookTop, mouseX, mouseY);
        }

        gui.pose().popMatrix();

        // Mensaje temporal de pista cuando algo está bloqueado
        if (this.statusMessage != null && now < this.statusMessageUntilMs) {
            int msgW = this.font.width(this.statusMessage);
            int boxX = centerX - msgW / 2 - 8;
            int boxY = bookTop + BOOK_HEIGHT + 8;
            gui.fill(boxX, boxY, boxX + msgW + 16, boxY + 18, 0xD81B140E);
            gui.outline(boxX, boxY, msgW + 16, 18, 0xFFD4AF37);
            gui.text(this.font, this.statusMessage, centerX - msgW / 2, boxY + 5, 0xFFFFE4A0, true);
        }

        // Tooltips (después del popMatrix para coordenadas exactas de pantalla)
        if (openProgress >= 0.99F) {
            renderHoverTooltips(gui, mouseX, mouseY);
        }

        super.extractRenderState(gui, mouseX, mouseY, partialTick);
    }

    private void renderCoverTransition(GuiGraphicsExtractor gui, Chapter chapter, int centerX, int centerY, float scale) {
        int cardW = 136;
        int cardH = 176;
        int left = centerX - cardW / 2;
        int top = centerY - cardH / 2;

        gui.pose().pushMatrix();
        gui.pose().translate(centerX, centerY);
        gui.pose().scale(scale, scale);
        gui.pose().translate(-centerX, -centerY);

        gui.fill(left - 3, top - 3, left + cardW + 3, top + cardH + 3, 0xEE1A120B);
        gui.outline(left - 3, top - 3, cardW + 6, cardH + 6, 0xFFD4AF37);

        Identifier cover = chapter.coverImage();
        if (cover != null) {
            gui.blit(
                    RenderPipelines.GUI_TEXTURED,
                    cover,
                    left, top,
                    0.0F, 0.0F,
                    cardW, cardH,
                    cardW, cardH
            );
        }

        // Cartel del título sobre la portada
        String title = chapter.title();
        int titleW = this.font.width(title);
        int bannerW = Math.max(titleW + 16, 90);
        int bannerX = centerX - bannerW / 2;
        int bannerY = top + cardH - 28;
        gui.fill(bannerX, bannerY, bannerX + bannerW, bannerY + 18, 0xCC1E140B);
        gui.outline(bannerX, bannerY, bannerW, 18, chapter.accentColor());
        gui.text(this.font, title, centerX - titleW / 2, bannerY + 5, 0xFFFFE9B8, true);

        gui.pose().popMatrix();
    }

    private void renderPage(GuiGraphicsExtractor gui, Chapter chapter, Page page, int pageIndex, int pageX, int pageY, int mouseX, int mouseY) {
        int cursorY = 0;

        if (page.heading() != null && !page.heading().isBlank()) {
            String heading = page.heading();
            int hw = this.font.width(heading);
            int drawX = pageX + Math.max(0, (PAGE_CONTENT_WIDTH - hw) / 2);
            gui.text(this.font, heading, drawX, pageY, INK_COLOR, false);
            gui.fill(pageX + 6, pageY + 11, pageX + PAGE_CONTENT_WIDTH - 6, pageY + 12, 0x557A5633);
            cursorY = 17;
        }

        for (PageElement element : page.elements()) {
            int elY = elementY(element) >= 0 ? elementY(element) : cursorY;
            int absX = pageX + elementX(element);
            int absY = pageY + elY;

            if (element instanceof TextElement textEl) {
                int usedHeight = renderRichText(gui, textEl, absX, absY, mouseX, mouseY);
                cursorY = Math.max(cursorY, elY + usedHeight + 5);
            } else if (element instanceof ImageElement imgEl) {
                renderImageElement(gui, imgEl, absX, absY);
                cursorY = Math.max(cursorY, elY + imgEl.height() + 6);
            } else if (element instanceof ItemElement itemEl) {
                renderItemElement(gui, itemEl, absX, absY);
                cursorY = Math.max(cursorY, elY + 22);
            } else if (element instanceof RecipeElement recipeEl) {
                int h = renderRecipeElement(gui, recipeEl, absX, absY);
                cursorY = Math.max(cursorY, elY + h + 6);
            } else if (element instanceof IndexElement indexEl) {
                int h = renderIndexElement(gui, indexEl, absX, absY, mouseX, mouseY);
                cursorY = Math.max(cursorY, elY + h + 6);
            } else if (element instanceof DividerElement divEl) {
                gui.fill(absX, absY + 2, absX + divEl.width(), absY + 3, 0x557A5633);
                cursorY = Math.max(cursorY, elY + 7);
            }
        }
    }

    private int elementX(PageElement el) {
        return switch (el) {
            case TextElement e -> e.x();
            case ImageElement e -> e.x();
            case ItemElement e -> e.x();
            case RecipeElement e -> e.x();
            case IndexElement e -> e.x();
            case DividerElement e -> e.x();
        };
    }

    private int elementY(PageElement el) {
        return switch (el) {
            case TextElement e -> e.y();
            case ImageElement e -> e.y();
            case ItemElement e -> e.y();
            case RecipeElement e -> e.y();
            case IndexElement e -> e.y();
            case DividerElement e -> e.y();
        };
    }

    private int renderRichText(GuiGraphicsExtractor gui, TextElement el, int x, int y, int mouseX, int mouseY) {
        List<WrappedLine> lines = wrapRichText(el.text(), el.width());
        int lineY = y;
        for (WrappedLine line : lines) {
            int drawX = el.centered()
                    ? x + Math.max(0, (el.width() - line.totalWidth()) / 2)
                    : x;
            for (StyledSegment seg : line.segments()) {
                int segW = this.font.width(seg.text());
                if (seg.targetChapter() != null) {
                    Chapter target = this.book.findChapter(seg.targetChapter());
                    boolean locked = target != null && !ClientBookProgression.isUnlocked(target.unlockId());
                    String hint = target != null ? target.lockedHint() : "";
                    boolean hovered = isInside(mouseX, mouseY, drawX, lineY, segW, 9);

                    int color = locked ? LOCKED_COLOR : (hovered ? LINK_HOVER_COLOR : LINK_COLOR);
                    gui.text(this.font, seg.text(), drawX, lineY, color, false);
                    if (hovered || !locked) {
                        gui.fill(drawX, lineY + 9, drawX + segW, lineY + 10, color);
                    }
                    this.linkHitboxes.add(new LinkHitbox(drawX, lineY, segW, 10, seg.targetChapter(), seg.targetPage(), locked, hint));
                } else {
                    gui.text(this.font, seg.text(), drawX, lineY, el.color(), false);
                }
                drawX += segW;
            }
            lineY += 10;
        }
        return lines.size() * 10;
    }

    private void renderImageElement(GuiGraphicsExtractor gui, ImageElement el, int x, int y) {
        if (el.framed()) {
            gui.fill(x - 2, y - 2, x + el.width() + 2, y + el.height() + 2, 0xFF5E4126);
            gui.fill(x - 1, y - 1, x + el.width() + 1, y + el.height() + 1, 0xFFE5CE9E);
        }
        gui.pose().pushMatrix();
        gui.pose().translate(x, y);
        gui.pose().scale(el.width() / (float) el.textureWidth(), el.height() / (float) el.textureHeight());
        gui.blit(
                RenderPipelines.GUI_TEXTURED,
                el.texture(),
                0, 0,
                0.0F, 0.0F,
                el.textureWidth(), el.textureHeight(),
                el.textureWidth(), el.textureHeight()
        );
        gui.pose().popMatrix();
    }

    private void renderItemElement(GuiGraphicsExtractor gui, ItemElement el, int x, int y) {
        ItemStack stack = resolveItemStack(el.itemId());
        drawSlotBox(gui, x, y, 18);
        if (!stack.isEmpty()) {
            gui.item(stack, x + 1, y + 1);
            this.itemTooltips.add(new ItemTooltipHitbox(x, y, 18, 18, stack));
        }
        if (el.label() != null && !el.label().isBlank()) {
            gui.text(this.font, el.label(), x + 23, y + 5, INK_COLOR, false);
        }
    }

    private int renderRecipeElement(GuiGraphicsExtractor gui, RecipeElement el, int x, int y) {
        int slotSize = 18;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                int idx = row * 3 + col;
                int sx = x + col * slotSize;
                int sy = y + row * slotSize;
                drawSlotBox(gui, sx, sy, slotSize);

                if (idx < el.ingredients().size()) {
                    String ingStr = el.ingredients().get(idx);
                    if (ingStr != null && !ingStr.isBlank()) {
                        Identifier id = Identifier.tryParse(ingStr);
                        if (id != null) {
                            ItemStack stack = resolveItemStack(id);
                            if (!stack.isEmpty()) {
                                gui.item(stack, sx + 1, sy + 1);
                                this.itemTooltips.add(new ItemTooltipHitbox(sx, sy, slotSize, slotSize, stack));
                            }
                        }
                    }
                }
            }
        }

        // Flecha de crafteo
        int arrowX = x + 3 * slotSize + 5;
        int arrowY = y + slotSize + 4;
        gui.text(this.font, "→", arrowX, arrowY, INK_COLOR, false);

        // Resultado
        int resX = arrowX + 14;
        int resY = y + slotSize - 1;
        gui.fill(resX - 1, resY - 1, resX + 21, resY + 21, 0xFF9E7B3B);
        drawSlotBox(gui, resX + 1, resY + 1, 18);
        ItemStack result = resolveItemStack(el.resultId());
        if (!result.isEmpty()) {
            gui.item(result, resX + 2, resY + 2);
            this.itemTooltips.add(new ItemTooltipHitbox(resX, resY, 20, 20, result));
        }

        int totalH = 3 * slotSize;
        if (el.caption() != null && !el.caption().isBlank()) {
            int cw = this.font.width(el.caption());
            gui.text(this.font, el.caption(), x + Math.max(0, (92 - cw) / 2), y + totalH + 4, MUTED_INK_COLOR, false);
            totalH += 14;
        }
        return totalH;
    }

    private int renderIndexElement(GuiGraphicsExtractor gui, IndexElement el, int x, int y, int mouseX, int mouseY) {
        int lineY = y;

        if ("all".equalsIgnoreCase(el.category()) || "main_index".equalsIgnoreCase(el.category())) {
            List<String> tracked = new ArrayList<>();
            for (String id : BookProgressionData.ALL_UNLOCK_IDS) {
                if (!BookProgressionData.INTRO.equals(id)) {
                    tracked.add(id);
                }
            }
            if (!tracked.isEmpty()) {
                int unlockedCount = ClientBookProgression.getUnlockedCount(tracked);
                Component progText = Component.translatable("book.newcolleaguemod.progress", unlockedCount, tracked.size());
                gui.text(this.font, progText, x, lineY, MUTED_INK_COLOR, false);
                lineY += 15;
            }
        }

        for (Chapter ch : this.book.chapters()) {
            if ("intro".equals(ch.id())) continue;
            if (!"all".equalsIgnoreCase(el.category()) && !el.category().equalsIgnoreCase(ch.category())) {
                continue;
            }

            boolean isFuture = ch.futurePlaceholder();
            boolean unlocked = !isFuture && ClientBookProgression.isUnlocked(ch.unlockId());
            String display;
            if (isFuture) {
                display = "• " + ch.title();
            } else if (unlocked) {
                display = "• " + ch.title();
            } else {
                display = "• ??? (" + Component.translatable("book.newcolleaguemod.locked_tag").getString() + ")";
            }

            if (this.font.width(display) > el.width()) {
                display = this.font.plainSubstrByWidth(display, el.width() - 6) + "...";
            }

            int textW = this.font.width(display);
            boolean hovered = isInside(mouseX, mouseY, x, lineY, Math.max(textW, el.width()), 10);

            int color;
            if (isFuture) {
                color = hovered ? 0xFF8C6B4A : 0xFF7D6E5D;
            } else if (!unlocked) {
                color = hovered ? 0xFFA45A2A : LOCKED_COLOR;
            } else {
                color = hovered ? LINK_HOVER_COLOR : LINK_COLOR;
            }

            gui.text(this.font, display, x, lineY, color, false);
            if (unlocked && hovered) {
                gui.fill(x + 6, lineY + 9, x + textW, lineY + 10, color);
            }
            if (!unlocked && hovered && ch.lockedHint() != null && !ch.lockedHint().isBlank()) {
                this.textTooltips.add(new TextTooltipHitbox(x, lineY, Math.max(textW, el.width()), 11, Component.literal(ch.lockedHint())));
            }

            this.linkHitboxes.add(new LinkHitbox(x, lineY, Math.max(textW, el.width()), 11, ch.id(), 0, !unlocked, ch.lockedHint()));
            lineY += 11;

            if (el.showSubtitles() && ch.subtitle() != null && !ch.subtitle().isBlank()) {
                String sub = unlocked ? "  " + ch.subtitle() : "  ...";
                if (this.font.width(sub) > el.width()) {
                    sub = this.font.plainSubstrByWidth(sub, el.width() - 6) + "...";
                }
                gui.text(this.font, sub, x, lineY, MUTED_INK_COLOR, false);
                lineY += 15;
            } else {
                lineY += 1;
            }
        }
        return lineY - y;
    }

    private void renderNavigationControls(GuiGraphicsExtractor gui, Chapter chapter, int bookLeft, int bookTop, int mouseX, int mouseY) {
        int totalSpreads = Math.max(1, (chapter.pages().size() + 1) / 2);

        // Botón página anterior "<"
        if (this.currentSpread > 0) {
            drawNavPill(gui, bookLeft + 14, bookTop + 178, 18, 12, "◀", "prev_page", mouseX, mouseY);
        }

        // Botón página siguiente ">"
        if (this.currentSpread + 1 < totalSpreads) {
            drawNavPill(gui, bookLeft + BOOK_WIDTH - 32, bookTop + 178, 18, 12, "▶", "next_page", mouseX, mouseY);
        }

        // Botón Índice (arriba a la izquierda del libro o abajo centro cuando no estamos en intro)
        if (!"intro".equals(this.currentChapterId) || this.currentSpread > 0) {
            String indexLabel = Component.translatable("book.newcolleaguemod.btn.index").getString();
            int w = Math.max(36, this.font.width(indexLabel) + 8);
            drawNavPill(gui, bookLeft + BOOK_WIDTH / 2 - w - 3, bookTop + 178, w, 12, indexLabel, "go_index", mouseX, mouseY);
        }

        // Botón Volver (historial)
        if (!this.history.isEmpty()) {
            String backLabel = Component.translatable("book.newcolleaguemod.btn.back").getString();
            int w = Math.max(36, this.font.width(backLabel) + 8);
            drawNavPill(gui, bookLeft + BOOK_WIDTH / 2 + 3, bookTop + 178, w, 12, backLabel, "go_back", mouseX, mouseY);
        }
    }

    private void drawNavPill(GuiGraphicsExtractor gui, int x, int y, int w, int h, String label, String action, int mouseX, int mouseY) {
        boolean hovered = isInside(mouseX, mouseY, x, y, w, h);
        int bg = hovered ? 0xFFEAD3A2 : 0xFFC5A46E;
        int border = hovered ? 0xFFB8862D : 0xFF8F693A;
        gui.fill(x, y, x + w, y + h, bg);
        gui.outline(x, y, w, h, border);
        int lw = this.font.width(label);
        gui.text(this.font, label, x + (w - lw) / 2, y + 2, hovered ? 0xFF1F1208 : INK_COLOR, false);
        this.navButtons.add(new NavButtonHitbox(x, y, w, h, action));
    }

    private void drawSlotBox(GuiGraphicsExtractor gui, int x, int y, int size) {
        gui.fill(x, y, x + size, y + size, 0xFF8B714D);
        gui.fill(x + 1, y + 1, x + size - 1, y + size - 1, 0xFFD7BF93);
    }

    private void renderHoverTooltips(GuiGraphicsExtractor gui, int mouseX, int mouseY) {
        for (ItemTooltipHitbox box : this.itemTooltips) {
            if (isInside(mouseX, mouseY, box.x(), box.y(), box.width(), box.height())) {
                gui.setTooltipForNextFrame(this.font, box.stack().getHoverName(), mouseX, mouseY);
                return;
            }
        }
        for (TextTooltipHitbox box : this.textTooltips) {
            if (isInside(mouseX, mouseY, box.x(), box.y(), box.width(), box.height())) {
                gui.setTooltipForNextFrame(this.font, box.text(), mouseX, mouseY);
                return;
            }
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return false;
        }

        // Si está reproduciendo transición de portada, un clic la salta de inmediato
        if (this.activeCoverChapter != null) {
            this.activeCoverChapter = null;
            return true;
        }

        double mx = event.x();
        double my = event.y();

        for (NavButtonHitbox btn : this.navButtons) {
            if (isInside(mx, my, btn.x(), btn.y(), btn.width(), btn.height())) {
                executeNavAction(btn.action());
                return true;
            }
        }

        for (LinkHitbox link : this.linkHitboxes) {
            if (isInside(mx, my, link.x(), link.y(), link.width(), link.height())) {
                if (link.locked()) {
                    playSound(SoundEvents.WOODEN_BUTTON_CLICK_OFF, 0.85F);
                    this.statusMessage = (link.lockedHint() != null && !link.lockedHint().isBlank())
                            ? link.lockedHint()
                            : Component.translatable("book.newcolleaguemod.locked_default").getString();
                    this.statusMessageUntilMs = System.currentTimeMillis() + 3500L;
                } else {
                    navigateTo(link.targetChapter(), link.targetPage(), true);
                }
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.activeCoverChapter != null) {
            return true;
        }
        if (scrollY < 0) {
            executeNavAction("next_page");
            return true;
        } else if (scrollY > 0) {
            executeNavAction("prev_page");
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private void executeNavAction(String action) {
        Chapter chapter = this.book.findChapter(this.currentChapterId);
        int totalSpreads = chapter != null ? Math.max(1, (chapter.pages().size() + 1) / 2) : 1;

        switch (action) {
            case "prev_page" -> {
                if (this.currentSpread > 0) {
                    this.currentSpread--;
                    playPageTurnSound();
                }
            }
            case "next_page" -> {
                if (this.currentSpread + 1 < totalSpreads) {
                    this.currentSpread++;
                    playPageTurnSound();
                }
            }
            case "go_index" -> navigateTo("intro", 0, false);
            case "go_back" -> {
                if (!this.history.isEmpty()) {
                    HistoryEntry prev = this.history.pop();
                    this.currentChapterId = prev.chapterId();
                    this.currentSpread = prev.spreadIndex();
                    this.activeCoverChapter = null;
                    playPageTurnSound();
                }
            }
        }
    }

    private void navigateTo(String chapterId, int pageIndex, boolean showCoverIfNewChapter) {
        Chapter target = this.book.findChapter(chapterId);
        if (target == null) return;

        int targetSpread = Math.max(0, pageIndex / 2);
        if (chapterId.equals(this.currentChapterId) && targetSpread == this.currentSpread) {
            return;
        }

        this.history.push(new HistoryEntry(this.currentChapterId, this.currentSpread));
        boolean changedChapter = !chapterId.equals(this.currentChapterId);
        this.currentChapterId = chapterId;
        this.currentSpread = targetSpread;
        this.statusMessage = null;
        playPageTurnSound();

        if (showCoverIfNewChapter && changedChapter && target.coverImage() != null && targetSpread == 0) {
            this.activeCoverChapter = target;
            this.coverStartTimestampMs = System.currentTimeMillis();
        } else {
            this.activeCoverChapter = null;
        }
    }

    private void playPageTurnSound() {
        playSound(SoundEvents.BOOK_PAGE_TURN, 1.0F);
    }

    private void playSound(net.minecraft.sounds.SoundEvent sound, float pitch) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.level != null) {
            mc.level.playSound(mc.player, mc.player.getX(), mc.player.getY(), mc.player.getZ(),
                    sound, SoundSource.PLAYERS, 0.8F, pitch);
        }
    }

    private static ItemStack resolveItemStack(Identifier id) {
        Item item = BuiltInRegistries.ITEM.getValue(id);
        if (item == null || item == Items.AIR) {
            return ItemStack.EMPTY;
        }
        return new ItemStack(item);
    }

    private static boolean isInside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    /**
     * Divide un texto con soporte de enlaces [[Etiqueta|capitulo:pagina]] y saltos de línea \n en líneas ajustadas al ancho.
     */
    private List<WrappedLine> wrapRichText(String rawText, int maxWidth) {
        List<WrappedLine> result = new ArrayList<>();
        if (rawText == null || rawText.isEmpty()) {
            return result;
        }

        String[] paragraphs = rawText.split("\n", -1);
        for (String paragraph : paragraphs) {
            if (paragraph.isEmpty()) {
                result.add(new WrappedLine(List.of(), 0));
                continue;
            }
            List<StyledSegment> tokens = parseStyledTokens(paragraph);
            List<StyledSegment> currentLine = new ArrayList<>();
            int currentWidth = 0;

            for (StyledSegment token : tokens) {
                if (token.targetChapter() != null) {
                    int tokenW = this.font.width(token.text());
                    if (currentWidth > 0 && currentWidth + tokenW > maxWidth) {
                        result.add(new WrappedLine(currentLine, currentWidth));
                        currentLine = new ArrayList<>();
                        currentWidth = 0;
                    }
                    currentLine.add(token);
                    currentWidth += tokenW;
                } else {
                    String[] words = token.text().split("(?<=\\s)|(?=\\s)");
                    StringBuilder chunk = new StringBuilder();
                    for (String word : words) {
                        if (word.isEmpty()) continue;
                        int wordW = this.font.width(word);
                        if (currentWidth + this.font.width(chunk.toString()) + wordW > maxWidth && (currentWidth > 0 || chunk.length() > 0)) {
                            if (chunk.length() > 0) {
                                currentLine.add(new StyledSegment(chunk.toString(), null, 0));
                                currentWidth += this.font.width(chunk.toString());
                                chunk.setLength(0);
                            }
                            result.add(new WrappedLine(currentLine, currentWidth));
                            currentLine = new ArrayList<>();
                            currentWidth = 0;
                            if (word.isBlank()) continue;
                        }
                        chunk.append(word);
                    }
                    if (chunk.length() > 0) {
                        String s = chunk.toString();
                        currentLine.add(new StyledSegment(s, null, 0));
                        currentWidth += this.font.width(s);
                    }
                }
            }
            if (!currentLine.isEmpty()) {
                result.add(new WrappedLine(currentLine, currentWidth));
            }
        }
        return result;
    }

    private static List<StyledSegment> parseStyledTokens(String paragraph) {
        List<StyledSegment> list = new ArrayList<>();
        int idx = 0;
        while (idx < paragraph.length()) {
            int start = paragraph.indexOf("[[", idx);
            if (start < 0) {
                list.add(new StyledSegment(paragraph.substring(idx), null, 0));
                break;
            }
            if (start > idx) {
                list.add(new StyledSegment(paragraph.substring(idx, start), null, 0));
            }
            int end = paragraph.indexOf("]]", start + 2);
            if (end < 0) {
                list.add(new StyledSegment(paragraph.substring(start), null, 0));
                break;
            }
            String inner = paragraph.substring(start + 2, end);
            int pipe = inner.indexOf('|');
            if (pipe >= 0) {
                String label = inner.substring(0, pipe);
                String target = inner.substring(pipe + 1);
                String chId = target;
                int page = 0;
                int colon = target.indexOf(':');
                if (colon >= 0) {
                    chId = target.substring(0, colon);
                    try {
                        page = Integer.parseInt(target.substring(colon + 1));
                    } catch (NumberFormatException ignored) {}
                }
                list.add(new StyledSegment(label, chId, page));
            } else {
                list.add(new StyledSegment(inner, null, 0));
            }
            idx = end + 2;
        }
        return list;
    }
}
