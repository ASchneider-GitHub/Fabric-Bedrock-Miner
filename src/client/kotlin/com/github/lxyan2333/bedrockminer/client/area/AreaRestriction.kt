package com.github.lxyan2333.bedrockminer.client.area

import com.github.lxyan2333.bedrockminer.client.config.Configs
import net.minecraft.core.BlockPos
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3

object AreaRestriction {
    /** Parses `x1,y1,z1;x2,y2,z2` into the box of blocks between the two corners (inclusive). */
    fun parseArea(area: String): AABB? {
        val corners = area.split(";").map { corner -> corner.split(",").map { it.trim().toIntOrNull() ?: return null } }
        if (corners.size != 2 || corners.any { it.size != 3 }) return null
        val (a, b) = corners
        return AABB.encapsulatingFullBlocks(BlockPos(a[0], a[1], a[2]), BlockPos(b[0], b[1], b[2]))
    }

    fun configuredAreas(): List<AABB> = Configs.Area.AREAS.strings.mapNotNull(::parseArea)

    fun isPositionAllowed(pos: BlockPos): Boolean =
        !Configs.Area.ENABLED.booleanValue || configuredAreas().any { it.contains(Vec3.atCenterOf(pos)) }
}
