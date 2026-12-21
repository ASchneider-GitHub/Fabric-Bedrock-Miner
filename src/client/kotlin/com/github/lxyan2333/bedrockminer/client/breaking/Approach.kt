package com.github.lxyan2333.bedrockminer.client.breaking

import com.github.lxyan2333.bedrockminer.client.config.ApproachMode
import com.github.lxyan2333.bedrockminer.client.config.Configs
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import net.minecraft.client.Minecraft
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.ClipContext
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.RedstoneWallTorchBlock
import net.minecraft.world.level.block.piston.PistonBaseBlock
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3

/**
 * Where to put the piston, torch and (optional) support block to break [targetPos].
 *
 * The piston sits on the [face] side of the target and first extends in [extendDir] (away from the
 * target); it is then replaced by a piston facing [pushDir] (into the target).
 */
class Approach(
    private val mode: ApproachMode,
    val targetPos: BlockPos,
    private val face: Direction,
    val extendDir: Direction,
    val torchPos: BlockPos,
    val supportPos: BlockPos?,
) {
    val pistonPos: BlockPos = targetPos.relative(face)
    val pushDir: Direction = face.opposite
    private val extendPos: BlockPos = pistonPos.relative(extendDir)

    fun occupies(pos: BlockPos) = pos == pistonPos || pos == torchPos || pos == supportPos || pos == extendPos || pos == targetPos

    /** Places a piston facing [direction] at [pistonPos], running [beforePlacing] right before the placement. */
    suspend fun placePiston(direction: Direction, beforePlacing: suspend () -> Unit = {}) {
        when (mode) {
            ApproachMode.VANILLA_FAST -> {
                beforePlacing()
                BlockPlacer.placePistonVanilla(pistonPos, direction)
            }
            ApproachMode.CARPET_ACCURATE -> {
                beforePlacing()
                BlockPlacer.placePistonCarpet(pistonPos, direction)
            }
            // The server only picks up a new yaw when the player entity ticks, so send the rotation
            // first and keep it forced on outgoing movement packets until the piston is placed.
            ApproachMode.VANILLA_ALL_DIRECTION -> rotationLock.withLock {
                try {
                    BlockPlacer.forcedRotation = BlockPlacer.sendRotation(direction)
                    ClientTickScheduler.awaitTicks(Configs.Server.WAIT_PLAYER_TICKS.integerValue)
                    beforePlacing()
                    BlockPlacer.placePistonVanilla(pistonPos, direction)
                } finally {
                    BlockPlacer.forcedRotation = null
                }
            }
        }
    }

    /** Lower is better; `null` means this approach can't be used. */
    private fun quality(level: Level, player: Player): Int? {
        val used = listOfNotNull(pistonPos, torchPos, supportPos)
        if (used.any { BreakingFlowController.isPositionProtected(it) || !player.isWithinBlockInteractionRange(it, 0.0) }) return null
        if (used.any { !canSeeAnyFace(level, player, it) }) return null
        if (!canPlace(player, pistonPos, Blocks.PISTON)) return null
        if (!level.getBlockState(extendPos).canBeReplaced() || BreakingFlowController.isPositionProtected(extendPos)) return null
        if (!level.getBlockState(torchPos).canBeReplaced()) return null
        if (supportPos == null && !torchCanSurvive(level, torchPos)) return null
        if (supportPos != null && !canPlace(player, supportPos, Configs.Generic.supportBlock)) return null

        return when {
            // Already powered (e.g. quasi-connectivity): the piston would extend at the wrong time.
            (Blocks.PISTON as PistonBaseBlock).getNeighborSignal(level, pistonPos, pushDir) -> 3
            player.boundingBox.intersects(AABB(extendPos)) -> 2
            supportPos != null -> 1
            else -> 0
        }
    }

    companion object {
        private val rotationLock = Mutex()
        private val VERTICAL = listOf(Direction.UP, Direction.DOWN)

        fun findBest(level: Level, targetPos: BlockPos, mode: ApproachMode): Approach? {
            val player = Minecraft.getInstance().player ?: return null
            val eye = player.eyePosition
            fun distance(pos: BlockPos) = eye.distanceTo(Vec3.atCenterOf(pos))

            val dirs = if (mode == ApproachMode.VANILLA_FAST) VERTICAL else Direction.entries
            // Try the nearest face last: that is usually the one the player is standing at or looking through.
            val faces = dirs.sortedBy { distance(targetPos.relative(it)) }.take(5)
                .let { if (it.size > 2) it.drop(1) + it.first() else it }

            val fallbacks = arrayOfNulls<Approach>(4)
            for (face in faces) {
                val pistonPos = targetPos.relative(face)
                if (!level.getBlockState(pistonPos).canBeReplaced()) continue

                for (extendDir in dirs.sortedByDescending { distance(pistonPos.relative(it)) }) {
                    val extendPos = pistonPos.relative(extendDir)
                    if (!level.getBlockState(extendPos).canBeReplaced()) continue
                    // Rejects positions where the piston head would leave the world (height limit, border).
                    if (!PistonBaseBlock.isPushable(Blocks.STONE.defaultBlockState(), level, pistonPos, extendDir, true, extendDir)) continue

                    for (torchDir in Direction.Plane.HORIZONTAL.sortedBy { distance(pistonPos.relative(it)) }) {
                        val torchPos = pistonPos.relative(torchDir)
                        if (torchPos == extendPos || !level.getBlockState(torchPos).canBeReplaced()) continue

                        for (supportPos in listOf(null, torchPos.below())) {
                            val approach = Approach(mode, targetPos, face, extendDir, torchPos, supportPos)
                            when (val q = approach.quality(level, player)) {
                                null -> {}
                                0 -> return approach
                                else -> if (fallbacks[q] == null) fallbacks[q] = approach
                            }
                        }
                    }
                }
            }
            return fallbacks.firstOrNull { it != null }
        }

        private fun canSeeAnyFace(level: Level, player: Player, pos: BlockPos): Boolean =
            Direction.entries.any { face ->
                val faceCenter = Vec3.atCenterOf(pos).add(face.stepX * 0.49, face.stepY * 0.49, face.stepZ * 0.49)
                val hit = level.clip(ClipContext(player.eyePosition, faceCenter, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player))
                hit.type == HitResult.Type.MISS || hit.blockPos == pos
            }

        private fun canPlace(player: Player, pos: BlockPos, block: Block): Boolean {
            val item = block.asItem() as? BlockItem ?: return false
            val ctx = BlockPlaceContext(
                player, InteractionHand.MAIN_HAND, ItemStack(block),
                BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false),
            )
            return item.canPlace(ctx, block.defaultBlockState())
        }

        private fun torchCanSurvive(level: Level, pos: BlockPos): Boolean =
            Blocks.REDSTONE_TORCH.defaultBlockState().canSurvive(level, pos) ||
                Direction.Plane.HORIZONTAL.any {
                    Blocks.REDSTONE_WALL_TORCH.defaultBlockState().setValue(RedstoneWallTorchBlock.FACING, it).canSurvive(level, pos)
                }
    }
}
