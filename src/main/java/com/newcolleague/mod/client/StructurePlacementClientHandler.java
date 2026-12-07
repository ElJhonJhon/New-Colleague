package com.newcolleague.mod.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.newcolleague.mod.NewColleagueMod;
import com.newcolleague.mod.network.OpenTribalBuildingPayload;
import com.newcolleague.mod.network.TribalBuildingActionPayload;
import com.newcolleague.mod.village.VillageProject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Gestor de previsualización holográfica en el mundo real (estilo Litematica / MineColonies)
 * para la colocación de estructuras tribales.
 * Permite rotar en 360° con la tecla R o la rueda del ratón, valida el terreno en tiempo real
 * con código de color (verde esmeralda / rojo carmesí) y proyecta los voxels, la huella perimetral
 * y la flecha cardinal de orientación sobre el terreno.
 */
@EventBusSubscriber(modid = NewColleagueMod.MODID, value = Dist.CLIENT)
public class StructurePlacementClientHandler {

    private static boolean active = false;
    private static boolean isRelocating = false;
    private static int queenId;
    private static int typeOrdinal;
    private static int builderCount;
    private static int variantOrdinal = 0;
    private static String structureName = "";
    private static int baseWidth = 5;
    private static int baseHeight = 5;
    private static int baseLength = 5;
    private static int rotationIndex = 0; // 0 = Norte (0°), 1 = Este (90°), 2 = Sur (180°), 3 = Oeste (270°)
    private static int yOffset = 0; // Offset vertical: -1 = al ras del suelo (cimientos hundidos), 0 = sobre el suelo
    private static List<OpenTribalBuildingPayload.PreviewBlock> previewBlocks = new ArrayList<>();

    public static final double MAX_PLACEMENT_REACH = 48.0D;
    private static long lastAttemptTick = 0;

    private static BlockPos lastTargetPos = null;
    private static boolean lastValid = false;
    private static String validityReason = "Terreno no analizado";

