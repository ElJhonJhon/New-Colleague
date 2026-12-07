package com.newcolleague.mod.entity.mining;

import net.minecraft.network.chat.Component;

public enum MinerMiningMode {
    STRUCTURED("newcolleaguemod.miner_mode.structured.name", "newcolleaguemod.miner_mode.structured.desc"),
    SPECIALIZED("newcolleaguemod.miner_mode.specialized.name", "newcolleaguemod.miner_mode.specialized.desc"),
    SURGICAL_FOLLOWER("newcolleaguemod.miner_mode.surgical.name", "newcolleaguemod.miner_mode.surgical.desc");

    private final String nameKey;
    private final String descKey;

    MinerMiningMode(String nameKey, String descKey) {
        this.nameKey = nameKey;
        this.descKey = descKey;
    }

    public Component getDisplayNameComponent() {
        return Component.translatable(this.nameKey);
    }

    public Component getDescriptionComponent() {
        return Component.translatable(this.descKey);
    }

    public String getDisplayName() {
        return Component.translatable(this.nameKey).getString();
    }

    public String getDescription() {
        return Component.translatable(this.descKey).getString();
    }

    public MinerMiningMode next() {
        MinerMiningMode[] values = values();
        return values[(this.ordinal() + 1) % values.length];
    }
}
