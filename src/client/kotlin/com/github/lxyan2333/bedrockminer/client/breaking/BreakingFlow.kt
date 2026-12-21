package com.github.lxyan2333.bedrockminer.client.breaking

import com.github.lxyan2333.bedrockminer.client.config.Configs
import com.github.lxyan2333.bedrockminer.client.message.Messager
import net.minecraft.client.Minecraft
import net.minecraft.core.BlockPos
import net.minecraft.world.item.Items
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.piston.PistonBaseBlock
import net.minecraft.world.level.block.state.BlockState

/**
 * Breaks one block:
 * 1. place a piston next to the target facing away from it, plus a redstone torch to power it;
 * 2. wait for the piston to extend;
 * 3. in a single tick, break the torch and the piston and place a new piston facing the target;
 * 4. the pending retraction pulls the new piston back, destroying the target block.
 */
class BreakingFlow(private val targetPos: BlockPos, private val targetState: BlockState) {
    var approach: Approach? = null
        private set

    var cleanUp = true

    suspend fun execute() {
        val level = Minecraft.getInstance().level ?: return
        if (level.getBlockState(targetPos) != targetState) return
        val name = targetState.block.name.string

        repeat(Configs.Generic.MAX_RETRIES.integerValue) {
            InventoryManager.missingRequirement()?.let {
                Messager.actionBar(it)
                return
            }

            val mode = Configs.Generic.approachMode
            val approach = Approach.findBest(level, targetPos, mode) ?: run {
                Messager.actionBar("Cannot find room to place the pistons for $name (mode: ${mode.displayName})")
                return
            }

            this.approach = approach
            try {
                if (attempt(level, approach)) {
                    Messager.actionBar("$name broken!")
                    return
                }
            } catch (_: OutOfRangeException) {
                Messager.actionBar("Out of range, retrying...")
            } finally {
                this.approach = null
                if (cleanUp) cleanup(level, approach)
            }
        }

        Messager.actionBar("Failed to break $name")
    }

    private suspend fun attempt(level: Level, approach: Approach): Boolean {
        approach.supportPos?.let { BlockPlacer.placeBlock(it, Configs.Generic.supportBlock.asItem()) }
        BlockPlacer.placeBlock(approach.torchPos, Items.REDSTONE_TORCH)
        approach.placePiston(approach.extendDir)

        val pistonState = { level.getBlockState(approach.pistonPos) }
        val extended = waitFor { pistonState().let { it.`is`(Blocks.PISTON) && it.getValue(PistonBaseBlock.EXTENDED) } }
        if (!extended) return false

        approach.placePiston(approach.pushDir) {
            BlockBreaker.breakBlock(approach.torchPos)
            BlockBreaker.breakBlock(approach.pistonPos)
        }

        // The retraction turns the new piston back into a retracted piston facing extendDir.
        waitFor { !pistonState().`is`(Blocks.MOVING_PISTON) }
        waitFor {
            pistonState().let {
                it.`is`(Blocks.PISTON) && !it.getValue(PistonBaseBlock.EXTENDED) &&
                    it.getValue(PistonBaseBlock.FACING) == approach.extendDir
            }
        }

        return level.getBlockState(targetPos) != targetState
    }

    /** Breaks the piston, torch and support block, then waits for them to disappear. */
    private suspend fun cleanup(level: Level, approach: Approach) {
        val placed = listOfNotNull(approach.pistonPos, approach.torchPos, approach.supportPos)
        try {
            placed.filterNot { level.getBlockState(it).canBeReplaced() }.forEach { BlockBreaker.breakBlock(it) }
        } catch (_: OutOfRangeException) {
        }
        waitFor { placed.all { level.getBlockState(it).canBeReplaced() } }
    }

    private suspend fun waitFor(condition: () -> Boolean): Boolean {
        repeat(Configs.Generic.WAIT_TICKS.integerValue) {
            if (condition()) return true
            ClientTickScheduler.awaitTicks(1)
        }
        return condition()
    }
}
