package com.example.domain

import com.example.data.model.FormatType
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.URI
import java.net.URLDecoder
import java.util.Locale
import java.util.zip.ZipInputStream

sealed interface DecodeResult {
    data class Decoded(
        val formatLabel: String,
        val summaryPairs: List<Pair<String, String>>,
        val redactedFields: List<String>,
        val notes: String
    ) : DecodeResult

    data class PasswordRequired(
        val formatLabel: String,
        val reason: String
    ) : DecodeResult

    data class RecognizedUnavailable(
        val formatLabel: String,
        val reason: String
    ) : DecodeResult

    data class UnknownFormat(
        val reason: String
    ) : DecodeResult
}

object ConfigDecoder {

    private val sensitiveJsonKeys = setOf(
        "id", "uuid", "password", "pass", "psk", "privatekey", "publickey",
        "shortid", "token", "secret", "auth", "credentials"
    )

    fun inspect(
        identifier: String,
        formatType: FormatType,
        rawText: String? = null,
        rawBytes: ByteArray? = null
    ): DecodeResult {
        val text = rawText ?: rawBytes?.toString(Charsets.UTF_8)
        val normId = identifier.lowercase(Locale.US)

        return when {
            normId == ".ovpn" || (formatType == FormatType.EXTENSION && normId == ".txt" && text?.contains("dev tun", true) == true) ->
                decodeOpenVpn(text ?: "")
            normId == ".conf" && (text?.contains("[Interface]", true) == true || text?.contains("[Peer]", true) == true) ->
                decodeWireGuard(text)
            normId == ".json" || (normId == ".nm" && text?.trimStart()?.startsWith("{") == true) ->
                decodeJsonConfig(text ?: "")
            normId == ".zip" && rawBytes != null ->
                inspectZip(rawBytes)
            normId == "vmess://" && text != null ->
                decodeVmessUri(text.trim())
            (normId == "vless://" || normId == "trojan://") && text != null ->
                decodeVlessOrTrojanUri(text.trim(), normId.removeSuffix("://").uppercase(Locale.US))
            normId == ".txt" && text != null ->
                inspectTextDocument(text)
            formatType == FormatType.UNKNOWN || normId == "unknown" ->
                DecodeResult.UnknownFormat("Unknown format — awaiting review. Original bytes/text are preserved untouched.")
            isLockedOrPasswordScheme(normId) ->
                DecodeResult.PasswordRequired(
                    formatLabel = identifier,
                    reason = "This configuration uses a locked or password-protected format ($identifier). Passwords and encryption protections are never bypassed."
                )
            else ->
                DecodeResult.RecognizedUnavailable(
                    formatLabel = identifier,
                    reason = "Recognized format ($identifier) — decoder unavailable. This proprietary or binary tunnel format cannot be reliably inspected in plaintext; original bytes are preserved intact."
                )
        }
    }

    private fun isLockedOrPasswordScheme(normId: String): Boolean =
        normId.contains("locked") || normId == "slipnet-enc://"

