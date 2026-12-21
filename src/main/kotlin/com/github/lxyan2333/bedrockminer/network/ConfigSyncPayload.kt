package com.github.lxyan2333.bedrockminer.network

import com.github.lxyan2333.bedrockminer.MOD_ID
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.Identifier

/** Sent from the server to clients so they respect the server's block rules. */
data class ConfigSyncPayload(
    val protocolVersion: Int,
    val blockList: Set<String>,
    val allowList: Set<String>,
    /** A [com.github.lxyan2333.bedrockminer.ListMode] name; kept as a string for wire compatibility. */
    val blockListMode: String,
) : CustomPacketPayload {
    override fun type(): CustomPacketPayload.Type<ConfigSyncPayload> = TYPE

    companion object {
        const val PROTOCOL_VERSION = 1

        val TYPE = CustomPacketPayload.Type<ConfigSyncPayload>(Identifier.fromNamespaceAndPath(MOD_ID, "config_sync"))

        private val CODEC: StreamCodec<RegistryFriendlyByteBuf, ConfigSyncPayload> = StreamCodec.of(
            { buf, p ->
                buf.writeVarInt(p.protocolVersion)
                buf.writeStrings(p.blockList)
                buf.writeStrings(p.allowList)
                buf.writeUtf(p.blockListMode)
            },
            { buf -> ConfigSyncPayload(buf.readVarInt(), buf.readStrings(), buf.readStrings(), buf.readUtf()) },
        )

        fun register() {
            PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC)
        }

        private fun FriendlyByteBuf.writeStrings(values: Set<String>) {
            writeVarInt(values.size)
            values.forEach(::writeUtf)
        }

        private fun FriendlyByteBuf.readStrings(): Set<String> = (0 until readVarInt()).mapTo(mutableSetOf()) { readUtf() }
    }
}
