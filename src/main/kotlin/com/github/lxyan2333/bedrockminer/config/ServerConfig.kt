package com.github.lxyan2333.bedrockminer.config

import com.github.lxyan2333.bedrockminer.BedrockMiner
import com.github.lxyan2333.bedrockminer.ListMode
import com.github.lxyan2333.bedrockminer.SPECIAL_BLOCKS
import com.github.lxyan2333.bedrockminer.network.ConfigSyncPayload
import com.google.gson.GsonBuilder
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import java.nio.file.Files

/** Server-side block rules, persisted to `config/bedrock-miner-server.json` and pushed to modded clients. */
object ServerConfig {
    private val file = FabricLoader.getInstance().configDir.resolve("bedrock-miner-server.json")
    private val gson = GsonBuilder().setPrettyPrinting().create()

    var server: MinecraftServer? = null

    val blockList: MutableSet<String> = SPECIAL_BLOCKS.toMutableSet()
    val allowList: MutableSet<String> = mutableSetOf()
    var blockListMode = ListMode.ALLOWED
        private set

    /** On-disk format. Field names are kept stable for existing config files. */
    private class Stored(
        val blockList: List<String>? = null,
        val allowList: List<String>? = null,
        val blockListMode: String? = null,
    )

    fun load() {
        if (!Files.exists(file)) {
            save()
            return
        }
        try {
            val stored = Files.newBufferedReader(file).use { gson.fromJson(it, Stored::class.java) } ?: return
            stored.blockList?.let { blockList.clear(); blockList.addAll(it) }
            stored.allowList?.let { allowList.clear(); allowList.addAll(it) }
            stored.blockListMode?.let { blockListMode = ListMode.parse(it) ?: blockListMode }
        } catch (e: Exception) {
            BedrockMiner.logger.error("Failed to read {}, using defaults", file, e)
        }
    }

    private fun save() {
        try {
            Files.createDirectories(file.parent)
            Files.newBufferedWriter(file).use {
                gson.toJson(Stored(blockList.sorted(), allowList.sorted(), blockListMode.name), it)
            }
        } catch (e: Exception) {
            BedrockMiner.logger.error("Failed to write {}", file, e)
        }
    }

    /** Applies [change], then persists and broadcasts the config if [change] returned true. */
    fun update(change: ServerConfig.() -> Boolean): Boolean {
        if (!change()) return false
        save()
        broadcast()
        return true
    }

    fun setMode(mode: ListMode) = update { blockListMode = mode; true }

    fun broadcast() {
        server?.playerList?.players?.forEach(::sendTo)
    }

    fun sendTo(player: ServerPlayer) {
        if (ServerPlayNetworking.canSend(player, ConfigSyncPayload.TYPE)) {
            ServerPlayNetworking.send(
                player,
                ConfigSyncPayload(ConfigSyncPayload.PROTOCOL_VERSION, blockList, allowList, blockListMode.name),
            )
        }
    }
}
