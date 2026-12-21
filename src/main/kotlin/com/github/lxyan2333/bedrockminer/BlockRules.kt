package com.github.lxyan2333.bedrockminer

import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.Identifier
import net.minecraft.world.level.block.Block

/** What to do with blocks that are in neither the allow list nor the block list. */
enum class ListMode {
    BLOCKED, ALLOWED;

    companion object {
        fun parse(value: String): ListMode? = entries.firstOrNull { it.name.equals(value, ignoreCase = true) }
    }
}

/**
 * Blocks that can never be broken on a server unless that server runs this mod and explicitly allows them.
 */
val SPECIAL_BLOCKS = setOf(
    "minecraft:barrier",
    "minecraft:command_block",
    "minecraft:chain_command_block",
    "minecraft:repeating_command_block",
    "minecraft:structure_block",
    "minecraft:structure_void",
    "minecraft:jigsaw",
)

fun blockId(block: Block): String = BuiltInRegistries.BLOCK.getKey(block).toString()

fun blockById(id: String): Block? =
    Identifier.tryParse(id)?.let { BuiltInRegistries.BLOCK.getOptional(it).orElse(null) }
