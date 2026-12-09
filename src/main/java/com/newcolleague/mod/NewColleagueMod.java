package com.newcolleague.mod;

import com.newcolleague.mod.entity.KoboldGirlEntity;
import com.newcolleague.mod.entity.ModCreativeTabs;
import com.newcolleague.mod.entity.ModEntities;
import com.newcolleague.mod.entity.ModItems;
import com.newcolleague.mod.sound.ModSounds;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(NewColleagueMod.MODID)
public class NewColleagueMod {
    public static final String MODID = "newcolleaguemod";
    public static final Logger LOGGER = LoggerFactory.getLogger(MODID);

    public NewColleagueMod(IEventBus modEventBus) {
        LOGGER.info("Initializing {}", MODID);

        // Registros en el bus de eventos del mod
        ModEntities.ENTITIES.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModSounds.SOUND_EVENTS.register(modEventBus);
        ModCreativeTabs.CREATIVE_MODE_TABS.register(modEventBus);
        com.newcolleague.mod.menu.ModMenus.MENUS.register(modEventBus);
        com.newcolleague.mod.book.ModAttachments.ATTACHMENT_TYPES.register(modEventBus);

        // Registro de paquetes de red
        modEventBus.addListener(com.newcolleague.mod.network.ModPayloads::register);

        // Atributos de la entidad
        modEventBus.addListener(this::registerAttributes);
        modEventBus.addListener(this::modifyAttributes);
    }

    private void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(ModEntities.KOBOLD_GIRL.get(), KoboldGirlEntity.createAttributes().build());
        event.put(ModEntities.SPIKE_BEAST.get(), com.newcolleague.mod.entity.boss.SpikeBeastEntity.createAttributes().build());
    }

    private void modifyAttributes(EntityAttributeModificationEvent event) {
        for (EntityType<? extends LivingEntity> type : event.getTypes()) {
            if (!event.has(type, Attributes.ATTACK_DAMAGE)) {
                event.add(type, Attributes.ATTACK_DAMAGE, 0.0D);
            }
        }
    }

    /**
     * Equivalente compatible con 26.2 de {@code BlockState#blocksMotion()}, eliminado en 26.3.
     */
    public static boolean blocksMotion(BlockState state) {
        return !state.is(Blocks.COBWEB) && !state.is(Blocks.BAMBOO_SAPLING) && state.isSolid();
    }
}
