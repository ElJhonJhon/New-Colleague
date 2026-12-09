package com.newcolleague.mod.client.book;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.newcolleague.mod.NewColleagueMod;
import com.newcolleague.mod.book.BookDefinition;
import com.newcolleague.mod.book.BookDefinition.*;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jspecify.annotations.Nullable;

import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Carga la definición del libro guía y sus capítulos desde assets/newcolleaguemod/book/<idioma>/.
 */
public final class BookDataLoader {

    private static final Gson GSON = new Gson();
    private static @Nullable BookDefinition cachedBook;
    private static @Nullable String cachedLang;

    private BookDataLoader() {}

    public static BookDefinition getBook() {
        Minecraft mc = Minecraft.getInstance();
        String selectedLang = mc.getLanguageManager() != null
                ? mc.getLanguageManager().getSelected().toLowerCase(Locale.ROOT)
                : "en_us";

        if (cachedBook != null && selectedLang.equals(cachedLang)) {
            return cachedBook;
        }

        ResourceManager rm = mc.getResourceManager();
        String folderLang = resolveBookLanguageFolder(rm, selectedLang);
        BookDefinition loaded = loadFromFolder(rm, folderLang);
        cachedLang = selectedLang;
        cachedBook = loaded;
        return loaded;
    }

    public static void invalidateCache() {
        cachedBook = null;
        cachedLang = null;
    }

    private static String resolveBookLanguageFolder(ResourceManager rm, String selectedLang) {
        if (hasBookJson(rm, selectedLang)) {
            return selectedLang;
        }
        if (selectedLang.startsWith("es") && hasBookJson(rm, "es_es")) {
            return "es_es";
        }
        return "en_us";
    }

    private static boolean hasBookJson(ResourceManager rm, String langFolder) {
        Identifier id = Identifier.fromNamespaceAndPath(NewColleagueMod.MODID, "book/" + langFolder + "/book.json");
        return rm.getResource(id).isPresent();
    }

    private static BookDefinition loadFromFolder(ResourceManager rm, String langFolder) {
        Identifier indexId = Identifier.fromNamespaceAndPath(NewColleagueMod.MODID, "book/" + langFolder + "/book.json");
        JsonObject root = readJson(rm, indexId);
        if (root == null) {
            NewColleagueMod.LOGGER.error("No se pudo cargar {}", indexId);
            return new BookDefinition("Códice", "", List.of());
        }

        String title = getString(root, "title", "Códice de las Tribus");
        String subtitle = getString(root, "subtitle", "");
        List<Chapter> chapters = new ArrayList<>();

        JsonArray chapterIds = root.getAsJsonArray("chapters");
        if (chapterIds != null) {
            for (JsonElement elem : chapterIds) {
                String chapterId = elem.getAsString();
                Identifier chLoc = Identifier.fromNamespaceAndPath(
                        NewColleagueMod.MODID,
                        "book/" + langFolder + "/chapters/" + chapterId + ".json"
                );
                JsonObject chJson = readJson(rm, chLoc);
                if (chJson != null) {
                    chapters.add(parseChapter(chapterId, chJson));
                } else {
                    NewColleagueMod.LOGGER.warn("Capítulo de libro no encontrado: {}", chLoc);
                }
            }
        }
        return new BookDefinition(title, subtitle, List.copyOf(chapters));
    }

    private static Chapter parseChapter(String fallbackId, JsonObject json) {
        String id = getString(json, "id", fallbackId);
        String title = getString(json, "title", id);
        String subtitle = getString(json, "subtitle", "");
        String category = getString(json, "category", "general");
        String unlockId = getString(json, "unlockId", id);
        String lockedHint = getString(json, "lockedHint", "");
        String coverStr = getString(json, "coverImage", "");
        Identifier coverImage = coverStr.isBlank() ? null : Identifier.tryParse(coverStr);
        int accentColor = parseColor(getString(json, "accentColor", "#8C6239"), 0xFF8C6239);
        boolean futurePlaceholder = getBool(json, "futurePlaceholder", false);

        List<Page> pages = new ArrayList<>();
        JsonArray pagesArr = json.getAsJsonArray("pages");
        if (pagesArr != null) {
            for (JsonElement pageEl : pagesArr) {
                if (pageEl.isJsonObject()) {
                    pages.add(parsePage(pageEl.getAsJsonObject()));
                }
            }
        }
        return new Chapter(id, title, subtitle, category, unlockId, lockedHint, coverImage, accentColor, futurePlaceholder, List.copyOf(pages));
    }

