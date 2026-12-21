package com.github.lxyan2333.bedrockminer.client.network

import com.github.lxyan2333.bedrockminer.ListMode
import com.github.lxyan2333.bedrockminer.SPECIAL_BLOCKS
import com.github.lxyan2333.bedrockminer.blockById
import com.github.lxyan2333.bedrockminer.blockId
import com.github.lxyan2333.bedrockminer.client.config.Configs
import com.github.lxyan2333.bedrockminer.client.config.ListModeOption
import com.github.lxyan2333.bedrockminer.client.message.Messager
import com.github.lxyan2333.bedrockminer.network.ConfigSyncPayload
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.minecraft.client.Minecraft
import net.minecraft.world.level.block.Block

/** Block rules received from a server running this mod. `null` while the server doesn't have it. */
object ServerRules {
    private var current: ConfigSyncPayload? = null

    fun register() {
        ClientPlayNetworking.registerGlobalReceiver(ConfigSyncPayload.TYPE) { payload, _ -> onSync(payload) }
    }

    fun reset() {
        current = null
        showInConfig(emptySet(), emptySet(), ListMode.BLOCKED)
    }

    /** Returns why the server forbids breaking [block], or `null` if it is allowed. */
    fun denialReason(block: Block): String? {
        // In singleplayer the player owns the world, so no server restrictions apply.
        if (Minecraft.getInstance().hasSingleplayerServer()) return null

        val id = blockId(block)
        val name = block.name.string
        val rules = current
        return when {
            rules == null && id in SPECIAL_BLOCKS ->
                "$name is restricted because the server does not have Bedrock Miner installed."
            rules == null -> null
            id in rules.blockList -> "$name is blocked by the server's Bedrock Miner config."
            id !in rules.allowList && ListMode.parse(rules.blockListMode) == ListMode.BLOCKED ->
                "$name is not allowed by the server's Bedrock Miner config."
            else -> null
        }
    }

    private fun onSync(payload: ConfigSyncPayload) {
        if (payload.protocolVersion != ConfigSyncPayload.PROTOCOL_VERSION) {
            reset()
            Messager.chat(
                "§c[Bedrock Miner]§r Protocol version mismatch (server: ${payload.protocolVersion}, " +
                    "client: ${ConfigSyncPayload.PROTOCOL_VERSION}). Ignoring the server's config."
            )
            return
        }

        current = payload
        val mode = ListMode.parse(payload.blockListMode) ?: ListMode.ALLOWED
        showInConfig(payload.blockList, payload.allowList, mode)
        Messager.chat("§a[Bedrock Miner]§r This server has Bedrock Miner installed.")
        Messager.chat("§7Block list:§r ${format(payload.blockList)}")
        Messager.chat("§7Allow list:§r ${format(payload.allowList)}")
        Messager.chat("§7Block list mode:§r $mode")
    }

    /** Mirrors the server's rules into the read-only "Server" config tab. */
    private fun showInConfig(blockList: Set<String>, allowList: Set<String>, mode: ListMode) {
        Configs.Server.BLOCK_LIST.setStrings(blockList.toList())
        Configs.Server.ALLOW_LIST.setStrings(allowList.toList())
        Configs.Server.BLOCK_LIST_MODE.optionListValue = ListModeOption.valueOf(mode.name)
    }

    private fun format(ids: Set<String>): String =
        if (ids.isEmpty()) "(empty)" else ids.joinToString(", ") { blockById(it)?.name?.string ?: it }
}
