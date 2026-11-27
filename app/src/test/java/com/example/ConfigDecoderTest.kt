package com.example

import com.example.data.model.FormatType
import com.example.domain.ConfigDecoder
import com.example.domain.DecodeResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ConfigDecoderTest {

    @Test
    fun `decodeOpenVpn extracts safe fields and redacts secret blocks`() {
        val ovpn = """
            client
            dev tun
            proto udp
            remote za.example.net 1194
            cipher AES-256-GCM
            auth-user-pass
            <key>
            -----BEGIN PRIVATE KEY-----
            SUPER_SECRET_PRIVATE_KEY_MATERIAL
            -----END PRIVATE KEY-----
            </key>
        """.trimIndent()

        val result = ConfigDecoder.inspect(".ovpn", FormatType.EXTENSION, rawText = ovpn)
        assertTrue(result is DecodeResult.Decoded)
        val decoded = result as DecodeResult.Decoded
        assertTrue(decoded.summaryPairs.any { it.first == "Remote Endpoint" && it.second == "za.example.net 1194" })
        assertTrue(decoded.summaryPairs.any { it.first == "Transport Protocol" && it.second == "udp" })
        assertFalse(decoded.summaryPairs.toString().contains("SUPER_SECRET_PRIVATE_KEY_MATERIAL"))
        assertTrue(decoded.redactedFields.contains("auth-user-pass"))
    }

    @Test
    fun `decodeWireGuard redacts PrivateKey and PresharedKey`() {
        val wg = """
            [Interface]
            PrivateKey = SECRET_WG_PRIVATE_KEY
            Address = 10.0.0.2/32
            DNS = 1.1.1.1

            [Peer]
            PublicKey = PUBLIC_KEY_VISIBLE
            Endpoint = vpn.econet.example:51820
        """.trimIndent()

        val result = ConfigDecoder.inspect(".conf", FormatType.EXTENSION, rawText = wg)
        assertTrue(result is DecodeResult.Decoded)
        val decoded = result as DecodeResult.Decoded
        assertTrue(decoded.summaryPairs.any { it.first == "PrivateKey" && it.second == "[REDACTED]" })
        assertFalse(decoded.summaryPairs.toString().contains("SECRET_WG_PRIVATE_KEY"))
        assertTrue(decoded.summaryPairs.any { it.first == "Endpoint" && it.second == "vpn.econet.example:51820" })
    }

    @Test
    fun `decodeVmessUri decodes Base64 JSON and redacts uuid`() {
        // {"ps":"ZW Econet","add":"vpn.example.com","port":"443","id":"my-secret-uuid","net":"ws","tls":"tls"}
        val rawJson = """{"ps":"ZW Econet","add":"vpn.example.com","port":"443","id":"my-secret-uuid","net":"ws","tls":"tls"}"""
        val b64 = androidBase64Encode(rawJson.toByteArray(Charsets.UTF_8))
        val result = ConfigDecoder.inspect("vmess://", FormatType.URI_SCHEME, rawText = "vmess://$b64")
        assertTrue(result is DecodeResult.Decoded)
        val decoded = result as DecodeResult.Decoded
        assertTrue(decoded.summaryPairs.any { it.first == "Server" && it.second == "vpn.example.com" })
        assertTrue(decoded.summaryPairs.any { it.first == "UUID (id)" && it.second == "[REDACTED]" })
        assertFalse(decoded.summaryPairs.toString().contains("my-secret-uuid"))
    }

    @Test
    fun `decodeVlessUri redacts userinfo uuid and preserves host port`() {
        val uri = "vless://secret-uuid-1234@za.example.com:443?type=ws&security=tls&sni=cdn.example.com#SA-Vodacom"
        val result = ConfigDecoder.inspect("vless://", FormatType.URI_SCHEME, rawText = uri)
        assertTrue(result is DecodeResult.Decoded)
        val decoded = result as DecodeResult.Decoded
        assertTrue(decoded.summaryPairs.any { it.first == "Host" && it.second == "za.example.com" })
        assertTrue(decoded.summaryPairs.any { it.first == "Port" && it.second == "443" })
        assertTrue(decoded.summaryPairs.any { it.first == "Credential / UUID" && it.second == "[REDACTED]" })
        assertFalse(decoded.summaryPairs.toString().contains("secret-uuid-1234"))
    }

    @Test
    fun `proprietary and locked formats honestly report unavailable or password required`() {
        val ehi = ConfigDecoder.inspect(".ehi", FormatType.EXTENSION, rawBytes = byteArrayOf(0x01, 0x02, 0x03))
        assertTrue(ehi is DecodeResult.RecognizedUnavailable)

        val locked = ConfigDecoder.inspect("v2box://locked=", FormatType.URI_SCHEME, rawText = "v2box://locked=abcdef")
        assertTrue(locked is DecodeResult.PasswordRequired)

        val unknown = ConfigDecoder.inspect("unknown", FormatType.UNKNOWN, rawBytes = byteArrayOf(0x7F))
        assertTrue(unknown is DecodeResult.UnknownFormat)
    }

    @Test
    fun `inspectZip safely lists entries in memory`() {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(ZipEntry("econet.ovpn"))
            zos.write("client\ndev tun\n".toByteArray())
            zos.closeEntry()
        }
        val result = ConfigDecoder.inspect(".zip", FormatType.EXTENSION, rawBytes = baos.toByteArray())
        assertTrue(result is DecodeResult.Decoded)
        val decoded = result as DecodeResult.Decoded
        assertTrue(decoded.summaryPairs.any { it.second.contains("econet.ovpn") })
    }

    private fun androidBase64Encode(bytes: ByteArray): String {
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
        val sb = StringBuilder()
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i].toInt() and 0xFF
            val b1 = if (i + 1 < bytes.size) bytes[i + 1].toInt() and 0xFF else -1
            val b2 = if (i + 2 < bytes.size) bytes[i + 2].toInt() and 0xFF else -1
            sb.append(alphabet[b0 ushr 2])
            sb.append(alphabet[((b0 and 0x03) shl 4) or (if (b1 >= 0) (b1 ushr 4) else 0)])
            sb.append(if (b1 >= 0) alphabet[((b1 and 0x0F) shl 2) or (if (b2 >= 0) (b2 ushr 6) else 0)] else '=')
            sb.append(if (b2 >= 0) alphabet[b2 and 0x3F] else '=')
            i += 3
        }
        return sb.toString()
    }
}
