package com.github.lxyan2333.bedrockminer.client.breaking

import com.github.lxyan2333.bedrockminer.blockId
import com.github.lxyan2333.bedrockminer.client.area.AreaRestriction
import com.github.lxyan2333.bedrockminer.client.config.Configs
import com.github.lxyan2333.bedrockminer.client.config.ListModeOption
import com.github.lxyan2333.bedrockminer.client.message.Messager
import com.github.lxyan2333.bedrockminer.client.network.ServerRules
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.launch
import net.minecraft.client.Minecraft
import net.minecraft.core.BlockPos
import net.minecraft.world.InteractionResult
import net.minecraft.world.level.block.state.BlockState

object BreakingFlowController {
    /**
     * All flows run on the client thread: they are started from the attack callback and resumed by
     * [ClientTickScheduler] from the client tick, so the unconfined dispatcher never leaves that thread.
     */
    private val job = SupervisorJob()
    val scope = CoroutineScope(Dispatchers.Unconfined + job)

    private val activeFlows = mutableSetOf<BreakingFlow>()

    /** Set while the mod itself breaks a block, so its own attacks don't start new flows. */
    var isInternalBreak = false

    val enabled: Boolean get() = Configs.Generic.ENABLED.booleanValue

    private var silentToggle = false

    fun onToggled(enabled: Boolean) {
        if (!enabled) cancelAllFlows()
        if (!silentToggle) Messager.actionBar(if (enabled) "Bedrock Miner enabled" else "Bedrock Miner disabled")
    }

    /** Turns the mod off without showing a message. */
    fun disableQuietly() {
        if (!enabled) return
        silentToggle = true
        try {
            Configs.Generic.ENABLED.booleanValue = false
        } finally {
            silentToggle = false
        }
    }

    fun isPositionProtected(pos: BlockPos): Boolean = activeFlows.any { it.approach?.occupies(pos) == true }

    /** Called when the player attacks a block. Returns FAIL to cancel the vanilla attack. */
    fun tryEnqueueBlock(pos: BlockPos): InteractionResult {
        val level = Minecraft.getInstance().level ?: return InteractionResult.PASS
        if (!enabled || isInternalBreak) return InteractionResult.PASS
        if (isPositionProtected(pos)) return InteractionResult.FAIL

        val state = level.getBlockState(pos)
        if (!isBlockAllowed(state)) return InteractionResult.PASS
        if (!AreaRestriction.isPositionAllowed(pos)) {
            Messager.actionBar("Block at ${pos.x}, ${pos.y}, ${pos.z} is outside the allowed mining area.")
            return InteractionResult.PASS
        }

        val flow = BreakingFlow(pos, state)
        activeFlows.add(flow)
        scope.launch {
            try {
                flow.execute()
            } finally {
                activeFlows.remove(flow)
            }
        }
        return InteractionResult.FAIL
    }

    /** Server rules first, then the client allow list, block list and default mode. */
    private fun isBlockAllowed(state: BlockState): Boolean {
        ServerRules.denialReason(state.block)?.let {
            Messager.actionBar(it)
            return false
        }
        val id = blockId(state.block)
        val name = state.block.name.string
        fun List<String>.matches() = any { it == id || it.equals(name, ignoreCase = true) }
        return when {
            Configs.Client.ALLOW_LIST.strings.matches() -> true
            Configs.Client.BLOCK_LIST.strings.matches() -> false
            else -> Configs.Client.listMode == ListModeOption.ALLOWED
        }
    }

    /** Stops all running flows without cleaning up the blocks they placed. */
    fun cancelAllFlows() {
        activeFlows.forEach { it.cleanUp = false }
        job.cancelChildren()
        activeFlows.clear()
    }
}
