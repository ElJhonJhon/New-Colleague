package com.newcolleague.mod.client.boss;

import com.geckolib.renderer.GeoEntityRenderer;
import com.newcolleague.mod.entity.boss.SpecialAttackSpikeEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;

public class SpecialAttackSpikeRenderer extends GeoEntityRenderer<SpecialAttackSpikeEntity, EntityRenderState> {

    public SpecialAttackSpikeRenderer(EntityRendererProvider.Context renderManager) {
        super(renderManager, new SpecialAttackSpikeModel());
        this.shadowRadius = 0.4F;
        this.withScale(1.8F);
    }
}
