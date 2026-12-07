package com.newcolleague.mod.client;

import com.newcolleague.mod.entity.KoboldTribeVariant;
import com.newcolleague.mod.network.OpenTribalBuildingPayload;
import com.newcolleague.mod.network.TribalBuildingActionPayload;
import com.newcolleague.mod.village.NbtStructureLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Pantalla de gestión y construcción tribal con visor 3D geométrico orbital en tiempo real.
 * Renderiza los bloques como modelos tridimensionales volumétricos (caras, oclusión,
 * iluminación direccional Minecraft y biselado) en lugar de iconos planos 2D de inventario,
 * con rotación orbital de cámara por ratón, zoom, paneo, corte de capas y selección de biomas.
 */
public class TribalBuildingScreen extends Screen {

    private final OpenTribalBuildingPayload payload;
    private int selectedIndex = 0;
    private int selectedVariantOrdinal = 0;
    private int builderCount;
    private boolean autonomousEnabled;

    // Estado de la cámara orbital 3D
    private float cameraYaw = 45.0f;
    private float cameraPitch = 28.0f;
    private float cameraZoom = 1.0f;
    private float panX = 0.0f;
    private float panY = 0.0f;
    private boolean isDraggingRotate = false;
    private boolean isDraggingPan = false;
    private double lastMouseX = 0.0;
    private double lastMouseY = 0.0;
    private boolean autoRotate = true;
    private int currentLayerCutoff = -1;

    private record RenderFace(
            float p0x, float p0y,
            float ux, float uy,
            float vx, float vy,
            float depth,
            int faceColor,
            int edgeColor,
            @Nullable TextureAtlasSprite sprite,
            BlockState blockState
    ) {}

    // Caché de texturas reales del atlas de bloques de Minecraft
    private record FaceTexture(@Nullable TextureAtlasSprite sprite, @Nullable BakedQuad quad) {}
    private static final Map<Long, FaceTexture> TEXTURE_CACHE = new HashMap<>();

    private static FaceTexture getTextureForFace(BlockState state, Direction dir) {
        if (state == null) return null;
        long key = (((long) state.hashCode()) << 4) | (dir != null ? dir.get3DDataValue() : 7);
        return TEXTURE_CACHE.computeIfAbsent(key, k -> loadFaceTexture(state, dir));
    }

    private static FaceTexture loadFaceTexture(BlockState state, Direction dir) {
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc == null || mc.getModelManager() == null) return null;
            BlockStateModelSet modelSet = mc.getModelManager().getBlockStateModelSet();
            if (modelSet == null) return null;
            BlockStateModel model = modelSet.get(state);
            if (model == null) return null;

            List<BlockStateModelPart> parts = new ArrayList<>();
            model.collectParts(RandomSource.create(42L), parts);

            // 1. Quads con dirección específica (Top, North, South, etc.)
            for (BlockStateModelPart part : parts) {
                List<BakedQuad> quads = part.getQuads(dir);
                if (quads != null && !quads.isEmpty()) {
                    BakedQuad q = quads.get(0);
                    if (q != null && q.materialInfo() != null && q.materialInfo().sprite() != null) {
                        return new FaceTexture(q.materialInfo().sprite(), q);
                    }
                }
            }

            // 2. Quads sin dirección (unculled) para vallas, antorchas, crucetas, etc.
            for (BlockStateModelPart part : parts) {
                List<BakedQuad> unculled = part.getQuads(null);
                if (unculled != null && !unculled.isEmpty()) {
                    for (BakedQuad q : unculled) {
                        if (q != null && (q.direction() == dir || q.direction() == null)) {
                            if (q.materialInfo() != null && q.materialInfo().sprite() != null) {
                                return new FaceTexture(q.materialInfo().sprite(), q);
                            }
                        }
                    }
                    BakedQuad q0 = unculled.get(0);
                    if (q0 != null && q0.materialInfo() != null && q0.materialInfo().sprite() != null) {
                        return new FaceTexture(q0.materialInfo().sprite(), q0);
                    }
                }
            }

