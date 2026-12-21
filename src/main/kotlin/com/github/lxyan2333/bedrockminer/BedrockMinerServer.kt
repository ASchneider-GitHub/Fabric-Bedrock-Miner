package com.github.lxyan2333.bedrockminer

import com.github.lxyan2333.bedrockminer.command.ServerCommands
import com.github.lxyan2333.bedrockminer.config.ServerConfig
import net.fabricmc.api.DedicatedServerModInitializer
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents

object BedrockMinerServer : DedicatedServerModInitializer {
    override fun onInitializeServer() {
        ServerConfig.load()
        ServerCommands.register()

        ServerLifecycleEvents.SERVER_STARTED.register { ServerConfig.server = it }
        ServerLifecycleEvents.SERVER_STOPPED.register { ServerConfig.server = null }
        ServerPlayConnectionEvents.JOIN.register { listener, _, _ -> ServerConfig.sendTo(listener.player) }
    }
}
