package com.skystormer.skysmapexposer.integration.bmwebmarkers

import com.google.gson.JsonParser
import com.skystormer.skysmapexposer.Log
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.Identifier

/**
 * Optional plugin messaging channel (`bmwebmarkers:auth`) allowing the BlueMapWebMarkers server
 * plugin to hand online players a server-verified Bearer token automatically, without needing the
 * whitelist or manual token entry.
 */
object BlueMapWebMarkersChannel {
    val CHANNEL_ID: Identifier = Identifier.fromNamespaceAndPath("bmwebmarkers", "auth")

    class AuthPayload(val json: String) : CustomPacketPayload {
        override fun type(): CustomPacketPayload.Type<AuthPayload> = TYPE

        companion object {
            val TYPE = CustomPacketPayload.Type<AuthPayload>(CHANNEL_ID)
            val CODEC: StreamCodec<FriendlyByteBuf, AuthPayload> = StreamCodec.of(
                { buf, payload -> buf.writeUtf(payload.json, 4096) },
                { buf -> AuthPayload(buf.readUtf(4096)) },
            )
        }
    }

    private var registered = false

    fun register() {
        if (registered) return
        registered = true
        try {
            PayloadTypeRegistry.clientboundPlay().register(AuthPayload.TYPE, AuthPayload.CODEC)
            ClientPlayNetworking.registerGlobalReceiver(AuthPayload.TYPE) { payload, _ ->
                handle(payload.json)
            }
        } catch (e: Throwable) {
            Log.warn("Could not register bmwebmarkers:auth channel: {}", e.toString())
        }
    }

    private fun handle(raw: String) {
        try {
            val json = JsonParser.parseString(raw).asJsonObject
            val token = json.get("token")?.takeIf { it.isJsonPrimitive }?.asString ?: return
            val username = json.get("username")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
            val color = json.get("defaultColor")?.takeIf { it.isJsonPrimitive }?.asString ?: "#3b82f6"
            val admin = json.get("admin")?.takeIf { it.isJsonPrimitive }?.asBoolean == true
            BlueMapWebMarkersClient.setInGameAuth(
                BlueMapWebMarkersClient.AuthSession(token, username, color, admin),
            )
            Log.info("Received server-verified BlueMap Web Markers auth token")
        } catch (e: Exception) {
            Log.warn("Could not parse bmwebmarkers:auth payload: {}", e.toString())
        }
    }
}
