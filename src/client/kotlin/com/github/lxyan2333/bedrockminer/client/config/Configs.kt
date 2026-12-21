package com.github.lxyan2333.bedrockminer.client.config

import com.github.lxyan2333.bedrockminer.MOD_ID
import com.github.lxyan2333.bedrockminer.client.area.AreaRestriction
import com.github.lxyan2333.bedrockminer.client.breaking.BreakingFlowController
import com.github.lxyan2333.bedrockminer.client.compat.modmenu.GuiConfigs
import com.github.lxyan2333.bedrockminer.client.message.Messager
import com.github.lxyan2333.bedrockminer.blockById
import com.google.common.collect.ImmutableList
import com.google.gson.JsonObject
import fi.dy.masa.malilib.config.ConfigManager
import fi.dy.masa.malilib.config.ConfigUtils
import fi.dy.masa.malilib.config.IConfigBase
import fi.dy.masa.malilib.config.IConfigHandler
import fi.dy.masa.malilib.config.options.ConfigBlockState
import fi.dy.masa.malilib.config.options.ConfigBoolean
import fi.dy.masa.malilib.config.options.ConfigBooleanHotkeyed
import fi.dy.masa.malilib.config.options.ConfigColor
import fi.dy.masa.malilib.config.options.ConfigFloat
import fi.dy.masa.malilib.config.options.ConfigHotkey
import fi.dy.masa.malilib.config.options.ConfigInteger
import fi.dy.masa.malilib.config.options.ConfigOptionList
import fi.dy.masa.malilib.config.options.ConfigStringList
import fi.dy.masa.malilib.event.InputEventHandler
import fi.dy.masa.malilib.gui.GuiBase
import fi.dy.masa.malilib.gui.GuiConfigsBase.ConfigOptionWrapper
import fi.dy.masa.malilib.hotkeys.IKeybindManager
import fi.dy.masa.malilib.hotkeys.IKeybindProvider
import fi.dy.masa.malilib.util.FileUtils
import fi.dy.masa.malilib.util.data.json.JsonUtils
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.level.EmptyBlockGetter
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.SupportType

object Configs : IConfigHandler, IKeybindProvider {
    private val configFile = FileUtils.getConfigDirectory().resolve("bedrock-miner.json")

    object Generic {
        val ENABLED = ConfigBooleanHotkeyed(
            "toggleEnabled", false, "LEFT_ALT,B,M", "Toggle Bedrock Miner on/off (always turns off when you leave a world)",
        ).apply {
            setValueChangeCallback { BreakingFlowController.onToggled(it.booleanValue) }
            // Replace MaLiLib's default callback, whose "Toggled <option name> ON" message would
            // overwrite the one from onToggled.
            keybind.setCallback { _, _ ->
                toggleBooleanValue()
                true
            }
        }

        val APPROACH_MODE = ConfigOptionList(
            "approachMode", ApproachMode.VANILLA_FAST,
            """
            How pistons are placed.

            §aVanilla Fast§r: works on vanilla servers and is fast, but can only
            break blocks from above or below.
            §aVanilla All Directions§r: works on vanilla servers and can break
            blocks from any side, but is slower because it has to wait for the
            server to update the player's head rotation.
            §aCarpet Accurate§r: for servers with Carpet Extra and
            accurateBlockPlacement enabled; breaks blocks from any side, fast.
            """.trimIndent(),
        )

        val OPEN_CONFIG_GUI = ConfigHotkey("openConfigGui", "LEFT_ALT,B,C", "Hotkey to open the config GUI").apply {
            keybind.setCallback { _, _ ->
                GuiBase.openGui(GuiConfigs())
                true
            }
        }

        val MAX_RETRIES = ConfigInteger("maxRetries", 2, 1, 100, "Maximum attempts per block")

        val WAIT_TICKS = ConfigInteger(
            "waitTicks", 20, 1, 200, "Maximum ticks to wait for a piston to extend or retract",
        )

