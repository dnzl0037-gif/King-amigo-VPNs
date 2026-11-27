package com.example.domain

import com.example.data.model.FormatRegistryEntry
import com.example.data.model.FormatType
import java.security.MessageDigest
import java.util.Locale

data class DetectedFormatResult(
    val formatType: FormatType,
    val identifier: String,
    val displayName: String,
    val family: String,
    val protocol: String,
    val known: Boolean,
    val statusLabel: String
)

data class DetectedTextItem(
    val rawLine: String,
    val detection: DetectedFormatResult,
    val sha256Hash: String
)

object FormatRegistry {

    private fun ext(
        identifier: String,
        displayName: String,
        family: String,
        protocol: String,
        description: String
    ) = FormatRegistryEntry(
        id = "ext_${identifier.removePrefix(".").lowercase(Locale.US)}",
        formatType = FormatType.EXTENSION.name,
        identifier = identifier,
        displayName = displayName,
        family = family,
        protocol = protocol,
        description = description,
        acceptsFile = true,
        acceptsText = identifier in setOf(".ovpn", ".conf", ".json", ".txt"),
        enabled = true,
        isCustom = false
    )

    private fun uri(
        identifier: String,
        displayName: String,
        family: String,
        protocol: String,
        description: String
    ) = FormatRegistryEntry(
        id = "uri_${identifier.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_").trim('_')}",
        formatType = FormatType.URI_SCHEME.name,
        identifier = identifier,
        displayName = displayName,
        family = family,
        protocol = protocol,
        description = description,
        acceptsFile = false,
        acceptsText = true,
        enabled = true,
        isCustom = false
    )

    val builtInExtensions: List<FormatRegistryEntry> = listOf(
        // A. Traditional file extensions (6)
        ext(".ovpn", "OpenVPN Profile", "OpenVPN Connect", "OpenVPN", "Standard OpenVPN configuration file"),
        ext(".conf", "Generic / WireGuard Config", "WireGuard", "WireGuard", "INI-style tunnel or WireGuard configuration"),
        ext(".json", "Xray / V2Ray / Sing-box JSON", "V2Ray / Xray", "VLESS / VMess", "Structured JSON proxy configuration"),
        ext(".txt", "Plain Text Config / Links", "Universal Text", "Multi-Protocol", "Text document containing VPN links or payloads"),
        ext(".vpn", "Generic VPN Config", "Generic VPN", "Proprietary Tunnel", "Standard .vpn configuration container"),
        ext(".zip", "Archive Bundle", "Archive Bundle", "Multi-Protocol", "ZIP archive containing configuration files"),

        // B. HABIBI DECODEZ format list
        // EHI (2)
        ext(".ehi", "HTTP Injector Config", "HTTP Injector", "SSH / SSL", "Evozi HTTP Injector configuration file"),
        ext(".ehil", "HTTP Injector Lite Config", "HTTP Injector", "SSH / SSL", "HTTP Injector Lite configuration file"),
        // HC (1)
        ext(".hc", "HTTP Custom Config", "HTTP Custom", "SSH / SSL", "HTTP Custom tunnel configuration"),
        // NPVT (3)
        ext(".npvt", "NapsternetV Config", "NapsternetV", "VLESS / VMess", "NapsternetV encrypted tunnel config"),
        ext(".npvtsub", "NapsternetV Subscription", "NapsternetV", "VLESS / VMess", "NapsternetV subscription bundle"),
        ext(".npv4", "NapsternetV v4 Config", "NapsternetV", "VLESS / VMess", "NapsternetV v4 configuration file"),
        // DARK (1)
        ext(".dark", "Dark Tunnel Config", "Dark Tunnel", "SSH / SSL", "Dark Tunnel configuration file"),
        // SSC (1)
        ext(".ssc", "SSC Tunnel Config", "SSC Tunnel", "SSH / SSL", "SSC Tunnel encrypted config"),
        // EV2RAY (1)
        ext(".v2", "eV2Ray Config", "eV2Ray", "VLESS / VMess", "eV2Ray exported configuration"),
        // HTTP TWEAK (1)
        ext(".ht", "HTTP Tweak Config", "HTTP Tweak", "HTTP Payload", "HTTP Tweak tunnel file"),
        // SIP (1)
        ext(".sip", "SocksIP Config", "SocksIP", "Socks5", "SocksIP tunnel configuration"),
        // HAT (1)
        ext(".hat", "HA Tunnel Plus Config", "HA Tunnel Plus", "Proprietary Tunnel", "HA Tunnel Plus configuration file"),
        // NETMOD (1)
        ext(".nm", "NetMod Config", "NetMod", "VLESS / VMess", "NetMod Syna exported configuration"),
        // OPENTUNNEL (1)
        ext(".tnl", "OpenTunnel Config", "OpenTunnel", "SSH / SSL", "OpenTunnel configuration file"),
        // SLIPNET (1)
        ext(".slipnet", "SlipNet Config", "SlipNet", "DNSTT / DNS", "SlipNet encrypted configuration"),
        // TLS (1)
        ext(".tls", "TLS Tunnel Config", "TLS Tunnel", "SSH / SSL", "TLS Tunnel configuration file"),
        // LINKLAYER (1)
        ext(".lnk", "LinkLayer VPN Config", "LinkLayer VPN", "Proprietary Tunnel", "LinkLayer VPN configuration file"),
        // MINA (2)
        ext(".mina", "Mina VPN Config", "Mina VPN", "Proprietary Tunnel", "MinaProNet configuration file"),
        ext(".oc", "Mina OC Config", "Mina VPN", "Proprietary Tunnel", "Mina OC tunnel configuration"),
        // SANDOK (25)
        ext(".aura", "Aura Tunnel Config", "Sandok Series", "Proprietary Tunnel", "Sandok family Aura config"),
        ext(".bcl", "BCL Tunnel Config", "Sandok Series", "Proprietary Tunnel", "Sandok family BCL config"),
        ext(".bee", "Bee Tunnel Config", "Sandok Series", "Proprietary Tunnel", "Sandok family Bee config"),
        ext(".btv", "BTV Tunnel Config", "Sandok Series", "Proprietary Tunnel", "Sandok family BTV config"),
        ext(".ena", "ENA Tunnel Config", "Sandok Series", "Proprietary Tunnel", "Sandok family ENA config"),
        ext(".vel", "VEL Tunnel Config", "Sandok Series", "Proprietary Tunnel", "Sandok family VEL config"),
        ext(".eta", "ETA Tunnel Config", "Sandok Series", "Proprietary Tunnel", "Sandok family ETA config"),
        ext(".fix", "FIX Tunnel Config", "Sandok Series", "Proprietary Tunnel", "Sandok family FIX config"),
        ext(".glory", "Glory Tunnel Config", "Sandok Series", "Proprietary Tunnel", "Sandok family Glory config"),
        ext(".marvs", "Marvs Tunnel Config", "Sandok Series", "Proprietary Tunnel", "Sandok family Marvs config"),
        ext(".nur", "Nur Tunnel Config", "Sandok Series", "Proprietary Tunnel", "Sandok family Nur config"),
        ext(".mdvpn", "MDVPN Config", "Sandok Series", "Proprietary Tunnel", "Sandok family MDVPN config"),
        ext(".md", "MD Tunnel Config", "Sandok Series", "Proprietary Tunnel", "Sandok family MD config"),
        ext(".ost", "OST Tunnel Config", "Sandok Series", "Proprietary Tunnel", "Sandok family OST config"),
        ext(".osv", "OSV Tunnel Config", "Sandok Series", "Proprietary Tunnel", "Sandok family OSV config"),
        ext(".ry", "RY Tunnel Config", "Sandok Series", "Proprietary Tunnel", "Sandok family RY config"),
        ext(".t20", "T20 Tunnel Config", "Sandok Series", "Proprietary Tunnel", "Sandok family T20 config"),
        ext(".tik", "Tik Tunnel Config", "Sandok Series", "Proprietary Tunnel", "Sandok family Tik config"),
        ext(".tsm", "TSM Tunnel Config", "Sandok Series", "Proprietary Tunnel", "Sandok family TSM config"),
        ext(".tx", "TX Tunnel Config", "Sandok Series", "Proprietary Tunnel", "Sandok family TX config"),
        ext(".ulti", "Ulti Tunnel Config", "Sandok Series", "Proprietary Tunnel", "Sandok family Ulti config"),
        ext(".ultra", "Ultra Tunnel Config", "Sandok Series", "Proprietary Tunnel", "Sandok family Ultra config"),
        ext(".vlx", "VLX Tunnel Config", "Sandok Series", "Proprietary Tunnel", "Sandok family VLX config"),
        ext(".wolf", "Wolf Tunnel Config", "Sandok Series", "Proprietary Tunnel", "Sandok family Wolf config"),
        ext(".mmt", "MMT Tunnel Config", "Sandok Series", "Proprietary Tunnel", "Sandok family MMT config"),
        // RENZ (8)
        ext(".tcx", "TCX Tunnel Config", "Renz Series", "Proprietary Tunnel", "Renz family TCX config"),
        ext(".7net", "7Net VPN Config", "Renz Series", "Proprietary Tunnel", "Renz family 7Net config"),
        ext(".ihome", "iHome VPN Config", "Renz Series", "Proprietary Tunnel", "Renz family iHome config"),
        ext(".xhypher", "Xhypher Tunnel Config", "Renz Series", "Proprietary Tunnel", "Renz family Xhypher config"),
        ext(".izph", "IZPH VPN Config", "Renz Series", "Proprietary Tunnel", "Renz family IZPH config"),
        ext(".osp", "OSP Tunnel Config", "Renz Series", "Proprietary Tunnel", "Renz family OSP config"),
        ext(".bshield", "BShield Net Config", "Renz Series", "Proprietary Tunnel", "Renz family BShield config"),
        ext(".enz", "Enz Tunnel Lite Config", "Renz Series", "Proprietary Tunnel", "Renz family Enz config"),
        // PRINCE (8)
        ext(".apnalite", "ApnaLite VPN Config", "Prince Series", "Proprietary Tunnel", "Prince family ApnaLite config"),
        ext(".bdnet", "BDNet VPN Config", "Prince Series", "Proprietary Tunnel", "Prince family BDNet config"),
        ext(".hxt", "HXT Tunnel Config", "Prince Series", "Proprietary Tunnel", "Prince family HXT config"),
        ext(".4ulite", "4uLite VPN Config", "Prince Series", "Proprietary Tunnel", "Prince family 4uLite config"),
        ext(".fnf", "FNF Tunnel Config", "Prince Series", "Proprietary Tunnel", "Prince family FNF config"),
        ext(".omanova", "Omanova VPN Config", "Prince Series", "Proprietary Tunnel", "Prince family Omanova config"),
        ext(".ursa", "Ursa VPN Config", "Prince Series", "Proprietary Tunnel", "Prince family Ursa config"),
        ext(".hsome", "Hsome VPN Config", "Prince Series", "Proprietary Tunnel", "Prince family Hsome config"),
        // STARK / ZIV / WYR / INT / EUT / NOOBDEV
        ext(".stk", "Stark VPN Config", "Stark VPN", "Proprietary Tunnel", "Stark VPN Reloaded configuration"),
        ext(".ziv", "ZIVPN Config", "ZIVPN", "UDP / Hysteria", "ZIVPN UDP tunnel configuration"),
        ext(".wyr", "WYR Tunnel Config", "WYR Tunnel", "Proprietary Tunnel", "WYR tunnel configuration"),
        ext(".int", "INT Tunnel Config", "INT Tunnel", "Proprietary Tunnel", "INT tunnel configuration"),
        ext(".eut", "EUT VPN Config", "EUT VPN", "Proprietary Tunnel", "EUT VPN configuration file"),
        ext(".maya", "Maya Tunnel Config", "NoobDev", "Proprietary Tunnel", "NoobDev Maya tunnel configuration"),
        ext(".roy", "Roy Tunnel Config", "NoobDev", "Proprietary Tunnel", "NoobDev Roy tunnel configuration"),
        ext(".ar", "AR Tunnel Config", "NoobDev", "Proprietary Tunnel", "NoobDev AR tunnel configuration")
    )

    val builtInUriSchemes: List<FormatRegistryEntry> = listOf(
        // C. HTTP TWEAK
        uri("httptweak://", "HTTP Tweak URI", "HTTP Tweak", "HTTP Payload", "HTTP Tweak direct import URI"),
        // D. V2BOX
        uri("v2box://locked=", "V2Box Locked URI", "V2Box", "VLESS / VMess", "V2Box locked configuration link"),
        // NETMOD (8)
        uri("nm-vmess://", "NetMod VMess", "NetMod", "VMess", "NetMod VMess link"),
        uri("nm-vless://", "NetMod VLESS", "NetMod", "VLESS", "NetMod VLESS link"),
        uri("nm-dns://", "NetMod DNS", "NetMod", "DNSTT / DNS", "NetMod DNSTT link"),
        uri("nm-trojan://", "NetMod Trojan", "NetMod", "Trojan", "NetMod Trojan link"),
        uri("nm-ssh://", "NetMod SSH", "NetMod", "SSH / SSL", "NetMod SSH link"),
        uri("nm-ssr://", "NetMod SSR", "NetMod", "Shadowsocks", "NetMod ShadowsocksR link"),
        uri("nm-ss://", "NetMod SS", "NetMod", "Shadowsocks", "NetMod Shadowsocks link"),
        uri("nm-xray-json://", "NetMod Xray JSON", "NetMod", "VLESS / VMess", "NetMod Xray JSON link"),
        // ARMOD (7)
        uri("ar-dns://", "ArMod DNS", "ArMod Tunnel", "DNSTT / DNS", "ArMod DNS tunnel link"),
        uri("ar-vless://", "ArMod VLESS", "ArMod Tunnel", "VLESS", "ArMod VLESS link"),
        uri("ar-vmess://", "ArMod VMess", "ArMod Tunnel", "VMess", "ArMod VMess link"),
        uri("ar-trojan://", "ArMod Trojan", "ArMod Tunnel", "Trojan", "ArMod Trojan link"),
        uri("ar-ssr://", "ArMod SSR", "ArMod Tunnel", "Shadowsocks", "ArMod ShadowsocksR link"),
        uri("ar-trojan-go://", "ArMod Trojan-Go", "ArMod Tunnel", "Trojan", "ArMod Trojan-Go link"),
        uri("ar-ssh://", "ArMod SSH", "ArMod Tunnel", "SSH / SSL", "ArMod SSH link"),
        // HOWDY (3)
        uri("howdy://", "Howdy URI", "Howdy", "Proprietary Tunnel", "Howdy tunnel link"),
        uri("n7pr://", "Howdy N7PR URI", "Howdy", "Proprietary Tunnel", "Howdy N7PR tunnel link"),
        uri("Mark://", "Howdy Mark URI", "Howdy", "Proprietary Tunnel", "Howdy Mark tunnel link"),
        // GENERIC VMESS / VLESS / TROJAN (3)
        uri("vmess://", "VMess Standard URI", "V2Ray / Xray", "VMess", "Standard Base64-encoded VMess URI"),
        uri("vless://", "VLESS Standard URI", "V2Ray / Xray", "VLESS", "Standard Xray VLESS URI"),
        uri("trojan://", "Trojan Standard URI", "V2Ray / Xray", "Trojan", "Standard Trojan TLS URI"),
        // XRAYPB (5)
        uri("pb-vmess://", "XrayPB VMess", "XrayPB", "VMess", "XrayPB VMess link"),
        uri("pb-ss://", "XrayPB Shadowsocks", "XrayPB", "Shadowsocks", "XrayPB Shadowsocks link"),
        uri("pb-socks://", "XrayPB Socks5", "XrayPB", "Socks5", "XrayPB Socks5 link"),
        uri("pb-vless://", "XrayPB VLESS", "XrayPB", "VLESS", "XrayPB VLESS link"),
        uri("pb-trojan://", "XrayPB Trojan", "XrayPB", "Trojan", "XrayPB Trojan link"),
        // ZIVPN (1)
        uri("zivpn://", "ZIVPN URI", "ZIVPN", "UDP / Hysteria", "ZIVPN direct link"),
        // HAPP (2)
        uri("happ://", "Happ Proxy URI", "Happ", "VLESS / VMess", "Happ configuration link"),
        uri("happ2://", "Happ2 Proxy URI", "Happ", "VLESS / VMess", "Happ v2 configuration link"),
        // WYR / INT (1)
        uri("WYR,INT://", "WYR/INT Tunnel URI", "WYR Tunnel", "Proprietary Tunnel", "WYR/INT shared URI link"),
        // EUT TUN (1)
        uri("eut-settings://", "EUT Tun Settings URI", "EUT VPN", "Proprietary Tunnel", "EUT VPN settings link"),
        // ZOBA (1)
        uri("ZOBA://", "ZOBA Tunnel URI", "ZOBA", "Proprietary Tunnel", "ZOBA tunnel link"),
        // EC (1)
        uri("EC://", "EC Tunnel URI", "EC Tunnel", "Proprietary Tunnel", "EC tunnel link"),
        // SLIPNET-ENC (1)
        uri("slipnet-enc://", "SlipNet Encrypted URI", "SlipNet", "DNSTT / DNS", "SlipNet encrypted tunnel link"),
        // DARK (2)
        uri("DARK:", "Dark Tunnel Prefix", "Dark Tunnel", "SSH / SSL", "Dark Tunnel encoded string"),
        uri("darktunnel://", "Dark Tunnel URI", "Dark Tunnel", "SSH / SSL", "Dark Tunnel direct link"),
        // SSC (1)
        uri("ssc://", "SSC Tunnel URI", "SSC Tunnel", "SSH / SSL", "SSC Tunnel link"),
        // SANDOK (27)
        uri("aura://", "Aura URI", "Sandok Series", "Proprietary Tunnel", "Sandok family Aura link"),
        uri("bcl://", "BCL URI", "Sandok Series", "Proprietary Tunnel", "Sandok family BCL link"),
        uri("bee://", "Bee URI", "Sandok Series", "Proprietary Tunnel", "Sandok family Bee link"),
        uri("btv://", "BTV URI", "Sandok Series", "Proprietary Tunnel", "Sandok family BTV link"),
        uri("ena://", "ENA URI", "Sandok Series", "Proprietary Tunnel", "Sandok family ENA link"),
        uri("vel://", "VEL URI", "Sandok Series", "Proprietary Tunnel", "Sandok family VEL link"),
        uri("eta://", "ETA URI", "Sandok Series", "Proprietary Tunnel", "Sandok family ETA link"),
        uri("fix://", "FIX URI", "Sandok Series", "Proprietary Tunnel", "Sandok family FIX link"),
        uri("glory://", "Glory URI", "Sandok Series", "Proprietary Tunnel", "Sandok family Glory link"),
        uri("marvs://", "Marvs URI", "Sandok Series", "Proprietary Tunnel", "Sandok family Marvs link"),
        uri("nur://", "Nur URI", "Sandok Series", "Proprietary Tunnel", "Sandok family Nur link"),
        uri("mdvpn://", "MDVPN URI", "Sandok Series", "Proprietary Tunnel", "Sandok family MDVPN link"),
        uri("md://", "MD URI", "Sandok Series", "Proprietary Tunnel", "Sandok family MD link"),
        uri("ost://", "OST URI", "Sandok Series", "Proprietary Tunnel", "Sandok family OST link"),
        uri("osv://", "OSV URI", "Sandok Series", "Proprietary Tunnel", "Sandok family OSV link"),
        uri("ry://", "RY URI", "Sandok Series", "Proprietary Tunnel", "Sandok family RY link"),
        uri("t20://", "T20 URI", "Sandok Series", "Proprietary Tunnel", "Sandok family T20 link"),
        uri("tik://", "Tik URI", "Sandok Series", "Proprietary Tunnel", "Sandok family Tik link"),
        uri("tsm://", "TSM URI", "Sandok Series", "Proprietary Tunnel", "Sandok family TSM link"),
        uri("tx://", "TX URI", "Sandok Series", "Proprietary Tunnel", "Sandok family TX link"),
        uri("ulti://", "Ulti URI", "Sandok Series", "Proprietary Tunnel", "Sandok family Ulti link"),
        uri("ultra://", "Ultra URI", "Sandok Series", "Proprietary Tunnel", "Sandok family Ultra link"),
        uri("vlx://", "VLX URI", "Sandok Series", "Proprietary Tunnel", "Sandok family VLX link"),
        uri("wolf://", "Wolf URI", "Sandok Series", "Proprietary Tunnel", "Sandok family Wolf link"),
        uri("mmt://", "MMT URI", "Sandok Series", "Proprietary Tunnel", "Sandok family MMT link"),
        uri("mehaf://", "Mehaf URI", "Sandok Series", "Proprietary Tunnel", "Sandok family Mehaf link"),
        uri("deep://", "Deep URI", "Sandok Series", "Proprietary Tunnel", "Sandok family Deep link"),
        // RENZ (17)
        uri("tcx://", "TCX URI", "Renz Series", "Proprietary Tunnel", "Renz family TCX link"),
        uri("tcxtunnelplus://", "TCX Tunnel Plus URI", "Renz Series", "Proprietary Tunnel", "Renz family TCX Tunnel Plus link"),
        uri("tunnelcoreplus://", "TunnelCore Plus URI", "Renz Series", "Proprietary Tunnel", "Renz family TunnelCore Plus link"),
        uri("7net://", "7Net URI", "Renz Series", "Proprietary Tunnel", "Renz family 7Net link"),
        uri("7netvpn://", "7Net VPN URI", "Renz Series", "Proprietary Tunnel", "Renz family 7Net VPN link"),
        uri("ihome://", "iHome URI", "Renz Series", "Proprietary Tunnel", "Renz family iHome link"),
        uri("ihomevpn://", "iHome VPN URI", "Renz Series", "Proprietary Tunnel", "Renz family iHome VPN link"),
        uri("xhypher://", "Xhypher URI", "Renz Series", "Proprietary Tunnel", "Renz family Xhypher link"),
        uri("xhyphertunnelpro://", "Xhypher Tunnel Pro URI", "Renz Series", "Proprietary Tunnel", "Renz family Xhypher Tunnel Pro link"),
        uri("izph://", "IZPH URI", "Renz Series", "Proprietary Tunnel", "Renz family IZPH link"),
        uri("izphvpnpro://", "IZPH VPN Pro URI", "Renz Series", "Proprietary Tunnel", "Renz family IZPH VPN Pro link"),
        uri("osp://", "OSP URI", "Renz Series", "Proprietary Tunnel", "Renz family OSP link"),
        uri("osptunnel://", "OSP Tunnel URI", "Renz Series", "Proprietary Tunnel", "Renz family OSP Tunnel link"),
        uri("bshield://", "BShield URI", "Renz Series", "Proprietary Tunnel", "Renz family BShield link"),
        uri("bshieldnet://", "BShieldNet URI", "Renz Series", "Proprietary Tunnel", "Renz family BShieldNet link"),
        uri("enz://", "Enz URI", "Renz Series", "Proprietary Tunnel", "Renz family Enz link"),
        uri("enztunnellite://", "Enz Tunnel Lite URI", "Renz Series", "Proprietary Tunnel", "Renz family Enz Tunnel Lite link"),
        // NOOBDEV (5)
        uri("maya://", "Maya URI", "NoobDev", "Proprietary Tunnel", "NoobDev Maya link"),
        uri("asl://", "ASL URI", "NoobDev", "Proprietary Tunnel", "NoobDev ASL link"),
        uri("roy://", "Roy URI", "NoobDev", "Proprietary Tunnel", "NoobDev Roy link"),
        uri("ar://", "AR URI", "NoobDev", "Proprietary Tunnel", "NoobDev AR link"),
        uri("jez://", "Jez URI", "NoobDev", "Proprietary Tunnel", "NoobDev Jez link"),
        // SYLNET (1)
        uri("mludp://", "SylNet MLUDP URI", "SylNet", "UDP / Hysteria", "SylNet MLUDP tunnel link"),
        // PRINCE (12)
        uri("apnalite://", "ApnaLite URI", "Prince Series", "Proprietary Tunnel", "Prince family ApnaLite link"),
        uri("apnavpn://", "ApnaVPN URI", "Prince Series", "Proprietary Tunnel", "Prince family ApnaVPN link"),
        uri("bdnet://", "BDNet URI", "Prince Series", "Proprietary Tunnel", "Prince family BDNet link"),
        uri("hxt://", "HXT URI", "Prince Series", "Proprietary Tunnel", "Prince family HXT link"),
        uri("4ulite://", "4uLite URI", "Prince Series", "Proprietary Tunnel", "Prince family 4uLite link"),
        uri("fnf://", "FNF URI", "Prince Series", "Proprietary Tunnel", "Prince family FNF link"),
        uri("omanova://", "Omanova URI", "Prince Series", "Proprietary Tunnel", "Prince family Omanova link"),
        uri("ursa://", "Ursa URI", "Prince Series", "Proprietary Tunnel", "Prince family Ursa link"),
        uri("hsome://", "Hsome URI", "Prince Series", "Proprietary Tunnel", "Prince family Hsome link"),
        uri("taj://", "Taj URI", "Prince Series", "Proprietary Tunnel", "Prince family Taj link"),
        uri("mxpro://", "MXPro URI", "Prince Series", "Proprietary Tunnel", "Prince family MXPro link"),
        uri("mxt://", "MXT URI", "Prince Series", "Proprietary Tunnel", "Prince family MXT link")
    )

    fun mergedRegistry(customEntries: List<FormatRegistryEntry>): List<FormatRegistryEntry> {
        val byKey = LinkedHashMap<String, FormatRegistryEntry>()
        for (entry in builtInExtensions + builtInUriSchemes) {
            val key = "${entry.formatType}:${entry.identifier.lowercase(Locale.US)}"
            byKey[key] = entry
        }
        for (entry in customEntries) {
            val key = "${entry.formatType}:${entry.identifier.lowercase(Locale.US)}"
            byKey[key] = entry.copy(isCustom = true)
        }
        return byKey.values.toList()
    }

    fun detectFromFile(
        fileName: String,
        bytes: ByteArray,
        customEntries: List<FormatRegistryEntry> = emptyList()
    ): DetectedFormatResult {
        val all = mergedRegistry(customEntries).filter { it.enabled && it.formatTypeEnum() == FormatType.EXTENSION }
        val dotIndex = fileName.lastIndexOf('.')
        val ext = if (dotIndex >= 0 && dotIndex < fileName.length - 1) {
            fileName.substring(dotIndex).lowercase(Locale.US)
        } else ""

        val matched = if (ext.isNotEmpty()) {
            all.firstOrNull { it.identifier.equals(ext, ignoreCase = true) }
        } else null

        if (matched != null) {
            // Check content signature hint for .txt or .conf if applicable, without overriding extension registry
            return DetectedFormatResult(
                formatType = FormatType.EXTENSION,
                identifier = matched.identifier,
                displayName = matched.displayName,
                family = matched.family,
                protocol = matched.protocol,
                known = true,
                statusLabel = "Detected ${matched.displayName} (${matched.identifier})"
            )
        }

        // Signature fallback for common text/zip payloads without extension
        if (bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()) {
            return DetectedFormatResult(
                formatType = FormatType.EXTENSION,
                identifier = ".zip",
                displayName = "Archive Bundle",
                family = "Archive Bundle",
                protocol = "Multi-Protocol",
                known = true,
                statusLabel = "Detected ZIP signature (.zip)"
            )
        }

        return DetectedFormatResult(
            formatType = FormatType.UNKNOWN,
            identifier = ext.ifEmpty { "unknown" },
            displayName = "Unknown Format",
            family = "Unknown",
            protocol = "Unknown",
            known = false,
            statusLabel = "Unknown format — awaiting review"
        )
    }

    fun detectSingleText(
        rawText: String,
        customEntries: List<FormatRegistryEntry> = emptyList()
    ): DetectedFormatResult {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) {
            return DetectedFormatResult(
                formatType = FormatType.UNKNOWN,
                identifier = "unknown",
                displayName = "Empty Input",
                family = "Unknown",
                protocol = "Unknown",
                known = false,
                statusLabel = "Unknown format — awaiting review"
            )
        }

        val schemes = mergedRegistry(customEntries)
            .filter { it.enabled && it.formatTypeEnum() == FormatType.URI_SCHEME }
            .sortedByDescending { it.identifier.length }

        // Exact prefix first, then case-insensitive prefix
        val matched = schemes.firstOrNull { trimmed.startsWith(it.identifier) }
            ?: schemes.firstOrNull { trimmed.startsWith(it.identifier, ignoreCase = true) }

        if (matched != null) {
            return DetectedFormatResult(
                formatType = FormatType.URI_SCHEME,
                identifier = matched.identifier,
                displayName = matched.displayName,
                family = matched.family,
                protocol = matched.protocol,
                known = true,
                statusLabel = "Detected ${matched.displayName} (${matched.identifier})"
            )
        }

        // Check if raw text is an OpenVPN, WireGuard, or Xray JSON config
        val lower = trimmed.lowercase(Locale.US)
        if ((trimmed.startsWith("{") && trimmed.endsWith("}")) &&
            (lower.contains("\"outbounds\"") || lower.contains("\"inbounds\""))
        ) {
            return DetectedFormatResult(
                formatType = FormatType.EXTENSION,
                identifier = ".json",
                displayName = "Xray / V2Ray / Sing-box JSON",
                family = "V2Ray / Xray",
                protocol = "VLESS / VMess",
                known = true,
                statusLabel = "Detected JSON Proxy Config (.json)"
            )
        }
        if (lower.contains("remote ") && (lower.contains("client") || lower.contains("dev tun"))) {
            return DetectedFormatResult(
                formatType = FormatType.EXTENSION,
                identifier = ".ovpn",
                displayName = "OpenVPN Profile",
                family = "OpenVPN Connect",
                protocol = "OpenVPN",
                known = true,
                statusLabel = "Detected OpenVPN Text (.ovpn)"
            )
        }
        if (lower.contains("[interface]") && lower.contains("[peer]")) {
            return DetectedFormatResult(
                formatType = FormatType.EXTENSION,
                identifier = ".conf",
                displayName = "WireGuard Config",
                family = "WireGuard",
                protocol = "WireGuard",
                known = true,
                statusLabel = "Detected WireGuard Config (.conf)"
            )
        }

        return DetectedFormatResult(
            formatType = FormatType.UNKNOWN,
            identifier = "unknown",
            displayName = "Unknown Format",
            family = "Unknown",
            protocol = "Unknown",
            known = false,
            statusLabel = "Unknown format — awaiting review"
        )
    }

    fun detectFromTextLines(
        rawText: String,
        customEntries: List<FormatRegistryEntry> = emptyList()
    ): List<DetectedTextItem> {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return emptyList()

        // If multi-line structured config (JSON, OpenVPN, WireGuard), keep as single item
        val lower = trimmed.lowercase(Locale.US)
        val isStructuredDoc = (trimmed.startsWith("{") && trimmed.endsWith("}")) ||
            (lower.contains("[interface]") && lower.contains("[peer]")) ||
            (lower.contains("remote ") && lower.contains("dev tun"))

        if (isStructuredDoc) {
            return listOf(
                DetectedTextItem(
                    rawLine = rawText,
                    detection = detectSingleText(rawText, customEntries),
                    sha256Hash = sha256Hex(rawText.toByteArray(Charsets.UTF_8))
                )
            )
        }

        // Otherwise split non-blank lines so multiple pasted VPN links are detected separately
        val lines = rawText.lines().filter { it.isNotBlank() }
        return lines.map { line ->
            val trimmedLine = line.trim()
            DetectedTextItem(
                rawLine = line,
                detection = detectSingleText(trimmedLine, customEntries),
                sha256Hash = sha256Hex(trimmedLine.toByteArray(Charsets.UTF_8))
            )
        }
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
