package com.newcolleague.mod.client;

import com.newcolleague.mod.client.book.ClientBookProgression;
import com.newcolleague.mod.network.ModPayloads;
import com.newcolleague.mod.network.OpenQueenDialoguePayload;
import com.newcolleague.mod.network.OpenTribalBuildingPayload;
import com.newcolleague.mod.network.SyncBookProgressionPayload;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public class ClientPayloadHandlers {

    public static void registerClientHandlers() {
        ModPayloads.openQueenDialogueHandler = ClientPayloadHandlers::onOpenQueenDialogue;
        ModPayloads.openTribalBuildingHandler = ClientPayloadHandlers::onOpenTribalBuilding;
        ModPayloads.syncBookProgressionHandler = ClientPayloadHandlers::onSyncBookProgression;
    }

    public static void onSyncBookProgression(SyncBookProgressionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientBookProgression.setUnlockedIds(payload.unlockedIds()));
    }

    public static void onOpenQueenDialogue(OpenQueenDialoguePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> handleOpenDialogue(payload));
    }

    public static void onOpenTribalBuilding(OpenTribalBuildingPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> handleOpenTribalBuilding(payload));
    }

    public static void handleOpenDialogue(OpenQueenDialoguePayload payload) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            mc.setScreenAndShow(new QueenDialogueScreen(
                    payload.queenEntityId(),
                    payload.queenTitle(),
                    payload.tribeName(),
                    payload.pacifistRouteChosen(),
                    payload.isRuler(),
                    payload.playerOwnsAnotherTribe(),
                    payload.isDownedJudgment(),
                    payload.presentProfessions()
            ));
        }
    }

    public static void handleOpenTribalBuilding(OpenTribalBuildingPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            mc.setScreenAndShow(new TribalBuildingScreen(payload));
        }
    }
}
