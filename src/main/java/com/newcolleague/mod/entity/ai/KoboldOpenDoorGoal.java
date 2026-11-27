package com.newcolleague.mod.entity.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;

/**
 * Meta de IA para Kobolds: Permite abrir y atravesar cualquier tipo de puerta (madera, hierro, cobre, bambú, etc.)
 * y puertas de vallas (fence gates), excluyendo explícitamente cualquier tipo de trampilla (trapdoor).
 * Tras cruzar la puerta o valla, la cierra automáticamente para resguardar la seguridad de la aldea.
 */
public class KoboldOpenDoorGoal extends Goal {
    protected final Mob mob;
    protected BlockPos doorPos = BlockPos.ZERO;
    protected boolean hasDoor = false;
    private final boolean closeDoor;
    private int forgetTime = 0;
    private boolean passed = false;
    private float doorOpenDirX;
    private float doorOpenDirZ;

    public KoboldOpenDoorGoal(Mob mob, boolean closeDoor) {
        this.mob = mob;
        this.closeDoor = closeDoor;
    }

    /**
     * Valida si el bloque en dicha posición es una puerta o puerta de valla soportada.
     * Excluye estrictamente cualquier bloque de trampilla (TrapDoorBlock o etiqueta TRAPDOORS).
     */
    public static boolean isSupportedDoor(Level level, BlockPos pos) {
        if (!level.isLoaded(pos)) return false;
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof TrapDoorBlock || state.is(BlockTags.TRAPDOORS)) {
            return false;
        }
        return state.getBlock() instanceof DoorBlock || state.getBlock() instanceof FenceGateBlock;
    }

    protected boolean isOpen() {
        if (!this.hasDoor) return false;
        BlockState state = this.mob.level().getBlockState(this.doorPos);
        if (state.getBlock() instanceof DoorBlock && !(state.getBlock() instanceof TrapDoorBlock) && !state.is(BlockTags.TRAPDOORS)) {
            return state.getValue(DoorBlock.OPEN);
        }
        if (state.getBlock() instanceof FenceGateBlock) {
            return state.getValue(FenceGateBlock.OPEN);
        }
        this.hasDoor = false;
        return false;
    }

    protected void setOpen(boolean open) {
        if (this.hasDoor) {
            BlockState state = this.mob.level().getBlockState(this.doorPos);
            if (state.getBlock() instanceof DoorBlock door && !(state.getBlock() instanceof TrapDoorBlock) && !state.is(BlockTags.TRAPDOORS)) {
                door.setOpen(this.mob, this.mob.level(), state, this.doorPos, open);
            } else if (state.getBlock() instanceof FenceGateBlock) {
                if (state.getValue(FenceGateBlock.OPEN) != open) {
                    this.mob.level().setBlock(this.doorPos, state.setValue(FenceGateBlock.OPEN, open), 10);
                    this.mob.level().playSound(
                            null,
                            this.doorPos,
                            open ? SoundEvents.FENCE_GATE_OPEN : SoundEvents.FENCE_GATE_CLOSE,
                            SoundSource.BLOCKS,
                            1.0F,
                            this.mob.level().getRandom().nextFloat() * 0.1F + 0.9F
                    );
                    this.mob.level().gameEvent(
                            this.mob,
                            open ? GameEvent.BLOCK_OPEN : GameEvent.BLOCK_CLOSE,
                            this.doorPos
                    );
                }
            }
        }
    }

    @Override
    public boolean canUse() {
        if (!this.mob.isAlive()) {
            return false;
        }

        Path path = this.mob.getNavigation().getPath();
        if (path != null && !path.isDone()) {
            int maxIdx = Math.min(path.getNextNodeIndex() + 2, path.getNodeCount());
            for (int i = 0; i < maxIdx; ++i) {
                Node node = path.getNode(i);
                BlockPos nodePos = new BlockPos(node.x, node.y, node.z);
                BlockPos nodePosAbove = new BlockPos(node.x, node.y + 1, node.z);

                if (this.mob.distanceToSqr(node.x + 0.5D, this.mob.getY(), node.z + 0.5D) <= 4.0D) {
                    if (isSupportedDoor(this.mob.level(), nodePos)) {
                        this.doorPos = nodePos;
                        this.hasDoor = true;
                        return true;
                    }
                    if (isSupportedDoor(this.mob.level(), nodePosAbove)) {
                        this.doorPos = nodePosAbove;
                        this.hasDoor = true;
                        return true;
                    }
                }
            }
        }

        // Detección por colisión o proximidad directa
        BlockPos currentPos = this.mob.blockPosition();
        if (isSupportedDoor(this.mob.level(), currentPos)) {
            this.doorPos = currentPos;
            this.hasDoor = true;
            return true;
        }
        BlockPos abovePos = currentPos.above();
        if (isSupportedDoor(this.mob.level(), abovePos)) {
            this.doorPos = abovePos;
            this.hasDoor = true;
            return true;
        }

        if (this.mob.horizontalCollision) {
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                BlockPos facingPos = currentPos.relative(dir);
                if (isSupportedDoor(this.mob.level(), facingPos)) {
                    this.doorPos = facingPos;
                    this.hasDoor = true;
                    return true;
                }
                BlockPos facingAbove = facingPos.above();
                if (isSupportedDoor(this.mob.level(), facingAbove)) {
                    this.doorPos = facingAbove;
                    this.hasDoor = true;
                    return true;
                }
            }
        }

        return false;
    }

    @Override
    public boolean canContinueToUse() {
        return this.closeDoor && this.forgetTime > 0 && !this.passed;
    }

    @Override
    public void start() {
        this.passed = false;
        this.forgetTime = 30; // 1.5 segundos de margen para cruzar con comodidad
        this.setOpen(true);
        this.doorOpenDirX = (float) (this.doorPos.getX() + 0.5D - this.mob.getX());
        this.doorOpenDirZ = (float) (this.doorPos.getZ() + 0.5D - this.mob.getZ());
    }

    @Override
    public void stop() {
        if (this.closeDoor && this.hasDoor) {
            // Evitar cerrar la puerta si otra entidad viva está cruzando el marco en ese instante
            AABB doorBox = new AABB(this.doorPos).inflate(0.3D, 0.5D, 0.3D);
            boolean entityInDoorway = !this.mob.level().getEntitiesOfClass(LivingEntity.class, doorBox).isEmpty();
            if (!entityInDoorway) {
                this.setOpen(false);
            }
        }
        this.hasDoor = false;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        this.forgetTime--;
        float dx = (float) (this.doorPos.getX() + 0.5D - this.mob.getX());
        float dz = (float) (this.doorPos.getZ() + 0.5D - this.mob.getZ());
        float dot = this.doorOpenDirX * dx + this.doorOpenDirZ * dz;
        if (dot < 0.0F) {
            this.passed = true;
        }
    }
}
