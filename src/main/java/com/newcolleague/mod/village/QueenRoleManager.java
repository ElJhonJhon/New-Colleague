package com.newcolleague.mod.village;

import com.newcolleague.mod.entity.AbstractTribalEntity;
import com.newcolleague.mod.entity.AbstractTribalEntity.KoboldProfession;
import com.newcolleague.mod.sound.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.List;

/**
 * El Cerebro de la Reina: Administrador de asignación periódica de roles para tribus salvajes.
 * En tribus conquistadas por el jugador (isOwned()), la Reina NUNCA altera ni reasigna
 * las profesiones que el jugador ha configurado manualmente en su pueblo.
 * Tampoco demota nunca súbditas que ya tengan una profesión establecida.
 */
public class QueenRoleManager {

    public static void evaluateAndAssignRoles(AbstractTribalEntity queen, List<AbstractTribalEntity> tribeMembers, VillageStorage storage) {
        if (!queen.isAnyQueen() || !(queen.level() instanceof ServerLevel sl) || queen.isOwned()) return;

        int foodCount = storage.getTotalFood();
        boolean hasActiveProject = storage.hasActiveProject();
        boolean isNightOrThreatened = queen.isNightTime() || queen.hasNearbyHostiles(sl, 32.0D);

        int builderCount = 0;
        int carpenterCount = 0;
        int farmerCount = 0;
        int hunterCount = 0;
        int defenderCount = 0;
        int minerCount = 0;
        List<AbstractTribalEntity> civilians = new ArrayList<>();

        for (AbstractTribalEntity member : tribeMembers) {
            if (member == queen) continue;
            switch (member.getProfession()) {
                case BUILDER -> builderCount++;
                case CARPENTER -> carpenterCount++;
                case FARMER -> farmerCount++;
                case HUNTER -> hunterCount++;
                case GUARD, VIGILANT -> defenderCount++;
                case MINER -> minerCount++;
                case NONE -> civilians.add(member);
                default -> {}
            }
        }

        // Si no hay civiles disponibles sin profesión, ninguna súbdita especializada es forzada a cambiar
        if (civilians.isEmpty()) return;

        // Prioridad 1: Defensa Perimetral Salvaje
        // Al caer la noche o detectar hostiles cercanos, recluta civiles sin profesión como guardias o vigilantes
        if (isNightOrThreatened && defenderCount < 2) {
            AbstractTribalEntity recruit = civilians.remove(0);
            KoboldProfession newRole = (defenderCount == 0) ? KoboldProfession.GUARD : KoboldProfession.VIGILANT;
            recruit.setProfession(newRole);
            recruit.equipForCombat(true);
            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, recruit.getX(), recruit.getY() + 1.2D, recruit.getZ(), 8, 0.2D, 0.2D, 0.2D, 0.05D);
            recruit.playSound(SoundEvents.ARMOR_EQUIP_GENERIC.value(), 1.0F, 1.0F);
            queen.playSound(ModSounds.KOBOLD_ACCEPT.get(), 1.0F, 1.0F);
            return;
        }

        // Prioridad 2: Emergencia de Alimento Salvaje
        // Si la comida total en los cofres es < 12, convierte civiles en FARMER o HUNTER
        if (foodCount < 12 && (farmerCount + hunterCount) < 3 && !civilians.isEmpty()) {
            AbstractTribalEntity recruit = civilians.remove(0);
            KoboldProfession newProf = (farmerCount <= hunterCount) ? KoboldProfession.FARMER : KoboldProfession.HUNTER;
            recruit.setProfession(newProf);
            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, recruit.getX(), recruit.getY() + 1.2D, recruit.getZ(), 8, 0.2D, 0.2D, 0.2D, 0.05D);
            recruit.playSound(SoundEvents.VILLAGER_WORK_FARMER, 1.0F, 1.0F);
            queen.playSound(ModSounds.KOBOLD_ACCEPT.get(), 1.0F, 1.0F);
            return;
        }

        int targetBuilders = queen.getDesignatedBuilderCount();

        // Prioridad 3: Infraestructura y Obras
        // Si hay una obra activa y faltan constructoras, recluta civiles
        if (hasActiveProject && builderCount < targetBuilders && !civilians.isEmpty()) {
            AbstractTribalEntity recruit = civilians.remove(0);
            recruit.setProfession(KoboldProfession.BUILDER);
            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, recruit.getX(), recruit.getY() + 1.2D, recruit.getZ(), 8, 0.2D, 0.2D, 0.2D, 0.05D);
            recruit.playSound(SoundEvents.STONE_PLACE, 1.0F, 1.0F);
            queen.playSound(ModSounds.KOBOLD_ACCEPT.get(), 1.0F, 1.0F);
            return;
        }

        // Prioridad 4: Apoyo Minero
        // Si hay proyectos de construcción y falta extracción de piedra o minerales
        if (hasActiveProject && minerCount < 1 && !civilians.isEmpty()) {
            AbstractTribalEntity recruit = civilians.remove(0);
            recruit.setProfession(KoboldProfession.MINER);
            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, recruit.getX(), recruit.getY() + 1.2D, recruit.getZ(), 8, 0.2D, 0.2D, 0.2D, 0.05D);
            recruit.playSound(SoundEvents.STONE_BREAK, 1.0F, 1.0F);
            queen.playSound(ModSounds.KOBOLD_ACCEPT.get(), 1.0F, 1.0F);
            return;
        }

        // Prioridad 5: Apoyo de Carpintería y Silvicultura
        // Si hay proyectos de construcción y falta extracción/plantación de madera
        if (hasActiveProject && carpenterCount < 1 && !civilians.isEmpty()) {
            AbstractTribalEntity recruit = civilians.remove(0);
            recruit.setProfession(KoboldProfession.CARPENTER);
            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, recruit.getX(), recruit.getY() + 1.2D, recruit.getZ(), 8, 0.2D, 0.2D, 0.2D, 0.05D);
            recruit.playSound(SoundEvents.WOOD_BREAK, 1.0F, 1.0F);
            queen.playSound(ModSounds.KOBOLD_ACCEPT.get(), 1.0F, 1.0F);
            return;
        }
    }

    public static void evaluateAndAssignRoles(AbstractTribalEntity queen, List<AbstractTribalEntity> tribeMembers) {
        evaluateAndAssignRoles(queen, tribeMembers, new VillageStorage(queen, 32));
    }
}
