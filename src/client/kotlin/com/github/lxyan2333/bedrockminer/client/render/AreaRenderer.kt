package com.github.lxyan2333.bedrockminer.client.render

import com.github.lxyan2333.bedrockminer.BedrockMiner
import com.github.lxyan2333.bedrockminer.client.area.AreaRestriction
import com.github.lxyan2333.bedrockminer.client.config.Configs
import com.mojang.blaze3d.pipeline.RenderTarget
import com.mojang.renderpearl.api.buffers.GpuBufferSlice
import fi.dy.masa.malilib.interfaces.IRenderer
import fi.dy.masa.malilib.render.MaLiLibPipelines
import fi.dy.masa.malilib.render.RenderContext
import fi.dy.masa.malilib.render.RenderUtils
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.RenderBuffers
import net.minecraft.client.renderer.culling.Frustum
import net.minecraft.client.renderer.state.level.CameraRenderState
import net.minecraft.util.profiling.ProfilerFiller
import net.minecraft.world.phys.AABB
import org.joml.Vector4f

/** Draws the outlines of the allowed mining areas. */
object AreaRenderer : IRenderer {
    private const val MAX_DISTANCE = 64.0

    override fun onRenderWorldLast(
        fb: RenderTarget,
        cameraState: CameraRenderState,
        culling: Frustum,
        buffers: RenderBuffers,
        terrainFog: GpuBufferSlice,
        fogColor: Vector4f,
        profiler: ProfilerFiller,
    ) {
        if (!Configs.Area.ENABLED.booleanValue) return
        val eye = Minecraft.getInstance().player?.eyePosition ?: return

        profiler.push("bedrock_miner_area_restriction")
        for (area in AreaRestriction.configuredAreas()) {
            if (area.distanceToSqr(eye) <= MAX_DISTANCE * MAX_DISTANCE) renderOutline(area)
        }
        profiler.pop()
    }

    private fun renderOutline(area: AABB) {
        val box = area.move(RenderUtils.camPos().reverse())
        val pipeline = if (Configs.Area.HIDE_BOX_BEHIND_BLOCKS.booleanValue) {
            MaLiLibPipelines.DEBUG_LINES_MASA_SIMPLE_LEQUAL_DEPTH
        } else {
            MaLiLibPipelines.DEBUG_LINES_MASA_SIMPLE_NO_CULL
        }

        val ctx = RenderContext({ "bedrock-miner:area_restriction_outline" }, pipeline, 0)
        try {
            val buffer = ctx.builder
            RenderUtils.drawBoxAllEdgesBatchedLines(
                box.minX.toFloat(), box.minY.toFloat(), box.minZ.toFloat(),
                box.maxX.toFloat(), box.maxY.toFloat(), box.maxZ.toFloat(),
                Configs.Area.BOX_COLOR.color, Configs.Area.BOX_LINE_WIDTH.floatValue, buffer,
            )
            buffer.build()?.use { ctx.draw(it, false, true) }
        } catch (e: Exception) {
            BedrockMiner.logger.error("Failed to draw mining area outline", e)
        } finally {
            ctx.close()
        }
    }
}
