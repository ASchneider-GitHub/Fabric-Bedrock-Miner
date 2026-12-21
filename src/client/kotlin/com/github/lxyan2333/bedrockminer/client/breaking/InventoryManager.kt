package com.github.lxyan2333.bedrockminer.client.breaking

import com.github.lxyan2333.bedrockminer.client.config.Configs
import net.minecraft.client.Minecraft
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.registries.Registries
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket
import net.minecraft.tags.FluidTags
import net.minecraft.world.effect.MobEffectUtil
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.inventory.ContainerInput
import net.minecraft.world.inventory.InventoryMenu
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.enchantment.EnchantmentHelper
import net.minecraft.world.item.enchantment.Enchantments
import net.minecraft.world.level.block.Blocks
import kotlin.math.pow

object InventoryManager {
    /** A piston (hardness 1.5) breaks instantly once the destroy speed exceeds 1.5 * 30. */
    private const val INSTANT_MINE_SPEED = 45f

    /** Inventory slots 0-8 are the hotbar and 9-35 the main inventory; they map 1:1 to InventoryMenu slots 9-35. */
    private val MAIN_SLOTS = 0 until Inventory.INVENTORY_SIZE

    private val player: LocalPlayer? get() = Minecraft.getInstance().player

    /** Puts a stack of [item] in the off hand. Returns false if the player has none. */
    fun moveToOffhand(item: Item): Boolean {
        val player = player ?: return false
        if (player.offhandItem.`is`(item)) return true
        val slot = MAIN_SLOTS.firstOrNull { player.inventory.getItem(it).`is`(item) } ?: return false
        swap(player, slot, Inventory.SLOT_OFFHAND)
        return true
    }

    /** Selects a tool that can mine pistons instantly (or the fastest one, if the instant-mine check is skipped). */
    suspend fun selectPistonBreakingTool(): Boolean {
        val player = player ?: return false
        val inventory = player.inventory
        if (destroySpeed(player, inventory.selectedItem) > INSTANT_MINE_SPEED) return true

        val slot = if (Configs.Generic.SKIP_INSTANT_MINE_CHECK.booleanValue) {
            MAIN_SLOTS.maxByOrNull { destroySpeed(player, inventory.getItem(it)) }
        } else {
            MAIN_SLOTS.firstOrNull { destroySpeed(player, inventory.getItem(it)) > INSTANT_MINE_SPEED }
        } ?: return false

        if (Inventory.isHotbarSlot(slot)) {
            inventory.selectedSlot = slot
        } else {
            val hotbarSlot = inventory.suitableHotbarSlot
            swap(player, slot, hotbarSlot)
            inventory.selectedSlot = hotbarSlot
        }
        Minecraft.getInstance().connection?.send(ServerboundSetCarriedItemPacket(inventory.selectedSlot))
        // The server applies the tool's attributes (e.g. Efficiency) on the next player tick.
        ClientTickScheduler.awaitTicks(Configs.Server.WAIT_PLAYER_TICKS.integerValue)
        return true
    }

    /** Returns a message describing what's missing to start breaking, or `null` if ready. */
    fun missingRequirement(): String? {
        val mc = Minecraft.getInstance()
        val gameMode = mc.gameMode ?: return "Not in game"
        val player = player ?: return "Not in game"
        val inventory = player.inventory
        val supportBlock = Configs.Generic.supportBlock

        return when {
            !gameMode.playerMode.isSurvival -> "Survival mode only!"
            inventory.countItem(Items.PISTON) < 2 -> "Need at least 2 pistons!"
            inventory.countItem(Items.REDSTONE_TORCH) < 1 -> "Need a redstone torch!"
            inventory.countItem(supportBlock.asItem()) < 1 -> "Need ${supportBlock.name.string}!"
            !Configs.Generic.SKIP_INSTANT_MINE_CHECK.booleanValue &&
                MAIN_SLOTS.none { destroySpeed(player, inventory.getItem(it)) > INSTANT_MINE_SPEED } ->
                "Cannot instantly mine pistons! Need an Efficiency V pickaxe and Haste II."
            else -> null
        }
    }

    /** Swaps inventory slot [slot] with hotbar/off-hand slot [target] via a container click. */
    private fun swap(player: LocalPlayer, slot: Int, target: Int) {
        val menuSlot = if (Inventory.isHotbarSlot(slot)) InventoryMenu.USE_ROW_SLOT_START + slot else slot
        Minecraft.getInstance().gameMode
            ?.handleContainerInput(player.inventoryMenu.containerId, menuSlot, target, ContainerInput.SWAP, player)
    }

    /** Mirrors `Player.getDestroySpeed` for pistons, but for any stack rather than only the held one. */
    private fun destroySpeed(player: LocalPlayer, stack: ItemStack): Float {
        if (stack.isEmpty) return 0f
        val piston = Blocks.PISTON.defaultBlockState()
        var speed = stack.getDestroySpeed(piston)

        if (speed > 1f) {
            val efficiency = player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.EFFICIENCY)
            val level = EnchantmentHelper.getItemEnchantmentLevel(efficiency, stack)
            if (level > 0) speed += level * level + 1
        }
        if (MobEffectUtil.hasDigSpeed(player)) {
            speed *= 1f + (MobEffectUtil.getDigSpeedAmplification(player) + 1) * 0.2f
        }
        player.getEffect(MobEffects.MINING_FATIGUE)?.let {
            speed *= 0.3.pow(it.amplifier + 1).toFloat()
        }
        speed *= player.getAttributeValue(Attributes.BLOCK_BREAK_SPEED).toFloat()
        if (player.isEyeInFluid(FluidTags.WATER)) {
            speed *= player.getAttributeValue(Attributes.SUBMERGED_MINING_SPEED).toFloat()
        }
        if (!player.onGround()) speed /= 5f
        return speed
    }
}