        val SUPPORT_BLOCK = ConfigBlockState(
            "supportBlock", Blocks.SLIME_BLOCK.defaultBlockState(),
            "Block placed under the redstone torch when there is nothing to attach it to (e.g. slime block)",
        ).apply {
            setValueChangeCallback { config ->
                if (!isValidSupportBlock(config.blockStateValue.block)) {
                    config.setBlockStateValue(config.lastBlockStateValue)
                    Messager.actionBar("Invalid support block! Its top face must be sturdy enough to hold a redstone torch.")
                }
            }
        }

        val REMOVE_GHOST_BLOCKS = ConfigBoolean(
            "removeGhostBlocks", true, "Force a render-section rebuild after breaking to remove ghost blocks",
        )

        val SKIP_INSTANT_MINE_CHECK = ConfigBoolean(
            "skipInstantMineCheck", false,
            "Skip checking that pistons can be mined instantly (needs an Efficiency V pickaxe and Haste II)",
        )

        val approachMode: ApproachMode get() = APPROACH_MODE.optionListValue as ApproachMode
        val supportBlock: Block get() = SUPPORT_BLOCK.blockStateValue.block

        val OPTIONS: List<IConfigBase> = listOf(
            ENABLED, APPROACH_MODE, OPEN_CONFIG_GUI, MAX_RETRIES, WAIT_TICKS,
            SUPPORT_BLOCK, REMOVE_GHOST_BLOCKS, SKIP_INSTANT_MINE_CHECK,
        )
    }

    object Client {
        val BLOCK_LIST = blockListOption(
            "blockList", ImmutableList.of(),
            "Blocks this mod must never break\n(e.g. §lminecraft:command_block§r or §lCommand Block§r)",
        )

        val ALLOW_LIST = blockListOption(
            "allowList", ImmutableList.of("minecraft:bedrock"),
            "Blocks this mod may always break\n(e.g. §lminecraft:bedrock§r or §lBedrock§r)",
        )

        val BLOCK_LIST_MODE = ConfigOptionList(
            "blockListMode", ListModeOption.BLOCKED,
            "Whether blocks that are in neither list may be broken",
        )

        val listMode: ListModeOption get() = BLOCK_LIST_MODE.optionListValue as ListModeOption

        val OPTIONS: List<IConfigBase> = listOf(BLOCK_LIST, ALLOW_LIST, BLOCK_LIST_MODE)

        private fun blockListOption(name: String, default: ImmutableList<String>, comment: String) =
            ConfigStringList(name, default, comment).apply {
                setValueChangeCallback { config ->
                    val invalid = config.strings.firstOrNull { it.isNotEmpty() && !isValidBlockName(it) }
                    if (invalid != null) {
                        Messager.actionBar("Invalid block name: $invalid! Reverted to the previous list.")
                        config.setStrings(config.lastStringListValue)
                    }
                }
            }
    }

    /** Values mirrored from the server; editing the lists here has no effect. */
    object Server {
        val WAIT_PLAYER_TICKS = ConfigInteger(
            "waitServerTickPlayerEntityTicks", 2, 0, 100,
            """
            Ticks to wait for the server to update the player entity
            (its §5§oyHeadRot§r for §aVanilla All Directions§r mode, and attributes after switching tools).
            Increase this if breaking often fails in §aVanilla All Directions§r mode.
            """.trimIndent(),
        )

        val BLOCK_LIST = ConfigStringList("blockList", ImmutableList.of(), "Server's block list (overrides client config)")
        val ALLOW_LIST = ConfigStringList("allowList", ImmutableList.of(), "Server's allow list")
        val BLOCK_LIST_MODE = ConfigOptionList(
            "blockListMode", ListModeOption.BLOCKED, "Server's mode for blocks in neither list (overrides client config)",
        )

        /** Only [WAIT_PLAYER_TICKS] is saved; the rest comes from the server on join. */
        val OPTIONS: List<IConfigBase> = listOf(WAIT_PLAYER_TICKS)

