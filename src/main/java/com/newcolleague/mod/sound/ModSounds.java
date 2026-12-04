package com.newcolleague.mod.sound;

import com.newcolleague.mod.NewColleagueMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registro central de eventos de sonido personalizados del mod.
 */
public class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(Registries.SOUND_EVENT, NewColleagueMod.MODID);

    public static final DeferredHolder<SoundEvent, SoundEvent> KOBOLD_IDLE =
            register("entity.kobold_girl.idle");

    public static final DeferredHolder<SoundEvent, SoundEvent> KOBOLD_ACCEPT =
            register("entity.kobold_girl.accept");

    public static final DeferredHolder<SoundEvent, SoundEvent> KOBOLD_DENY =
            register("entity.kobold_girl.deny");

    public static final DeferredHolder<SoundEvent, SoundEvent> KOBOLD_HURT =
            register("entity.kobold_girl.hurt");

    public static final DeferredHolder<SoundEvent, SoundEvent> KOBOLD_DEATH =
            register("entity.kobold_girl.death");

    public static final DeferredHolder<SoundEvent, SoundEvent> KOBOLD_TRADE =
            register("entity.kobold_girl.trade");

    public static final DeferredHolder<SoundEvent, SoundEvent> SPIKE_IDLE =
            register("entity.spike_beast.idle");

    public static final DeferredHolder<SoundEvent, SoundEvent> SPIKE_SLEEP =
            register("entity.spike_beast.sleep");

    public static final DeferredHolder<SoundEvent, SoundEvent> SPIKE_HURT =
            register("entity.spike_beast.hurt");

    public static final DeferredHolder<SoundEvent, SoundEvent> SPIKE_DEATH =
            register("entity.spike_beast.death");

    public static final DeferredHolder<SoundEvent, SoundEvent> SPIKE_INTIMIDATION =
            register("entity.spike_beast.intimidation");

    public static final DeferredHolder<SoundEvent, SoundEvent> SPIKE_FRENEZY =
            register("entity.spike_beast.frenzy");

    public static final DeferredHolder<SoundEvent, SoundEvent> SPIKE_ATTACK2 =
            register("entity.spike_beast.attack2");

    public static final DeferredHolder<SoundEvent, SoundEvent> SPIKE_ATTACK2_CRASH =
            register("entity.spike_beast.attack2_crash");

    public static final DeferredHolder<SoundEvent, SoundEvent> SPIKE_SPECIAL =
            register("entity.spike_beast.special");

    public static final DeferredHolder<SoundEvent, SoundEvent> SPIKE_NO =
            register("entity.spike_beast.no");

    private static DeferredHolder<SoundEvent, SoundEvent> register(String name) {
        Identifier id = Identifier.fromNamespaceAndPath(NewColleagueMod.MODID, name);
        return SOUND_EVENTS.register(name, () -> SoundEvent.createVariableRangeEvent(id));
    }
}
