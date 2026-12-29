package com.mokhalad.miratvlauncher.streaming

import fi.iki.elonen.NanoHTTPD
import java.net.URI
import java.security.SecureRandom
import java.util.UUID
import org.json.JSONObject

internal data class IncomingMedia(val url: String, val title: String, val mime: String, val position: Long)

internal fun trustedMediaUrl(url: String, peer: String): Boolean = runCatching {
    val uri = URI(url)
    isLanIp(peer) && uri.scheme == "http" && uri.host == peer && uri.port in 1024..65535 &&
        uri.userInfo == null && uri.query == null && uri.fragment == null &&
        uri.path.matches(Regex("""/media/[0-9a-fA-F-]{36}"""))
}.getOrDefault(false)

internal class ReceiverServer(
    address: String, private val load: (IncomingMedia) -> Unit, private val command: (String) -> Unit
) : NanoHTTPD(address, 0) {
    val pin = SecureRandom().nextInt(1_000_000).toString().padStart(6, '0')
    private var tries = 0
    private var token: String? = null
    private var owner: String? = null
    @Synchronized fun clear() { token = null; owner = null }

    @Synchronized override fun serve(session: IHTTPSession): Response {
        fun error(status: Response.Status, message: String) = newFixedLengthResponse(status, "application/json", JSONObject().put("error", message).toString())
        fun ok(value: JSONObject) = newFixedLengthResponse(Response.Status.OK, "application/json", value.toString())
        val peer = session.remoteIpAddress
        if (!isLanIp(peer) || session.method != Method.POST || session.uri !in listOf("/load", "/control"))
            return error(Response.Status.FORBIDDEN, "Local POST only")
        val length = session.headers["content-length"]?.toIntOrNull() ?: 0
        if (length !in 1..4096) return error(Response.Status.BAD_REQUEST, "Invalid body size")
        val data = try {
            val files = HashMap<String, String>()
            session.parseBody(files)
            JSONObject(files["postData"] ?: "")
        } catch (_: Exception) { return error(Response.Status.BAD_REQUEST, "Invalid JSON") }
        if (session.uri == "/load") {
            if (tries >= 8 || data.optString("pin") != pin) {
                tries++
                return error(Response.Status.FORBIDDEN, "Invalid PIN; reopen receiver after eight failed attempts")
            }
            if (token != null) return error(Response.Status.BAD_REQUEST, "Stop active stream first")
            val url = data.optString("url")
            val mime = data.optString("mime")
            if (!trustedMediaUrl(url, peer) || !mime.matches(Regex("""(audio|video)/[a-zA-Z0-9.+_-]{1,80}""")))
                return error(Response.Status.BAD_REQUEST, "Unsupported source")
            token = UUID.randomUUID().toString()
            owner = peer
            tries = 0
            load(IncomingMedia(url, data.optString("title").take(200), mime, data.optLong("position").coerceAtLeast(0L)))
            return ok(JSONObject().put("token", token))
        }
        if (token == null || owner != peer || data.optString("token") != token)
            return error(Response.Status.FORBIDDEN, "Session expired")
        val action = data.optString("command")
        if (action !in listOf("play", "pause", "back", "forward", "stop"))
            return error(Response.Status.BAD_REQUEST, "Unknown command")
        command(action)
        if (action == "stop") clear()
        return ok(JSONObject().put("ok", true))
    }
}