        val GUI_OPTIONS: List<ConfigOptionWrapper> = listOf(
            ConfigOptionWrapper(WAIT_PLAYER_TICKS),
            ConfigOptionWrapper("§a§lThe options below are managed by the server's Bedrock Miner;§r"),
            ConfigOptionWrapper("§a§lchanging them here has no effect.§r"),
            ConfigOptionWrapper(BLOCK_LIST),
            ConfigOptionWrapper(ALLOW_LIST),
            ConfigOptionWrapper(BLOCK_LIST_MODE),
        )
    }

    object Area {
        val ENABLED = ConfigBoolean("areaRestrictionEnabled", false, "Only allow mining inside the areas below")

        val AREAS = ConfigStringList(
            "restrictMiningArea", ImmutableList.of(), "Allowed mining areas (format: x1,y1,z1;x2,y2,z2)",
        ).apply {
            setValueChangeCallback { config ->
                val invalid = config.strings.firstOrNull { it.isNotEmpty() && AreaRestriction.parseArea(it) == null }
                if (invalid != null) {
                    Messager.actionBar("Invalid area format: $invalid")
                    config.setStrings(config.lastStringListValue)
                }
            }
        }

        val BOX_COLOR = ConfigColor("areaBoxColor", "#FF40FF78", "Area outline color")
        val HIDE_BOX_BEHIND_BLOCKS = ConfigBoolean("hideAreaBoxBehindBlocks", false, "Hide area outlines behind blocks")
        val BOX_LINE_WIDTH = ConfigFloat("areaBoxLineWidth", 2.0f, 0.5f, 8.0f, true, "Area outline line width")

        val OPTIONS: List<IConfigBase> = listOf(ENABLED, AREAS, BOX_COLOR, HIDE_BOX_BEHIND_BLOCKS, BOX_LINE_WIDTH)
    }

    private val categories = mapOf(
        "Generic" to Generic.OPTIONS,
        "Client" to Client.OPTIONS,
        "Server" to Server.OPTIONS,
        "Area" to Area.OPTIONS,
    )

    fun register() {
        ConfigManager.getInstance().registerConfigHandler(MOD_ID, this)
        InputEventHandler.getKeybindManager().registerKeybindProvider(this)
    }

    override fun load() {
        val root = JsonUtils.parseJsonFileAsPath(configFile)?.takeIf { it.isJsonObject }?.asJsonObject ?: return
        categories.forEach { (name, options) -> ConfigUtils.readConfigBase(root, name, options) }
        // MaLiLib reloads configs when joining a world; never restore a saved "on" state.
        BreakingFlowController.disableQuietly()
    }

    override fun save() {
        val root = JsonObject()
        categories.forEach { (name, options) -> ConfigUtils.writeConfigBase(root, name, options) }
        JsonUtils.writeJsonToFile(root, configFile)
    }

    override fun onConfigsChanged() {
        super.onConfigsChanged()
        BreakingFlowController.cancelAllFlows()
    }

    override fun addKeysToMap(manager: IKeybindManager) {
        manager.addKeybindToMap(Generic.ENABLED.keybind)
        manager.addKeybindToMap(Generic.OPEN_CONFIG_GUI.keybind)
    }

    override fun addHotkeys(manager: IKeybindManager) {
        manager.addHotkeysForCategory(MOD_ID, "Hotkeys", listOf(Generic.ENABLED, Generic.OPEN_CONFIG_GUI))
    }

    /** Accepts a block ID (`minecraft:bedrock`) or an English block name (`Bedrock`). */
    fun isValidBlockName(name: String): Boolean =
        blockById(name) != null || BuiltInRegistries.BLOCK.any { it.name.string.equals(name, ignoreCase = true) }

    private fun isValidSupportBlock(block: Block): Boolean =
        block.defaultBlockState().isFaceSturdy(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.UP, SupportType.CENTER)
}