            // 3. Fallback a la partícula del modelo
            Material.Baked particle = model.particleMaterial();
            if (particle != null && particle.sprite() != null) {
                return new FaceTexture(particle.sprite(), null);
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static int getFaceTintColor(BlockState state, Direction dir, @Nullable BakedQuad quad, float lightFactor) {
        boolean isTinted = (quad != null && quad.materialInfo() != null && quad.materialInfo().isTinted());
        int baseColor = 0xFFFFFFFF; // Textura original a todo color (madera, piedra, lana, etc.)

        if (state.is(Blocks.GRASS_BLOCK)) {
            if (dir == Direction.UP || isTinted) {
                baseColor = 0xFF79C05A; // Verde vivo de hierba Minecraft
            }
        } else if (state.is(BlockTags.LEAVES)) {
            baseColor = 0xFF5DB32B; // Verde follaje
        } else if (state.is(Blocks.WATER)) {
            baseColor = 0xCC3F76E4; // Azul agua translúcido
        } else if (isTinted) {
            try {
                int mapCol = state.getMapColor(null, BlockPos.ZERO).col;
                if (mapCol != 0) baseColor = 0xFF000000 | mapCol;
            } catch (Throwable ignored) {}
        }

        return applyLighting(baseColor, lightFactor);
    }

    private record VoxelBox(
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            int baseColor,
            BlockState state
    ) {}

    private record BlockHoverNode(
            int relX, int relY, int relZ,
            float screenX, float screenY, float depth,
            String blockName
    ) {}

    public TribalBuildingScreen(OpenTribalBuildingPayload payload) {
        super(Component.translatable("screen.newcolleaguemod.building.title"));
        this.payload = payload;
        this.builderCount = payload.designatedBuilderCount();
        this.autonomousEnabled = payload.autonomousBuildingEnabled();
        this.selectedVariantOrdinal = payload.defaultVariantOrdinal();

        // Seleccionar por defecto la primera estructura desbloqueada prioritaria
        for (int i = 0; i < 5; i++) {
            OpenTribalBuildingPayload.StructureData sd = this.getStructureForType(i);
            if (sd != null && sd.unlocked()) {
                this.selectedIndex = i;
                break;
            }
        }
    }

    private OpenTribalBuildingPayload.StructureData getStructureForType(int typeIdx) {
        for (OpenTribalBuildingPayload.StructureData sd : this.payload.structures()) {
            if (sd.typeOrdinal() == typeIdx && sd.variantOrdinal() == this.selectedVariantOrdinal) {
                return sd;
            }
        }
        for (OpenTribalBuildingPayload.StructureData sd : this.payload.structures()) {
            if (sd.typeOrdinal() == typeIdx) {
                return sd;
            }
        }
        return null;
    }

    private OpenTribalBuildingPayload.StructureData getSelectedStructure() {
        return this.getStructureForType(this.selectedIndex);
    }

    private boolean isStructureTypeBuilt(int typeOrdinal) {
        if (this.payload == null) return false;
        return switch (typeOrdinal) {
            case 0 -> this.payload.builtCampfire();
            case 1 -> this.payload.builtTents() > 0;
            case 2 -> this.payload.builtFarms() > 0;
            case 3 -> this.payload.builtStorehouses() > 0;
            case 4 -> this.payload.builtWatchtowers() > 0;
            default -> false;
        };
    }

    private int getStructureBuiltCount(int typeOrdinal) {
        if (this.payload == null) return 0;
        return switch (typeOrdinal) {
            case 0 -> this.payload.builtCampfire() ? 1 : 0;
            case 1 -> this.payload.builtTents();
            case 2 -> this.payload.builtFarms();
            case 3 -> this.payload.builtStorehouses();
            case 4 -> this.payload.builtWatchtowers();
            default -> 0;
        };
    }

    private static Component getStructureDisplayNameComponent(OpenTribalBuildingPayload.StructureData data) {
        NbtStructureLoader.StructureType[] types = NbtStructureLoader.StructureType.values();
        if (data.typeOrdinal() >= 0 && data.typeOrdinal() < types.length) {
            return types[data.typeOrdinal()].getDisplayNameComponent();
        }
        return Component.literal(data.displayName());
    }

    private Component getLocalizedQueenTitleComponent() {
        if (this.minecraft != null && this.minecraft.level != null) {
            net.minecraft.world.entity.Entity entity = this.minecraft.level.getEntity(this.payload.queenEntityId());
            if (entity instanceof com.newcolleague.mod.entity.AbstractTribalEntity queen) {
                return queen.getQueenTitleComponent();
            }
        }
        String raw = this.payload.queenTitle() != null ? this.payload.queenTitle() : "";
        String rankBase = "Reina";
        if (raw.startsWith("Emperatriz")) rankBase = "Emperatriz";
        else if (raw.startsWith("Gran Reina")) rankBase = "Gran Reina";
        else if (raw.startsWith("Princesa")) rankBase = "Princesa";
        String customName = raw.startsWith(rankBase) ? raw.substring(rankBase.length()).trim() : raw;
        Component rankComp = Component.translatable(com.newcolleague.mod.item.BaculoItem.getQueenRankTranslationKey(rankBase));
        if (customName.isEmpty()) return rankComp;
        return Component.translatable("queen_soul.newcolleaguemod.rank_and_name", rankComp, customName);
    }

    private Component getLocalizedLockReasonComponent(OpenTribalBuildingPayload.StructureData data) {
        NbtStructureLoader.StructureType[] types = NbtStructureLoader.StructureType.values();
        if (data.typeOrdinal() >= 0 && data.typeOrdinal() < types.length) {
            NbtStructureLoader.StructureType type = types[data.typeOrdinal()];
            boolean hasCampfire = this.payload.builtCampfire();
            int tentsCount = this.payload.builtTents();
            int farmsCount = this.payload.builtFarms();
            int storehousesCount = this.payload.builtStorehouses();
            int memberCount = this.payload.tribeMemberCount();
            switch (type) {
                case CAMPFIRE_BASE -> {
                    if (hasCampfire) return Component.translatable("structure_lock.newcolleaguemod.campfire_established");
                }
                case TENT -> {
                    if (!hasCampfire) return Component.translatable("structure_lock.newcolleaguemod.require_campfire");
                }
                case FARM -> {
                    if (!hasCampfire) return Component.translatable("structure_lock.newcolleaguemod.require_campfire");
                    if (tentsCount < Math.min(1, memberCount)) {
                        return Component.translatable("structure_lock.newcolleaguemod.require_tents", tentsCount, memberCount);
                    }
                }
                case STOREHOUSE -> {
                    if (!hasCampfire) return Component.translatable("structure_lock.newcolleaguemod.require_campfire");
                    if (farmsCount < 1) return Component.translatable("structure_lock.newcolleaguemod.require_farm");
                }
                case WATCHTOWER -> {
                    if (!hasCampfire) return Component.translatable("structure_lock.newcolleaguemod.require_campfire");
                    if (storehousesCount < 1) return Component.translatable("structure_lock.newcolleaguemod.require_storehouse");
                }
                default -> {}
            }
        }
        return Component.literal(data.lockReason());
    }

    private Component getLocalizedActiveProjectName() {
        String raw = this.payload.activeProjectName();
        if (raw == null || raw.isEmpty()) return Component.empty();
        for (NbtStructureLoader.StructureType st : NbtStructureLoader.StructureType.values()) {
            if (raw.equals(st.getDisplayName())) {
                return st.getDisplayNameComponent();
            }
            if (raw.startsWith(st.getDisplayName() + " (")) {
                String suffix = raw.substring(st.getDisplayName().length() + 2, raw.endsWith(")") ? raw.length() - 1 : raw.length());
                KoboldTribeVariant variant = KoboldTribeVariant.byName(suffix);
                if (variant != null) {
                    return Component.translatable("screen.newcolleaguemod.structure_with_variant",
                            st.getDisplayNameComponent(), variant.getDisplayNameComponent());
                }
                return Component.literal("").append(st.getDisplayNameComponent()).append(" (" + suffix + ")");
            }
        }
        return Component.literal(raw);
    }

    @Override
    protected void init() {
        this.clearWidgets();
        int centerX = this.width / 2;
        int centerY = this.height / 2;
        int cardWidth = 430;
        int cardHeight = 246;
        int cardLeft = centerX - cardWidth / 2;
        int cardTop = centerY - cardHeight / 2;

        int leftColX = cardLeft + 12;
        int leftColWidth = 148;
        int btnHeight = 20;

        // 1. Botones de las 5 estructuras de progresión
        for (int typeIdx = 0; typeIdx < 5; typeIdx++) {
            final int index = typeIdx;
            OpenTribalBuildingPayload.StructureData data = this.getStructureForType(typeIdx);
            if (data == null) continue;

            String prefix = switch (data.typeOrdinal()) {
                case 0 -> "🔥 ";
                case 1 -> "⛺ ";
                case 2 -> "🌾 ";
                case 3 -> "📦 ";
                case 4 -> "🛡 ";
                default -> "🏗 ";
            };

            Component structName = getStructureDisplayNameComponent(data);
            net.minecraft.network.chat.MutableComponent btnComp;
            if (index == this.selectedIndex) {
                btnComp = Component.literal("▶ " + prefix).append(structName);
            } else if (!data.unlocked()) {
                btnComp = Component.literal("🔒 " + prefix).append(structName);
            } else {
                btnComp = Component.literal(prefix).append(structName);
            }

            ChatFormatting color = (index == this.selectedIndex) ? ChatFormatting.GOLD : (data.unlocked() ? ChatFormatting.WHITE : ChatFormatting.GRAY);

            this.addRenderableWidget(Button.builder(
                    btnComp.withStyle(color),
                    btn -> {
                        this.selectedIndex = index;
                        OpenTribalBuildingPayload.StructureData newSel = this.getSelectedStructure();
                        if (newSel != null) {
                            this.currentLayerCutoff = newSel.height();
                        }
                        this.init();
                    }
            ).bounds(leftColX, cardTop + 40 + (index * 22), leftColWidth, btnHeight).build());
        }

        // 2. Control de Modo Autónomo
        int controlsY = cardTop + 40 + (5 * 22) + 6;
        Component autoComp = Component.translatable(this.autonomousEnabled
                ? "screen.newcolleaguemod.building.mode.autonomous"
                : "screen.newcolleaguemod.building.mode.manual");
        this.addRenderableWidget(Button.builder(
                autoComp,
                btn -> {
                    this.autonomousEnabled = !this.autonomousEnabled;
                    ClientPacketDistributor.sendToServer(new TribalBuildingActionPayload(
                            this.payload.queenEntityId(),
                            TribalBuildingActionPayload.ACTION_TOGGLE_AUTONOMOUS,
                            0
                    ));
                    this.init();
                }
        ).bounds(leftColX, controlsY, leftColWidth, btnHeight).build());

        // 3. Control de Constructoras designadas: [-] [ N ] [+]
        int stepperY = controlsY + 23;
        this.addRenderableWidget(Button.builder(
                Component.literal("◀ -").withStyle(ChatFormatting.RED),
                btn -> {
                    if (this.builderCount > 1) {
                        this.builderCount--;
                        ClientPacketDistributor.sendToServer(new TribalBuildingActionPayload(
                                this.payload.queenEntityId(),
                                TribalBuildingActionPayload.ACTION_SET_BUILDER_COUNT,
                                0,
                                BlockPos.ZERO,
                                this.builderCount
                        ));
                        this.init();
                    }
                }
        ).bounds(leftColX, stepperY, 36, btnHeight).build());

        Component builderLabel = Component.translatable("screen.newcolleaguemod.building.builders_count", this.builderCount);
        this.addRenderableWidget(Button.builder(
                builderLabel.copy().withStyle(ChatFormatting.AQUA),
                btn -> {}
        ).bounds(leftColX + 38, stepperY, leftColWidth - 76, btnHeight).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("+ ▶").withStyle(ChatFormatting.GREEN),
                btn -> {
                    if (this.builderCount < 5) {
                        this.builderCount++;
                        ClientPacketDistributor.sendToServer(new TribalBuildingActionPayload(
                                this.payload.queenEntityId(),
                                TribalBuildingActionPayload.ACTION_SET_BUILDER_COUNT,
                                0,
                                BlockPos.ZERO,
                                this.builderCount
                        ));
                        this.init();
                    }
                }
        ).bounds(leftColX + leftColWidth - 36, stepperY, 36, btnHeight).build());

        // 4. Panel Derecho: Botones de Acción para la estructura seleccionada
        int rightColX = cardLeft + 168;
        int rightColWidth = 246;
        int rightBottomY = cardTop + cardHeight - 25;

        // Botón Cerrar
        int closeBtnWidth = 46;
        int closeBtnX = rightColX + rightColWidth - closeBtnWidth;
        this.addRenderableWidget(Button.builder(
                Component.translatable("screen.newcolleaguemod.common.close").withStyle(ChatFormatting.GRAY),
                btn -> this.onClose()
        ).bounds(closeBtnX, rightBottomY, closeBtnWidth, btnHeight).build());

        // Botones de ejecución, cancelación, reubicación o desmantelamiento
        if (this.payload.hasActiveProject()) {
            this.addRenderableWidget(Button.builder(
                    Component.translatable("screen.newcolleaguemod.building.cancel_project").withStyle(ChatFormatting.RED),
                    btn -> {
                        ClientPacketDistributor.sendToServer(new TribalBuildingActionPayload(
                                this.payload.queenEntityId(),
                                TribalBuildingActionPayload.ACTION_CANCEL_PROJECT,
                                0
                        ));
                    }
            ).bounds(rightColX, rightBottomY, 140, btnHeight).build());
        } else {
            OpenTribalBuildingPayload.StructureData selected = this.getSelectedStructure();
            if (selected != null) {
                KoboldTribeVariant currentVar = KoboldTribeVariant.byId(this.selectedVariantOrdinal);
                boolean isBuilt = this.isStructureTypeBuilt(selected.typeOrdinal());
                boolean canBuildMore = selected.unlocked();
                int currentX = rightColX;
                String localizedFullName = Component.translatable("screen.newcolleaguemod.structure_with_variant",
                        getStructureDisplayNameComponent(selected), currentVar.getDisplayNameComponent()).getString();

                if (canBuildMore && !isBuilt) {
                    // Caso 1: Estructura aún no construida
                    this.addRenderableWidget(Button.builder(
                            Component.translatable("screen.newcolleaguemod.building.btn.build").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
                            btn -> {
                                ClientPacketDistributor.sendToServer(new TribalBuildingActionPayload(
                                        this.payload.queenEntityId(),
                                        TribalBuildingActionPayload.ACTION_START_BUILD,
                                        selected.typeOrdinal(),
                                        BlockPos.ZERO,
                                        this.builderCount,
                                        0,
                                        this.selectedVariantOrdinal
                                ));
                                this.onClose();
                            }
                    ).tooltip(Tooltip.create(Component.translatable("screen.newcolleaguemod.building.btn.build.tooltip"))).bounds(currentX, rightBottomY, 114, btnHeight).build());
                    currentX += 116;

                    this.addRenderableWidget(Button.builder(
                            Component.translatable("screen.newcolleaguemod.building.btn.place").withStyle(ChatFormatting.YELLOW),
                            btn -> {
                                int placementRot = Math.floorMod(Math.round(this.cameraYaw / 90.0f), 4);
                                StructurePlacementClientHandler.startPlacement(
                                        this.payload.queenEntityId(),
                                        selected.typeOrdinal(),
                                        this.builderCount,
                                        localizedFullName,
                                        selected.width(),
                                        selected.height(),
                                        selected.length(),
                                        placementRot,
                                        selected.blocks(),
                                        this.selectedVariantOrdinal,
                                        false
                                );
                                this.onClose();
                            }
                    ).tooltip(Tooltip.create(Component.translatable("screen.newcolleaguemod.building.btn.place.tooltip"))).bounds(currentX, rightBottomY, 78, btnHeight).build());

                } else if (!canBuildMore && isBuilt) {
                    // Caso 2: Estructura única ya construida (ej: Campamento Central) -> Reubicar o Desmantelar
                    this.addRenderableWidget(Button.builder(
                            Component.translatable("screen.newcolleaguemod.building.btn.relocate").withStyle(ChatFormatting.GOLD),
                            btn -> {
                                int placementRot = Math.floorMod(Math.round(this.cameraYaw / 90.0f), 4);
                                StructurePlacementClientHandler.startPlacement(
                                        this.payload.queenEntityId(),
                                        selected.typeOrdinal(),
                                        this.builderCount,
                                        localizedFullName,
                                        selected.width(),
                                        selected.height(),
                                        selected.length(),
                                        placementRot,
                                        selected.blocks(),
                                        this.selectedVariantOrdinal,
                                        true
                                );
                                this.onClose();
                            }
                    ).tooltip(Tooltip.create(Component.translatable("screen.newcolleaguemod.building.btn.relocate.tooltip"))).bounds(currentX, rightBottomY, 94, btnHeight).build());
                    currentX += 96;

                    this.addRenderableWidget(Button.builder(
                            Component.translatable("screen.newcolleaguemod.building.btn.dismantle").withStyle(ChatFormatting.RED),
                            btn -> {
                                ClientPacketDistributor.sendToServer(new TribalBuildingActionPayload(
                                        this.payload.queenEntityId(),
                                        TribalBuildingActionPayload.ACTION_DISMANTLE_STRUCTURE,
                                        selected.typeOrdinal(),
                                        BlockPos.ZERO,
                                        0,
                                        0,
                                        this.selectedVariantOrdinal
                                ));
                                this.onClose();
                            }
                    ).tooltip(Tooltip.create(Component.translatable("screen.newcolleaguemod.building.btn.dismantle.tooltip"))).bounds(currentX, rightBottomY, 96, btnHeight).build());

                } else if (canBuildMore && isBuilt) {
                    // Caso 3: Estructura repetible ya construida (ej: Tiendas, Torres, Granjas)
                    int bW = 48;
                    this.addRenderableWidget(Button.builder(
                            Component.literal("🔨 +").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
                            btn -> {
                                ClientPacketDistributor.sendToServer(new TribalBuildingActionPayload(
                                        this.payload.queenEntityId(),
                                        TribalBuildingActionPayload.ACTION_START_BUILD,
                                        selected.typeOrdinal(),
                                        BlockPos.ZERO,
                                        this.builderCount,
                                        0,
                                        this.selectedVariantOrdinal
                                ));
                                this.onClose();
                            }
                    ).tooltip(Tooltip.create(Component.translatable("screen.newcolleaguemod.building.btn.build_more.tooltip"))).bounds(currentX, rightBottomY, bW - 2, btnHeight).build());
                    currentX += bW;

                    this.addRenderableWidget(Button.builder(
                            Component.translatable("screen.newcolleaguemod.building.btn.place_short").withStyle(ChatFormatting.YELLOW),
                            btn -> {
                                int placementRot = Math.floorMod(Math.round(this.cameraYaw / 90.0f), 4);
                                StructurePlacementClientHandler.startPlacement(
                                        this.payload.queenEntityId(),
                                        selected.typeOrdinal(),
                                        this.builderCount,
                                        localizedFullName,
                                        selected.width(),
                                        selected.height(),
                                        selected.length(),
                                        placementRot,
                                        selected.blocks(),
                                        this.selectedVariantOrdinal,
                                        false
                                );
                                this.onClose();
                            }
                    ).tooltip(Tooltip.create(Component.translatable("screen.newcolleaguemod.building.btn.place_short.tooltip"))).bounds(currentX, rightBottomY, bW, btnHeight).build());
                    currentX += bW + 2;

                    this.addRenderableWidget(Button.builder(
                            Component.translatable("screen.newcolleaguemod.building.btn.relocate_short").withStyle(ChatFormatting.GOLD),
                            btn -> {
                                int placementRot = Math.floorMod(Math.round(this.cameraYaw / 90.0f), 4);
                                StructurePlacementClientHandler.startPlacement(
                                        this.payload.queenEntityId(),
                                        selected.typeOrdinal(),
                                        this.builderCount,
                                        localizedFullName,
                                        selected.width(),
                                        selected.height(),
                                        selected.length(),
                                        placementRot,
                                        selected.blocks(),
                                        this.selectedVariantOrdinal,
                                        true
                                );
                                this.onClose();
                            }
                    ).tooltip(Tooltip.create(Component.translatable("screen.newcolleaguemod.building.btn.relocate_short.tooltip"))).bounds(currentX, rightBottomY, bW, btnHeight).build());
                    currentX += bW + 2;

                    this.addRenderableWidget(Button.builder(
                            Component.translatable("screen.newcolleaguemod.building.btn.dismantle_short").withStyle(ChatFormatting.RED),
                            btn -> {
                                ClientPacketDistributor.sendToServer(new TribalBuildingActionPayload(
                                        this.payload.queenEntityId(),
                                        TribalBuildingActionPayload.ACTION_DISMANTLE_STRUCTURE,
                                        selected.typeOrdinal(),
                                        BlockPos.ZERO,
                                        0,
                                        0,
                                        this.selectedVariantOrdinal
                                ));
                                this.onClose();
                            }
                    ).tooltip(Tooltip.create(Component.translatable("screen.newcolleaguemod.building.btn.dismantle_short.tooltip"))).bounds(currentX, rightBottomY, bW, btnHeight).build());
                }
            }
        }

        // 5. Selector de Modelo / Bioma de Estructura y herramientas de cámara (Fila a cardTop + 54)
        int modelBarY = cardTop + 54;
        int modelBtnHeight = 15;
        KoboldTribeVariant currentVar = KoboldTribeVariant.byId(this.selectedVariantOrdinal);
        String variantIcon = switch (currentVar) {
            case CEREZOS -> "🌸 ";
            case SABANA -> "🌾 ";
            case ABEDUL -> "⚪ ";
            case TAIGA -> "🌲 ";
            default -> "🌿 ";
        };

        this.addRenderableWidget(Button.builder(
                Component.literal("◀").withStyle(ChatFormatting.GOLD),
                btn -> {
                    this.selectedVariantOrdinal = (this.selectedVariantOrdinal - 1 + 5) % 5;
                    OpenTribalBuildingPayload.StructureData newSel = this.getSelectedStructure();
                    if (newSel != null) this.currentLayerCutoff = newSel.height();
                    this.init();
                }
        ).bounds(rightColX, modelBarY, 16, modelBtnHeight).build());

        Component modelLabel = Component.translatable("screen.newcolleaguemod.building.model_label",
                variantIcon, currentVar.getDisplayNameComponent());
        this.addRenderableWidget(Button.builder(
                modelLabel.copy().withStyle(ChatFormatting.YELLOW),
                btn -> {
                    this.selectedVariantOrdinal = (this.selectedVariantOrdinal + 1) % 5;
                    OpenTribalBuildingPayload.StructureData newSel = this.getSelectedStructure();
                    if (newSel != null) this.currentLayerCutoff = newSel.height();
                    this.init();
                }
        ).bounds(rightColX + 18, modelBarY, 134, modelBtnHeight).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("▶").withStyle(ChatFormatting.GOLD),
                btn -> {
                    this.selectedVariantOrdinal = (this.selectedVariantOrdinal + 1) % 5;
                    OpenTribalBuildingPayload.StructureData newSel = this.getSelectedStructure();
                    if (newSel != null) this.currentLayerCutoff = newSel.height();
                    this.init();
                }
        ).bounds(rightColX + 154, modelBarY, 16, modelBtnHeight).build());

