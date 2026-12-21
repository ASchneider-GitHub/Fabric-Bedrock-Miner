package com.github.lxyan2333.bedrockminer.client.message

import com.github.lxyan2333.bedrockminer.BedrockMiner
import fi.dy.masa.malilib.gui.Message
import fi.dy.masa.malilib.util.InfoUtils
import fi.dy.masa.malilib.util.game.wrap.GameWrap

object Messager {
    private val formatting = Regex("§.")

    fun actionBar(message: String) {
        BedrockMiner.logger.info(message.replace(formatting, ""))
        // MaLiLib treats the message as a format string, so pass the text as an argument to keep '%' literal.
        InfoUtils.showGuiOrActionBarMessage(Message.MessageType.INFO, "%s", message)
    }

    fun chat(message: String) = GameWrap.printToChat(message)
}
