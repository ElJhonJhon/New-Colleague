package com.newcolleague.mod.network;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadHandler;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public class ModPayloads {

    // Handlers para paquetes que se procesan en el cliente (inicializados como no-op para servidores dedicados)
    public static IPayloadHandler<OpenQueenDialoguePayload> openQueenDialogueHandler = (payload, context) -> {};
    public static IPayloadHandler<OpenTribalBuildingPayload> openTribalBuildingHandler = (payload, context) -> {};
    public static IPayloadHandler<SyncBookProgressionPayload> syncBookProgressionHandler = (payload, context) -> {};

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(
                FireballCastPayload.TYPE,
                FireballCastPayload.STREAM_CODEC,
                FireballCastPayload::handle
        );
        registrar.playToClient(
                OpenQueenDialoguePayload.TYPE,
                OpenQueenDialoguePayload.STREAM_CODEC,
                (payload, context) -> openQueenDialogueHandler.handle(payload, context)
        );
        registrar.playToServer(
                QueenDialogueActionPayload.TYPE,
                QueenDialogueActionPayload.STREAM_CODEC,
                QueenDialogueActionPayload::handle
        );
        registrar.playToServer(
                RenameKoboldPayload.TYPE,
                RenameKoboldPayload.STREAM_CODEC,
                RenameKoboldPayload::handle
        );
        registrar.playToServer(
                ChangeWeaponSpecialtyPayload.TYPE,
                ChangeWeaponSpecialtyPayload.STREAM_CODEC,
                ChangeWeaponSpecialtyPayload::handle
        );
        registrar.playToServer(
                StartScoutExpeditionPayload.TYPE,
                StartScoutExpeditionPayload.STREAM_CODEC,
                StartScoutExpeditionPayload::handle
        );
        registrar.playToClient(
                OpenTribalBuildingPayload.TYPE,
                OpenTribalBuildingPayload.STREAM_CODEC,
                (payload, context) -> openTribalBuildingHandler.handle(payload, context)
        );
        registrar.playToServer(
                TribalBuildingActionPayload.TYPE,
                TribalBuildingActionPayload.STREAM_CODEC,
                TribalBuildingActionPayload::handle
        );
        registrar.playToServer(
                SpikeAbilityPayload.TYPE,
                SpikeAbilityPayload.STREAM_CODEC,
                SpikeAbilityPayload::handle
        );
        registrar.playToClient(
                SyncBookProgressionPayload.TYPE,
                SyncBookProgressionPayload.STREAM_CODEC,
                (payload, context) -> syncBookProgressionHandler.handle(payload, context)
        );
    }
}