    private fun decodeOpenVpn(text: String): DecodeResult {
        if (text.isBlank()) {
            return DecodeResult.RecognizedUnavailable(".ovpn", "Empty OpenVPN profile.")
        }
        val pairs = mutableListOf<Pair<String, String>>()
        val redacted = mutableListOf<String>()
        var inSecretBlock = false
        for (rawLine in text.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#") || line.startsWith(";")) continue
            when {
                line.startsWith("<key>", true) || line.startsWith("<tls-auth>", true) || line.startsWith("<tls-crypt>", true) || line.startsWith("<secret>", true) -> {
                    inSecretBlock = true
                    redacted += line
                }
                line.startsWith("</key>", true) || line.startsWith("</tls-auth>", true) || line.startsWith("</tls-crypt>", true) || line.startsWith("</secret>", true) -> {
                    inSecretBlock = false
                }
                inSecretBlock -> continue
                line.startsWith("remote ", true) -> pairs += "Remote Endpoint" to line.removePrefix("remote ").trim()
                line.startsWith("proto ", true) -> pairs += "Transport Protocol" to line.removePrefix("proto ").trim()
                line.startsWith("dev ", true) -> pairs += "Tunnel Device" to line.removePrefix("dev ").trim()
                line.startsWith("cipher ", true) || line.startsWith("data-ciphers ", true) -> pairs += "Cipher" to line.substringAfter(" ").trim()
                line.startsWith("auth ", true) -> pairs += "Digest Auth" to line.removePrefix("auth ").trim()
                line.startsWith("http-proxy ", true) -> pairs += "HTTP Proxy" to line.removePrefix("http-proxy ").trim()
                line.startsWith("verify-x509-name ", true) -> pairs += "SNI / Peer Name" to line.removePrefix("verify-x509-name ").trim()
                line.startsWith("auth-user-pass", true) -> {
                    pairs += "Auth Mode" to "Username / Password [REDACTED]"
                    redacted += "auth-user-pass"
                }
            }
        }
        if (pairs.isEmpty()) {
            return DecodeResult.RecognizedUnavailable(".ovpn", "No readable OpenVPN directives found.")
        }
        return DecodeResult.Decoded(
            formatLabel = "OpenVPN (.ovpn)",
            summaryPairs = pairs,
            redactedFields = redacted.distinct(),
            notes = "Private keys, TLS-Auth keys, and inline credentials are redacted by default."
        )
    }

