package com.newcolleague.mod.village;

import org.jspecify.annotations.Nullable;

public enum VillageTier {
    NOMADIC_SETTLEMENT(1, "Asentamiento Nómada", "🏕", 0),
    PROSPEROUS_VILLAGE(2, "Aldea Próspera", "🌾", 100),
    ELITE_CITY(3, "Ciudad de Élite", "⚔", 200),
    NEW_EMPIRE(4, "Nuevo Imperio", "👑", 300);

    // Aliases para compatibilidad con código existente
    public static final VillageTier NOMAD = NOMADIC_SETTLEMENT;
    public static final VillageTier ESTABLISHED = PROSPEROUS_VILLAGE;
    public static final VillageTier DIAMOND_FORTRESS = NEW_EMPIRE;

    private final int level;
    private final String displayName;
    private final String icon;
    private final int requiredProsperity;

    VillageTier(int level, String displayName, String icon, int requiredProsperity) {
        this.level = level;
        this.displayName = displayName;
        this.icon = icon;
        this.requiredProsperity = requiredProsperity;
    }

    public int getLevel() {
        return this.level;
    }

    public String getDisplayName() {
        return this.displayName;
    }

    public String getIcon() {
        return this.icon;
    }

    public int getRequiredProsperity() {
        return this.requiredProsperity;
    }

    public @Nullable VillageTier getNextTier() {
        return switch (this) {
            case NOMADIC_SETTLEMENT -> PROSPEROUS_VILLAGE;
            case PROSPEROUS_VILLAGE -> ELITE_CITY;
            case ELITE_CITY -> NEW_EMPIRE;
            case NEW_EMPIRE -> null;
        };
    }

    public static VillageTier fromLevel(int lvl) {
        for (VillageTier t : values()) {
            if (t.level == lvl) return t;
        }
        return NOMADIC_SETTLEMENT;
    }
}
