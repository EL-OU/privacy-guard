package com.privacyguard.app.firewall.packet

class DnsQuery(
    val id: Int,
    /** Lower-cased query name, e.g. "tracker.example.com". */
    val name: String,
    val type: Int,
    /** Absolute buffer offset just past the first question (QNAME + QTYPE + QCLASS). */
    val questionEnd: Int,
)

object DnsParser {
    const val RCODE_NXDOMAIN = 3

    /** Parses a standard DNS query message located at [offset] in [b]. Returns null if malformed. */
    fun parseQuery(b: ByteArray, offset: Int, length: Int): DnsQuery? {
        if (length < 12 || offset < 0 || offset + length > b.size) return null
        val end = offset + length
        val flags = PacketParser.u16(b, offset + 2)
        if ((flags and 0x8000) != 0) return null // a response, not a query
        if (PacketParser.u16(b, offset + 4) < 1) return null // no question
        var p = offset + 12
        val name = StringBuilder()
        var labels = 0
        while (true) {
            if (p >= end) return null
            val len = PacketParser.u8(b, p)
            if (len == 0) {
                p++
                break
            }
            if ((len and 0xC0) != 0) return null // compression is not valid in a query's first QNAME
            if (p + 1 + len > end || ++labels > 127) return null
            if (name.isNotEmpty()) name.append('.')
            for (i in 1..len) name.append((b[p + i].toInt() and 0xFF).toChar())
            p += 1 + len
        }
        if (p + 4 > end) return null
        val type = PacketParser.u16(b, p)
        p += 4
        return DnsQuery(PacketParser.u16(b, offset), name.toString().lowercase(), type, p)
    }
}

/**
 * Builds an NXDOMAIN answer to a blocked app's DNS query and returns a complete IP packet to
 * write back into the TUN interface. The blocked app then fails immediately instead of waiting
 * for a DNS timeout. The answer is generated locally; nothing is forwarded to any resolver.
 */
object DnsBlockResponder {

    fun build(b: ByteArray, pkt: PacketInfo, query: DnsQuery): ByteArray? {
        if (pkt.protocol != IpProtocol.UDP) return null
        if (pkt.version == 6 && pkt.transportOffset != 40) return null // skip IPv6 with extension headers
        val ipLen = pkt.transportOffset
        val dnsStart = pkt.payloadOffset
        val dnsLen = query.questionEnd - dnsStart
        if (dnsLen < 12) return null
        val udpLen = 8 + dnsLen
        val total = ipLen + udpLen
        val out = ByteArray(total)

        System.arraycopy(b, 0, out, 0, ipLen)
        System.arraycopy(b, dnsStart, out, ipLen + 8, dnsLen)

        // DNS header: QR=1, keep opcode and RD, RA=1, RCODE=NXDOMAIN; 1 question, 0 answers.
        val d = ipLen + 8
        val reqFlags = PacketParser.u16(b, dnsStart + 2)
        put16(out, d + 2, 0x8000 or (reqFlags and 0x7900) or 0x0080 or DnsParser.RCODE_NXDOMAIN)
        put16(out, d + 4, 1)
        put16(out, d + 6, 0)
        put16(out, d + 8, 0)
        put16(out, d + 10, 0)

        // UDP header with swapped ports.
        put16(out, ipLen, pkt.destinationPort)
        put16(out, ipLen + 2, pkt.sourcePort)
        put16(out, ipLen + 4, udpLen)
        put16(out, ipLen + 6, 0)

        val srcOff: Int
        val addrLen: Int
        if (pkt.version == 4) {
            System.arraycopy(pkt.destination, 0, out, 12, 4)
            System.arraycopy(pkt.source, 0, out, 16, 4)
            put16(out, 2, total)
            put16(out, 6, 0) // no fragmentation
            out[8] = 64 // TTL
            put16(out, 10, 0)
            put16(out, 10, Checksum.fold(Checksum.sum(out, 0, ipLen)))
            srcOff = 12; addrLen = 4
        } else {
            System.arraycopy(pkt.destination, 0, out, 8, 16)
            System.arraycopy(pkt.source, 0, out, 24, 16)
            put16(out, 4, udpLen)
            out[7] = 64 // hop limit
            srcOff = 8; addrLen = 16
        }

        // UDP checksum over the pseudo-header (mandatory for IPv6, good practice for IPv4).
        var sum = Checksum.sum(out, srcOff, addrLen * 2)
        sum += IpProtocol.UDP.toLong() + udpLen.toLong()
        sum = Checksum.sum(out, ipLen, udpLen, sum)
        var c = Checksum.fold(sum)
        if (c == 0) c = 0xFFFF
        put16(out, ipLen + 6, c)
        return out
    }

    private fun put16(b: ByteArray, i: Int, v: Int) {
        b[i] = (v ushr 8).toByte()
        b[i + 1] = v.toByte()
    }
}
