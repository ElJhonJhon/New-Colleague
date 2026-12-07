package com.newcolleague.mod.village;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jspecify.annotations.Nullable;

public enum VillageTier {
    NOMADIC_SETTLEMENT(1, "village_tier.newcolleaguemod.nomadic_settlement", "Asentamiento Nómada", "🏕", 0),
    PROSPEROUS_VILLAGE(2, "village_tier.newcolleaguemod.prosperous_village", "Aldea Próspera", "🌾", 100),
    ELITE_CITY(3, "village_tier.newcolleaguemod.elite_city", "Ciudad de Élite", "⚔", 200),
    NEW_EMPIRE(4, "village_tier.newcolleaguemod.new_empire", "Nuevo Imperio", "👑", 300);

    // Aliases para compatibilidad con código existente
    public static final VillageTier NOMAD = NOMADIC_SETTLEMENT;
    public static final VillageTier ESTABLISHED = PROSPEROUS_VILLAGE;
    public static final VillageTier DIAMOND_FORTRESS = NEW_EMPIRE;

    private final int level;
    private final String translationKey;
    private final String displayName;
    private final String icon;
    private final int requiredProsperity;

    VillageTier(int level, String translationKey, String displayName, String icon, int requiredProsperity) {
        this.level = level;
        this.translationKey = translationKey;
        this.displayName = displayName;
        this.icon = icon;
        this.requiredProsperity = requiredProsperity;
    }

    public int getLevel() {
        return this.level;
    }

    public String getTranslationKey() {
        return this.translationKey;
    }

    public MutableComponent getDisplayNameComponent() {
        return Component.translatable(this.translationKey);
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