    public static void startPlacement(int qId, int tOrd, int bCount, String name, int w, int h, int l, int initialRotation, List<OpenTribalBuildingPayload.PreviewBlock> blocks, int vOrd, boolean relocate) {
        queenId = qId;
        typeOrdinal = tOrd;
        builderCount = bCount;
        variantOrdinal = vOrd;
        structureName = name;
        baseWidth = Math.max(1, w);
        baseHeight = Math.max(1, h);
        baseLength = Math.max(1, l);
        rotationIndex = Math.max(0, initialRotation % 4);
        // Estructuras con base de caminos/suelo (como Campamento Central) inician por defecto al ras del suelo (-1)
        yOffset = (tOrd == 0) ? -1 : 0;
        previewBlocks = (blocks != null) ? new ArrayList<>(blocks) : new ArrayList<>();
        isRelocating = relocate;
        active = true;

        Minecraft mc = Minecraft.getInstance();
        if (mc.getSoundManager() != null) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BEACON_ACTIVATE, 1.8F));
        }
        if (mc.gui != null && mc.gui.hud != null) {
            Component modePrefix = Component.translatable(isRelocating
                    ? "hud.newcolleaguemod.placement.mode.relocate"
                    : "hud.newcolleaguemod.placement.mode.place");
            Component actionPrompt = Component.translatable(isRelocating
                    ? "hud.newcolleaguemod.placement.action.relocate"
                    : "hud.newcolleaguemod.placement.action.build");
            mc.gui.hud.setOverlayMessage(
                    Component.translatable("hud.newcolleaguemod.placement.start_hint",
                            modePrefix, getLocalizedStructureNameComponent(), actionPrompt),
                    false
            );
        }
    }

    private static Component getLocalizedStructureNameComponent() {
        com.newcolleague.mod.village.NbtStructureLoader.StructureType[] types =
                com.newcolleague.mod.village.NbtStructureLoader.StructureType.values();
        if (typeOrdinal >= 0 && typeOrdinal < types.length) {
            Component structComp = types[typeOrdinal].getDisplayNameComponent();
            Component varComp = com.newcolleague.mod.entity.KoboldTribeVariant.byId(variantOrdinal).getDisplayNameComponent();
            return Component.translatable("screen.newcolleaguemod.structure_with_variant", structComp, varComp);
        }
        return Component.literal(structureName);
    }

    public static void startPlacement(int qId, int tOrd, int bCount, String name, int w, int h, int l, int initialRotation, List<OpenTribalBuildingPayload.PreviewBlock> blocks, int vOrd) {
        startPlacement(qId, tOrd, bCount, name, w, h, l, initialRotation, blocks, vOrd, false);
    }

    public static void startPlacement(int qId, int tOrd, int bCount, String name, int w, int h, int l, int initialRotation, List<OpenTribalBuildingPayload.PreviewBlock> blocks) {
        startPlacement(qId, tOrd, bCount, name, w, h, l, initialRotation, blocks, 0);
    }

    public static boolean isPlacing() {
        return active;
    }

    public static void reset() {
        active = false;
        isRelocating = false;
        previewBlocks.clear();
        lastTargetPos = null;
        lastValid = false;
        validityReason = Component.translatable("hud.newcolleaguemod.placement.reason.unanalyzed").getString();
        yOffset = 0;
    }

    public static void cancelPlacement() {
        if (!active) return;
        reset();
        Minecraft mc = Minecraft.getInstance();
        if (mc.getSoundManager() != null) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 0.8F));
        }
        if (mc.gui != null && mc.gui.hud != null) {
            mc.gui.hud.setOverlayMessage(Component.translatable("hud.newcolleaguemod.placement.cancelled"), false);
        }
    }

    @SubscribeEvent
    public static void onClientLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        reset();
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            reset();
        }
    }

    public static int getEffectiveWidth() {
        return (rotationIndex == 1 || rotationIndex == 3) ? baseLength : baseWidth;
    }

    public static int getEffectiveLength() {
        return (rotationIndex == 1 || rotationIndex == 3) ? baseWidth : baseLength;
    }

    public static String getFacingName(int rot) {
        return Component.translatable(switch (Math.floorMod(rot, 4)) {
            case 1 -> "hud.newcolleaguemod.facing.east";
            case 2 -> "hud.newcolleaguemod.facing.south";
            case 3 -> "hud.newcolleaguemod.facing.west";
            default -> "hud.newcolleaguemod.facing.north";
        }).getString();
    }

    public static BlockPos getRotatedBlockPos(BlockPos targetPos, OpenTribalBuildingPayload.PreviewBlock pb) {
        int rx, rz;
        switch (Math.floorMod(rotationIndex, 4)) {
            case 1 -> { // 90° Horario
                rx = baseLength - 1 - pb.relZ();
                rz = pb.relX();
            }
            case 2 -> { // 180°
                rx = baseWidth - 1 - pb.relX();
                rz = baseLength - 1 - pb.relZ();
            }
            case 3 -> { // 270° Antihorario
                rx = pb.relZ();
                rz = baseWidth - 1 - pb.relX();
            }
            default -> { // 0°
                rx = pb.relX();
                rz = pb.relZ();
            }
        }
        return targetPos.offset(rx, pb.relY(), rz);
    }

    /**
     * Realiza un trazado de rayos extendido (hasta 48 bloques) desde la vista del jugador.
     */
    public static @Nullable BlockHitResult getTargetBlockHit(Minecraft mc) {
        if (mc.player == null || mc.level == null) return null;
        HitResult hit = mc.player.pick(MAX_PLACEMENT_REACH, 1.0F, false);
        if (hit instanceof BlockHitResult bhr && bhr.getType() == HitResult.Type.BLOCK) {
            return bhr;
        }
        return null;
    }

    /**
     * Obtiene el bloque de terreno apuntado, ajustando si el impacto es sobre un bloque reemplazable
     * (césped alto, nieve blanda, helechos) para evitar que la construcción quede flotando.
     */
    public static @Nullable BlockPos getAimedGroundPos(Minecraft mc) {
        BlockHitResult bhr = getTargetBlockHit(mc);
        if (bhr == null || mc.level == null) return null;
        BlockPos hitPos = bhr.getBlockPos();
        BlockState state = mc.level.getBlockState(hitPos);
        if (state.canBeReplaced()) {
            return hitPos;
        }
        return hitPos.above();
    }

    public static String getElevationLabel() {
        if (yOffset == -1) return Component.translatable("hud.newcolleaguemod.elevation.flush").getString();
        if (yOffset == 0) return Component.translatable("hud.newcolleaguemod.elevation.ground").getString();
        if (yOffset > 0) return Component.translatable("hud.newcolleaguemod.elevation.elevated", yOffset).getString();
        return Component.translatable("hud.newcolleaguemod.elevation.sunken", yOffset).getString();
    }

    /**
     * Calcula las coordenadas de origen (esquina mínima) desplazadas de forma que el punto apuntado
     * por el jugador coincida con el centro exacto de la huella de la construcción.
     */
    public static @Nullable BlockPos getCenteredPlacementOrigin(Minecraft mc) {
        BlockPos aimedPos = getAimedGroundPos(mc);
        if (aimedPos == null || mc.level == null) return null;

        int effWidth = getEffectiveWidth();
        int effLength = getEffectiveLength();

        int originX = aimedPos.getX() - (effWidth / 2);
        int originY = aimedPos.getY() + yOffset;
        int originZ = aimedPos.getZ() - (effLength / 2);

        BlockPos origin = new BlockPos(originX, originY, originZ);
        if (!mc.level.hasChunkAt(origin)) {
            return null;
        }
        return origin;
    }

    /**
     * Evalúa si el relieve del terreno es apto para emplazar la estructura:
     * - Cimentación Inteligente: verifica que el terreno tenga base sólida directamente o dentro del rango
     *   de cimentación automática (hasta MAX_UNDERFILL_DEPTH hacia abajo) en colinas, desniveles y riberas.
     * - No debe estar bloqueado por lecho de roca, lava o acantilados de piedra maciza infranqueables.
     */
    private static boolean checkPlacementValidity(Level level, BlockPos origin, int effWidth, int height, int effLength) {
        if (level == null || origin == null) return false;

        int supportedColumns = 0;
        int totalFootprint = effWidth * effLength;
        boolean hasUnderfill = false;

        // 1. Verificar soporte bajo los cimientos con Cimentación Inteligente (hasta MAX_UNDERFILL_DEPTH hacia abajo)
        for (int x = 0; x < effWidth; x++) {
            for (int z = 0; z < effLength; z++) {
                boolean columnSupported = false;
                for (int dy = -1; dy >= -VillageProject.MAX_UNDERFILL_DEPTH; dy--) {
                    BlockPos p = origin.offset(x, dy, z);
                    BlockState s = level.getBlockState(p);
                    if (VillageProject.isSolidLoadBearing(s)) {
                        columnSupported = true;
                        if (dy < -1) {
                            hasUnderfill = true;
                        }
                        break;
                    }
                }
                if (columnSupported) {
                    supportedColumns++;
                }
            }
        }

        if (supportedColumns < (totalFootprint * 0.40)) {
            validityReason = Component.translatable("hud.newcolleaguemod.placement.reason.abyss", VillageProject.MAX_UNDERFILL_DEPTH).getString();
            return false;
        }

        // 2. Obstáculos graves en el espacio de construcción (primeros 3 bloques de altura)
        int obstacles = 0;
        int checkHeight = Math.min(height, 3);
        int totalVolume = effWidth * effLength * checkHeight;

        for (int x = 0; x < effWidth; x++) {
            for (int z = 0; z < effLength; z++) {
                for (int y = 0; y < checkHeight; y++) {
                    BlockPos p = origin.offset(x, y, z);
                    BlockState s = level.getBlockState(p);
                    if (s.is(Blocks.BEDROCK) || s.is(Blocks.LAVA)) {
                        validityReason = Component.translatable("hud.newcolleaguemod.placement.reason.lava_bedrock").getString();
                        return false;
                    }
                    if (!s.isAir() && s.isSolid() && !s.canBeReplaced() && !s.is(BlockTags.LEAVES) && !s.is(BlockTags.LOGS)) {
                        // En la capa 0 (suelo/cimientos), los bloques de tierra, pasto o arena no son obstáculos porque se nivelan/excavan
                        if (y == 0 && (s.is(BlockTags.DIRT) || s.is(Blocks.DIRT_PATH) || s.is(Blocks.SAND) || s.is(Blocks.GRAVEL))) {
                            continue;
                        }
                        obstacles++;
                    }
                }
            }
        }

        if (obstacles > (totalVolume * 0.45)) {
            validityReason = Component.translatable("hud.newcolleaguemod.placement.reason.obstructed").getString();
            return false;
        }

        validityReason = Component.translatable(hasUnderfill
                ? "hud.newcolleaguemod.placement.reason.valid_underfill"
                : "hud.newcolleaguemod.placement.reason.valid_optimal").getString();
        return true;
    }

    /**
     * Renderizado holográfico 3D por fotograma nativo utilizando Gizmos y el pipeline moderno de MC 26.2.
     */
    @SubscribeEvent
    public static void onExtractLevelRenderState(ExtractLevelRenderStateEvent event) {
        if (!active) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            active = false;
            return;
        }

        BlockPos targetPos = getCenteredPlacementOrigin(mc);
        if (targetPos == null) {
            lastTargetPos = null;
            return;
        }

        int effWidth = getEffectiveWidth();
        int effLength = getEffectiveLength();
        int height = Math.max(1, baseHeight);

        boolean valid = checkPlacementValidity(mc.level, targetPos, effWidth, height, effLength);
        lastTargetPos = targetPos;
        lastValid = valid;

        try (var ignored = event.getLevelExtractor().collectPerFrameMainThreadGizmos()) {
            // 1. Cubo delimitador 3D translúcido volumétrico
            AABB boundingBox = new AABB(
                    targetPos.getX(), targetPos.getY(), targetPos.getZ(),
                    targetPos.getX() + effWidth, targetPos.getY() + height, targetPos.getZ() + effLength
            );
            int strokeColor = valid ? 0xFF00FFAA : 0xFFFF3333; // Esmeralda neón / Rojo carmesí
            int fillColor = valid ? 0x2000FFAA : 0x28FF3333;   // Relleno translúcido
            Gizmos.cuboid(boundingBox, GizmoStyle.strokeAndFill(strokeColor, 2.5F, fillColor));

            // 2. Marco perimetral en el suelo
            GizmoStyle floorStyle = GizmoStyle.stroke(valid ? 0xFF00E5FF : 0xFFFF5555, 3.0F);
            Gizmos.rect(
                    new Vec3(targetPos.getX(), targetPos.getY() + 0.02D, targetPos.getZ()),
                    new Vec3(targetPos.getX() + effWidth, targetPos.getY() + 0.02D, targetPos.getZ() + effLength),
                    Direction.UP,
                    floorStyle
            );

            // 3. Indicador del pivote central en el suelo (Punto y Círculo Ancla)
            double cx = targetPos.getX() + (effWidth / 2.0D);
            double cy = targetPos.getY() + 0.05D;
            double cz = targetPos.getZ() + (effLength / 2.0D);
            Vec3 centerPoint = new Vec3(cx, cy, cz);
            Gizmos.circle(centerPoint, 0.45F, GizmoStyle.stroke(valid ? 0xFF00FFAA : 0xFFFF3333, 2.5F));
            Gizmos.point(centerPoint, 0xFFFFD700, 4.0F);

            // 4. Flecha 3D de Orientación / Fachada (Frente) desde el centro hacia el borde
            Vec3 arrowStart = centerPoint;
            Vec3 arrowEnd;
            switch (Math.floorMod(rotationIndex, 4)) {
                case 1 -> arrowEnd = new Vec3(targetPos.getX() + effWidth, cy, cz); // Este (+X)
                case 2 -> arrowEnd = new Vec3(cx, cy, targetPos.getZ() + effLength); // Sur (+Z)
                case 3 -> arrowEnd = new Vec3(targetPos.getX(), cy, cz); // Oeste (-X)
                default -> arrowEnd = new Vec3(cx, cy, targetPos.getZ()); // Norte (-Z)
            }
            Gizmos.arrow(arrowStart, arrowEnd, valid ? 0xFFFFD700 : 0xFFFF5555, 3.5F);

            // 5. Bloques fantasma holográficos individuales (Voxel Blueprint)
            if (!previewBlocks.isEmpty()) {
                GizmoStyle voxelStyle = GizmoStyle.stroke(valid ? 0x5500FFAA : 0x55FF4444, 1.0F);
                GizmoStyle keyVoxelStyle = GizmoStyle.strokeAndFill(0xFFFFD700, 1.5F, 0x44FFD700);

                for (OpenTribalBuildingPayload.PreviewBlock pb : previewBlocks) {
                    BlockState bs = Block.stateById(pb.blockStateId());
                    if (bs == null || bs.isAir()) continue;

                    BlockPos bp = getRotatedBlockPos(targetPos, pb);
                    boolean isKey = bs.getBlock() instanceof BedBlock || bs.is(Blocks.CHEST) || bs.is(Blocks.BARREL)
                            || bs.is(Blocks.CAMPFIRE) || bs.is(Blocks.SOUL_CAMPFIRE) || bs.is(Blocks.BELL);

                    if (isKey) {
                        Gizmos.cuboid(bp, keyVoxelStyle);
                    } else {
                        Gizmos.cuboid(bp, voxelStyle);
                    }
                }
            }

            // 5.B. Proyección holográfica de Cimentación Inteligente (Pilares y Zócalos de Underfill en laderas)
            GizmoStyle underfillStyle = GizmoStyle.strokeAndFill(
                    valid ? 0x90E5A040 : 0x90FF4444, // Tono ámbar/dorado de mampostería y cimientos
                    1.2F,
                    valid ? 0x25E5A040 : 0x25FF4444
            );

            for (int x = 0; x < effWidth; x++) {
                for (int z = 0; z < effLength; z++) {
                    boolean isPerimeter = (x == 0 || x == effWidth - 1 || z == 0 || z == effLength - 1);
                    if (!isPerimeter) continue;

                    BlockPos belowPos = targetPos.offset(x, -1, z);
                    BlockState belowState = mc.level.getBlockState(belowPos);
                    if (VillageProject.isHoleNeedingFill(belowState)) {
                        int groundY = VillageProject.findGroundY(mc.level, targetPos.getX() + x, targetPos.getZ() + z, targetPos.getY() - 1, VillageProject.MAX_UNDERFILL_DEPTH);
                        if (groundY != Integer.MIN_VALUE) {
                            AABB underfillBox = new AABB(
                                    targetPos.getX() + x, groundY + 1, targetPos.getZ() + z,
                                    targetPos.getX() + x + 1, targetPos.getY(), targetPos.getZ() + z + 1
                            );
                            Gizmos.cuboid(underfillBox, underfillStyle);
                        }
                    }
                }
            }

            // 6. Interfaz Holográfica Flotante (Billboard Text 3D apilado sobre la estructura)
            BlockPos headerPos = targetPos.offset(effWidth / 2, height, effLength / 2);
            Component structDisplay = getLocalizedStructureNameComponent();
            String titleText = Component.translatable(isRelocating
                            ? "hud.newcolleaguemod.placement.billboard.title_relocate"
                            : "hud.newcolleaguemod.placement.billboard.title_build",
                    structDisplay, effWidth, effLength, height).getString();
            String statusText = Component.translatable("hud.newcolleaguemod.placement.billboard.status",
                    (valid ? "§a✔ " : "§c✖ ") + validityReason,
                    getFacingName(rotationIndex),
                    getElevationLabel()).getString();
            Component actionWord = Component.translatable(isRelocating
                    ? "hud.newcolleaguemod.placement.word.relocate"
                    : "hud.newcolleaguemod.placement.word.build");
            String controlsText = Component.translatable("hud.newcolleaguemod.placement.billboard.controls", actionWord).getString();

            Gizmos.billboardTextOverBlock(titleText, headerPos, 0, 0xFFFFFFFF, 1.0F);
            Gizmos.billboardTextOverBlock(statusText, headerPos, 1, 0xFFFFFFFF, 0.9F);
            Gizmos.billboardTextOverBlock(controlsText, headerPos, 2, 0xFFFFFFFF, 0.8F);
        }
    }

    /**
     * Muestra mensajes de estado y guía rápida en el HUD del jugador.
     */
    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (!active) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            active = false;
            return;
        }

        if (mc.gui != null && mc.gui.hud != null && mc.player.tickCount % 5 == 0) {
            String modePrefix = isRelocating ? "§6[📦 " : "§e[📍 ";
            Component structDisplay = getLocalizedStructureNameComponent();
            Component actionHint = Component.translatable(isRelocating
                    ? "hud.newcolleaguemod.placement.hud.action_relocate"
                    : "hud.newcolleaguemod.placement.hud.action_build");
            if (lastTargetPos != null) {
                Component status = lastValid
                        ? Component.translatable("hud.newcolleaguemod.placement.hud.valid")
                        : Component.literal("§c✖ " + validityReason);
                mc.gui.hud.setOverlayMessage(
                        Component.translatable("hud.newcolleaguemod.placement.hud.overlay",
                                modePrefix, structDisplay, status, getFacingName(rotationIndex), getElevationLabel(), actionHint),
                        false
                );
            } else {
                mc.gui.hud.setOverlayMessage(
                        Component.translatable("hud.newcolleaguemod.placement.hud.aim_ground", modePrefix, structDisplay),
                        false
                );
            }
        }
    }

    /**
     * Intercepta la tecla 'R' para rotar, 'G' para alternar nivel de suelo (al ras / sobre superficie),
     * flechas Arriba/Abajo para ajuste fino vertical, o ESC para cancelar.
     */
    @SubscribeEvent
    public static void onKeyInput(InputEvent.Key event) {
        if (!active) return;
        if (event.getAction() != InputConstants.PRESS) return;

        Minecraft mc = Minecraft.getInstance();
        if (event.getKey() == InputConstants.KEY_R) {
            boolean shift = (event.getModifiers() & InputConstants.MOD_SHIFT) != 0;
            if (shift) {
                rotationIndex = Math.floorMod(rotationIndex - 1, 4);
            } else {
                rotationIndex = (rotationIndex + 1) % 4;
            }
            if (mc.getSoundManager() != null) {
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ITEM_FRAME_ROTATE_ITEM, 1.0F + (rotationIndex * 0.15F)));
            }
        } else if (event.getKey() == InputConstants.KEY_G) {
            yOffset = (yOffset == -1) ? 0 : -1;
            if (mc.getSoundManager() != null) {
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.DISPENSER_DISPENSE, yOffset == -1 ? 1.0F : 1.3F));
            }
        } else if (event.getKey() == InputConstants.KEY_UP) {
            if (yOffset < 3) {
                yOffset++;
                if (mc.getSoundManager() != null) {
                    mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.DISPENSER_DISPENSE, 1.4F));
                }
            }
        } else if (event.getKey() == InputConstants.KEY_DOWN) {
            if (yOffset > -3) {
                yOffset--;
                if (mc.getSoundManager() != null) {
                    mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.DISPENSER_DISPENSE, 0.9F));
                }
            }
        } else if (event.getKey() == InputConstants.KEY_ESCAPE) {
            cancelPlacement();
        }
    }

    /**
     * Intercepta el scroll del ratón:
     * - Scroll normal: Rotación orbital de la estructura.
     * - Ctrl + Scroll: Ajuste de elevación vertical (subir/bajar cimientos).
     */
    @SubscribeEvent
    public static void onMouseScroll(InputEvent.MouseScrollingEvent event) {
        if (!active) return;
        double scroll = event.getScrollDeltaY();
        if (Math.abs(scroll) > 0.1D) {
            Minecraft mc = Minecraft.getInstance();
            boolean isCtrl = InputConstants.isKeyDown(InputConstants.KEY_LCONTROL)
                          || InputConstants.isKeyDown(InputConstants.KEY_RCONTROL);
            if (isCtrl) {
                if (scroll > 0 && yOffset < 3) {
                    yOffset++;
                    if (mc.getSoundManager() != null) {
                        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.DISPENSER_DISPENSE, 1.4F));
                    }
                } else if (scroll < 0 && yOffset > -3) {
                    yOffset--;
                    if (mc.getSoundManager() != null) {
                        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.DISPENSER_DISPENSE, 0.9F));
                    }
                }
            } else {
                if (scroll > 0) {
                    rotationIndex = (rotationIndex + 1) % 4;
                } else {
                    rotationIndex = Math.floorMod(rotationIndex - 1, 4);
                }
                if (mc.getSoundManager() != null) {
                    mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ITEM_FRAME_ROTATE_ITEM, 1.0F + (rotationIndex * 0.15F)));
                }
            }
            event.setCanceled(true);
        }
    }

    /**
     * Intento unificado de confirmación de colocación (manejado tanto por interacción de teclado como clics).
     */
    public static void handlePlacementAttempt() {
        if (!active) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;

        long now = mc.level.getGameTime();
        if (now == lastAttemptTick) return;
        lastAttemptTick = now;

        if (mc.player.isCrouching()) {
            cancelPlacement();
            return;
        }

        BlockPos targetPos = getCenteredPlacementOrigin(mc);
        if (targetPos == null) {
            if (mc.player != null) {
                mc.player.playSound(SoundEvents.NOTE_BLOCK_BASS.value(), 0.8F, 0.7F);
            }
            if (mc.gui != null && mc.gui.hud != null) {
                mc.gui.hud.setOverlayMessage(Component.translatable("hud.newcolleaguemod.placement.out_of_reach"), false);
            }
            return;
        }

        int effWidth = getEffectiveWidth();
        int effLength = getEffectiveLength();
        int height = Math.max(1, baseHeight);

        boolean valid = checkPlacementValidity(mc.level, targetPos, effWidth, height, effLength);
        if (!valid) {
            if (mc.player != null) {
                mc.player.playSound(SoundEvents.NOTE_BLOCK_BASS.value(), 0.8F, 0.7F);
            }
            if (mc.gui != null && mc.gui.hud != null) {
                mc.gui.hud.setOverlayMessage(Component.translatable("hud.newcolleaguemod.placement.invalid_terrain", validityReason), false);
            }
            return;
        }

        boolean relocating = isRelocating;
        active = false;
        isRelocating = false;

        ClientPacketDistributor.sendToServer(new TribalBuildingActionPayload(
                queenId,
                relocating ? TribalBuildingActionPayload.ACTION_RELOCATE_STRUCTURE : TribalBuildingActionPayload.ACTION_START_BUILD_AT,
                typeOrdinal,
                targetPos,
                builderCount,
                rotationIndex,
                variantOrdinal
        ));

        if (mc.player != null) {
            mc.player.playSound(SoundEvents.PLAYER_LEVELUP, 0.8F, 1.2F);
        }

        if (mc.gui != null && mc.gui.hud != null) {
            Component structDisplay = getLocalizedStructureNameComponent();
            if (relocating) {
                mc.gui.hud.setOverlayMessage(
                        Component.translatable("hud.newcolleaguemod.placement.confirmed.relocate", structDisplay, getFacingName(rotationIndex)),
                        false
                );
            } else {
                mc.gui.hud.setOverlayMessage(
                        Component.translatable("hud.newcolleaguemod.placement.confirmed.build", structDisplay, getFacingName(rotationIndex)),
                        false
                );
            }
        }
    }

    /**
     * Intercepta la tecla o botón de uso (Clic Derecho / Use Item) a cualquier distancia (hasta 48 bloques).
     */
    @SubscribeEvent
    public static void onInteractionKey(InputEvent.InteractionKeyMappingTriggered event) {
        if (!active) return;
        if (event.isUseItem()) {
            event.setCanceled(true);
            event.setSwingHand(false);
            handlePlacementAttempt();
        }
    }

    /**
     * Confirma la colocación al hacer clic derecho en bloques dentro del alcance estándar.
     */
    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!active || !event.getLevel().isClientSide()) return;
        event.setCanceled(true);
        handlePlacementAttempt();
    }

    @SubscribeEvent
    public static void onRightClickEmpty(PlayerInteractEvent.RightClickEmpty event) {
        if (!active || !event.getLevel().isClientSide()) return;
        handlePlacementAttempt();
    }

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (!active || !event.getLevel().isClientSide()) return;
        event.setCanceled(true);
    }
}
