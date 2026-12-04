package com.newcolleague.mod.client.boss;

import com.geckolib.model.DefaultedEntityGeoModel;
import com.newcolleague.mod.NewColleagueMod;
import com.newcolleague.mod.entity.boss.SpecialAttackSpikeEntity;
import net.minecraft.resources.Identifier;

public class SpecialAttackSpikeModel extends DefaultedEntityGeoModel<SpecialAttackSpikeEntity> {

    public SpecialAttackSpikeModel() {
        super(Identifier.fromNamespaceAndPath(NewColleagueMod.MODID, "special_attack_spike"));
    }
}