    private static Page parsePage(JsonObject json) {
        String heading = json.has("heading") ? getString(json, "heading", null) : null;
        List<PageElement> elements = new ArrayList<>();
        JsonArray arr = json.getAsJsonArray("elements");
        if (arr != null) {
            for (JsonElement el : arr) {
                if (!el.isJsonObject()) continue;
                PageElement parsed = parseElement(el.getAsJsonObject());
                if (parsed != null) {
                    elements.add(parsed);
                }
            }
        }
        return new Page(heading, List.copyOf(elements));
    }

    private static @Nullable PageElement parseElement(JsonObject json) {
        String type = getString(json, "type", "text").toLowerCase(Locale.ROOT);
        int x = getInt(json, "x", 0);
        int y = getInt(json, "y", -1);

        return switch (type) {
            case "text" -> new TextElement(
                    getString(json, "text", ""),
                    x,
                    y,
                    getInt(json, "width", 126),
                    parseColor(getString(json, "color", "#3B2818"), 0xFF3B2818),
                    getBool(json, "centered", false)
            );
            case "image" -> {
                Identifier tex = Identifier.tryParse(getString(json, "texture", ""));
                if (tex == null) yield null;
                int w = getInt(json, "width", 96);
                int h = getInt(json, "height", 64);
                int tw = getInt(json, "textureWidth", w);
                int th = getInt(json, "textureHeight", h);
                yield new ImageElement(tex, x, y, w, h, tw, th, getBool(json, "framed", true));
            }
            case "item" -> {
                Identifier itemId = Identifier.tryParse(getString(json, "item", "minecraft:air"));
                if (itemId == null) yield null;
                String label = json.has("label") ? getString(json, "label", null) : null;
                yield new ItemElement(itemId, x, y, label);
            }
            case "recipe" -> {
                List<String> ingredients = new ArrayList<>();
                JsonArray ingArr = json.getAsJsonArray("ingredients");
                if (ingArr != null) {
                    for (JsonElement e : ingArr) {
                        ingredients.add(e.getAsString());
                    }
                }
                while (ingredients.size() < 9) {
                    ingredients.add("");
                }
                Identifier resultId = Identifier.tryParse(getString(json, "result", "minecraft:air"));
                if (resultId == null) yield null;
                String caption = json.has("caption") ? getString(json, "caption", null) : null;
                yield new RecipeElement(List.copyOf(ingredients), resultId, x, y, caption);
            }
            case "index" -> new IndexElement(
                    getString(json, "category", "all"),
                    x,
                    y,
                    getInt(json, "width", 126),
                    getBool(json, "showSubtitles", false)
            );
            case "divider" -> new DividerElement(x, y, getInt(json, "width", 120));
            default -> null;
        };
    }

    private static @Nullable JsonObject readJson(ResourceManager rm, Identifier id) {
        Optional<Resource> resOpt = rm.getResource(id);
        if (resOpt.isEmpty()) return null;
        try (Reader reader = new InputStreamReader(resOpt.get().open(), StandardCharsets.UTF_8)) {
            return GSON.fromJson(reader, JsonObject.class);
        } catch (Exception e) {
            NewColleagueMod.LOGGER.error("Error leyendo JSON del libro: {}", id, e);
            return null;
        }
    }

    private static String getString(JsonObject obj, String key, @Nullable String fallback) {
        return obj.has(key) && !obj.get(key).isJsonNull() ? obj.get(key).getAsString() : fallback;
    }

    private static int getInt(JsonObject obj, String key, int fallback) {
        return obj.has(key) && !obj.get(key).isJsonNull() ? obj.get(key).getAsInt() : fallback;
    }

    private static boolean getBool(JsonObject obj, String key, boolean fallback) {
        return obj.has(key) && !obj.get(key).isJsonNull() ? obj.get(key).getAsBoolean() : fallback;
    }

    private static int parseColor(@Nullable String hex, int fallback) {
        if (hex == null || hex.isBlank()) return fallback;
        try {
            String clean = hex.trim();
            if (clean.startsWith("#")) clean = clean.substring(1);
            if (clean.length() == 6) {
                return 0xFF000000 | Integer.parseInt(clean, 16);
            }
            if (clean.length() == 8) {
                return (int) Long.parseLong(clean, 16);
            }
        } catch (NumberFormatException ignored) {}
        return fallback;
    }
}
