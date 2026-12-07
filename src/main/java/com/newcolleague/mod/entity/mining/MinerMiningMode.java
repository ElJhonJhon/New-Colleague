package com.newcolleague.mod.entity.mining;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.Locale;

public enum MinerMiningMode {
    STRUCTURED("Mina Maestra Estructurada (Plan 3x3 + Ramas)", "Construye pozo seguro con escaleras, galería en cruz 3x3 y ramas 1x2."),
    SPECIALIZED("Mina Especializada en Recurso", "Desciende directamente a la capa óptima del recurso seleccionado."),
    SURGICAL_FOLLOWER("Escolta y Minería Quirúrgica", "Sigue al jugador, detecta vetas en cuevas y las mina de forma directa.");

    private final String displayName;
    private final String description;

    MinerMiningMode(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    public String getDisplayNameKey() {
        return "mining_mode.newcolleaguemod." + this.name().toLowerCase(Locale.ROOT) + ".name";
    }

    public String getDescriptionKey() {
        return "mining_mode.newcolleaguemod." + this.name().toLowerCase(Locale.ROOT) + ".desc";
    }

    public MutableComponent getDisplayNameComponent() {
        return Component.translatable(this.getDisplayNameKey());
    }

    public MutableComponent getDescriptionComponent() {
        return Component.translatable(this.getDescriptionKey());
    }

    public String getDisplayName() {
        return this.displayName;
    }

    public String getDescription() {
        return this.description;
    }

    public MinerMiningMode next() {
        MinerMiningMode[] values = values();
        return values[(this.ordinal() + 1) % values.length];
    }
}