    private fun decodeWireGuard(text: String): DecodeResult {
        val pairs = mutableListOf<Pair<String, String>>()
        val redacted = mutableListOf<String>()
        for (rawLine in text.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("[")) continue
            val eqIdx = line.indexOf('=')
            if (eqIdx <= 0) continue
            val key = line.substring(0, eqIdx).trim()
            val value = line.substring(eqIdx + 1).trim()
            when (key.lowercase(Locale.US)) {
                "privatekey", "presharedkey" -> {
                    pairs += key to "[REDACTED]"
                    redacted += key
                }
                "address", "dns", "mtu", "endpoint", "allowedips", "persistentkeepalive", "publickey" ->
                    pairs += key to value
            }
        }
        if (pairs.isEmpty()) {
            return DecodeResult.RecognizedUnavailable(".conf", "No WireGuard/INI fields detected.")
        }
        return DecodeResult.Decoded(
            formatLabel = "WireGuard / INI (.conf)",
            summaryPairs = pairs,
            redactedFields = redacted.distinct(),
            notes = "PrivateKey and PresharedKey values are always redacted."
        )
    }

    private fun decodeJsonConfig(text: String): DecodeResult {
        return try {
            val root = JSONObject(text)
            val pairs = mutableListOf<Pair<String, String>>()
            val redacted = mutableListOf<String>()

            root.optJSONArray("outbounds")?.let { outbounds ->
                pairs += "Outbounds Count" to outbounds.length().toString()
                if (outbounds.length() > 0) {
                    val first = outbounds.optJSONObject(0)
                    first?.optString("protocol")?.takeIf { it.isNotBlank() }?.let {
                        pairs += "Primary Protocol" to it
                    }
                    first?.optJSONObject("settings")?.optJSONArray("vnext")?.optJSONObject(0)?.let { vnext ->
                        vnext.optString("address").takeIf { it.isNotBlank() }?.let { pairs += "Server Address" to it }
                        vnext.optInt("port", -1).takeIf { it > 0 }?.let { pairs += "Port" to it.toString() }
                        if (vnext.optJSONArray("users") != null) {
                            pairs += "User UUID / Credentials" to "[REDACTED]"
                            redacted += "users[].id"
                        }
                    }
                    first?.optJSONObject("streamSettings")?.let { stream ->
                        stream.optString("network").takeIf { it.isNotBlank() }?.let { pairs += "Network" to it }
                        stream.optString("security").takeIf { it.isNotBlank() }?.let { pairs += "Security" to it }
                    }
                }
            }

            root.optJSONArray("inbounds")?.let { inbounds ->
                pairs += "Inbounds Count" to inbounds.length().toString()
            }

            // Redaction scan across top-level keys
            val keysIter = root.keys()
            while (keysIter.hasNext()) {
                val key = keysIter.next()
                if (key.lowercase(Locale.US) in sensitiveJsonKeys) {
                    redacted += key
                }
            }

            if (pairs.isEmpty()) {
                pairs += "Top-Level Keys" to root.keys().asSequence().take(8).joinToString(", ")
            }

            DecodeResult.Decoded(
                formatLabel = "JSON Proxy Config",
                summaryPairs = pairs,
                redactedFields = redacted.distinct(),
                notes = "UUIDs, passwords, tokens, and private keys are redacted."
            )
        } catch (_: Exception) {
            DecodeResult.RecognizedUnavailable(".json", "File is not valid plain JSON (may be encrypted or compressed).")
        }
    }

    private fun decodeVmessUri(uri: String): DecodeResult {
        val payload = uri.substringAfter("://", "").trim()
        return try {
            val decodedBytes = decodeBase64Flexible(payload)
            val json = JSONObject(String(decodedBytes, Charsets.UTF_8))
            val pairs = mutableListOf<Pair<String, String>>()
            json.optString("ps").takeIf { it.isNotBlank() }?.let { pairs += "Remark" to it }
            json.optString("add").takeIf { it.isNotBlank() }?.let { pairs += "Server" to it }
            json.opt("port")?.toString()?.takeIf { it.isNotBlank() }?.let { pairs += "Port" to it }
            pairs += "UUID (id)" to "[REDACTED]"
            json.optString("net").takeIf { it.isNotBlank() }?.let { pairs += "Transport" to it }
            json.optString("type").takeIf { it.isNotBlank() }?.let { pairs += "Header Type" to it }
            json.optString("host").takeIf { it.isNotBlank() }?.let { pairs += "Host / SNI" to it }
            json.optString("path").takeIf { it.isNotBlank() }?.let { pairs += "Path" to it }
            json.optString("tls").takeIf { it.isNotBlank() }?.let { pairs += "TLS" to it }
            json.optString("sni").takeIf { it.isNotBlank() }?.let { pairs += "SNI" to it }

            DecodeResult.Decoded(
                formatLabel = "VMess URI (vmess://)",
                summaryPairs = pairs,
                redactedFields = listOf("id (UUID)"),
                notes = "VMess client UUID is redacted by default."
            )
        } catch (_: Exception) {
            DecodeResult.RecognizedUnavailable("vmess://", "Payload is not standard Base64 VMess JSON.")
        }
    }

    internal fun decodeBase64Flexible(input: String): ByteArray {
        val cleaned = input.trim().replace("\n", "").replace("\r", "").replace("=", "")
        val out = ByteArrayOutputStream((cleaned.length * 3) / 4 + 3)
        var buffer = 0
        var bitsCollected = 0
        for (ch in cleaned) {
            val value = when (ch) {
                in 'A'..'Z' -> ch - 'A'
                in 'a'..'z' -> ch - 'a' + 26
                in '0'..'9' -> ch - '0' + 52
                '+', '-' -> 62
                '/', '_' -> 63
                else -> throw IllegalArgumentException("Invalid Base64 character: $ch")
            }
            buffer = (buffer shl 6) or value
            bitsCollected += 6
            if (bitsCollected >= 8) {
                bitsCollected -= 8
                out.write((buffer ushr bitsCollected) and 0xFF)
            }
        }
        return out.toByteArray()
    }

    private fun decodeVlessOrTrojanUri(rawUri: String, label: String): DecodeResult {
        return try {
            val parsed = URI(rawUri)
            val pairs = mutableListOf<Pair<String, String>>()
            parsed.fragment?.let {
                val clean = URLDecoder.decode(it, "UTF-8")
                if (clean.isNotBlank()) pairs += "Remark" to clean
            }
            parsed.host?.takeIf { it.isNotBlank() }?.let { pairs += "Host" to it }
            if (parsed.port > 0) pairs += "Port" to parsed.port.toString()
            if (!parsed.userInfo.isNullOrBlank()) {
                pairs += "Credential / UUID" to "[REDACTED]"
            }
            parsed.rawQuery?.split("&")?.forEach { param ->
                val eq = param.indexOf('=')
                if (eq > 0) {
                    val k = URLDecoder.decode(param.substring(0, eq), "UTF-8")
                    val v = URLDecoder.decode(param.substring(eq + 1), "UTF-8")
                    if (k.lowercase(Locale.US) in sensitiveJsonKeys) {
                        pairs += k to "[REDACTED]"
                    } else if (v.isNotBlank()) {
                        pairs += k to v
                    }
                }
            }
            if (pairs.isEmpty()) {
                return DecodeResult.RecognizedUnavailable("${label.lowercase(Locale.US)}://", "Could not extract URI parameters.")
            }
            DecodeResult.Decoded(
                formatLabel = "$label URI",
                summaryPairs = pairs,
                redactedFields = listOf("userInfo / UUID / password"),
                notes = "Authentication credentials in userinfo are redacted by default."
            )
        } catch (_: Exception) {
            DecodeResult.RecognizedUnavailable("${label.lowercase(Locale.US)}://", "Malformed or custom-encoded $label URI.")
        }
    }

    private fun inspectZip(rawBytes: ByteArray): DecodeResult {
        return try {
            val entries = mutableListOf<Pair<String, String>>()
            var hasEncryptedEntry = false
            ZipInputStream(ByteArrayInputStream(rawBytes)).use { zis ->
                var count = 0
                while (count < 50) {
                    val entry = zis.nextEntry ?: break
                    val cleanName = entry.name.replace("..", "")
                    val sizeLabel = if (entry.size >= 0) "${entry.size} bytes" else "compressed"
                    entries += "Entry ${count + 1}" to "$cleanName ($sizeLabel)"
                    // Attempt reading 1 byte to check if entry is encrypted
                    try {
                        zis.read()
                    } catch (e: Exception) {
                        if (e.message?.contains("encrypted", ignoreCase = true) == true) {
                            hasEncryptedEntry = true
                        }
                    }
                    count++
                }
            }
            if (hasEncryptedEntry) {
                DecodeResult.PasswordRequired(
                    formatLabel = "ZIP Archive (.zip)",
                    reason = "Archive contains password-encrypted entries. Passwords are never bypassed."
                )
            } else if (entries.isEmpty()) {
                DecodeResult.RecognizedUnavailable(".zip", "Empty or unreadable ZIP archive.")
            } else {
                DecodeResult.Decoded(
                    formatLabel = "ZIP Archive (.zip)",
                    summaryPairs = entries,
                    redactedFields = emptyList(),
                    notes = "Archive entry listing inspected safely in memory without executing or extracting to storage."
                )
            }
        } catch (e: Exception) {
            if (e.message?.contains("encrypted", ignoreCase = true) == true) {
                DecodeResult.PasswordRequired("ZIP Archive (.zip)", "Password-protected ZIP archive.")
            } else {
                DecodeResult.RecognizedUnavailable(".zip", "Could not inspect ZIP structure.")
            }
        }
    }

    private fun inspectTextDocument(text: String): DecodeResult {
        val items = FormatRegistry.detectFromTextLines(text)
        if (items.isEmpty()) {
            return DecodeResult.RecognizedUnavailable(".txt", "Text document is empty.")
        }
        val first = items.first()
        if (items.size == 1 && (first.detection.identifier == "vmess://" || first.detection.identifier == "vless://" || first.detection.identifier == "trojan://" || first.detection.identifier == ".ovpn" || first.detection.identifier == ".conf" || first.detection.identifier == ".json")) {
            return inspect(first.detection.identifier, first.detection.formatType, rawText = first.rawLine)
        }
        val pairs = items.take(15).mapIndexed { index, item ->
            "Line ${index + 1}" to "${item.detection.displayName} (${item.detection.identifier})"
        }
        return DecodeResult.Decoded(
            formatLabel = "Text Link Bundle (.txt)",
            summaryPairs = pairs + ("Total Lines Detected" to items.size.toString()),
            redactedFields = listOf("Raw payloads hidden in summary"),
            notes = "Each line was inspected independently against the Format Registry."
        )
    }
}
