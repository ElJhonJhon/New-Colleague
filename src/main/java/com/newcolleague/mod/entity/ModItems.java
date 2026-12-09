package com.newcolleague.mod.entity;

import com.newcolleague.mod.NewColleagueMod;
import com.newcolleague.mod.item.BaculoItem;
import com.newcolleague.mod.item.GuideBookItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NewColleagueMod.MODID);

    public static final DeferredItem<SpawnEggItem> KOBOLD_GIRL_SPAWN_EGG =
            ITEMS.registerItem("kobold_girl_spawn_egg",
                    properties -> new SpawnEggItem(properties.spawnEgg(ModEntities.KOBOLD_GIRL.get())));

    public static final DeferredItem<SpawnEggItem> SPIKE_BEAST_SPAWN_EGG =
            ITEMS.registerItem("spike_beast_spawn_egg",
                    properties -> new SpawnEggItem(properties.spawnEgg(ModEntities.SPIKE_BEAST.get())));

    public static final DeferredItem<BaculoItem> BACULO =
            ITEMS.registerItem("baculo", BaculoItem::new, properties -> properties
                    .durability(250)
                    .enchantable(15));

    public static final DeferredItem<GuideBookItem> LAS_OTRAS_RAZAS_LIBRO =
            ITEMS.registerItem("las_otras_razas_libro", GuideBookItem::new, properties -> properties
                    .stacksTo(1));
}
