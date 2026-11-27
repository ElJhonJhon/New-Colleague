package com.newcolleague.mod.entity.ai;

import com.newcolleague.mod.entity.KoboldGirlEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;

/**
 * Evaluador de nodos: penaliza fuertemente nodos junto a caídas de más de 2 bloques,
 * prioriza caminar por Dirt Path frente a terrenos normales, permite el uso fluido
 * bidireccional (subida y bajada) de escaleras de mano (Ladders / Climbables) y escalones (Stairs),
 * y habilita el paso por puertas y puertas de vallas (Fence Gates).
 */
public class KoboldNodeEvaluator extends WalkNodeEvaluator {
    @Override
    public Node getStart() {
        if (this.currentContext != null) {
            BlockPos pos = this.mob.blockPosition();
            BlockState state = this.currentContext.getBlockState(pos);
            BlockState belowState = this.currentContext.getBlockState(pos.below());
            if (this.mob.onClimbable() || state.is(BlockTags.CLIMBABLE) || belowState.is(BlockTags.CLIMBABLE)) {
                int startY = state.is(BlockTags.CLIMBABLE) ? pos.getY() : Mth.floor(this.mob.getY() + 0.25D);
                Node startNode = this.getNode(pos.getX(), startY, pos.getZ());
                startNode.type = PathType.WALKABLE;
                startNode.costMalus = 0.0F;
                return startNode;
            }
        }
        return super.getStart();
    }

    @Override
    public PathType getPathTypeOfMob(PathfindingContext context, int x, int y, int z, Mob mob) {
        BlockPos checkPos = new BlockPos(x, y, z);
        BlockState state = context.level().getBlockState(checkPos);
        BlockState belowState = context.level().getBlockState(checkPos.below());

        // Escaleras de mano (Ladders / Climbable) y escaleras de bloques (Stairs): siempre transitables
        if (state.is(BlockTags.CLIMBABLE) || belowState.is(BlockTags.CLIMBABLE)) {
            BlockState aboveState = context.level().getBlockState(checkPos.above());
            if (!aboveState.is(BlockTags.CLIMBABLE) && !aboveState.getCollisionShape(context.level(), checkPos.above()).isEmpty()) {
                return PathType.BLOCKED;
            }
            return PathType.WALKABLE;
        }
        if (state.is(BlockTags.STAIRS) || belowState.is(BlockTags.STAIRS)) {
            return PathType.WALKABLE;
        }

        // Habilitar puertas de todo tipo (madera, hierro, cobre, etc.) y puertas de vallas (Fence Gates), excluyendo trampillas
        boolean isDoor = state.getBlock() instanceof DoorBlock && !(state.getBlock() instanceof TrapDoorBlock) && !state.is(BlockTags.TRAPDOORS);
        boolean isFenceGate = state.getBlock() instanceof FenceGateBlock;
        if (isDoor || isFenceGate) {
            if (this.canOpenDoors() && this.canPassDoors()) {
                return PathType.WALKABLE_DOOR;
            }
        }

        PathType type = super.getPathTypeOfMob(context, x, y, z, mob);
        if (type == PathType.DOOR_IRON_CLOSED || type == PathType.DOOR_WOOD_CLOSED || type == PathType.FENCE) {
            if (isDoor || isFenceGate) {
                if (this.canOpenDoors() && this.canPassDoors()) {
                    return PathType.WALKABLE_DOOR;
                }
            }
            boolean belowIsDoor = belowState.getBlock() instanceof DoorBlock && !(belowState.getBlock() instanceof TrapDoorBlock) && !belowState.is(BlockTags.TRAPDOORS);
            boolean belowIsFenceGate = belowState.getBlock() instanceof FenceGateBlock;
            if (belowIsDoor || belowIsFenceGate) {
                if (this.canOpenDoors() && this.canPassDoors()) {
                    return PathType.WALKABLE_DOOR;
                }
            }
        }

        if (type == PathType.WALKABLE) {
            // Si el nodo está pegado a un desnivel de más de 2 bloques, clasificarlo como DAMAGE_CAUTIOUS
            // para que el pathfinder aplique el malus alto y busque una ruta más alejada del borde
            if (KoboldGirlEntity.isNearDangerousDrop(context.level(), checkPos, 1)) {
                return PathType.DAMAGE_CAUTIOUS;
            }
        }
        return type;
    }