        // Botón Alternar Rotación Automática [⟳ ON] alineado a la derecha
        this.addRenderableWidget(Button.builder(
                Component.literal(this.autoRotate ? "⟳ ON" : "⟳ OFF").withStyle(this.autoRotate ? ChatFormatting.GREEN : ChatFormatting.GRAY),
                btn -> {
                    this.autoRotate = !this.autoRotate;
                    this.init();
                }
        ).bounds(rightColX + rightColWidth - 54, modelBarY, 36, modelBtnHeight).build());

        // Botón Restablecer Cámara [↺]
        this.addRenderableWidget(Button.builder(
                Component.literal("↺").withStyle(ChatFormatting.YELLOW),
                btn -> {
                    this.cameraYaw = 45.0f;
                    this.cameraPitch = 28.0f;
                    this.cameraZoom = 1.0f;
                    this.panX = 0.0f;
                    this.panY = 0.0f;
                }
        ).bounds(rightColX + rightColWidth - 16, modelBarY, 16, modelBtnHeight).build());

        // 6. Controles superpuestos del Visor 3D (Capas)
        int viewLeft = rightColX;
        int viewTop = cardTop + 72;
        int viewWidth = rightColWidth;
        int viewHeight = 86;

        OpenTribalBuildingPayload.StructureData currentSel = this.getSelectedStructure();
        int maxLayers = (currentSel != null) ? Math.max(1, currentSel.height()) : 1;
        if (this.currentLayerCutoff < 1 || this.currentLayerCutoff > maxLayers) {
            this.currentLayerCutoff = maxLayers;
        }

