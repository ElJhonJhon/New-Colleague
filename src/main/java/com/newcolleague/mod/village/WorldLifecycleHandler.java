package com.newcolleague.mod.village;

import com.newcolleague.mod.NewColleagueMod;
import com.newcolleague.mod.entity.AbstractTribalEntity;
import com.newcolleague.mod.entity.KoboldGirlEntity;
import com.newcolleague.mod.entity.QueenSoulTracker;
import com.newcolleague.mod.entity.ai.KoboldMiningSquadGoal;
import com.newcolleague.mod.entity.scout.ScoutExpeditionTracker;
import com.newcolleague.mod.item.BaculoEventHandler;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Gestor del ciclo de vida del mundo y del servidor.
 * Garantiza la persistencia de datos (save) y previene fugas de memoria y contaminación
 * de estado entre mundos (cross-world data contamination) en modo Singleplayer y Dedicated Server.
 */
@EventBusSubscriber(modid = NewColleagueMod.MODID)
public class WorldLifecycleHandler {

    @SubscribeEvent
    public static void onLevelLoad(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel sl && sl.dimension() == Level.OVERWORLD) {
            KoboldVillageDataTracker.get().ensureLoaded(sl);
            SpikeCaveDataTracker.get().ensureLoaded(sl);
            ScoutExpeditionTracker.get().ensureLoaded(sl);
            NewColleagueMod.LOGGER.info("Datos de mundo NewColleague cargados correctamente (Overworld Load).");
        }
    }

    @SubscribeEvent
    public static void onLevelSave(LevelEvent.Save event) {
        if (event.getLevel() instanceof ServerLevel sl && sl.dimension() == Level.OVERWORLD) {
            saveAllData(sl);
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel sl && sl.dimension() == Level.OVERWORLD) {
            saveAllData(sl);
            resetAllServerData();
            NewColleagueMod.LOGGER.info("Datos de mundo NewColleague guardados y memoria estática liberada (Overworld Unload).");
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        resetAllServerData();
        NewColleagueMod.LOGGER.info("Memoria estática global de NewColleague limpiada (Server Stopped).");
    }

    public static void saveAllData(ServerLevel sl) {
        try {
            KoboldVillageDataTracker.get().save(sl);
            SpikeCaveDataTracker.get().save(sl);
            ScoutExpeditionTracker.get().save(sl);
        } catch (Exception e) {
            NewColleagueMod.LOGGER.error("Error al persistir datos de mundo de NewColleague", e);
        }
    }

    public static void resetAllServerData() {
        KoboldVillageDataTracker.get().reset();
        SpikeCaveDataTracker.get().reset();
        ScoutExpeditionTracker.get().reset();
        AbstractTribalEntity.resetGlobalData();
        KoboldGirlEntity.resetDialogData();
        QueenSoulTracker.reset();
        KoboldMiningSquadGoal.resetMiningTargets();
        BaculoEventHandler.resetSpellData();
        com.newcolleague.mod.book.BookProgressionEvents.resetServerCache();
    }
}
