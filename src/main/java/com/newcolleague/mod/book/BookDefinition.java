package com.newcolleague.mod.book;

import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Modelo de datos inmutable para el contenido del libro guía cargado desde JSON.
 */
public record BookDefinition(
        String title,
        String subtitle,
        List<Chapter> chapters
) {
    public @Nullable Chapter findChapter(String id) {
        if (id == null) return null;
        for (Chapter ch : this.chapters) {
            if (ch.id().equals(id)) {
                return ch;
            }
        }
        return null;
    }

    public record Chapter(
            String id,
            String title,
            String subtitle,
            String category,
            String unlockId,
            String lockedHint,
            @Nullable Identifier coverImage,
            int accentColor,
            boolean futurePlaceholder,
            List<Page> pages
    ) {}

    public record Page(
            @Nullable String heading,
            List<PageElement> elements
    ) {}

    public sealed interface PageElement permits TextElement, ImageElement, ItemElement, RecipeElement, IndexElement, DividerElement {}

    public record TextElement(
            String text,
            int x,
            int y,
            int width,
            int color,
            boolean centered
    ) implements PageElement {}

    public record ImageElement(
            Identifier texture,
            int x,
            int y,
            int width,
            int height,
            int textureWidth,
            int textureHeight,
            boolean framed
    ) implements PageElement {}

    public record ItemElement(
            Identifier itemId,
            int x,
            int y,
            @Nullable String label
    ) implements PageElement {}

    public record RecipeElement(
            List<String> ingredients,
            Identifier resultId,
            int x,
            int y,
            @Nullable String caption
    ) implements PageElement {}

    public record IndexElement(
            String category,
            int x,
            int y,
            int width,
            boolean showSubtitles
    ) implements PageElement {}

    public record DividerElement(
            int x,
            int y,
            int width
    ) implements PageElement {}
}
