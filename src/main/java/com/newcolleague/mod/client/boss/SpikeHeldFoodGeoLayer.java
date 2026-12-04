package com.newcolleague.mod.client.boss;

import com.geckolib.cache.model.BakedGeoModel;
import com.geckolib.cache.model.GeoBone;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.GeoRenderer;
import com.geckolib.renderer.base.PerBoneRender;
import com.geckolib.renderer.base.RenderPassInfo;
import com.geckolib.renderer.layer.GeoRenderLayer;
import com.geckolib.util.RenderUtil;
import com.google.common.reflect.TypeToken;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.newcolleague.mod.entity.boss.SpikeBeastEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;

/**
 * Capa de renderizado GeckoLib que muestra la comida recolectada en las manos de Spike:
 * - Ranura 0 y 1 en el hueso "dedosderechos" (mano derecha, apilados uno sobre otro)
 * - Ranura 2 y 3 en el hueso "deosizquierdos" (mano izquierda, apilados uno sobre otro)
 */
public class SpikeHeldFoodGeoLayer<R extends GeoRenderState> extends GeoRenderLayer<SpikeBeastEntity, Void, R> {

    @SuppressWarnings("serial")
    public static final DataTicket<List<ItemStackRenderState>> HELD_FOOD_TICKET =
            DataTicket.create("spike_held_food", new TypeToken<List<ItemStackRenderState>>() {});

    private final ItemModelResolver itemModelResolver;

    public SpikeHeldFoodGeoLayer(EntityRendererProvider.Context context, GeoRenderer<SpikeBeastEntity, Void, R> renderer) {
        super(renderer);
        this.itemModelResolver = context.getItemModelResolver();
    }

    @Override
    public void addRenderData(SpikeBeastEntity animatable, @Nullable Void relatedObject, R renderState, float partialTick) {
        List<ItemStackRenderState> foodStates = new ArrayList<>(4);
        for (int i = 0; i < 4; i++) {
            ItemStack stack = animatable.getHeldFood(i);
            if (!stack.isEmpty()) {
                ItemStackRenderState itemState = RenderUtil.createRenderStateForItem(
                        stack, this.itemModelResolver, ItemDisplayContext.NONE, animatable
                );
                foodStates.add(itemState);
            } else {
                foodStates.add(new ItemStackRenderState());
            }
        }
        renderState.addGeckolibData(HELD_FOOD_TICKET, foodStates);
    }

    @Override
    public void addPerBoneRender(RenderPassInfo<R> renderPassInfo, BiConsumer<GeoBone, PerBoneRender<R>> consumer) {
        if (!renderPassInfo.willRender()) return;

        List<ItemStackRenderState> foodStates = renderPassInfo.renderState().getOrDefaultGeckolibData(HELD_FOOD_TICKET, List.of());
        if (foodStates == null || foodStates.isEmpty()) return;

        BakedGeoModel model = renderPassInfo.model();

        // 1. Mano derecha: Hueso "dedosderechos" (Ranura 0 base, Ranura 1 apilada encima)
        model.getBone("dedosderechos").ifPresent(rightBone -> {
            consumer.accept(rightBone, (info, bone, renderTasks) -> {
                PoseStack poseStack = info.poseStack();
                int light = info.packedLight();
                int outline = info.renderState() instanceof LivingEntityRenderState les ? les.outlineColor : 0;

                // Ranura 0: Primer ítem en mano derecha (base)
                if (foodStates.size() > 0 && !foodStates.get(0).isEmpty()) {
                    renderItemInHand(poseStack, foodStates.get(0), renderTasks, light, outline, false, 0);
                }

                // Ranura 1: Segundo ítem en mano derecha (apilado sobre el primero)
                if (foodStates.size() > 1 && !foodStates.get(1).isEmpty()) {
                    renderItemInHand(poseStack, foodStates.get(1), renderTasks, light, outline, false, 1);
                }
            });
        });

        // 2. Mano izquierda: Hueso "deosizquierdos" (Ranura 2 base, Ranura 3 apilada encima)
        Optional<GeoBone> leftBoneOpt = model.getBone("deosizquierdos");
        if (leftBoneOpt.isEmpty()) {
            leftBoneOpt = model.getBone("dedosizquierdos");
        }
        leftBoneOpt.ifPresent(leftBone -> {
            consumer.accept(leftBone, (info, bone, renderTasks) -> {
                PoseStack poseStack = info.poseStack();
                int light = info.packedLight();
                int outline = info.renderState() instanceof LivingEntityRenderState les ? les.outlineColor : 0;

                // Ranura 2: Primer ítem en mano izquierda (base)
                if (foodStates.size() > 2 && !foodStates.get(2).isEmpty()) {
                    renderItemInHand(poseStack, foodStates.get(2), renderTasks, light, outline, true, 0);
                }

                // Ranura 3: Segundo ítem en mano izquierda (apilado sobre el primero)
                if (foodStates.size() > 3 && !foodStates.get(3).isEmpty()) {
                    renderItemInHand(poseStack, foodStates.get(3), renderTasks, light, outline, true, 1);
                }
            });
        });
    }

    /**
     * Renderiza un ítem de comida perfectamente alineado en la palma/dedos de Spike:
     * - Aplica los ángulos de inclinación del hueso de los dedos (~52.4° en Z).
     * - Lo acuesta plano sobre la palma (inclinación en X y ligera rotación en Y).
     * - Si es un ítem apilado (stackIndex > 0), lo desplaza a lo largo de la normal de la cara plana (+Z local)
     *   para que descanse de forma natural uno sobre otro sin flotar lejos en el aire.
     */
    private void renderItemInHand(
            PoseStack poseStack,
            ItemStackRenderState itemState,
            SubmitNodeCollector renderTasks,
            int light,
            int outline,
            boolean isLeftHand,
            int stackIndex
    ) {
        if (itemState.isEmpty()) return;

        poseStack.pushPose();

        // 1. Desplazamiento fino hacia el centro de la palma/dedos desde el pivote del hueso
        float palmX = isLeftHand ? 0.04F : -0.04F;
        float palmY = -0.015F;
        float palmZ = -0.035F;
        poseStack.translate(palmX, palmY, palmZ);

        // 2. Rotación para alinear el ítem con la orientación de la mano:
        // Inclinación lateral de los dedos en Z (~52.4 grados)
        float rotZ = isLeftHand ? -52.4F : 52.4F;
        poseStack.mulPose(Axis.ZP.rotationDegrees(rotZ));

        // Acostar el ítem plano sobre la palma (rotación en X de -85 grados)
        poseStack.mulPose(Axis.XN.rotationDegrees(85.0F));

        // Rotación ligera en Y para alinear el largo del ítem con los dedos
        float rotY = isLeftHand ? -15.0F : 15.0F;
        poseStack.mulPose(Axis.YP.rotationDegrees(rotY));

        // 3. Escala del ítem (tamaño proporcionado a la escala 2.8x de Spike)
        poseStack.scale(0.40F, 0.40F, 0.40F);

        // 4. Apilado: Si es el segundo ítem, se desplaza a lo largo del eje normal (+Z local)
        // para apoyarse directamente sobre la cara superior del primer ítem
        if (stackIndex > 0) {
            poseStack.translate(0.0F, 0.0F, 0.18F);
            // Pequeño giro estético para evitar superposición idéntica (z-fighting) y dar aspecto orgánico
            poseStack.mulPose(Axis.ZP.rotationDegrees(isLeftHand ? -12.0F : 12.0F));
        }

        itemState.submit(poseStack, renderTasks, light, OverlayTexture.NO_OVERLAY, outline);
        poseStack.popPose();
    }
}
