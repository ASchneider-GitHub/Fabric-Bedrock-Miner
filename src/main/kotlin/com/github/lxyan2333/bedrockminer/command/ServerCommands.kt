package com.github.lxyan2333.bedrockminer.command

import com.github.lxyan2333.bedrockminer.ListMode
import com.github.lxyan2333.bedrockminer.blockById
import com.github.lxyan2333.bedrockminer.config.ServerConfig
import com.github.lxyan2333.bedrockminer.network.ConfigSyncPayload
import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import com.mojang.brigadier.context.CommandContext
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands
import net.minecraft.commands.SharedSuggestionProvider
import net.minecraft.commands.arguments.IdentifierArgument
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.server.permissions.Permissions

/**
 * `/bedrock-miner blocklist|allowlist add|remove|clear|list`, `mode <BLOCKED|ALLOWED>`, `reload`, `show`.
 */
object ServerCommands {
    fun register() {
        CommandRegistrationCallback.EVENT.register { dispatcher, _, _ ->
            dispatcher.register(
                Commands.literal("bedrock-miner")
                    .requires { it.permissions().hasPermission(Permissions.COMMANDS_ADMIN) }
                    .then(listCommand("blocklist", "block list", ServerConfig.blockList))
                    .then(listCommand("allowlist", "allow list", ServerConfig.allowList))
                    .then(
                        Commands.literal("mode").then(
                            Commands.argument("mode", StringArgumentType.word())
                                .suggests { _, builder ->
                                    SharedSuggestionProvider.suggest(ListMode.entries.map { it.name }, builder)
                                }
                                .executes { ctx ->
                                    val mode = ListMode.parse(StringArgumentType.getString(ctx, "mode"))
                                        ?: return@executes ctx.fail("Invalid mode. Use BLOCKED or ALLOWED.")
                                    ServerConfig.setMode(mode)
                                    ctx.ok("Set block list mode to $mode", broadcast = true)
                                })
                    )
                    .then(Commands.literal("reload").executes { ctx ->
                        ServerConfig.load()
                        ServerConfig.broadcast()
                        ctx.ok("Reloaded server config from disk", broadcast = true)
                    })
                    .then(Commands.literal("show").executes { ctx ->
                        ctx.ok("§7Block list:§r ${format(ServerConfig.blockList)}")
                        ctx.ok("§7Allow list:§r ${format(ServerConfig.allowList)}")
                        ctx.ok("§7Block list mode:§r ${ServerConfig.blockListMode}")
                        ctx.ok("§7Protocol version:§r ${ConfigSyncPayload.PROTOCOL_VERSION}")
                    })
            )
        }
    }

    private fun listCommand(
        literal: String,
        label: String,
        list: MutableSet<String>,
    ): LiteralArgumentBuilder<CommandSourceStack> = Commands.literal(literal)
        .then(Commands.literal("add").then(
            Commands.argument("block", IdentifierArgument.id())
                .suggests { _, builder -> SharedSuggestionProvider.suggestResource(BuiltInRegistries.BLOCK.keySet(), builder) }
                .executes { ctx ->
                    val block = ctx.blockArg()
                    if (blockById(block) == null) return@executes ctx.fail("Unknown block: $block")
                    ServerConfig.update { list.add(block) }
                    ctx.ok("Added $block to $label", broadcast = true)
                }
        ))
        .then(Commands.literal("remove").then(
            Commands.argument("block", IdentifierArgument.id())
                .suggests { _, builder -> SharedSuggestionProvider.suggestResource(list.mapNotNull(Identifier::tryParse), builder) }
                .executes { ctx ->
                    val block = ctx.blockArg()
                    if (!ServerConfig.update { list.remove(block) }) return@executes ctx.fail("$block is not in the $label")
                    ctx.ok("Removed $block from $label", broadcast = true)
                }
        ))
        .then(Commands.literal("clear").executes { ctx ->
            ServerConfig.update { list.clear(); true }
            ctx.ok("Cleared $label", broadcast = true)
        })
        .then(Commands.literal("list").executes { ctx -> ctx.ok("${label.replaceFirstChar(Char::uppercase)}: ${format(list)}") })

    private fun format(list: Set<String>) = if (list.isEmpty()) "(empty)" else list.sorted().joinToString(", ")

    private fun CommandContext<CommandSourceStack>.blockArg() = IdentifierArgument.getId(this, "block").toString()

    private fun CommandContext<CommandSourceStack>.ok(message: String, broadcast: Boolean = false): Int {
        source.sendSuccess({ Component.literal(message) }, broadcast)
        return 1
    }

    private fun CommandContext<CommandSourceStack>.fail(message: String): Int {
        source.sendFailure(Component.literal(message))
        return 0
    }
}
