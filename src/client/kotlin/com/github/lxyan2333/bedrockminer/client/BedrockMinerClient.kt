package com.github.lxyan2333.bedrockminer.client

import com.github.lxyan2333.bedrockminer.client.breaking.BreakingFlowController
import com.github.lxyan2333.bedrockminer.client.breaking.ClientTickScheduler
import com.github.lxyan2333.bedrockminer.client.config.Configs
import com.github.lxyan2333.bedrockminer.client.message.Messager
import com.github.lxyan2333.bedrockminer.client.network.ServerRules
import com.github.lxyan2333.bedrockminer.client.render.AreaRenderer
import fi.dy.masa.malilib.event.RenderEventHandler
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.fabric.api.event.player.AttackBlockCallback
import net.fabricmc.fabric.api.event.player.UseBlockCallback
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.level.block.Blocks

object BedrockMinerClient : ClientModInitializer {
    override fun onInitializeClient() {
        // MaLiLib is client-only, so it can't be a hard dependency in fabric.mod.json
        // without also breaking dedicated servers.
        check(FabricLoader.getInstance().isModLoaded("malilib")) {
            "Bedrock Miner requires MaLiLib on the client: https://modrinth.com/mod/malilib"
        }

        Configs.register()
        RenderEventHandler.getInstance().registerWorldLastRenderer(AreaRenderer)
        ServerRules.register()

        AttackBlockCallback.EVENT.register { _, level, _, pos, _ ->
            if (level.isClientSide) BreakingFlowController.tryEnqueueBlock(pos) else InteractionResult.PASS
        }

        // Right-clicking bedrock with both hands empty shows the mod's state and hotkeys as a reminder.
        UseBlockCallback.EVENT.register { player, level, hand, hit ->
            if (level.isClientSide && hand == InteractionHand.MAIN_HAND &&
                player.mainHandItem.isEmpty && player.offhandItem.isEmpty &&
                level.getBlockState(hit.blockPos).`is`(Blocks.BEDROCK)
            ) {
                val toggle = Configs.Generic.ENABLED.keybind.keysDisplayString
                val openGui = Configs.Generic.OPEN_CONFIG_GUI.keybind.keysDisplayString
                Messager.actionBar(
                    if (BreakingFlowController.enabled) {
                        "Bedrock Miner is §aon§r: left-click bedrock to break it | Turn off: §e$toggle§r | Config: §e$openGui§r"
                    } else {
                        "Bedrock Miner is §coff§r | Turn on: §e$toggle§r | Config: §e$openGui§r"
                    }
                )
            }
            InteractionResult.PASS
        }

        ClientTickEvents.END_LEVEL_TICK.register { ClientTickScheduler.onTick() }
        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register { _, _ -> BreakingFlowController.cancelAllFlows() }

        // The mod always starts off in a new session (see also Configs.load).
        ClientPlayConnectionEvents.JOIN.register { _, _, _ -> BreakingFlowController.disableQuietly() }
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ ->
            BreakingFlowController.disableQuietly()
            BreakingFlowController.cancelAllFlows()
            ServerRules.reset()
        }
    }
}