    @Override
    public int getNeighbors(Node[] output, Node node) {
        int count = super.getNeighbors(output, node);
        if (this.currentContext == null) return count;

        BlockGetter level = this.currentContext.level();
        BlockPos currentPos = new BlockPos(node.x, node.y, node.z);
        BlockState currentState = level.getBlockState(currentPos);
        boolean currentIsClimbable = currentState.is(BlockTags.CLIMBABLE);

        // 1. Subir por escalera (Y + 1): si el bloque actual es escalera o el superior es escalera
        BlockPos abovePos = currentPos.above();
        BlockState aboveState = level.getBlockState(abovePos);
        if ((aboveState.is(BlockTags.CLIMBABLE) || currentIsClimbable)
                && (aboveState.is(BlockTags.CLIMBABLE) || aboveState.getCollisionShape(level, abovePos).isEmpty())) {
            BlockPos headPos = abovePos.above();
            BlockState headState = level.getBlockState(headPos);
            if (headState.is(BlockTags.CLIMBABLE) || headState.getCollisionShape(level, headPos).isEmpty()) {
                if (count < output.length) {
                    Node upNode = this.getNode(node.x, node.y + 1, node.z);
                    if (upNode != null && !upNode.closed) {
                        upNode.type = PathType.WALKABLE;
                        upNode.costMalus = 0.5F;
                        output[count++] = upNode;
                    }
                }
            }
        }

        // 2. Bajar por escalera (Y - 1): si el bloque inferior es escalera o el actual es escalera
        BlockPos belowPos = currentPos.below();
        BlockState belowState = level.getBlockState(belowPos);
        if ((belowState.is(BlockTags.CLIMBABLE) || currentIsClimbable)
                && (belowState.is(BlockTags.CLIMBABLE) || belowState.getCollisionShape(level, belowPos).isEmpty())) {
            if (count < output.length) {
                Node downNode = this.getNode(node.x, node.y - 1, node.z);
                if (downNode != null && !downNode.closed) {
                    downNode.type = PathType.WALKABLE;
                    downNode.costMalus = 0.5F;
                    output[count++] = downNode;
                }
            }
        }

        return count;
    }

    @Override
    protected Node findAcceptedNode(int x, int y, int z, int jumpSize, double nodeHeight, Direction travelDirection, PathType blockPathTypeCurrent) {
        Node node = super.findAcceptedNode(x, y, z, jumpSize, nodeHeight, travelDirection, blockPathTypeCurrent);
        if (node != null && node.costMalus >= 0.0F) {
            // Si el nodo no es un peligro grave (malus < 16.0F)
            if (node.costMalus < 16.0F && this.currentContext != null) {
                BlockGetter level = this.currentContext.level();
                BlockPos nodePos = new BlockPos(node.x, node.y, node.z);
                BlockPos groundPos = new BlockPos(node.x, node.y - 1, node.z);
                BlockState nodeBlock = level.getBlockState(nodePos);
                BlockState groundBlock = level.getBlockState(groundPos);

                // Nodos en escaleras de mano y escalones: coste bajo para incentivar su uso fluido
                if (nodeBlock.is(BlockTags.CLIMBABLE) || groundBlock.is(BlockTags.CLIMBABLE)
                        || nodeBlock.is(BlockTags.STAIRS) || groundBlock.is(BlockTags.STAIRS)) {
                    node.costMalus = 0.5F;
                    return node;
                }

                // Nodos en puertas transitables: coste neutro para permitir el paso fluido por cualquier puerta
                if (node.type == PathType.WALKABLE_DOOR || node.type == PathType.DOOR_OPEN) {
                    node.costMalus = 0.0F;
                    return node;
                }

                // Evitar caminar o subirse encima de las camas (preferir rodearlas por el suelo)
                if (nodeBlock.getBlock() instanceof BedBlock || groundBlock.getBlock() instanceof BedBlock) {
                    node.costMalus += 8.0F;
                }

                boolean isPath = groundBlock.is(Blocks.DIRT_PATH) || nodeBlock.is(Blocks.DIRT_PATH);

                if (!isPath) {
                    // Terreno normal fuera del Dirt Path (hierba, tierra, roca):
                    // Añadir coste adicional de +2.0F para que A* priorice fuertemente los Dirt Path
                    node.costMalus += 2.0F;
                }
            }
        }
        return node;
    }
}
