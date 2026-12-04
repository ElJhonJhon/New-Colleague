package com.newcolleague.mod.client;

import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.RenderPassInfo;
import com.geckolib.renderer.layer.builtin.ItemInHandGeoLayer;
import com.newcolleague.mod.entity.KoboldGirlEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.jspecify.annotations.Nullable;

public class KoboldGirlRenderer extends GeoEntityRenderer<KoboldGirlEntity, LivingEntityRenderState> {

    public static final DataTicket<Boolean> IS_QUEEN = DataTicket.create("is_queen", Boolean.class);
    public static final DataTicket<Boolean> IS_SURVIVOR_QUEEN = DataTicket.create("is_survivor_queen", Boolean.class);
    public static final DataTicket<Boolean> IS_REINCARNATING = DataTicket.create("is_reincarnating", Boolean.class);
    public static final DataTicket<Integer> TRIBE_VARIANT = DataTicket.create("tribe_variant", Integer.class);
    public static final DataTicket<Boolean> IS_SLEEPING = DataTicket.create("is_sleeping", Boolean.class);
    public static final DataTicket<Boolean> IS_DOWNED = DataTicket.create("is_downed", Boolean.class);

    @SuppressWarnings({"rawtypes", "unchecked"})
    public KoboldGirlRenderer(EntityRendererProvider.Context renderManager) {
        super(renderManager, new KoboldGirlModel());
        this.shadowRadius = 0.5F;
        this.withRenderLayer(new ItemInHandGeoLayer(renderManager, this, "rigth_item", "left_item"));
    }

    @Override
    public void addRenderData(KoboldGirlEntity animatable, @Nullable Void relatedObject, LivingEntityRenderState renderState, float partialTick) {
        super.addRenderData(animatable, relatedObject, renderState, partialTick);
        if ((Object) renderState instanceof com.geckolib.renderer.base.GeoRenderState geoState) {
            geoState.addGeckolibData(IS_QUEEN, animatable.isAnyQueen());
            geoState.addGeckolibData(IS_SURVIVOR_QUEEN, animatable.isSurvivorQueen());
            geoState.addGeckolibData(IS_REINCARNATING, animatable.isReincarnating());
            geoState.addGeckolibData(TRIBE_VARIANT, animatable.getTribeVariant());
            geoState.addGeckolibData(IS_SLEEPING, animatable.isSleeping());
            geoState.addGeckolibData(IS_DOWNED, animatable.isDownedQueen());
        }
    }

    @SuppressWarnings("rawtypes")
    @Override
    public void adjustModelBonesForRender(RenderPassInfo renderPassInfo, BoneSnapshots snapshots) {
        super.adjustModelBonesForRender(renderPassInfo, snapshots);
        boolean isQueen = false;
        boolean isSleeping = false;
        boolean isDowned = false;
        boolean isReincarnating = false;

        if (renderPassInfo.renderState() instanceof com.geckolib.renderer.base.GeoRenderState geoState) {
            isQueen = geoState.getOrDefaultGeckolibData(IS_QUEEN, false);
            isSleeping = geoState.getOrDefaultGeckolibData(IS_SLEEPING, false);
            isDowned = geoState.getOrDefaultGeckolibData(IS_DOWNED, false);
            isReincarnating = geoState.getOrDefaultGeckolibData(IS_REINCARNATING, false);
        }

        final boolean queen = isQueen;
        snapshots.ifPresent("corona", s -> {
            s.skipRender(!queen);
            s.skipChildrenRender(!queen);
        });
        snapshots.ifPresent("brazaleteI", s -> {
            s.skipRender(!queen);
            s.skipChildrenRender(!queen);
        });
        snapshots.ifPresent("brazaleteD", s -> {
            s.skipRender(!queen);
            s.skipChildrenRender(!queen);
        });

        // Movimiento libre, expresivo y orgánico de la cabeza siguiendo la mirada
        if (!isSleeping && !isDowned && !isReincarnating && renderPassInfo.renderState() instanceof LivingEntityRenderState livingState) {
            float netHeadYaw = livingState.yRot;
            float headPitch = livingState.xRot;

            // Limitar a rangos anatómicos naturales para evitar torsiones forzadas
            netHeadYaw = Math.max(-75.0F, Math.min(75.0F, netHeadYaw));
            headPitch = Math.max(-50.0F, Math.min(50.0F, headPitch));

            float radYaw = netHeadYaw * ((float) Math.PI / 180.0F);
            float radPitch = headPitch * ((float) Math.PI / 180.0F);

            // Sutil inclinación lateral (roll) al rotar la cabeza (expresión de curiosidad natural)
            float tiltRoll = netHeadYaw * 0.04F * ((float) Math.PI / 180.0F);

            // 1. Hueso "craneo" (nodo principal de la cabeza creado en el modelo para rotación libre)
            snapshots.ifPresent("craneo", s -> {
                s.setRotX(s.getRotX() - radPitch);
                s.setRotY(s.getRotY() - radYaw);
                s.setRotZ(s.getRotZ() + tiltRoll);
            });

            // 2. Acompañamiento sutil del cuello para mayor flexibilidad y naturalidad
            snapshots.ifPresent("cuello", s -> {
                s.setRotX(s.getRotX() - radPitch * 0.25F);
                s.setRotY(s.getRotY() - radYaw * 0.25F);
            });

            // 3. Fallback de compatibilidad: Si el modelo no tuviese 'craneo', aplicar sobre 'Cabeza'
            if (!snapshots.get("craneo").isPresent()) {
                snapshots.ifPresent("Cabeza", s -> {
                    s.setRotX(s.getRotX() - radPitch);
                    s.setRotY(s.getRotY() - radYaw);
                    s.setRotZ(s.getRotZ() + tiltRoll);
                });
            }
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    @Override
    public void scaleModelForRender(RenderPassInfo renderPassInfo, float widthScale, float heightScale) {
        boolean isQueen = false;
        boolean isReincarnating = false;
        if (renderPassInfo.renderState() instanceof com.geckolib.renderer.base.GeoRenderState geoState) {
            isQueen = geoState.getOrDefaultGeckolibData(IS_QUEEN, false);
            isReincarnating = geoState.getOrDefaultGeckolibData(IS_REINCARNATING, false);
        }
        if (isReincarnating) {
            float jx = (float) ((Math.random() - 0.5F) * 0.08F);
            float jz = (float) ((Math.random() - 0.5F) * 0.08F);
            renderPassInfo.poseStack().translate(jx, 0.0F, jz);
        }
        float scale = isQueen ? 1.05F : 1.0F;
        super.scaleModelForRender(renderPassInfo, widthScale * scale, heightScale * scale);
    }
}
