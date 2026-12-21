package com.github.lxyan2333.bedrockminer.client.breaking

import net.minecraft.client.Minecraft
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket
import net.minecraft.world.InteractionHand
import net.minecraft.world.item.Item
import net.minecraft.world.item.Items
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.Vec3

class OutOfRangeException(pos: BlockPos) : Exception("Block at $pos is out of interaction range")

fun requireInRange(pos: BlockPos) {
    val player = Minecraft.getInstance().player ?: return
    if (!player.isWithinBlockInteractionRange(pos, 0.0)) throw OutOfRangeException(pos)
}

/** Blocks are placed from the off hand so the main hand can keep the pickaxe. */
object BlockPlacer {
    /**
     * While set, every outgoing movement packet carries this (yaw, pitch); see `ServerboundMovePlayerPacketMixin`.
     */
    @JvmField
    var forcedRotation: Pair<Float, Float>? = null

    fun placeBlock(pos: BlockPos, item: Item) {
        requireInRange(pos)
        if (!InventoryManager.moveToOffhand(item)) return
        useOffhandOn(BlockHitResult(Vec3.atBottomCenterOf(pos), Direction.DOWN, pos, false))
    }

    /** Places a piston facing [direction] by making the player look the opposite way. */
    fun placePistonVanilla(pos: BlockPos, direction: Direction) {
        requireInRange(pos)
        if (!InventoryManager.moveToOffhand(Items.PISTON)) return
        val hitVec = Vec3.atCenterOf(pos).add(-direction.stepX * 0.5, -direction.stepY * 0.5, -direction.stepZ * 0.5)
        sendRotation(direction)
        withClientRotation(direction) { useOffhandOn(BlockHitResult(hitVec, direction, pos, false)) }
    }

    /**
     * Carpet's accurate block placement protocol: the facing is encoded in the hit X coordinate as
     * `pos.x + 2 + direction.ordinal * 2`, which the server decodes to override the facing.
     */
    fun placePistonCarpet(pos: BlockPos, direction: Direction) {
        requireInRange(pos)
        if (!InventoryManager.moveToOffhand(Items.PISTON)) return
        val hitVec = Vec3(pos.x + 2 + direction.ordinal * 2.0, pos.y.toDouble(), pos.z.toDouble())
        withClientRotation(direction) { useOffhandOn(BlockHitResult(hitVec, direction, pos, false)) }
    }

    /** Tells the server the player looks so that a piston placed now faces [direction]. */
    fun sendRotation(direction: Direction): Pair<Float, Float> {
        val rotation = rotationFor(direction)
        val mc = Minecraft.getInstance()
        val player = mc.player ?: return rotation
        mc.connection?.send(ServerboundMovePlayerPacket.Rot(rotation.first, rotation.second, player.onGround(), player.horizontalCollision))
        return rotation
    }

    /** Pistons face the opposite of where the player looks: (yaw, pitch) that makes one face [direction]. */
    private fun rotationFor(direction: Direction): Pair<Float, Float> = when (direction) {
        Direction.UP -> 0f to 90f
        Direction.DOWN -> 0f to -90f
        Direction.NORTH -> 0f to 0f
        Direction.SOUTH -> 180f to 0f
        Direction.WEST -> -90f to 0f
        Direction.EAST -> 90f to 0f
    }

    /** Temporarily rotates the client player too, so the client-side prediction places the same facing. */
    private inline fun withClientRotation(direction: Direction, action: () -> Unit) {
        val player = Minecraft.getInstance().player ?: return
        val (oldX, oldY, oldHead) = Triple(player.xRot, player.yRot, player.yHeadRot)
        val (yaw, pitch) = rotationFor(direction)
        try {
            player.xRot = pitch
            player.yRot = yaw
            player.yHeadRot = yaw
            action()
        } finally {
            player.xRot = oldX
            player.yRot = oldY
            player.yHeadRot = oldHead
        }
    }

    private fun useOffhandOn(hit: BlockHitResult) {
        val mc = Minecraft.getInstance()
        val player = mc.player ?: return
        mc.gameMode?.useItemOn(player, InteractionHand.OFF_HAND, hit)
    }
}
