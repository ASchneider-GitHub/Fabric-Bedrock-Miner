package com.github.lxyan2333.bedrockminer.client.compat.modmenu

import com.github.lxyan2333.bedrockminer.MOD_ID
import com.github.lxyan2333.bedrockminer.client.config.Configs
import fi.dy.masa.malilib.gui.GuiConfigsBase
import fi.dy.masa.malilib.gui.button.ButtonGeneric

class GuiConfigs : GuiConfigsBase(10, 50, MOD_ID, null, "Bedrock Miner Config") {

    enum class Tab(val label: String) {
        GENERIC("Generic"),
        AREA("Mining Area Restriction"),
        CLIENT("Client"),
        SERVER("Server"),
    }

    override fun initGui() {
        super.initGui()
        clearOptions()

        var x = 10
        for (tab in Tab.entries) {
            val button = ButtonGeneric(x, 26, -1, 20, tab.label)
            button.setEnabled(currentTab != tab)
            addButton(button) { _, _ ->
                currentTab = tab
                reCreateListWidget()
                listWidget?.resetScrollbarPosition()
                initGui()
            }
            x += button.width + 2
        }
    }

    override fun getConfigs(): List<ConfigOptionWrapper> = when (currentTab) {
        Tab.GENERIC -> ConfigOptionWrapper.createFor(Configs.Generic.OPTIONS)
        Tab.CLIENT -> ConfigOptionWrapper.createFor(Configs.Client.OPTIONS)
        Tab.SERVER -> Configs.Server.GUI_OPTIONS
        Tab.AREA -> ConfigOptionWrapper.createFor(Configs.Area.OPTIONS)
    }

    companion object {
        /** Remembered across GUI openings. */
        private var currentTab = Tab.GENERIC
    }
}
