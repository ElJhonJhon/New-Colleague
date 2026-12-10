package com.newcolleague.mod.entity.ai;

import com.newcolleague.mod.entity.KoboldGirlEntity;
import com.newcolleague.mod.entity.AbstractTribalEntity;
import com.newcolleague.mod.entity.AbstractTribalEntity.CommandStance;
import com.newcolleague.mod.entity.AbstractTribalEntity.KoboldProfession;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;

import java.util.*;

/**
 * Meta de Silvicultura y Carpintería Autónoma:
 * Exclusiva para Carpinteras. Tala árboles de manera sostenible talando de forma completa
 * todas las ramificaciones y árboles 2x2 (evitando árboles flotantes), recolecta madera,
 * replanta retoños asegurando un espaciado adecuado entre árboles
 * (con soporte para el roble oscuro en cuadrados de 2x2), acelera la caída de hojas
 * y almacena los materiales en los cofres comunales.
 */
public class KoboldForestryGoal extends Goal {

    private final KoboldGirlEntity kobold;
    private final double speedModifier;

    private @Nullable BlockPos currentTreeLog = null;
    private @Nullable BlockPos currentPlantSpot = null;
    private int chopTicks = 0;
    private int searchCooldown = 0;
    private int pathFailTicks = 0;

    public KoboldForestryGoal(KoboldGirlEntity kobold, double speedModifier) {
        this.kobold = kobold;
        this.speedModifier = speedModifier;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (this.kobold.isSleeping() || this.kobold.isThreatened() || this.kobold.isInPowerStruggle()) {
            return false;
        }
        if (this.kobold.getProfession() != KoboldProfession.CARPENTER) {
            return false;
        }
        if (this.kobold.isOwned() && this.kobold.getCommandStance() != CommandStance.WORK) {
            return false;
        }
        if (!this.kobold.isWorkScheduleTime() || this.kobold.isSleepTime()) {
            return false;
        }
        if (!this.kobold.hasAxe()) {
            return false;
        }
        if (--this.searchCooldown > 0) {
            return false;
        }
        this.searchCooldown = this.kobold.isWorkScheduleTime() ? 3 + this.kobold.getRandom().nextInt(4) : 20 + this.kobold.getRandom().nextInt(20);

        Level level = this.kobold.level();
        BlockPos center = this.kobold.blockPosition();

        // 1. Prioridad: Replantar retoños si tiene en inventario y hay tierra desprovista de árboles
        ItemStack saplingStack = this.getFirstSaplingStack();
        if (!saplingStack.isEmpty()) {
            this.currentPlantSpot = this.findNearbyPlantSpot(level, center, 18, saplingStack);
            if (this.currentPlantSpot != null) {
                this.currentTreeLog = null;
                return true;
            }
        }

        // 2. Talar árboles naturales en los alrededores fuera de las parcelas de la aldea
        this.currentTreeLog = this.findNearbyHarvestableTree(level, center, 32);
        return this.currentTreeLog != null;
    }

    @Override
    public boolean canContinueToUse() {
        if (this.kobold.isSleeping() || this.kobold.isThreatened() || this.kobold.isInPowerStruggle() || !this.kobold.hasAxe() || this.pathFailTicks > 140) {
            return false;
        }
        if (this.kobold.getProfession() != KoboldProfession.CARPENTER) {
            return false;
        }
        if (this.kobold.isOwned() && this.kobold.getCommandStance() != CommandStance.WORK) {
            return false;
        }
        if (!this.kobold.isWorkScheduleTime() || this.kobold.isSleepTime()) {
            return false;
        }
        if (this.currentPlantSpot != null) {
            return this.hasSaplingsInInventory() && isValidSaplingPlantSpot(this.kobold.level(), this.currentPlantSpot);
        }
        if (this.currentTreeLog != null) {
            return this.kobold.level().getBlockState(this.currentTreeLog).is(BlockTags.LOGS)
                    && this.isNaturalHarvestableTree(this.kobold.level(), this.currentTreeLog);
        }
        return false;
    }

    @Override
    public void start() {
        this.chopTicks = 0;
        this.pathFailTicks = 0;
        BlockPos target = this.currentPlantSpot != null ? this.currentPlantSpot : this.currentTreeLog;
        if (target != null) {
            this.navigateToBlock(target);
        }
        if (this.currentTreeLog != null) {
            this.kobold.equipBestWorkTool();
        }
    }

    @Override
    public void stop() {
        this.currentTreeLog = null;
        this.currentPlantSpot = null;
        this.chopTicks = 0;
        this.searchCooldown = (this.pathFailTicks > 140) ? 40 : (this.kobold.isWorkScheduleTime() ? 3 : 20);
        this.pathFailTicks = 0;
        this.kobold.getNavigation().stop();
    }

