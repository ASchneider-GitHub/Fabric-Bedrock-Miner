package com.github.lxyan2333.bedrockminer

import com.github.lxyan2333.bedrockminer.network.ConfigSyncPayload
import net.fabricmc.api.ModInitializer
import org.slf4j.LoggerFactory

const val MOD_ID = "bedrock-miner"

/** Common entrypoint, runs on both the client and the dedicated server. */
object BedrockMiner : ModInitializer {
    val logger = LoggerFactory.getLogger(MOD_ID)!!

    override fun onInitialize() {
        ConfigSyncPayload.register()
    }
}