        // Controles de Capas en altura dentro del visor: [▼] [Capas: N/Max] [▲]
        this.addRenderableWidget(Button.builder(
                Component.literal("▼").withStyle(ChatFormatting.AQUA),
                btn -> {
                    if (this.currentLayerCutoff > 1) {
                        this.currentLayerCutoff--;
                        this.init();
                    }
                }
        ).bounds(viewLeft + 3, viewTop + 3, 14, 13).build());

        Component layerLabel = this.currentLayerCutoff >= maxLayers
                ? Component.translatable("screen.newcolleaguemod.building.layers_all")
                : Component.translatable("screen.newcolleaguemod.building.layer_partial", this.currentLayerCutoff, maxLayers);
        this.addRenderableWidget(Button.builder(
                layerLabel.copy().withStyle(this.currentLayerCutoff >= maxLayers ? ChatFormatting.WHITE : ChatFormatting.GOLD),
                btn -> {
                    this.currentLayerCutoff = maxLayers;
                    this.init();
                }
        ).bounds(viewLeft + 19, viewTop + 3, 74, 13).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("▲").withStyle(ChatFormatting.AQUA),
                btn -> {
                    if (this.currentLayerCutoff < maxLayers) {
                        this.currentLayerCutoff++;
                        this.init();
                    }
                }
        ).bounds(viewLeft + 95, viewTop + 3, 14, 13).build());
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }

        int centerX = this.width / 2;
        int centerY = this.height / 2;
        int cardLeft = centerX - 430 / 2;
        int cardTop = centerY - 246 / 2;
        int viewLeft = cardLeft + 168;
        int viewTop = cardTop + 72;
        int viewWidth = 246;
        int viewHeight = 86;

        double mx = event.x();
        double my = event.y();

        if (mx >= viewLeft && mx <= viewLeft + viewWidth && my >= viewTop && my <= viewTop + viewHeight) {
            if (doubleClick) {
                this.autoRotate = !this.autoRotate;
                this.init();
                return true;
            }

            if (event.button() == 0) { // Clic izquierdo: Rotación orbital 3D
                this.isDraggingRotate = true;
                this.lastMouseX = mx;
                this.lastMouseY = my;
                this.autoRotate = false;
                return true;
            } else if (event.button() == 1) { // Clic derecho: Desplazamiento (Pan)
                this.isDraggingPan = true;
                this.lastMouseX = mx;
                this.lastMouseY = my;
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        this.isDraggingRotate = false;
        this.isDraggingPan = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (this.isDraggingRotate) {
            this.cameraYaw = (this.cameraYaw + (float) dragX * 0.85f);
            if (this.cameraYaw < 0.0f) this.cameraYaw += 360.0f;
            if (this.cameraYaw >= 360.0f) this.cameraYaw -= 360.0f;

            this.cameraPitch = Math.max(-25.0f, Math.min(85.0f, this.cameraPitch - (float) dragY * 0.65f));
            return true;
        }

        if (this.isDraggingPan) {
            this.panX += (float) dragX;
            this.panY += (float) dragY;
            return true;
        }

        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int centerX = this.width / 2;
        int centerY = this.height / 2;
        int cardLeft = centerX - 430 / 2;
        int cardTop = centerY - 246 / 2;
        int viewLeft = cardLeft + 168;
        int viewTop = cardTop + 72;
        int viewWidth = 246;
        int viewHeight = 86;

        if (mouseX >= viewLeft && mouseX <= viewLeft + viewWidth && mouseY >= viewTop && mouseY <= viewTop + viewHeight) {
            float zoomDelta = (float) scrollY * 0.12f;
            this.cameraZoom = Math.max(0.45f, Math.min(2.8f, this.cameraZoom + zoomDelta));
            return true;
        }

        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        this.extractTransparentBackground(gui);

        // Giro suave continuo si está activado el modo auto-turntable
        if (this.autoRotate && !this.isDraggingRotate) {
            this.cameraYaw = (this.cameraYaw + 0.45f) % 360.0f;
        }

        int centerX = this.width / 2;
        int centerY = this.height / 2;
        int cardWidth = 430;
        int cardHeight = 246;
        int cardLeft = centerX - cardWidth / 2;
        int cardTop = centerY - cardHeight / 2;
        int cardRight = cardLeft + cardWidth;
        int cardBottom = cardTop + cardHeight;

        // Fondo del diálogo oscuro
        gui.fill(cardLeft, cardTop, cardRight, cardBottom, 0xEE12141C);

        // Doble borde decorativo dorado tribal
        gui.fill(cardLeft, cardTop, cardRight, cardTop + 2, 0xFFFFD700);
        gui.fill(cardLeft, cardBottom - 2, cardRight, cardBottom, 0xFFFFD700);
        gui.fill(cardLeft, cardTop, cardLeft + 2, cardBottom, 0xFFFFD700);
        gui.fill(cardRight - 2, cardTop, cardRight, cardBottom, 0xFFFFD700);

        // Borde interior sutil
        gui.outline(cardLeft + 3, cardTop + 3, cardWidth - 6, cardHeight - 6, 0xFF352B18);

        // Separador vertical entre panel izquierdo y panel derecho
        gui.fill(cardLeft + 163, cardTop + 34, cardLeft + 164, cardBottom - 10, 0xFF354454);

        // 1. Título y Cabecera de la Reina (evitando nombres duplicados)
        Component titleComp = this.getLocalizedQueenTitleComponent();
        String tribe = this.payload.tribeName();
        Component header;
        if (titleComp.getString().toLowerCase(Locale.ROOT).contains(tribe.toLowerCase(Locale.ROOT))) {
            header = Component.translatable("screen.newcolleaguemod.building.header_no_tribe", titleComp);
        } else {
            header = Component.translatable("screen.newcolleaguemod.building.header", titleComp, tribe);
        }
        gui.text(this.font, header, cardLeft + 12, cardTop + 10, 0xFFFFD700, true);

        // Subtítulo con métricas de la tribu con mejor espaciado
        Component modeComp = Component.translatable(this.autonomousEnabled
                ? "screen.newcolleaguemod.building.mode.short.autonomous"
                : "screen.newcolleaguemod.building.mode.short.manual");
        Component subHeader = Component.translatable("screen.newcolleaguemod.building.subheader",
                this.payload.prosperity(), this.payload.tribeMemberCount(), modeComp);
        gui.text(this.font, subHeader, cardLeft + 12, cardTop + 22, 0xFFCCCCCC, true);

        // Separador horizontal bajo la cabecera
        gui.fill(cardLeft + 10, cardTop + 33, cardRight - 10, cardTop + 34, 0xFF2A3648);

        // 2. Renderizado del Panel Derecho: Estructura Seleccionada
        OpenTribalBuildingPayload.StructureData data = this.getSelectedStructure();
        if (data != null) {
            int rightColX = cardLeft + 168;

            // Nombre y dimensiones de la estructura
            Component structTitleComp = Component.translatable("screen.newcolleaguemod.building.struct_title_dims",
                    getStructureDisplayNameComponent(data), data.width(), data.length(), data.height());
            gui.text(this.font, structTitleComp, rightColX, cardTop + 36, 0xFFFFFFFF, true);

            // Estado de desbloqueo o motivo de bloqueo
            boolean isBuilt = this.isStructureTypeBuilt(data.typeOrdinal());
            int builtCount = this.getStructureBuiltCount(data.typeOrdinal());
            if (!data.unlocked()) {
                if (isBuilt) {
                    gui.text(this.font, Component.translatable("screen.newcolleaguemod.building.status.built_unique", builtCount), rightColX, cardTop + 46, 0xFFFFAA00, true);
                } else {
                    Component lockText = Component.translatable("screen.newcolleaguemod.building.status.locked", this.getLocalizedLockReasonComponent(data));
                    gui.text(this.font, lockText, rightColX, cardTop + 46, 0xFFFF5555, true);
                }
            } else {
                if (isBuilt) {
                    gui.text(this.font, Component.translatable("screen.newcolleaguemod.building.status.built_repeatable", builtCount), rightColX, cardTop + 46, 0xFF55FF55, true);
                } else {
                    gui.text(this.font, Component.translatable("screen.newcolleaguemod.building.status.unlocked"), rightColX, cardTop + 46, 0xFF55FF55, true);
                }
            }

            // 3. Viewport 3D Orbital de la Estructura (Modelo volumétrico 3D real con texturas nativas)
            int viewLeft = rightColX;
            int viewTop = cardTop + 72;
            int viewWidth = 246;
            int viewHeight = 86;

            // Marco decorativo con doble borde para efecto marco de diorama
            gui.fill(viewLeft, viewTop, viewLeft + viewWidth, viewTop + viewHeight, 0xFF0A0C11);
            gui.outline(viewLeft, viewTop, viewWidth, viewHeight, 0xFF2B374A);
            gui.outline(viewLeft + 1, viewTop + 1, viewWidth - 2, viewHeight - 2, 0xFF141922);

            // Renderizado de modelos 3D volumétricos reales con texturas del atlas de Minecraft
            this.render3DVoxelStructure(gui, data, viewLeft, viewTop, viewWidth, viewHeight, mouseX, mouseY);

            // 4. Panel de Materiales Requeridos
            int matY = cardTop + 162;
            gui.text(this.font, Component.translatable("screen.newcolleaguemod.building.materials_header"), rightColX, matY, 0xFFFFDD66, true);

            int matBoxY = cardTop + 172;
            int matBoxHeight = 42;
            gui.fill(rightColX, matBoxY, rightColX + viewWidth, matBoxY + matBoxHeight, 0x44000000);
            gui.outline(rightColX, matBoxY, viewWidth, matBoxHeight, 0xFF263040);

            for (int i = 0; i < data.materials().size(); i++) {
                OpenTribalBuildingPayload.MaterialInfo mat = data.materials().get(i);
                int col = i % 4;
                int row = i / 4;
                int ix = rightColX + 5 + col * 60;
                int iy = matBoxY + 3 + row * 19;

                boolean hasEnough = mat.availableCount() >= mat.requiredCount();
                ItemStack st = mat.getItemStack();

                // Ranura de ítem estilizada
                gui.fill(ix, iy, ix + 16, iy + 16, 0x6610141C);
                gui.outline(ix - 1, iy - 1, 18, 18, hasEnough ? 0xFF2A5E35 : 0xFF5E2828);
                gui.item(st, ix, iy);

                String countStr = (hasEnough ? "§a" : "§c") + mat.availableCount() + "/" + mat.requiredCount();
                gui.text(this.font, Component.literal(countStr), ix + 19, iy + 4, 0xFFFFFFFF, true);

                if (mouseX >= ix - 1 && mouseX <= ix + 57 && mouseY >= iy - 1 && mouseY <= iy + 17) {
                    Component statusComp = Component.translatable(hasEnough
                                    ? "screen.newcolleaguemod.building.material_sufficient"
                                    : "screen.newcolleaguemod.building.material_missing")
                            .withStyle(hasEnough ? ChatFormatting.GREEN : ChatFormatting.RED);
                    gui.setTooltipForNextFrame(this.font, List.of(
                            st.getHoverName(),
                            Component.translatable("screen.newcolleaguemod.building.material_counts",
                                    (hasEnough ? "§a" : "§c") + mat.availableCount(),
                                    mat.requiredCount()),
                            statusComp
                    ), java.util.Optional.empty(), mouseX, mouseY);
                }
            }

            // 5. Barra de progreso si hay obra activa
            if (this.payload.hasActiveProject()) {
                int barY = cardTop + cardHeight - 44;
                Component progText = Component.translatable("screen.newcolleaguemod.building.active_project",
                        this.getLocalizedActiveProjectName(), this.payload.activeProjectProgress());
                gui.text(this.font, progText, rightColX, barY, 0xFFFFAA00, true);

                if (!this.payload.activeMissingItemName().isEmpty()) {
                    gui.text(this.font, Component.translatable("screen.newcolleaguemod.building.paused_missing",
                            this.payload.activeMissingItemName()), rightColX + 110, barY, 0xFFFF5555, true);
                }

                int barWidth = 246;
                gui.fill(rightColX, barY + 10, rightColX + barWidth, barY + 14, 0xFF222222);
                int filledWidth = (barWidth * this.payload.activeProjectProgress()) / 100;
                gui.fill(rightColX, barY + 10, rightColX + filledWidth, barY + 14, 0xFF00DD44);
            }
        }

        super.extractRenderState(gui, mouseX, mouseY, partialTick);
    }

    /**
     * Renderizado 3D volumétrico real de bloques (Voxels geométricos con caras, sombreado e iluminación),
     * sustituyendo por completo los iconos 2D planos de inventario por auténticos modelos 3D.
     */
    private void render3DVoxelStructure(GuiGraphicsExtractor gui, OpenTribalBuildingPayload.StructureData data,
                                       int viewLeft, int viewTop, int viewWidth, int viewHeight,
                                       int mouseX, int mouseY) {
        List<OpenTribalBuildingPayload.PreviewBlock> blocks = data.blocks();
        if (blocks.isEmpty()) {
            gui.text(this.font, Component.translatable("screen.newcolleaguemod.building.no_preview"), viewLeft + viewWidth / 2 - 35, viewTop + viewHeight / 2 - 4, 0xFF888888, false);
            return;
        }

        int width = data.width();
        int length = data.length();
        int height = data.height();

        // 1. Matriz de ocupación 3D para oclusión de caras internas
        boolean[][][] isSolid = new boolean[width][height][length];
        for (OpenTribalBuildingPayload.PreviewBlock pb : blocks) {
            if (pb.relX() >= 0 && pb.relX() < width && pb.relY() >= 0 && pb.relY() < height && pb.relZ() >= 0 && pb.relZ() < length) {
                BlockState state = Block.stateById(pb.blockStateId());
                if (state != null && !state.isAir() && !NbtStructureLoader.isTechnicalBlock(state)) {
                    isSolid[pb.relX()][pb.relY()][pb.relZ()] = isFullOpaqueBlock(state);
                }
            }
        }

        // 2. Parámetros de proyección orbital 3D
        float cx = width / 2.0f;
        float cy = height / 2.0f;
        float cz = length / 2.0f;

        float maxDim = Math.max(width, Math.max(length, height));
        float baseStep = Math.max(5.5f, Math.min(18.0f, 82.0f / Math.max(1.0f, maxDim)));
        float step = baseStep * this.cameraZoom;

        double radYaw = Math.toRadians(this.cameraYaw);
        double radPitch = Math.toRadians(this.cameraPitch);
        double cosY = Math.cos(radYaw);
        double sinY = Math.sin(radYaw);
        double cosP = Math.cos(radPitch);
        double sinP = Math.sin(radPitch);

        float originX = viewLeft + viewWidth / 2.0f + this.panX;
        float originY = viewTop + viewHeight / 2.0f + this.panY + (height * step * 0.12f);

        List<RenderFace> faceList = new ArrayList<>();
        List<BlockHoverNode> hoverNodes = new ArrayList<>();

        // 3. Generación de cajas volumétricas y caras visibles
        for (OpenTribalBuildingPayload.PreviewBlock pb : blocks) {
            if (pb.relY() >= this.currentLayerCutoff) continue;

            BlockState state = Block.stateById(pb.blockStateId());
            if (state == null || state.isAir() || NbtStructureLoader.isTechnicalBlock(state)) continue;

            int bx = pb.relX();
            int by = pb.relY();
            int bz = pb.relZ();

            // Guardar nodo de inspección con su centro 3D
            float[] centerScreen = project3D(bx + 0.5f - cx, by + 0.5f - cy, bz + 0.5f - cz, cosY, sinY, cosP, sinP, step, originX, originY);
            hoverNodes.add(new BlockHoverNode(bx, by, bz, centerScreen[0], centerScreen[1], centerScreen[2], state.getBlock().getName().getString()));

            // Obtener cajas de colisión geométrica del bloque (soporte para losas, escaleras, camas, etc.)
            List<VoxelBox> boxes = getVoxelBoxesForBlock(bx, by, bz, state);

            for (VoxelBox box : boxes) {
                // Para cada una de las 6 caras del paralelepípedo
                // TOP (+Y)
                emitFace(faceList, box.x0, box.y1, box.z0, box.x1 - box.x0, 0, 0, 0, 0, box.z1 - box.z0,
                        0, 1, 0, Direction.UP, 1.00f, box.baseColor, box.state,
                        cx, cy, cz, cosY, sinY, cosP, sinP, step, originX, originY,
                        by < height - 1 && isSolid[bx][by + 1][bz] && (by + 1 != this.currentLayerCutoff));

                // BOTTOM (-Y)
                emitFace(faceList, box.x0, box.y0, box.z1, box.x1 - box.x0, 0, 0, 0, 0, box.z0 - box.z1,
                        0, -1, 0, Direction.DOWN, 0.48f, box.baseColor, box.state,
                        cx, cy, cz, cosY, sinY, cosP, sinP, step, originX, originY,
                        by > 0 && isSolid[bx][by - 1][bz]);

                // SOUTH (+Z): Top-Left (x0, y1, z1) -> u along +X, v downwards along -Y
                emitFace(faceList, box.x0, box.y1, box.z1, box.x1 - box.x0, 0, 0, 0, box.y0 - box.y1, 0,
                        0, 0, 1, Direction.SOUTH, 0.85f, box.baseColor, box.state,
                        cx, cy, cz, cosY, sinY, cosP, sinP, step, originX, originY,
                        bz < length - 1 && isSolid[bx][by][bz + 1]);

                // NORTH (-Z): Top-Left (x1, y1, z0) -> u along -X, v downwards along -Y
                emitFace(faceList, box.x1, box.y1, box.z0, box.x0 - box.x1, 0, 0, 0, box.y0 - box.y1, 0,
                        0, 0, -1, Direction.NORTH, 0.75f, box.baseColor, box.state,
                        cx, cy, cz, cosY, sinY, cosP, sinP, step, originX, originY,
                        bz > 0 && isSolid[bx][by][bz - 1]);

                // EAST (+X): Top-Left (x1, y1, z1) -> u along -Z, v downwards along -Y
                emitFace(faceList, box.x1, box.y1, box.z1, 0, 0, box.z0 - box.z1, 0, box.y0 - box.y1, 0,
                        1, 0, 0, Direction.EAST, 0.65f, box.baseColor, box.state,
                        cx, cy, cz, cosY, sinY, cosP, sinP, step, originX, originY,
                        bx < width - 1 && isSolid[bx + 1][by][bz]);

                // WEST (-X): Top-Left (x0, y1, z0) -> u along +Z, v downwards along -Y
                emitFace(faceList, box.x0, box.y1, box.z0, 0, 0, box.z1 - box.z0, 0, box.y0 - box.y1, 0,
                        -1, 0, 0, Direction.WEST, 0.58f, box.baseColor, box.state,
                        cx, cy, cz, cosY, sinY, cosP, sinP, step, originX, originY,
                        bx > 0 && isSolid[bx - 1][by][bz]);
            }
        }

        // 4. Algoritmo del Pintor Tridimensional: ordenación ascendente por profundidad (distancia a la cámara)
        faceList.sort(Comparator.comparingDouble(f -> f.depth));

        // 5. Renderizado seguro con Scissor
        gui.enableScissor(viewLeft + 1, viewTop + 1, viewLeft + viewWidth - 1, viewTop + viewHeight - 1);

        // Brújula cardinal dinámica en la base del diorama
        this.renderGroundCompass(gui, viewLeft, viewTop, viewWidth, viewHeight, cx, cy, cz, radYaw, radPitch, step, originX, originY);

        // Dibujar cada cara 3D como un cuadrilátero orientado geométricamente con su textura y sombreado
        for (RenderFace f : faceList) {
            gui.pose().pushMatrix();
            // Matriz afín directa: mapea la cuadrícula canónica [0, 16] x [0, 16] al paralelogramo proyectado
            gui.pose().set(f.ux / 16.0f, f.uy / 16.0f, f.vx / 16.0f, f.vy / 16.0f, f.p0x, f.p0y);

            if (f.sprite != null) {
                // Textura nativa del atlas de Minecraft mapeada en la cara 3D con iluminación direccional
                gui.blitSprite(RenderPipelines.GUI_TEXTURED, f.sprite, 0, 0, 16, 16, f.faceColor);
            } else {
                // Fallback sólido si no hay sprite disponible
                gui.fill(0, 0, 16, 16, f.faceColor);
            }

            // Biselado perimetral sutil para realce 3D de aristas
            gui.outline(0, 0, 16, 16, f.edgeColor);

            gui.pose().popMatrix();
        }

        // Barra inferior sutil con controles (ancho completo sin colisiones)
        gui.fill(viewLeft + 1, viewTop + viewHeight - 11, viewLeft + viewWidth - 1, viewTop + viewHeight - 1, 0xCC090C12);
        gui.text(this.font, Component.translatable("screen.newcolleaguemod.building.viewer_controls"), viewLeft + 6, viewTop + viewHeight - 9, 0xFF8899AA, false);

        // Indicador de rotación/zoom en la esquina superior derecha (espacio libre garantizado)
        String stats = String.format(Locale.ROOT, "§8%d° · %.1fx", Math.floorMod(Math.round(this.cameraYaw), 360), this.cameraZoom);
        gui.text(this.font, Component.literal(stats), viewLeft + viewWidth - 48, viewTop + 5, 0xFF8899A6, false);

        gui.disableScissor();

        // 6. Inspección de bloque al pasar el cursor (el bloque frontal más cercano al puntero)
        BlockHoverNode hovered = null;
        float hoverRadiusSq = Math.max(36.0f, (step * 0.7f) * (step * 0.7f));
        float closestDistSq = hoverRadiusSq;

        for (BlockHoverNode node : hoverNodes) {
            float dx = (float) mouseX - node.screenX;
            float dy = (float) mouseY - node.screenY;
            float distSq = dx * dx + dy * dy;
            if (distSq <= hoverRadiusSq) {
                if (hovered == null || node.depth > hovered.depth) {
                    hovered = node;
                    closestDistSq = distSq;
                }
            }
        }

        if (hovered != null) {
            Component tip = Component.translatable("screen.newcolleaguemod.building.viewer_hover_block",
                    hovered.blockName, hovered.relX, hovered.relY, hovered.relZ, hovered.relY + 1, height);
            gui.setTooltipForNextFrame(this.font, tip, mouseX, mouseY);
        }
    }

    /**
     * Emite una cara 3D proyectada si pasa el descarte de caras traseras (backface culling)
     * y el descarte por oclusión de vecinos, obteniendo su textura del atlas de Minecraft.
     */
    private static void emitFace(List<RenderFace> faceList,
                                float p0x, float p0y, float p0z,
                                float ux, float uy, float uz,
                                float vx, float vy, float vz,
                                float nx, float ny, float nz,
                                Direction direction,
                                float lightFactor, int fallbackBaseColor, BlockState state,
                                float cx, float cy, float cz,
                                double cosY, double sinY, double cosP, double sinP,
                                float step, float originX, float originY,
                                boolean isOccludedByNeighbor) {
        if (isOccludedByNeighbor) return;

        // 1. Proyección de la normal en espacio de cámara para descarte de caras traseras
        double nx1 = nx * cosY + nz * sinY;
        double nz1 = -nx * sinY + nz * cosY;
        double ny1 = ny;

        double nz2 = ny1 * sinP + nz1 * cosP;
        if (nz2 <= 0.001) {
            return; // Cara orientada en sentido contrario a la cámara (Backface Culling)
        }

        // 2. Proyección de vértices de la cara en pantalla
        float[] pt0 = project3D(p0x - cx, p0y - cy, p0z - cz, cosY, sinY, cosP, sinP, step, originX, originY);
        float[] pt1 = project3D((p0x + ux) - cx, (p0y + uy) - cy, (p0z + uz) - cz, cosY, sinY, cosP, sinP, step, originX, originY);
        float[] pt3 = project3D((p0x + vx) - cx, (p0y + vy) - cy, (p0z + vz) - cz, cosY, sinY, cosP, sinP, step, originX, originY);

        float screenUx = pt1[0] - pt0[0];
        float screenUy = pt1[1] - pt0[1];
        float screenVx = pt3[0] - pt0[0];
        float screenVy = pt3[1] - pt0[1];

        // 3. Centro de la cara para ordenación precisa por profundidad
        float midX = p0x + 0.5f * (ux + vx);
        float midY = p0y + 0.5f * (uy + vy);
        float midZ = p0z + 0.5f * (uz + vz);
        float[] ptMid = project3D(midX - cx, midY - cy, midZ - cz, cosY, sinY, cosP, sinP, step, originX, originY);

        // 4. Obtener sprite real del atlas de Minecraft
        FaceTexture faceTex = getTextureForFace(state, direction);
        TextureAtlasSprite sprite = (faceTex != null) ? faceTex.sprite : null;
        BakedQuad quad = (faceTex != null) ? faceTex.quad : null;

        int litColor;
        int edgeColor;

        if (sprite != null) {
            // Textura nativa a todo color con sombreado e iluminación Minecraft
            litColor = getFaceTintColor(state, direction, quad, lightFactor);
            edgeColor = 0x2D000000; // Arista sutil oscura para delimitar cubos
        } else {
            // Fallback de color plano si no hay atlas disponible
            litColor = applyLighting(fallbackBaseColor, lightFactor);
            edgeColor = applyLighting(litColor, 0.72f);
        }

        faceList.add(new RenderFace(
                pt0[0], pt0[1],
                screenUx, screenUy,
                screenVx, screenVy,
                ptMid[2],
                litColor,
                edgeColor,
                sprite,
                state
        ));
    }

    /**
     * Descompone un bloque en sus cajas geométricas 3D constituyentes (cubo lleno, losas, escalones, postes, camas, etc.)
     * con dimensiones proporcionales exactas del modelo de Minecraft.
     */
    private static List<VoxelBox> getVoxelBoxesForBlock(int bx, int by, int bz, BlockState state) {
        List<VoxelBox> list = new ArrayList<>();
        int baseCol = getBlockBaseColor(state);
        Block b = state.getBlock();

        // 1. Losas (Slabs)
        if (b instanceof SlabBlock) {
            SlabType type = state.hasProperty(SlabBlock.TYPE) ? state.getValue(SlabBlock.TYPE) : SlabType.BOTTOM;
            if (type == SlabType.BOTTOM) {
                list.add(new VoxelBox(bx, by, bz, bx + 1.0f, by + 0.5f, bz + 1.0f, baseCol, state));
            } else if (type == SlabType.TOP) {
                list.add(new VoxelBox(bx, by + 0.5f, bz, bx + 1.0f, by + 1.0f, bz + 1.0f, baseCol, state));
            } else {
                list.add(new VoxelBox(bx, by, bz, bx + 1.0f, by + 1.0f, bz + 1.0f, baseCol, state));
            }
            return list;
        }

        // 2. Escaleras (Stairs)
        if (b instanceof StairBlock) {
            Half half = state.hasProperty(StairBlock.HALF) ? state.getValue(StairBlock.HALF) : Half.BOTTOM;
            Direction facing = state.hasProperty(StairBlock.FACING) ? state.getValue(StairBlock.FACING) : Direction.NORTH;

            if (half == Half.BOTTOM) {
                // Base inferior completa
                list.add(new VoxelBox(bx, by, bz, bx + 1.0f, by + 0.5f, bz + 1.0f, baseCol, state));
                // Peldaño superior en la orientación correspondiente
                switch (facing) {
                    case NORTH -> list.add(new VoxelBox(bx, by + 0.5f, bz, bx + 1.0f, by + 1.0f, bz + 0.5f, baseCol, state));
                    case SOUTH -> list.add(new VoxelBox(bx, by + 0.5f, bz + 0.5f, bx + 1.0f, by + 1.0f, bz + 1.0f, baseCol, state));
                    case WEST -> list.add(new VoxelBox(bx, by + 0.5f, bz, bx + 0.5f, by + 1.0f, bz + 1.0f, baseCol, state));
                    default -> list.add(new VoxelBox(bx + 0.5f, by + 0.5f, bz, bx + 1.0f, by + 1.0f, bz + 1.0f, baseCol, state));
                }
            } else {
                // Base superior completa
                list.add(new VoxelBox(bx, by + 0.5f, bz, bx + 1.0f, by + 1.0f, bz + 1.0f, baseCol, state));
                switch (facing) {
                    case NORTH -> list.add(new VoxelBox(bx, by, bz, bx + 1.0f, by + 0.5f, bz + 0.5f, baseCol, state));
                    case SOUTH -> list.add(new VoxelBox(bx, by, bz + 0.5f, bx + 1.0f, by + 0.5f, bz + 1.0f, baseCol, state));
                    case WEST -> list.add(new VoxelBox(bx, by, bz, bx + 0.5f, by + 0.5f, bz + 1.0f, baseCol, state));
                    default -> list.add(new VoxelBox(bx + 0.5f, by, bz, bx + 1.0f, by + 0.5f, bz + 1.0f, baseCol, state));
                }
            }
            return list;
        }

        // 3. Fogata (Campfire) - Altura real 7/16 (0.4375)
        if (state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE)) {
            list.add(new VoxelBox(bx, by, bz, bx + 1.0f, by + 0.4375f, bz + 1.0f, baseCol, state));
            return list;
        }

        // 4. Vallas y muros (Fences / Walls) - Poste central y brazos laterales si están conectados
        if (b instanceof FenceBlock) {
            list.add(new VoxelBox(bx + 0.375f, by, bz + 0.375f, bx + 0.625f, by + 1.0f, bz + 0.625f, baseCol, state));
            if (state.hasProperty(FenceBlock.NORTH) && Boolean.TRUE.equals(state.getValue(FenceBlock.NORTH))) {
                list.add(new VoxelBox(bx + 0.375f, by + 0.375f, bz, bx + 0.625f, by + 0.9375f, bz + 0.375f, baseCol, state));
            }
            if (state.hasProperty(FenceBlock.SOUTH) && Boolean.TRUE.equals(state.getValue(FenceBlock.SOUTH))) {
                list.add(new VoxelBox(bx + 0.375f, by + 0.375f, bz + 0.625f, bx + 0.625f, by + 0.9375f, bz + 1.0f, baseCol, state));
            }
            if (state.hasProperty(FenceBlock.WEST) && Boolean.TRUE.equals(state.getValue(FenceBlock.WEST))) {
                list.add(new VoxelBox(bx, by + 0.375f, bz + 0.375f, bx + 0.375f, by + 0.9375f, bz + 0.625f, baseCol, state));
            }
            if (state.hasProperty(FenceBlock.EAST) && Boolean.TRUE.equals(state.getValue(FenceBlock.EAST))) {
                list.add(new VoxelBox(bx + 0.625f, by + 0.375f, bz + 0.375f, bx + 1.0f, by + 0.9375f, bz + 0.625f, baseCol, state));
            }
            return list;
        }
        if (b instanceof WallBlock || state.is(Blocks.IRON_BARS) || b instanceof IronBarsBlock) {
            list.add(new VoxelBox(bx + 0.3125f, by, bz + 0.3125f, bx + 0.6875f, by + 1.0f, bz + 0.6875f, baseCol, state));
            return list;
        }

        // 5. Camas (Beds)
        if (b instanceof BedBlock) {
            list.add(new VoxelBox(bx, by, bz, bx + 1.0f, by + 0.5625f, bz + 1.0f, baseCol, state));
            return list;
        }

        // 6. Cofres y Barriles
        if (state.is(Blocks.CHEST) || state.is(Blocks.BARREL)) {
            list.add(new VoxelBox(bx + 0.0625f, by, bz + 0.0625f, bx + 0.9375f, by + 0.875f, bz + 0.9375f, baseCol, state));
            return list;
        }

        // 7. Alfombras (Carpet)
        if (b instanceof CarpetBlock) {
            list.add(new VoxelBox(bx, by, bz, bx + 1.0f, by + 0.0625f, bz + 1.0f, baseCol, state));
            return list;
        }

        // 8. Trampillas (Trapdoors)
        if (b instanceof TrapDoorBlock) {
            Half half = state.hasProperty(TrapDoorBlock.HALF) ? state.getValue(TrapDoorBlock.HALF) : Half.BOTTOM;
            boolean open = state.hasProperty(TrapDoorBlock.OPEN) && Boolean.TRUE.equals(state.getValue(TrapDoorBlock.OPEN));
            if (!open) {
                if (half == Half.TOP) {
                    list.add(new VoxelBox(bx, by + 0.8125f, bz, bx + 1.0f, by + 1.0f, bz + 1.0f, baseCol, state));
                } else {
                    list.add(new VoxelBox(bx, by, bz, bx + 1.0f, by + 0.1875f, bz + 1.0f, baseCol, state));
                }
                return list;
            }
        }

        // 9. Antorchas y linternas
        if (state.is(Blocks.TORCH) || state.is(Blocks.SOUL_TORCH)) {
            list.add(new VoxelBox(bx + 0.4375f, by, bz + 0.4375f, bx + 0.5625f, by + 0.625f, bz + 0.5625f, baseCol, state));
            return list;
        }
        if (state.is(Blocks.WALL_TORCH) || state.is(Blocks.SOUL_WALL_TORCH)) {
            Direction f = state.hasProperty(WallTorchBlock.FACING) ? state.getValue(WallTorchBlock.FACING) : Direction.NORTH;
            float tx0 = bx + 0.4375f;
            float tz0 = bz + 0.4375f;
            if (f == Direction.NORTH) tz0 = bz + 0.7f;
            else if (f == Direction.SOUTH) tz0 = bz + 0.175f;
            else if (f == Direction.WEST) tx0 = bx + 0.7f;
            else if (f == Direction.EAST) tx0 = bx + 0.175f;
            list.add(new VoxelBox(tx0, by + 0.2f, tz0, tx0 + 0.125f, by + 0.8f, tz0 + 0.125f, baseCol, state));
            return list;
        }
        if (state.is(Blocks.LANTERN) || state.is(Blocks.SOUL_LANTERN)) {
            boolean hanging = state.hasProperty(LanternBlock.HANGING) && Boolean.TRUE.equals(state.getValue(LanternBlock.HANGING));
            float ly0 = hanging ? by + 0.125f : by;
            float ly1 = hanging ? by + 0.6875f : by + 0.5625f;
            list.add(new VoxelBox(bx + 0.3125f, ly0, bz + 0.3125f, bx + 0.6875f, ly1, bz + 0.6875f, baseCol, state));
            return list;
        }

        // 10. Tierra arada y camino de tierra (15/16 de altura)
        if (state.is(Blocks.FARMLAND) || state.is(Blocks.DIRT_PATH)) {
            list.add(new VoxelBox(bx, by, bz, bx + 1.0f, by + 0.9375f, bz + 1.0f, baseCol, state));
            return list;
        }

        // 11. Agua
        if (state.is(Blocks.WATER)) {
            list.add(new VoxelBox(bx, by, bz, bx + 1.0f, by + 0.875f, bz + 1.0f, baseCol, state));
            return list;
        }

        // 12. Cultivos
        if (b instanceof CropBlock) {
            list.add(new VoxelBox(bx, by, bz, bx + 1.0f, by + 0.5f, bz + 1.0f, baseCol, state));
            return list;
        }

        // 13. Bloque sólido estándar completo
        list.add(new VoxelBox(bx, by, bz, bx + 1.0f, by + 1.0f, bz + 1.0f, baseCol, state));
        return list;
    }

    private static boolean isFullOpaqueBlock(BlockState state) {
        if (state == null || state.isAir()) return false;
        Block b = state.getBlock();
        if (b instanceof SlabBlock || b instanceof StairBlock || b instanceof FenceBlock || b instanceof WallBlock || b instanceof BedBlock) return false;
        if (b instanceof CarpetBlock || b instanceof TrapDoorBlock || b instanceof DoorBlock || b instanceof CropBlock) return false;
        if (state.is(Blocks.GLASS) || state.is(Blocks.GLASS_PANE) || state.is(Blocks.IRON_BARS) || state.is(Blocks.WATER)) return false;
        if (state.is(Blocks.TORCH) || state.is(Blocks.WALL_TORCH) || state.is(Blocks.SOUL_TORCH) || state.is(Blocks.SOUL_WALL_TORCH)) return false;
        if (state.is(Blocks.LANTERN) || state.is(Blocks.SOUL_LANTERN) || state.is(Blocks.CHEST) || state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE)) return false;
        if (state.is(Blocks.DIRT_PATH) || state.is(Blocks.FARMLAND)) return false;
        return true;
    }

    public static int getBlockBaseColor(BlockState state) {
        if (state == null) return 0xFF7F7F7F;

        // Madera: Tablones
        if (state.is(Blocks.OAK_PLANKS)) return 0xFFB8945F;
        if (state.is(Blocks.SPRUCE_PLANKS)) return 0xFF6B4D2B;
        if (state.is(Blocks.BIRCH_PLANKS)) return 0xFFD7C58D;
        if (state.is(Blocks.CHERRY_PLANKS)) return 0xFFE08D97;
        if (state.is(Blocks.ACACIA_PLANKS)) return 0xFFA85A32;
        if (state.is(Blocks.JUNGLE_PLANKS)) return 0xFFA07354;
        if (state.is(Blocks.DARK_OAK_PLANKS)) return 0xFF432B15;

        // Madera: Troncos
        String name = state.getBlock().getName().getString();
        if (name.contains("Log") || name.contains("Wood") || name.contains("Tronco")) {
            if (state.is(Blocks.BIRCH_LOG) || state.is(Blocks.BIRCH_WOOD)) return 0xFFD0D0CE;
            if (state.is(Blocks.CHERRY_LOG) || state.is(Blocks.CHERRY_WOOD)) return 0xFF352229;
            if (state.is(Blocks.ACACIA_LOG) || state.is(Blocks.ACACIA_WOOD)) return 0xFF676157;
            if (state.is(Blocks.SPRUCE_LOG) || state.is(Blocks.SPRUCE_WOOD)) return 0xFF3B2611;
            return 0xFF58422A; // Roble
        }

        // Hojas
        if (state.is(Blocks.CHERRY_LEAVES)) return 0xFFF396A8;
        if (state.is(Blocks.SPRUCE_LEAVES)) return 0xFF3D5E3A;
        if (state.is(Blocks.BIRCH_LEAVES)) return 0xFF6A8E37;
        if (state.is(Blocks.ACACIA_LEAVES)) return 0xFF5B6E1E;
        if (state.is(BlockTags.LEAVES)) return 0xFF4A7423;

        // Piedra y Roca
        if (state.is(Blocks.COBBLESTONE) || state.is(Blocks.MOSSY_COBBLESTONE)) return 0xFF828282;
        if (state.is(Blocks.STONE_BRICKS) || state.is(Blocks.MOSSY_STONE_BRICKS) || state.is(Blocks.CRACKED_STONE_BRICKS)) return 0xFF767676;
        if (state.is(Blocks.STONE) || state.is(Blocks.SMOOTH_STONE)) return 0xFF8A8A8A;
        if (state.is(Blocks.DEEPSLATE) || state.is(Blocks.COBBLED_DEEPSLATE)) return 0xFF4D4D50;
        if (state.is(Blocks.ANDESITE) || state.is(Blocks.POLISHED_ANDESITE)) return 0xFF888889;

        // Tierra y Terreno
        if (state.is(Blocks.GRASS_BLOCK)) return 0xFF5B8731;
        if (state.is(Blocks.DIRT)) return 0xFF866043;
        if (state.is(Blocks.DIRT_PATH)) return 0xFF916D38;
        if (state.is(Blocks.FARMLAND)) return 0xFF56381D;
        if (state.is(Blocks.SAND) || state.is(Blocks.SANDSTONE)) return 0xFFD8CB9A;
        if (state.is(Blocks.GRAVEL)) return 0xFF7F7A78;
        if (state.is(Blocks.MUD) || state.is(Blocks.PACKED_MUD)) return 0xFF3C3938;

        // Agua y Cristal
        if (state.is(Blocks.WATER)) return 0xCC2C68A6;
        if (state.is(Blocks.GLASS) || state.is(Blocks.GLASS_PANE)) return 0x99BCE2E8;

        // Lana y Camas
        if (state.is(BlockTags.WOOL) || state.is(BlockTags.BEDS)) {
            try {
                Minecraft mc = Minecraft.getInstance();
                int mapCol = state.getMapColor(mc != null ? mc.level : null, BlockPos.ZERO).col;
                if (mapCol != 0) return 0xFF000000 | mapCol;
            } catch (Throwable ignored) {}
            return 0xFFECECEC;
        }

        // Estaciones de trabajo y utilidades
        if (state.is(Blocks.CRAFTING_TABLE)) return 0xFF835A34;
        if (state.is(Blocks.CHEST) || state.is(Blocks.BARREL)) return 0xFF86652D;
        if (state.is(Blocks.FURNACE) || state.is(Blocks.SMOKER)) return 0xFF686868;
        if (state.is(Blocks.BELL)) return 0xFFFFD700;
        if (state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE)) return 0xFF7A4A28;

        // Iluminación y cultivos
        if (state.is(Blocks.TORCH) || state.is(Blocks.WALL_TORCH)) return 0xFFFFCC00;
        if (state.is(Blocks.LANTERN) || state.is(Blocks.SOUL_LANTERN)) return 0xFF383838;
        if (state.is(Blocks.WHEAT) || state.is(Blocks.CARROTS) || state.is(Blocks.POTATOES) || state.is(Blocks.BEETROOTS)) return 0xFF488214;

        // Color de mapa nativo de Minecraft como fallback automático
        try {
            int mapColor = state.getMapColor(null, BlockPos.ZERO).col;
            if (mapColor != 0) {
                return 0xFF000000 | mapColor;
            }
        } catch (Throwable ignored) {}

        return 0xFF7F7F7F;
    }

    private static int applyLighting(int argb, float brightness) {
        int a = (argb >> 24) & 0xFF;
        int r = (int) (((argb >> 16) & 0xFF) * brightness);
        int g = (int) (((argb >> 8) & 0xFF) * brightness);
        int b = (int) ((argb & 0xFF) * brightness);
        return (a << 24) | (Math.min(255, Math.max(0, r)) << 16) | (Math.min(255, Math.max(0, g)) << 8) | Math.min(255, Math.max(0, b));
    }

    private void renderGroundCompass(GuiGraphicsExtractor gui, int viewLeft, int viewTop, int viewWidth, int viewHeight,
                                     float cx, float cy, float cz, double radYaw, double radPitch, float step,
                                     float originX, float originY) {
        double cosY = Math.cos(radYaw);
        double sinY = Math.sin(radYaw);
        double cosP = Math.cos(radPitch);
        double sinP = Math.sin(radPitch);

        float offset = Math.max(cx, cz) + 1.2f;
        float groundDy = -cy;

        float[] n = project3D(0, groundDy, -offset, cosY, sinY, cosP, sinP, step, originX, originY);
        float[] s = project3D(0, groundDy, offset, cosY, sinY, cosP, sinP, step, originX, originY);
        float[] e = project3D(offset, groundDy, 0, cosY, sinY, cosP, sinP, step, originX, originY);
        float[] w = project3D(-offset, groundDy, 0, cosY, sinY, cosP, sinP, step, originX, originY);

        if (inView(n[0], n[1], viewLeft, viewTop, viewWidth, viewHeight)) {
            gui.text(this.font, Component.literal("§cN"), (int) n[0] - 3, (int) n[1] - 4, 0xFFFF5555, true);
        }
        if (inView(s[0], s[1], viewLeft, viewTop, viewWidth, viewHeight)) {
            gui.text(this.font, Component.literal("§7S"), (int) s[0] - 3, (int) s[1] - 4, 0xFFAAAAAA, true);
        }
        if (inView(e[0], e[1], viewLeft, viewTop, viewWidth, viewHeight)) {
            gui.text(this.font, Component.literal("§eE"), (int) e[0] - 3, (int) e[1] - 4, 0xFFFFFF55, true);
        }
        if (inView(w[0], w[1], viewLeft, viewTop, viewWidth, viewHeight)) {
            gui.text(this.font, Component.translatable("screen.newcolleaguemod.compass.west"), (int) w[0] - 3, (int) w[1] - 4, 0xFF5555FF, true);
        }
    }

    private static float[] project3D(float dx, float dy, float dz, double cosY, double sinY, double cosP, double sinP, float step, float originX, float originY) {
        double x1 = dx * cosY + dz * sinY;
        double z1 = -dx * sinY + dz * cosY;
        double y1 = dy;

        double y2 = y1 * cosP - z1 * sinP;
        double z2 = y1 * sinP + z1 * cosP;

        float sx = originX + (float) (x1 * step);
        float sy = originY - (float) (y2 * step);
        return new float[]{sx, sy, (float) z2};
    }

    private static boolean inView(float px, float py, int vl, int vt, int vw, int vh) {
        return px >= vl + 6 && px <= vl + vw - 12 && py >= vt + 18 && py <= vt + vh - 12;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
