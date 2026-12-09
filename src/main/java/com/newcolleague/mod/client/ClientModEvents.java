package com.newcolleague.mod.client;

import com.geckolib.animatable.client.GeoRenderProvider;
import com.geckolib.renderer.GeoItemRenderer;
import com.newcolleague.mod.NewColleagueMod;
import com.newcolleague.mod.client.book.LoreBookScreen;
import com.newcolleague.mod.entity.ModEntities;
import com.newcolleague.mod.item.BaculoItem;
import com.newcolleague.mod.item.GuideBookItem;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.jspecify.annotations.Nullable;

@EventBusSubscriber(modid = NewColleagueMod.MODID, value = Dist.CLIENT)
public class ClientModEvents {

    static {
        ClientPayloadHandlers.registerClientHandlers();
        GuideBookItem.clientOpenBookAction = () -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null) {
                mc.setScreenAndShow(new LoreBookScreen());
            }
        };
        BaculoItem.clientSpeedSupplier = BaculoClientHandler::getStaffAnimationSpeed;
        BaculoItem.geoRendererRegistration = consumer -> consumer.accept(new GeoRenderProvider() {
            private BaculoRenderer renderer;

            @Override
            public @Nullable GeoItemRenderer<?> getGeoItemRenderer() {
                if (this.renderer == null) {
                    this.renderer = new BaculoRenderer();
                }
                return this.renderer;
            }
        });
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        ClientPayloadHandlers.registerClientHandlers();
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.KOBOLD_GIRL.get(), KoboldGirlRenderer::new);
        event.registerEntityRenderer(ModEntities.SPIKE_BEAST.get(), com.newcolleague.mod.client.boss.SpikeBeastRenderer::new);
        event.registerEntityRenderer(ModEntities.SPECIAL_ATTACK_SPIKE.get(), com.newcolleague.mod.client.boss.SpecialAttackSpikeRenderer::new);
    }

    @SubscribeEvent
    public static void registerScreens(net.neoforged.neoforge.client.event.RegisterMenuScreensEvent event) {
        event.register(com.newcolleague.mod.menu.ModMenus.KOBOLD_GIRL_MENU.get(), KoboldGirlScreen::new);
    }
}
