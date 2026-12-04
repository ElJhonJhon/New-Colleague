package com.newcolleague.mod.client.boss;

import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import com.newcolleague.mod.entity.boss.SpikeBeastEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class SpikeBeastRenderer extends GeoEntityRenderer<SpikeBeastEntity, LivingEntityRenderState> {

    @SuppressWarnings({"rawtypes", "unchecked"})
    public SpikeBeastRenderer(EntityRendererProvider.Context renderManager) {
        super(renderManager, new SpikeBeastModel());
        this.shadowRadius = 1.4F;
        // Escalar el modelo para que tenga un tamaño imponente similar al Wither Boss (~3.5 bloques de altura)
        this.withScale(2.8F);
        // Capa de renderizado para mostrar la comida en las manos de Spike (apiladas en dedosderechos y deosizquierdos)
        this.withRenderLayer(new SpikeHeldFoodGeoLayer(renderManager, this));
    }

    @Override
    protected float getDeathMaxRotation(GeoRenderState renderState) {
        // Al morir o caer derrotado reproduce su animación personalizada sin volcarse 90 grados
        return 0.0F;
    }

    @SuppressWarnings("rawtypes")
    @Override
    public void adjustModelBonesForRender(RenderPassInfo renderPassInfo, BoneSnapshots snapshots) {
        super.adjustModelBonesForRender(renderPassInfo, snapshots);

        // Movimiento orgánico del hueso Cabeza siguiendo la mirada (yaw y pitch)
        if (renderPassInfo.renderState() instanceof LivingEntityRenderState livingState) {
            float netHeadYaw = livingState.yRot;
            float headPitch = livingState.xRot;

            snapshots.ifPresent("Cabeza", s -> {
                // Invertir pitch (- headPitch) para que al mirar hacia abajo (jugador a sus pies) incline la cabeza hacia abajo,
                // y al mirar hacia arriba (jugador en terreno elevado) incline la cabeza hacia arriba
                s.setRotX(s.getRotX() - headPitch * ((float) Math.PI / 180.0F));
                s.setRotY(s.getRotY() + netHeadYaw * ((float) Math.PI / 180.0F));
            });
        }
    }
}


