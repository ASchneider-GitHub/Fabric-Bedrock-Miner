package com.github.lxyan2333.bedrockminer.client.breaking

import com.github.lxyan2333.bedrockminer.client.config.Configs
import kotlinx.coroutines.launch
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.chunk.RenderRegionCache
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction

object BlockBreaker {
    private val pendingUpdates = mutableSetOf<BlockPos>()

    suspend fun breakBlock(pos: BlockPos) {
        requireInRange(pos)
        InventoryManager.selectPistonBreakingTool()
        val gameMode = Minecraft.getInstance().gameMode ?: return
        BreakingFlowController.isInternalBreak = true
        try {
            gameMode.startDestroyBlock(pos, Direction.UP)
        } finally {
            BreakingFlowController.isInternalBreak = false
            if (Configs.Generic.REMOVE_GHOST_BLOCKS.booleanValue) pendingUpdates.add(pos)
        }
    }

    /**
     * Rebuilds the render sections of recently broken blocks. Without this, blocks broken during
     * the one-tick piston trick sometimes stay visible on the client. The root cause is unknown;
     * recompiling the sections a couple of ticks later reliably clears them.
     */
    fun removeGhostBlocks() {
        if (pendingUpdates.isEmpty()) return
        val mc = Minecraft.getInstance()
        val level = mc.level
        val viewArea = mc.levelRenderer.viewArea()
        val sections = if (level != null && viewArea != null) {
            pendingUpdates.mapNotNull { viewArea.getRenderSectionAt(it) }.distinct()
        } else {
            emptyList()
        }
        pendingUpdates.clear()
        if (sections.isEmpty()) return

        BreakingFlowController.scope.launch {
            ClientTickScheduler.awaitTicks(2)
            val cache = RenderRegionCache()
            for (section in sections) {
                section.compileAsync(cache.createRegion(level!!, section.sectionNode))
            }
        }
    }
}