    private void navigateToBlock(BlockPos targetPos) {
        double distSq = this.kobold.distanceToSqr(targetPos.getX() + 0.5D, targetPos.getY(), targetPos.getZ() + 0.5D);
        if (distSq > 26.0D * 26.0D) {
            net.minecraft.world.phys.Vec3 dir = new net.minecraft.world.phys.Vec3(
                    targetPos.getX() + 0.5D - this.kobold.getX(),
                    0.0D,
                    targetPos.getZ() + 0.5D - this.kobold.getZ()
            );
            double hLen = dir.horizontalDistance();
            if (hLen > 0.1D) {
                net.minecraft.world.phys.Vec3 step = this.kobold.position().add(dir.scale(22.0D / hLen));
                int wy = this.kobold.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(step.x), (int) Math.floor(step.z));
                this.kobold.getNavigation().moveTo(step.x, wy, step.z, this.speedModifier);
                return;
            }
        }
        this.kobold.getNavigation().moveTo(targetPos.getX() + 0.5D, targetPos.getY(), targetPos.getZ() + 0.5D, this.speedModifier);
    }

    @Override
    public void tick() {
        Level level = this.kobold.level();

        // Tarea A: Replantar retoño
        if (this.currentPlantSpot != null) {
            this.kobold.getLookControl().setLookAt(
                    this.currentPlantSpot.getX() + 0.5D,
                    this.currentPlantSpot.getY() + 0.5D,
                    this.currentPlantSpot.getZ() + 0.5D,
                    30.0F, 30.0F
            );
            double distSqr = this.kobold.distanceToSqr(this.currentPlantSpot.getX() + 0.5D, this.currentPlantSpot.getY(), this.currentPlantSpot.getZ() + 0.5D);
            if (distSqr <= 9.0D) {
                this.pathFailTicks = 0;
                this.kobold.getNavigation().stop();
                ItemStack saplingStack = this.getFirstSaplingStack();
                if (!saplingStack.isEmpty() && isValidSaplingPlantSpot(level, this.currentPlantSpot)) {

                    BlockState saplingState = this.getSaplingBlockState(saplingStack);
                    this.kobold.triggerActionAnimation();
                    this.kobold.swingForAttack(InteractionHand.MAIN_HAND);
                    level.setBlock(this.currentPlantSpot, saplingState, 3);
                    this.consumeSpecificSapling(saplingStack.getItem());
                    this.kobold.playSound(SoundEvents.GRASS_PLACE, 1.0F, 1.0F);

                    // Experiencia por reforestación y silvicultura sostenible
                    this.kobold.addProfessionXP(5);

                    if (level instanceof ServerLevel sl) {
                        sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.currentPlantSpot.getX() + 0.5D, this.currentPlantSpot.getY() + 0.5D, this.currentPlantSpot.getZ() + 0.5D, 5, 0.2D, 0.2D, 0.2D, 0.05D);
                    }
                }
                this.currentPlantSpot = null;
            } else {
                this.pathFailTicks++;
                if (this.kobold.getNavigation().isDone() || this.pathFailTicks % 20 == 0) {
                    this.navigateToBlock(this.currentPlantSpot);
                }
            }
            return;
        }

        // Tarea B: Talar árbol
        if (this.currentTreeLog != null) {
            this.kobold.getLookControl().setLookAt(
                    this.currentTreeLog.getX() + 0.5D,
                    this.currentTreeLog.getY() + 0.5D,
                    this.currentTreeLog.getZ() + 0.5D,
                    30.0F, 30.0F
            );
            double distSqr = this.kobold.distanceToSqr(this.currentTreeLog.getX() + 0.5D, this.currentTreeLog.getY(), this.currentTreeLog.getZ() + 0.5D);
            if (distSqr <= 9.0D) {
                this.pathFailTicks = 0;
                this.kobold.getNavigation().stop();
                this.kobold.equipBestWorkTool();
                this.chopTicks++;
                if (this.chopTicks == 1) {
                    this.kobold.triggerActionAnimation();
                }
                if (this.chopTicks % 4 == 0) {
                    this.kobold.playSound(SoundEvents.WOOD_HIT, 0.7F, 1.0F);
                    this.kobold.swingForAttack(InteractionHand.MAIN_HAND);
                }
                int requiredChopTicks = this.getRequiredChopTicks();
                if (this.chopTicks >= requiredChopTicks) {
                    this.chopTicks = 0;
                    if (this.isNaturalHarvestableTree(level, this.currentTreeLog)) {
                        this.harvestTree(level, this.currentTreeLog);
                    }
                    this.currentTreeLog = null;
                }
            } else {
                this.pathFailTicks++;
                if (this.kobold.getNavigation().isDone() || this.pathFailTicks % 20 == 0) {
                    this.navigateToBlock(this.currentTreeLog);
                }
            }
        }
    }

    public int getRequiredChopTicks() {
        int tier = this.kobold.getProfessionTier();
        return switch (tier) {
            case 4 -> 8;   // Maestra: tala relámpago (8 ticks / 0.4s)
            case 3 -> 13;  // Veterana: tala ágil (13 ticks / 0.65s)
            case 2 -> 18;  // Aprendiz: tala experimentada (18 ticks / 0.9s)
            default -> 24; // Novata: tala estándar (24 ticks / 1.2s)
        };
    }

    /**
     * Tala integral y completa del árbol mediante búsqueda por amplitud (BFS / Connected Logs):
     * Corta todas las ramificaciones diagonales, curvas y troncos de 2x2 conectados, evitando
     * que queden copas o troncos flotantes en el aire.
     */
    private void harvestTree(Level level, BlockPos baseLog) {
        if (!(level instanceof ServerLevel sl)) return;
        if (!this.isNaturalHarvestableTree(sl, baseLog)) return;

        Queue<BlockPos> queue = new ArrayDeque<>();
        Set<BlockPos> visited = new HashSet<>();
        List<BlockPos> logsToCut = new ArrayList<>();

        queue.add(baseLog);
        visited.add(baseLog);

        // Si es un árbol de 2x2 (roble oscuro, abeto gigante, etc.), agregar sus troncos base adyacentes
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos adj = baseLog.relative(d);
            if (isTreeSubstrate(sl.getBlockState(adj.below())) && sl.getBlockState(adj).is(BlockTags.LOGS) && visited.add(adj)) {
                queue.add(adj);
            }
            BlockPos diag = baseLog.offset(d.getStepX(), 0, d.getClockWise().getStepZ());
            if (isTreeSubstrate(sl.getBlockState(diag.below())) && sl.getBlockState(diag).is(BlockTags.LOGS) && visited.add(diag)) {
                queue.add(diag);
            }
        }

        // Búsqueda por amplitud de todos los troncos conectados del árbol (hasta un máximo seguro de 48 bloques)
        while (!queue.isEmpty() && logsToCut.size() < 48) {
            BlockPos curr = queue.poll();
            logsToCut.add(curr);

            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    for (int dy = -1; dy <= 1; dy++) {
                        if (dx == 0 && dy == 0 && dz == 0) continue;
                        BlockPos neighbor = curr.offset(dx, dy, dz);

                        // No descender por debajo de la base del árbol ni expandirse más allá del radio seguro del árbol
                        if (neighbor.getY() < baseLog.getY()) continue;
                        if (neighbor.getY() - baseLog.getY() > 30) continue;
                        if (Math.abs(neighbor.getX() - baseLog.getX()) > 6 || Math.abs(neighbor.getZ() - baseLog.getZ()) > 6) continue;

                        if (visited.add(neighbor) && sl.getBlockState(neighbor).is(BlockTags.LOGS)) {
                            queue.add(neighbor);
                        }
                    }
                }
            }
        }

        if (logsToCut.isEmpty()) return;

        this.kobold.triggerActionAnimation();

        int tier = this.kobold.getProfessionTier();
        int totalXpGained = 0;

        float saplingChance = (tier >= 2) ? 0.60F : 0.40F;
        float appleChance = (tier >= 4) ? 0.35F : ((tier >= 3) ? 0.25F : 0.10F);
        float stickChance = (tier >= 3) ? 0.50F : 0.35F;
        float leafInstantClearChance = switch (tier) {
            case 4 -> 0.70F;
            case 3 -> 0.50F;
            case 2 -> 0.35F;
            default -> 0.20F;
        };

        // Talar cada tronco registrado y recolectar sus recursos
        for (BlockPos logPos : logsToCut) {
            BlockState logState = sl.getBlockState(logPos);
            sl.levelEvent(2001, logPos, Block.getId(logState));
            sl.destroyBlock(logPos, false);

            // Tier 4 Pasiva ("Aserradero Tribal"):
            // 30% de probabilidad de procesar el tronco talado directamente en 4 tablones afinados
            if (tier >= 4 && sl.getRandom().nextFloat() < 0.30F) {
                ItemStack plankDrop = AbstractTribalEntity.getMatchingPlanksForWood(logState, 4);
                ItemStack plankLeftover = this.kobold.getInventory().addItem(plankDrop);
                if (!plankLeftover.isEmpty()) {
                    this.kobold.spawnAtLocation(sl, plankLeftover);
                }
            } else {
                ItemStack logDrop = new ItemStack(logState.getBlock().asItem());
                if (logDrop.isEmpty()) logDrop = new ItemStack(Items.OAK_LOG);

                ItemStack leftover = this.kobold.getInventory().addItem(logDrop);
                if (!leftover.isEmpty()) {
                    this.kobold.spawnAtLocation(sl, leftover);
                }
            }

            totalXpGained += 2; // +2 XP por cada bloque de tronco talado

            // Ocasionalmente obtiene retoños de la especie adecuada
            if (sl.getRandom().nextFloat() < saplingChance) {
                ItemStack saplingDrop = this.getMatchingSaplingForLog(logState);
                if (tier >= 3 && sl.getRandom().nextFloat() < 0.25F) {
                    saplingDrop.grow(1); // Drop doble de retoño en Veterana/Maestra
                }
                ItemStack saplingLeftover = this.kobold.getInventory().addItem(saplingDrop);
                if (!saplingLeftover.isEmpty()) {
                    this.kobold.spawnAtLocation(sl, saplingLeftover);
                }
            }

            // Ocasionalmente obtiene palos
            if (sl.getRandom().nextFloat() < stickChance) {
                int stickAmount = (tier >= 3) ? (2 + sl.getRandom().nextInt(3)) : (1 + sl.getRandom().nextInt(2));
                ItemStack stickDrop = new ItemStack(Items.STICK, stickAmount);
                ItemStack stickLeftover = this.kobold.getInventory().addItem(stickDrop);
                if (!stickLeftover.isEmpty()) {
                    this.kobold.spawnAtLocation(sl, stickLeftover);
                }
            }

            // Ocasionalmente obtiene manzanas si es roble o roble oscuro
            if (logState.is(Blocks.OAK_LOG) || logState.is(Blocks.DARK_OAK_LOG)) {
                if (sl.getRandom().nextFloat() < appleChance) {
                    ItemStack appleDrop = new ItemStack(Items.APPLE);
                    ItemStack appleLeftover = this.kobold.getInventory().addItem(appleDrop);
                    if (!appleLeftover.isEmpty()) {
                        this.kobold.spawnAtLocation(sl, appleLeftover);
                    }
                }
                // Hallazgo legendario en Tier 4: Manzana dorada (5% de probabilidad)
                if (tier >= 4 && sl.getRandom().nextFloat() < 0.05F) {
                    ItemStack goldApple = new ItemStack(Items.GOLDEN_APPLE);
                    ItemStack leftover = this.kobold.getInventory().addItem(goldApple);
                    if (!leftover.isEmpty()) {
                        this.kobold.spawnAtLocation(sl, leftover);
                    }
                    sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, logPos.getX() + 0.5D, logPos.getY() + 0.5D, logPos.getZ() + 0.5D, 7, 0.2D, 0.2D, 0.2D, 0.05D);
                }
            }

            // Acelerar la caída de las hojas adyacentes para evitar follaje flotante
            int maxLy = (tier >= 3) ? 3 : 2;
            for (int lx = -1; lx <= 1; lx++) {
                for (int lz = -1; lz <= 1; lz++) {
                    for (int ly = -1; ly <= maxLy; ly++) {
                        BlockPos leafPos = logPos.offset(lx, ly, lz);
                        BlockState leafState = sl.getBlockState(leafPos);
                        if (leafState.is(BlockTags.LEAVES)) {
                            sl.scheduleTick(leafPos, leafState.getBlock(), 1 + sl.getRandom().nextInt(5));
                            if (sl.getRandom().nextFloat() < leafInstantClearChance) {
                                sl.destroyBlock(leafPos, true);
                            }
                        }
                    }
                }
            }
        }

        // Aplicar desgaste balanceado al hacha según la cantidad de madera talada
        this.kobold.damageAxe(Math.max(1, logsToCut.size() / 2));
        this.kobold.playSound(SoundEvents.WOOD_BREAK, 1.0F, 1.0F);
        sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.kobold.getX(), this.kobold.getY() + 1.2D, this.kobold.getZ(), 8, 0.3D, 0.3D, 0.3D, 0.05D);

        // Otorgar experiencia de oficio por el árbol talado
        if (totalXpGained > 0) {
            this.kobold.addProfessionXP(totalXpGained);
        }

        // Si tiene madera suficiente acumulada, almacena parte en cofres comunales
        this.tryStoreExcessWoodInVillageChests(sl);
    }

    private static boolean isTreeSubstrate(BlockState state) {
        return state.is(BlockTags.DIRT) || state.is(Blocks.MOSS_BLOCK)
                || state.is(Blocks.MUD) || state.is(Blocks.MUDDY_MANGROVE_ROOTS);
    }

    private ItemStack getMatchingSaplingForLog(BlockState logState) {
        if (logState.is(Blocks.DARK_OAK_LOG) || logState.is(Blocks.DARK_OAK_WOOD) || logState.is(Blocks.STRIPPED_DARK_OAK_LOG)) return new ItemStack(Items.DARK_OAK_SAPLING);
        if (logState.is(Blocks.BIRCH_LOG) || logState.is(Blocks.BIRCH_WOOD) || logState.is(Blocks.STRIPPED_BIRCH_LOG)) return new ItemStack(Items.BIRCH_SAPLING);
        if (logState.is(Blocks.SPRUCE_LOG) || logState.is(Blocks.SPRUCE_WOOD) || logState.is(Blocks.STRIPPED_SPRUCE_LOG)) return new ItemStack(Items.SPRUCE_SAPLING);
        if (logState.is(Blocks.JUNGLE_LOG) || logState.is(Blocks.JUNGLE_WOOD) || logState.is(Blocks.STRIPPED_JUNGLE_LOG)) return new ItemStack(Items.JUNGLE_SAPLING);
        if (logState.is(Blocks.ACACIA_LOG) || logState.is(Blocks.ACACIA_WOOD) || logState.is(Blocks.STRIPPED_ACACIA_LOG)) return new ItemStack(Items.ACACIA_SAPLING);
        if (logState.is(Blocks.CHERRY_LOG) || logState.is(Blocks.CHERRY_WOOD) || logState.is(Blocks.STRIPPED_CHERRY_LOG)) return new ItemStack(Items.CHERRY_SAPLING);
        if (logState.is(Blocks.MANGROVE_LOG) || logState.is(Blocks.MANGROVE_WOOD) || logState.is(Blocks.STRIPPED_MANGROVE_LOG)) return new ItemStack(Items.MANGROVE_PROPAGULE);

        // Compatibilidad hacia adelante con Roble Pálido (Pale Oak)
        Optional<Item> paleOakSapling = BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath("minecraft", "pale_oak_sapling"));
        if (paleOakSapling.isPresent() && (logState.getBlock().getDescriptionId().contains("pale_oak"))) {
            return new ItemStack(paleOakSapling.get());
        }

        return new ItemStack(Items.OAK_SAPLING);
    }

    private void tryStoreExcessWoodInVillageChests(ServerLevel sl) {
        int totalLogs = 0;
        for (int i = 0; i < this.kobold.getInventory().getContainerSize(); i++) {
            ItemStack stack = this.kobold.getInventory().getItem(i);
            if (stack.is(ItemTags.LOGS) || stack.is(ItemTags.PLANKS)) {
                totalLogs += stack.getCount();
            }
        }
        if (totalLogs < 16) return;

        BlockPos center = this.kobold.getCampCenterPos();
        BlockPos chestPos = this.kobold.findNearbyUniqueChests(sl, center != null ? center : this.kobold.blockPosition(), 36, 1)
                .stream().findFirst().orElse(null);

        if (chestPos != null) {
            double distSq = this.kobold.distanceToSqr(chestPos.getX() + 0.5D, chestPos.getY() + 0.5D, chestPos.getZ() + 0.5D);
            if (distSq <= 16.0D) {
                Container chest = KoboldGirlEntity.getChestContainer(sl, chestPos);
                if (chest != null) {
                    int tier = this.kobold.getProfessionTier();
                    boolean storedAny = false;
                    for (int i = 0; i < this.kobold.getInventory().getContainerSize(); i++) {
                        ItemStack stack = this.kobold.getInventory().getItem(i);
                        if (stack.is(ItemTags.LOGS) || stack.is(ItemTags.PLANKS) || stack.is(Items.STICK)) {
                            // Pasiva Tier 4 "Aserradero Tribal": al depositar troncos, añade tablones de bonificación a la aldea
                            if (tier >= 4 && stack.is(ItemTags.LOGS) && stack.getCount() >= 4) {
                                int bonusPlanks = stack.getCount() / 4;
                                ItemStack extraPlanks = AbstractTribalEntity.getMatchingPlanksForWood(stack, bonusPlanks);
                                KoboldGirlEntity.addItemToContainer(chest, extraPlanks);
                            }
                            ItemStack leftover = KoboldGirlEntity.addItemToContainer(chest, stack);
                            this.kobold.getInventory().setItem(i, leftover);
                            storedAny = true;
                        }
                    }
                    if (storedAny) {
                        chest.setChanged();
                        this.kobold.playSound(SoundEvents.CHEST_CLOSE, 0.7F, 1.0F);
                        this.kobold.addProfessionXP(10); // +10 XP por entrega comunal
                        sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, chestPos.getX() + 0.5D, chestPos.getY() + 1.0D, chestPos.getZ() + 0.5D, 6, 0.2D, 0.2D, 0.2D, 0.05D);
                    }
                }
            }
        }
    }

    private boolean hasSaplingsInInventory() {
        return !this.getFirstSaplingStack().isEmpty();
    }

    private ItemStack getFirstSaplingStack() {
        for (int i = 0; i < this.kobold.getInventory().getContainerSize(); i++) {
            ItemStack stack = this.kobold.getInventory().getItem(i);
            if (!stack.isEmpty() && stack.is(ItemTags.SAPLINGS)) return stack;
        }
        return ItemStack.EMPTY;
    }

    private void consumeSpecificSapling(Item saplingItem) {
        for (int i = 0; i < this.kobold.getInventory().getContainerSize(); i++) {
            ItemStack stack = this.kobold.getInventory().getItem(i);
            if (stack.is(saplingItem)) {
                stack.shrink(1);
                return;
            }
        }
    }

    private BlockState getSaplingBlockState(ItemStack saplingStack) {
        if (saplingStack.is(Items.DARK_OAK_SAPLING)) return Blocks.DARK_OAK_SAPLING.defaultBlockState();
        if (saplingStack.is(Items.BIRCH_SAPLING)) return Blocks.BIRCH_SAPLING.defaultBlockState();
        if (saplingStack.is(Items.SPRUCE_SAPLING)) return Blocks.SPRUCE_SAPLING.defaultBlockState();
        if (saplingStack.is(Items.JUNGLE_SAPLING)) return Blocks.JUNGLE_SAPLING.defaultBlockState();
        if (saplingStack.is(Items.ACACIA_SAPLING)) return Blocks.ACACIA_SAPLING.defaultBlockState();
        if (saplingStack.is(Items.CHERRY_SAPLING)) return Blocks.CHERRY_SAPLING.defaultBlockState();
        if (saplingStack.getItem() instanceof BlockItem bi) {
            return bi.getBlock().defaultBlockState();
        }
        return Blocks.OAK_SAPLING.defaultBlockState();
    }

    private @Nullable BlockPos findNearbyPlantSpot(Level level, BlockPos center, int radius, ItemStack saplingStack) {
        boolean isDarkOak = saplingStack.is(Items.DARK_OAK_SAPLING);

        if (isDarkOak) {
            // El roble oscuro exige forzosamente 4 retoños en un cuadrado de 2x2 para crecer:
            // 1. Buscar si ya existe un grupo de 2x2 de roble oscuro incompleto para completar sus esquinas
            BlockPos incompleteCorner = this.findIncompleteDarkOakClusterSpot(level, center, radius);
            if (incompleteCorner != null) {
                return incompleteCorner;
            }
            // 2. Si no hay grupo incompleto, buscar un nuevo cuadrado de 2x2 despejado
            return this.findNewDarkOak2x2Plot(level, center, radius);
        }

        // Retoños normales (Roble, Abedul, Abeto, etc.):
        // Requieren al menos 4 bloques de separación entre sí para que sus copas crezcan adecuadamente
        return this.findRegularSaplingSpot(level, center, radius);
    }

    private @Nullable BlockPos findIncompleteDarkOakClusterSpot(Level level, BlockPos center, int radius) {
        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();
        for (int dx = -radius; dx <= radius; dx += 2) {
            for (int dz = -radius; dz <= radius; dz += 2) {
                int cx = center.getX() + dx;
                int cz = center.getZ() + dz;
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz);

                // Comprobar la superficie sólida resolviendo hacia abajo
                BlockPos ground = new BlockPos(cx, y, cz);
                while (ground.getY() > level.getMinY() && (level.getBlockState(ground).isAir() || level.getBlockState(ground).canBeReplaced() || !level.getFluidState(ground).isEmpty())) {
                    ground = ground.below();
                }
                BlockPos plantLevel = ground.above();

                mpos.set(plantLevel);
                if (level.getBlockState(mpos).is(Blocks.DARK_OAK_SAPLING)) {
                    // Evaluar los 4 posibles cuadrados de 2x2 que contienen a este retoño
                    int[][] offsets = { {0, 0}, {-1, 0}, {0, -1}, {-1, -1} };
                    for (int[] base : offsets) {
                        int bx = cx + base[0];
                        int bz = cz + base[1];

                        BlockPos missingSpot = null;
                        int darkOakCount = 0;
                        boolean validCluster = true;

                        for (int ox = 0; ox <= 1; ox++) {
                            for (int oz = 0; oz <= 1; oz++) {
                                int px = bx + ox;
                                int pz = bz + oz;
                                int py = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, px, pz);
                                BlockPos cornerGround = new BlockPos(px, py, pz);
                                while (cornerGround.getY() > level.getMinY() && (level.getBlockState(cornerGround).isAir() || level.getBlockState(cornerGround).canBeReplaced() || !level.getFluidState(cornerGround).isEmpty())) {
                                    cornerGround = cornerGround.below();
                                }
                                BlockPos corner = cornerGround.above();
                                BlockState state = level.getBlockState(corner);

                                if (state.is(Blocks.DARK_OAK_SAPLING)) {
                                    darkOakCount++;
                                } else if (isValidSaplingPlantSpot(level, corner)) {
                                    if (missingSpot == null) {
                                        missingSpot = corner;
                                    }
                                } else {
                                    validCluster = false;
                                    break;
                                }
                            }
                            if (!validCluster) break;
                        }

                        if (validCluster && darkOakCount >= 1 && darkOakCount < 4 && missingSpot != null) {
                            return missingSpot;
                        }
                    }
                }
            }
        }
        return null;
    }

    private @Nullable BlockPos findNewDarkOak2x2Plot(Level level, BlockPos center, int radius) {
        int validPlotsChecked = 0;
        for (int r = 4; r <= radius; r += 3) {
            for (int dx = -r; dx <= r; dx += 3) {
                for (int dz = -r; dz <= r; dz += 3) {
                    if (Math.abs(dx) < r - 2 && Math.abs(dz) < r - 2) continue;

                    int bx = center.getX() + dx;
                    int bz = center.getZ() + dz;
                    if (this.kobold.isPosInsideAnyOccupiedPlot(bx, bz)) continue;

                    boolean valid2x2 = true;
                    BlockPos firstCorner = null;

                    for (int ox = 0; ox <= 1; ox++) {
                        for (int oz = 0; oz <= 1; oz++) {
                            int px = bx + ox;
                            int pz = bz + oz;
                            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, px, pz);
                            BlockPos ground = new BlockPos(px, y, pz);
                            while (ground.getY() > level.getMinY() && (level.getBlockState(ground).isAir() || level.getBlockState(ground).canBeReplaced() || !level.getFluidState(ground).isEmpty())) {
                                ground = ground.below();
                            }
                            BlockPos corner = ground.above();
                            if (!isValidSaplingPlantSpot(level, corner)) {
                                valid2x2 = false;
                                break;
                            }
                            if (firstCorner == null) firstCorner = corner;
                        }
                        if (!valid2x2) break;
                    }

                    if (!valid2x2 || firstCorner == null) continue;
                    if (++validPlotsChecked > 25) return null;

                    if (!this.hasObstacleWithinClearance(level, bx, bz, 2, 4)) {
                        return firstCorner;
                    }
                }
            }
        }
        return null;
    }

    /**
     * Búsqueda en espiral radial optimizada:
     * Encuentra rápidamente el espacio despejado más cercano para sembrar hasta el radio completo.
     */
    private @Nullable BlockPos findRegularSaplingSpot(Level level, BlockPos center, int radius) {
        int validSpotsChecked = 0;
        for (int r = 4; r <= radius; r += 3) {
            for (int dx = -r; dx <= r; dx += 3) {
                for (int dz = -r; dz <= r; dz += 3) {
                    if (Math.abs(dx) < r - 2 && Math.abs(dz) < r - 2) continue;

                    int cx = center.getX() + dx;
                    int cz = center.getZ() + dz;
                    if (this.kobold.isPosInsideAnyOccupiedPlot(cx, cz)) continue;

                    int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz);
                    BlockPos ground = new BlockPos(cx, y, cz);
                    while (ground.getY() > level.getMinY() && (level.getBlockState(ground).isAir() || level.getBlockState(ground).canBeReplaced() || !level.getFluidState(ground).isEmpty())) {
                        ground = ground.below();
                    }

                    BlockPos plantPos = ground.above();
                    if (isValidSaplingPlantSpot(level, plantPos)) {
                        if (++validSpotsChecked > 35) return null;
                        if (!this.hasObstacleWithinClearance(level, plantPos.getX(), plantPos.getZ(), 1, 4)) {
                            return plantPos;
                        }
                    }
                }
            }
        }
        return null;
    }

    private boolean hasObstacleWithinClearance(Level level, int baseX, int baseZ, int plotSize, int clearance) {
        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();
        int minX = baseX - clearance;
        int maxX = baseX + (plotSize - 1) + clearance;
        int minZ = baseZ - clearance;
        int maxZ = baseZ + (plotSize - 1) + clearance;

        // Comprobación rápida en las esquinas: si el perímetro colisiona con un lote ocupado de la aldea, salir
        if (this.kobold.isPosInsideAnyOccupiedPlot(minX, minZ) || this.kobold.isPosInsideAnyOccupiedPlot(maxX, maxZ)
                || this.kobold.isPosInsideAnyOccupiedPlot(minX, maxZ) || this.kobold.isPosInsideAnyOccupiedPlot(maxX, minZ)) {
            return true;
        }

        for (int cx = minX; cx <= maxX; cx += 2) {
            for (int cz = minZ; cz <= maxZ; cz += 2) {
                if (cx >= baseX && cx < baseX + plotSize && cz >= baseZ && cz < baseZ + plotSize) {
                    continue;
                }
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz);
                for (int dy = -1; dy <= 3; dy++) {
                    mpos.set(cx, y + dy, cz);
                    BlockState st = level.getBlockState(mpos);
                    if (st.getBlock() instanceof SaplingBlock || st.is(BlockTags.LOGS) || isVillageStructureComponent(st)) {
                        return true;
                    }
                    if (!level.getFluidState(mpos).isEmpty()) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public static boolean isValidSaplingPlantSpot(Level level, BlockPos plantPos) {
        if (plantPos == null) return false;

        // 1. El bloque debe estar completamente seco (sin agua ni fluidos)
        if (!level.getFluidState(plantPos).isEmpty() || level.getBlockState(plantPos).liquid()) {
            return false;
        }

        // 2. Debe ser aire o vegetación reemplazable no acuática
        BlockState state = level.getBlockState(plantPos);
        if (!state.isAir() && (!state.canBeReplaced() || state.liquid() || !level.getFluidState(plantPos).isEmpty())) {
            return false;
        }

        // 3. El bloque debajo debe ser tierra natural seca (sin agua)
        BlockPos belowPos = plantPos.below();
        BlockState belowState = level.getBlockState(belowPos);
        if (!belowState.is(BlockTags.DIRT) && !belowState.is(Blocks.MOSS_BLOCK) && !belowState.is(Blocks.MUD)) {
            return false;
        }
        if (!level.getFluidState(belowPos).isEmpty()) {
            return false;
        }

        // 4. Ningún bloque horizontal adyacente debe contener agua o fluidos
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos neighbor = plantPos.relative(dir);
            if (!level.getFluidState(neighbor).isEmpty() || !level.getFluidState(neighbor.below()).isEmpty()) {
                return false;
            }
        }

        // 5. Espacio superior vertical libre de agua y bloque sólido para permitir el crecimiento del árbol
        BlockPos abovePos = plantPos.above();
        if (!level.getFluidState(abovePos).isEmpty() || (!level.getBlockState(abovePos).isAir() && !level.getBlockState(abovePos).canBeReplaced())) {
            return false;
        }

        return true;
    }

    /**
     * Búsqueda en anillos concéntricos optimizada para árboles talables:
     * Encuentra de inmediato el árbol natural más cercano sin doble escaneo redundante.
     */
    private @Nullable BlockPos findNearbyHarvestableTree(Level level, BlockPos center, int radius) {
        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();
        int treesEvaluated = 0;

        for (int r = 2; r <= radius; r += 2) {
            int step = (r <= 14) ? 1 : 2;
            for (int dx = -r; dx <= r; dx += step) {
                for (int dz = -r; dz <= r; dz += step) {
                    if (Math.abs(dx) < r - 1 && Math.abs(dz) < r - 1) continue;

                    int cx = center.getX() + dx;
                    int cz = center.getZ() + dz;
                    if (this.kobold.isPosInsideAnyOccupiedPlot(cx, cz)) continue;

                    int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz);
                    for (int dy = 0; dy <= 6; dy++) {
                        mpos.set(cx, y - dy, cz);
                        if (level.getBlockState(mpos).is(BlockTags.LOGS)) {
                            while (mpos.getY() > level.getMinY() && level.getBlockState(mpos.below()).is(BlockTags.LOGS)) {
                                mpos.move(Direction.DOWN);
                            }
                            BlockPos candidateBase = mpos.immutable();
                            if (++treesEvaluated > 40) return null;
                            if (this.isNaturalHarvestableTree(level, candidateBase)) {
                                return candidateBase;
                            }
                            break;
                        }
                    }
                }
            }
        }
        return null;
    }

    public boolean isNaturalHarvestableTree(Level level, BlockPos pos) {
        return isNaturalHarvestableTree(level, pos, this.kobold);
    }

    public static boolean isNaturalHarvestableTree(Level level, BlockPos pos, @Nullable KoboldGirlEntity kobold) {
        if (pos == null || !level.getBlockState(pos).is(BlockTags.LOGS)) {
            return false;
        }

        // Descender por la columna de troncos hasta hallar la base (baseLog)
        BlockPos.MutableBlockPos baseFinder = pos.mutable();
        while (baseFinder.getY() > level.getMinY() && level.getBlockState(baseFinder.below()).is(BlockTags.LOGS)) {
            baseFinder.move(Direction.DOWN);
        }
        BlockPos baseLog = baseFinder.immutable();

        // 1. Si se provee la entidad kobold, verificar que el árbol no esté dentro de un lote ocupado de la aldea
        if (kobold != null && kobold.isPosInsideAnyOccupiedPlot(baseLog.getX(), baseLog.getZ())) {
            return false;
        }

        // 2. El sustrato inferior debe ser suelo natural (tierra, césped, musgo, lodo), NUNCA construcción
        BlockState groundState = level.getBlockState(baseLog.below());
        if (!isTreeSubstrate(groundState)) {
            return false;
        }

        // 3. Medir la altura del tronco consecutivo
        BlockPos.MutableBlockPos mpos = baseLog.mutable();
        int height = 0;
        while (height < 32 && level.getBlockState(mpos).is(BlockTags.LOGS)) {
            height++;
            mpos.move(Direction.UP);
        }
        if (height < 2) {
            return false; // Tronco suelto solitario de 1 bloque, no es un árbol adulto
        }
        BlockPos topLog = baseLog.above(height - 1);

        // 4. Verificar que exista follaje/copa natural (BlockTags.LEAVES) en la parte superior
        int leavesCount = 0;
        BlockPos.MutableBlockPos scanPos = new BlockPos.MutableBlockPos();
        for (int lx = -2; lx <= 2; lx++) {
            for (int lz = -2; lz <= 2; lz++) {
                for (int ly = -1; ly <= 3; ly++) {
                    scanPos.set(topLog.getX() + lx, topLog.getY() + ly, topLog.getZ() + lz);
                    if (level.getBlockState(scanPos).is(BlockTags.LEAVES)) {
                        leavesCount++;
                        if (leavesCount >= 4) {
                            break;
                        }
                    }
                }
                if (leavesCount >= 4) break;
            }
            if (leavesCount >= 4) break;
        }
        if (leavesCount < 4) {
            return false; // No tiene copa de hojas: es un pilar, poste, techo o estructura artificial
        }

        // 5. Verificación ligera de estructuras artificiales: comprobar radio horizontal de 3 bloques
        // alrededor de la base y altura media para evitar talar postes o casas
        int[] checkYs = { baseLog.getY(), (baseLog.getY() + topLog.getY()) / 2, topLog.getY() };
        for (int checkY : checkYs) {
            for (int ox = -3; ox <= 3; ox++) {
                for (int oz = -3; oz <= 3; oz++) {
                    if (ox == 0 && oz == 0) continue;
                    scanPos.set(baseLog.getX() + ox, checkY, baseLog.getZ() + oz);
                    BlockState nearby = level.getBlockState(scanPos);
                    if (isVillageStructureComponent(nearby)) {
                        return false;
                    }
                }
            }
        }

        return true;
    }

    public static boolean isVillageStructureComponent(BlockState state) {
        if (state == null || state.isAir()) return false;
        return state.is(BlockTags.PLANKS)
                || state.is(BlockTags.WOODEN_DOORS)
                || state.is(BlockTags.DOORS)
                || state.is(BlockTags.TRAPDOORS)
                || state.is(BlockTags.FENCES)
                || state.is(BlockTags.FENCE_GATES)
                || state.is(BlockTags.BEDS)
                || state.is(BlockTags.WOOL)
                || state.is(BlockTags.STAIRS)
                || state.is(BlockTags.SLABS)
                || state.is(BlockTags.WALLS)
                || state.is(Blocks.CHEST)
                || state.is(Blocks.TRAPPED_CHEST)
                || state.is(Blocks.BARREL)
                || state.is(Blocks.CRAFTING_TABLE)
                || state.is(Blocks.FURNACE)
                || state.is(Blocks.BLAST_FURNACE)
                || state.is(Blocks.SMOKER)
                || state.is(Blocks.CAMPFIRE)
                || state.is(Blocks.SOUL_CAMPFIRE)
                || state.is(Blocks.LANTERN)
                || state.is(Blocks.SOUL_LANTERN)
                || state.is(Blocks.TORCH)
                || state.is(Blocks.WALL_TORCH)
                || state.is(Blocks.DIRT_PATH)
                || state.is(Blocks.COBBLESTONE)
                || state.is(Blocks.MOSSY_COBBLESTONE)
                || state.is(Blocks.STONE_BRICKS)
                || state.is(Blocks.MOSSY_STONE_BRICKS)
                || state.is(Blocks.CRACKED_STONE_BRICKS)
                || state.is(Blocks.CHISELED_STONE_BRICKS)
                || state.is(Blocks.SMOOTH_STONE)
                || state.is(Blocks.GLASS)
                || state.is(Blocks.GLASS_PANE)
                || state.is(Blocks.LADDER)
                || state.is(Blocks.SMITHING_TABLE)
                || state.is(Blocks.LOOM)
                || state.is(Blocks.CARTOGRAPHY_TABLE)
                || state.is(Blocks.GRINDSTONE)
                || state.is(Blocks.COMPOSTER)
                || state.is(Blocks.BOOKSHELF)
                || state.is(Blocks.LECTERN)
                || state.is(Blocks.BREWING_STAND)
                || state.is(Blocks.CAULDRON)
                || state.is(Blocks.BELL)
                || state.is(Blocks.HAY_BLOCK);
    }
}
