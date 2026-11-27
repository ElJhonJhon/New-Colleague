package com.newcolleague.mod.entity.mining;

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
