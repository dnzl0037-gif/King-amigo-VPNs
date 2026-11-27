package com.example

import com.example.data.model.FormatRegistryEntry
import com.example.data.model.FormatType
import com.example.domain.FormatRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FormatRegistryTest {

    @Test
    fun `registry contains exactly 74 extensions and 101 uri schemes with unique keys`() {
        assertEquals(74, FormatRegistry.builtInExtensions.size)
        assertEquals(101, FormatRegistry.builtInUriSchemes.size)

        val extIds = FormatRegistry.builtInExtensions.map { it.identifier.lowercase() }
        assertEquals(74, extIds.toSet().size)

        val uriIds = FormatRegistry.builtInUriSchemes.map { it.identifier.lowercase() }
        assertEquals(101, uriIds.toSet().size)

        val merged = FormatRegistry.mergedRegistry(emptyList())
        assertEquals(175, merged.size)
        assertEquals(175, merged.map { it.id }.toSet().size)
    }

    @Test
    fun `detectFromFile classifies all extension families accurately and unknown cleanly`() {
        val ehi = FormatRegistry.detectFromFile("econet_fast.ehi", byteArrayOf(1, 2, 3))
        assertTrue(ehi.known)
        assertEquals(FormatType.EXTENSION, ehi.formatType)
        assertEquals(".ehi", ehi.identifier)
        assertEquals("HTTP Injector", ehi.family)

        val sandok = FormatRegistry.detectFromFile("zimbabwe_bundle.aura", byteArrayOf(9, 8))
        assertTrue(sandok.known)
        assertEquals(FormatType.EXTENSION, sandok.formatType)
        assertEquals(".aura", sandok.identifier)
        assertEquals("Sandok Series", sandok.family)

        val unknown = FormatRegistry.detectFromFile("mystery.xyz123", byteArrayOf(0x01, 0x02))
        assertFalse(unknown.known)
        assertEquals(FormatType.UNKNOWN, unknown.formatType)
        assertEquals("Unknown format — awaiting review", unknown.statusLabel)
    }

    @Test
    fun `detectSingleText preserves case-sensitive schemes and distinguishes uri schemes from extensions`() {
        val dark = FormatRegistry.detectSingleText("DARK:encodedPayloadHere")
        assertTrue(dark.known)
        assertEquals(FormatType.URI_SCHEME, dark.formatType)
        assertEquals("DARK:", dark.identifier)

        val zoba = FormatRegistry.detectSingleText("ZOBA://server.example.com")
        assertTrue(zoba.known)
        assertEquals(FormatType.URI_SCHEME, zoba.formatType)
        assertEquals("ZOBA://", zoba.identifier)

        val locked = FormatRegistry.detectSingleText("v2box://locked=abc123")
        assertTrue(locked.known)
        assertEquals(FormatType.URI_SCHEME, locked.formatType)
        assertEquals("v2box://locked=", locked.identifier)

        val wyr = FormatRegistry.detectSingleText("WYR,INT://config-blob")
        assertTrue(wyr.known)
        assertEquals(FormatType.URI_SCHEME, wyr.formatType)
        assertEquals("WYR,INT://", wyr.identifier)
    }

    @Test
    fun `detectFromTextLines splits multiple pasted links and computes sha256 per line`() {
        val pasted = """
            vmess://eyJhZGQiOiIxLjIuMy40In0=
            vless://uuid@example.com:443?security=tls#ZW-Econet
            customunknown://test
        """.trimIndent()

        val results = FormatRegistry.detectFromTextLines(pasted)
        assertEquals(3, results.size)
        assertEquals("vmess://", results[0].detection.identifier)
        assertEquals("vless://", results[1].detection.identifier)
        assertFalse(results[2].detection.known)
        assertEquals(64, results[0].sha256Hash.length)
    }

    @Test
    fun `custom admin format entries integrate into detection dynamically`() {
        val custom = listOf(
            FormatRegistryEntry(
                id = "uri_kingamigo",
                formatType = FormatType.URI_SCHEME.name,
                identifier = "kingamigo://",
                displayName = "King Amigo Custom",
                family = "King Amigo",
                protocol = "VLESS",
                acceptsFile = false,
                acceptsText = true,
                enabled = true,
                isCustom = true
            )
        )
        val detected = FormatRegistry.detectSingleText("kingamigo://node1", custom)
        assertTrue(detected.known)
        assertEquals("kingamigo://", detected.identifier)
        assertEquals(FormatType.URI_SCHEME, detected.formatType)
    }
}
