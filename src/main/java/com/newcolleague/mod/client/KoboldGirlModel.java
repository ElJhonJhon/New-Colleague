package com.newcolleague.mod.client;

import com.geckolib.model.DefaultedEntityGeoModel;
import com.geckolib.renderer.base.GeoRenderState;
import com.newcolleague.mod.NewColleagueMod;
import com.newcolleague.mod.entity.KoboldGirlEntity;
import com.newcolleague.mod.entity.KoboldTribeVariant;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class KoboldGirlModel extends DefaultedEntityGeoModel<KoboldGirlEntity> {

    private static final Identifier DEFAULT_TEXTURE =
            Identifier.fromNamespaceAndPath(NewColleagueMod.MODID, "textures/entity/kobold_girl.png");

    private static final Identifier GENERIC_SURVIVOR_TEXTURE =
            Identifier.fromNamespaceAndPath(NewColleagueMod.MODID, "textures/entity/kobold_girl_survivor.png");

    private static final Map<Integer, Identifier> VARIANT_TEXTURE_CACHE = new ConcurrentHashMap<>();
    private static final Map<Integer, Identifier> VARIANT_SURVIVOR_TEXTURE_CACHE = new ConcurrentHashMap<>();
    private static final Map<Identifier, Boolean> RESOURCE_EXISTS_CACHE = new ConcurrentHashMap<>();

    private static final String[][] ALT_SURVIVOR_CANDIDATES = new String[][] {
            {"textures/entity/kobold_girl_survivor.png"},
            {"textures/entity/kobold_girl_sabana_survivor.png", "textures/entity/kobold_girl_orange_survivor.png", "textures/entity/kobold_girl_red_survivor.png"},
            {"textures/entity/kobold_girl_abedul_survivor.png", "textures/entity/kobold_girl_gray_survivor.png", "textures/entity/kobold_girl_blue_survivor.png"},
            {"textures/entity/kobold_girl_cerezos_survivor.png", "textures/entity/kobold_girl_pink_survivor.png", "textures/entity/kobold_girl_green_survivor.png"},
            {"textures/entity/kobold_girl_taiga_survivor.png", "textures/entity/kobold_girl_brown_survivor.png", "textures/entity/kobold_girl_purple_survivor.png"}
    };

    public KoboldGirlModel() {
        super(Identifier.fromNamespaceAndPath(NewColleagueMod.MODID, "kobold_girl"));
    }

    @Override
    public Identifier getTextureResource(GeoRenderState renderState) {
        boolean isSurvivor = renderState.getOrDefaultGeckolibData(KoboldGirlRenderer.IS_SURVIVOR_QUEEN, false);
        int variantId = renderState.getOrDefaultGeckolibData(KoboldGirlRenderer.TRIBE_VARIANT, 0);

        if (isSurvivor) {
            // 1. Textura de sobreviviente por variante
            Identifier survivorVariantTexture = VARIANT_SURVIVOR_TEXTURE_CACHE.computeIfAbsent(variantId, id -> {
                if (id >= 0 && id < ALT_SURVIVOR_CANDIDATES.length) {
                    for (String candidate : ALT_SURVIVOR_CANDIDATES[id]) {
                        Identifier loc = Identifier.fromNamespaceAndPath(NewColleagueMod.MODID, candidate);
                        if (isResourceAvailable(loc)) {
                            return loc;
                        }
                    }
                }
                KoboldTribeVariant variant = KoboldTribeVariant.byId(id);
                return Identifier.fromNamespaceAndPath(NewColleagueMod.MODID, variant.getSurvivorTexturePath());
            });

            if (isResourceAvailable(survivorVariantTexture)) {
                return survivorVariantTexture;
            }

            // 2. Textura de sobreviviente genérica
            if (isResourceAvailable(GENERIC_SURVIVOR_TEXTURE)) {
                return GENERIC_SURVIVOR_TEXTURE;
            }
        }

        // 3. Textura estándar de la variante según bioma
        Identifier texture = VARIANT_TEXTURE_CACHE.computeIfAbsent(variantId, id -> {
            KoboldTribeVariant variant = KoboldTribeVariant.byId(id);
            return Identifier.fromNamespaceAndPath(NewColleagueMod.MODID, variant.getTexturePath());
        });

        if (isResourceAvailable(texture)) {
            return texture;
        }

        // 4. Fallback seguro a la textura original
        return DEFAULT_TEXTURE;
    }

    private static boolean isResourceAvailable(Identifier id) {
        return RESOURCE_EXISTS_CACHE.computeIfAbsent(id, targetId -> {
            try {
                return Minecraft.getInstance().getResourceManager().getResource(targetId).isPresent();
            } catch (Throwable ignored) {
                return false;
            }
        });
    }
}
