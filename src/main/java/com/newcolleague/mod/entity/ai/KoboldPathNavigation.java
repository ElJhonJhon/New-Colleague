package com.newcolleague.mod.entity.ai;

import com.newcolleague.mod.entity.KoboldGirlEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;

/**
 * Navegación adaptada: descarta destinos inestables o cercanos a precipicios y peligros,
 * permite actualizar el camino durante la escalada vertical (ascenso y descenso)
 * y exige precisión vertical al atravesar nodos de escaleras de mano.
 */
public class KoboldPathNavigation extends GroundPathNavigation {
    public KoboldPathNavigation(Mob mob, Level level) {
        super(mob, level);
        this.setCanOpenDoors(true);
    }

    @Override
    protected PathFinder createPathFinder(int maxVisitedNodes) {
        this.nodeEvaluator = new KoboldNodeEvaluator();
        this.nodeEvaluator.setCanOpenDoors(true);
        this.nodeEvaluator.setCanPassDoors(true);
        return new PathFinder(this.nodeEvaluator, Math.max(maxVisitedNodes, 2048));
    }

    @Override
    protected boolean canUpdatePath() {
        if (super.canUpdatePath()) {
            return true;
        }
        BlockPos pos = this.mob.blockPosition();
        return this.mob.onClimbable()
                || this.level.getBlockState(pos).is(BlockTags.CLIMBABLE)
                || this.level.getBlockState(pos.below()).is(BlockTags.CLIMBABLE);
    }

    public boolean isClimbingOrTargetingLadder() {
        BlockPos pos = this.mob.blockPosition();
        if (this.mob.onClimbable()
                || this.level.getBlockState(pos).is(BlockTags.CLIMBABLE)
                || this.level.getBlockState(pos.below()).is(BlockTags.CLIMBABLE)) {
            return true;
        }
        if (this.path != null && !this.path.isDone()) {
            Node next = this.path.getNextNode();
            if (next != null) {
                BlockPos nextPos = next.asBlockPos();
                return this.level.getBlockState(nextPos).is(BlockTags.CLIMBABLE)
                        || this.level.getBlockState(nextPos.below()).is(BlockTags.CLIMBABLE);
            }
        }
        return false;
    }

    @Override
    public float getMaxVerticalDistanceToWaypoint() {
        if (this.isClimbingOrTargetingLadder()) {
            return 0.18F;
        }
        return super.getMaxVerticalDistanceToWaypoint();
    }

    @Override
    public boolean canCutCorner(PathType pathType) {
        if (this.isClimbingOrTargetingLadder()) {
            return false;
        }
        return super.canCutCorner(pathType);
    }

    @Override
    protected double getGroundY(Vec3 target) {
        BlockPos blockPos = BlockPos.containing(target);
        if (this.level.getBlockState(blockPos).is(BlockTags.CLIMBABLE)
                || this.level.getBlockState(blockPos.below()).is(BlockTags.CLIMBABLE)) {
            return target.y;
        }
        return super.getGroundY(target);
    }

    @Override
    public boolean isStableDestination(BlockPos pos) {
        if (this.level.getBlockState(pos).is(BlockTags.CLIMBABLE) || this.level.getBlockState(pos.below()).is(BlockTags.CLIMBABLE)
                || this.level.getBlockState(pos).is(BlockTags.STAIRS) || this.level.getBlockState(pos.below()).is(BlockTags.STAIRS)) {
            return true;
        }
        if (!super.isStableDestination(pos)) {
            return false;
        }
        if (KoboldGirlEntity.isNearDangerousDrop(this.level, pos, 1)) {
            return false;
        }
        if (KoboldGirlEntity.isNearHazard(this.level, pos, 1)) {
            return false;
        }
        return true;
    }
}
