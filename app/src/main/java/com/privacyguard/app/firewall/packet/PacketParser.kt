package com.privacyguard.app.firewall.packet

import java.net.InetAddress

object IpProtocol {
    const val ICMP = 1
    const val TCP = 6
    const val UDP = 17
    const val ICMPV6 = 58

    fun name(p: Int) = when (p) {
        TCP -> "TCP"; UDP -> "UDP"; ICMP -> "ICMP"; ICMPV6 -> "ICMPv6"; else -> "IP/$p"
    }
}

/** Parsed view of one IPv4/IPv6 packet read from the TUN interface. Offsets index the source buffer. */
class PacketInfo(
    val version: Int,
    val protocol: Int,
    val source: ByteArray,
    val destination: ByteArray,
    val sourcePort: Int,
    val destinationPort: Int,
    /** Offset of the transport header (= IP header length incl. IPv6 extension headers). */
    val transportOffset: Int,
    val payloadOffset: Int,
    val payloadLength: Int,
    val tcpFlags: Int,
    val totalLength: Int,
) {
    val isTcpSyn: Boolean
        get() = protocol == IpProtocol.TCP && (tcpFlags and TCP_SYN) != 0 && (tcpFlags and TCP_ACK) == 0

    /** New outbound connection attempt worth logging (TCP SYN or any UDP datagram). */
    val isConnectionAttempt: Boolean get() = isTcpSyn || protocol == IpProtocol.UDP

    val isDnsQuery: Boolean get() = protocol == IpProtocol.UDP && destinationPort == 53

    fun sourceAddress(): InetAddress = InetAddress.getByAddress(source)
    fun destinationAddress(): InetAddress = InetAddress.getByAddress(destination)
    fun destinationString(): String = destinationAddress().hostAddress ?: "?"

    companion object {
        const val TCP_SYN = 0x02
        const val TCP_ACK = 0x10
    }
}

/** Minimal, allocation-light, bounds-checked IP/TCP/UDP header parser. Never throws on bad input. */
object PacketParser {

    fun parse(buf: ByteArray, length: Int): PacketInfo? {
        if (length < 1 || length > buf.size) return null
        return try {
            when ((buf[0].toInt() ushr 4) and 0x0F) {
                4 -> parseV4(buf, length)
                6 -> parseV6(buf, length)
                else -> null
            }
        } catch (_: IndexOutOfBoundsException) {
            null
        }
    }

    internal fun u8(b: ByteArray, i: Int): Int = b[i].toInt() and 0xFF
    internal fun u16(b: ByteArray, i: Int): Int = (u8(b, i) shl 8) or u8(b, i + 1)

    private fun parseV4(b: ByteArray, len: Int): PacketInfo? {
        if (len < 20) return null
        val ihl = (u8(b, 0) and 0x0F) * 4
        if (ihl < 20 || ihl > len) return null
        val declared = u16(b, 2)
        val total = if (declared in ihl..len) declared else len
        val proto = u8(b, 9)
        val src = b.copyOfRange(12, 16)
        val dst = b.copyOfRange(16, 20)
        val fragmentOffset = u16(b, 6) and 0x1FFF
        if (fragmentOffset != 0) {
            // Non-first fragment: no transport header available.
            return PacketInfo(4, proto, src, dst, 0, 0, ihl, ihl, total - ihl, 0, total)
        }
        return transport(4, proto, src, dst, b, ihl, total)
    }

    private fun parseV6(b: ByteArray, len: Int): PacketInfo? {
        if (len < 40) return null
        val total = (40 + u16(b, 4)).coerceAtMost(len)
        val src = b.copyOfRange(8, 24)
        val dst = b.copyOfRange(24, 40)
        var next = u8(b, 6)
        var off = 40
        var hops = 0
        while (hops++ < 8) {
            when (next) {
                0, 43, 60 -> { // hop-by-hop, routing, destination options
                    if (off + 8 > total) return null
                    val hdrLen = (u8(b, off + 1) + 1) * 8
                    next = u8(b, off)
                    off += hdrLen
                }
                44 -> { // fragment
                    if (off + 8 > total) return null
                    val fragOffset = u16(b, off + 2) ushr 3
                    next = u8(b, off)
                    off += 8
                    if (fragOffset != 0) return PacketInfo(6, next, src, dst, 0, 0, off, off, total - off, 0, total)
                }
                else -> break
            }
        }
        if (off > total) return null
        return transport(6, next, src, dst, b, off, total)
    }

    private fun transport(v: Int, proto: Int, src: ByteArray, dst: ByteArray, b: ByteArray, off: Int, total: Int): PacketInfo? =
        when (proto) {
            IpProtocol.TCP -> {
                if (off + 20 > total) null
                else {
                    val dataOffset = (u8(b, off + 12) ushr 4) * 4
                    val payload = (off + dataOffset).coerceAtMost(total)
                    PacketInfo(v, proto, src, dst, u16(b, off), u16(b, off + 2), off, payload, total - payload, u8(b, off + 13), total)
                }
            }
            IpProtocol.UDP -> {
                if (off + 8 > total) null
                else PacketInfo(v, proto, src, dst, u16(b, off), u16(b, off + 2), off, off + 8, total - off - 8, 0, total)
            }
            else -> PacketInfo(v, proto, src, dst, 0, 0, off, off, total - off, 0, total)
        }
}

/** Internet checksum (RFC 1071) helpers. */
object Checksum {
    fun sum(b: ByteArray, off: Int, len: Int, initial: Long = 0L): Long {
        var s = initial
        var i = off
        val end = off + len
        while (i + 1 < end) {
            s += (((b[i].toInt() and 0xFF) shl 8) or (b[i + 1].toInt() and 0xFF)).toLong()
            i += 2
        }
        if (i < end) s += ((b[i].toInt() and 0xFF) shl 8).toLong()
        return s
    }

    fun fold(sum: Long): Int {
        var s = sum
        while ((s ushr 16) != 0L) s = (s and 0xFFFF) + (s ushr 16)
        return (s.inv() and 0xFFFF).toInt()
    }
}
