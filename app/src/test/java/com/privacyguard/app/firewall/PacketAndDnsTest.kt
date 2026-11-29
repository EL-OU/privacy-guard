package com.privacyguard.app.firewall

import com.privacyguard.app.firewall.packet.Checksum
import com.privacyguard.app.firewall.packet.DnsBlockResponder
import com.privacyguard.app.firewall.packet.DnsParser
import com.privacyguard.app.firewall.packet.IpProtocol
import com.privacyguard.app.firewall.packet.PacketParser
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PacketAndDnsTest {

    private fun put16(b: ByteArray, i: Int, v: Int) { b[i] = (v ushr 8).toByte(); b[i + 1] = v.toByte() }
    private fun u16(b: ByteArray, i: Int) = ((b[i].toInt() and 0xFF) shl 8) or (b[i + 1].toInt() and 0xFF)

    private val src4 = byteArrayOf(10, 111, 222.toByte(), 1)
    private val dst4 = byteArrayOf(10, 111, 222.toByte(), 2)

    private fun dnsQuery(name: String, id: Int = 0x1234, withEdns: Boolean = false): ByteArray {
        val q = ArrayList<Byte>()
        fun b16(v: Int) { q += (v ushr 8).toByte(); q += v.toByte() }
        b16(id); b16(0x0100); b16(1); b16(0); b16(0); b16(if (withEdns) 1 else 0)
        name.split('.').forEach { label -> q += label.length.toByte(); label.forEach { q += it.code.toByte() } }
        q += 0; b16(1); b16(1)
        if (withEdns) { q += 0; b16(41); b16(4096); b16(0); b16(0); b16(0) }
        return q.toByteArray()
    }

    private fun ipv4Udp(payload: ByteArray, srcPort: Int, dstPort: Int): ByteArray {
        val total = 20 + 8 + payload.size
        val p = ByteArray(total)
        p[0] = 0x45; put16(p, 2, total); p[8] = 64; p[9] = 17
        System.arraycopy(src4, 0, p, 12, 4); System.arraycopy(dst4, 0, p, 16, 4)
        put16(p, 10, Checksum.fold(Checksum.sum(p, 0, 20)))
        put16(p, 20, srcPort); put16(p, 22, dstPort); put16(p, 24, 8 + payload.size)
        System.arraycopy(payload, 0, p, 28, payload.size)
        return p
    }

    private fun ipv6Udp(payload: ByteArray, srcPort: Int, dstPort: Int): ByteArray {
        val p = ByteArray(40 + 8 + payload.size)
        p[0] = 0x60; put16(p, 4, 8 + payload.size); p[6] = 17; p[7] = 64
        p[8] = 0xFD.toByte(); p[23] = 1; p[24] = 0xFD.toByte(); p[39] = 2
        put16(p, 40, srcPort); put16(p, 42, dstPort); put16(p, 44, 8 + payload.size)
        System.arraycopy(payload, 0, p, 48, payload.size)
        return p
    }

    @Test
    fun parsesIpv4TcpSyn() {
        val p = ByteArray(40)
        p[0] = 0x45; put16(p, 2, 40); p[9] = 6
        System.arraycopy(src4, 0, p, 12, 4); byteArrayOf(93, 184.toByte(), 216.toByte(), 34).copyInto(p, 16)
        put16(p, 20, 40000); put16(p, 22, 443); p[32] = 0x50; p[33] = 0x02
        val info = PacketParser.parse(p, p.size)!!
        assertEquals(4, info.version)
        assertEquals(IpProtocol.TCP, info.protocol)
        assertEquals(40000, info.sourcePort)
        assertEquals(443, info.destinationPort)
        assertTrue(info.isTcpSyn)
        assertTrue(info.isConnectionAttempt)
        assertEquals("93.184.216.34", info.destinationString())
    }

    @Test
    fun tcpAckIsNotConnectionAttempt() {
        val p = ByteArray(40)
        p[0] = 0x45; put16(p, 2, 40); p[9] = 6; p[32] = 0x50; p[33] = 0x12 // SYN+ACK
        assertFalse(PacketParser.parse(p, p.size)!!.isConnectionAttempt)
    }

    @Test
    fun rejectsTruncatedAndGarbage() {
        assertNull(PacketParser.parse(ByteArray(0), 0))
        assertNull(PacketParser.parse(byteArrayOf(0x45, 0, 0), 3))
        assertNull(PacketParser.parse(ByteArray(60) { 0x11 }, 60)) // version 1
        val shortTcp = ByteArray(24).also { it[0] = 0x45; put16(it, 2, 24); it[9] = 6 }
        assertNull(PacketParser.parse(shortTcp, shortTcp.size))
    }

    @Test
    fun parsesDnsQueryOverIpv4() {
        val pkt = ipv4Udp(dnsQuery("Tracker.Example.com"), 53001, 53)
        val info = PacketParser.parse(pkt, pkt.size)!!
        assertTrue(info.isDnsQuery)
        val q = DnsParser.parseQuery(pkt, info.payloadOffset, info.payloadLength)!!
        assertEquals("tracker.example.com", q.name)
        assertEquals(1, q.type)
        assertEquals(0x1234, q.id)
    }

    @Test
    fun rejectsDnsResponsesAndCompression() {
        val resp = dnsQuery("a.b").also { put16(it, 2, 0x8180) }
        assertNull(DnsParser.parseQuery(resp, 0, resp.size))
        val compressed = dnsQuery("a.b").also { it[12] = 0xC0.toByte() }
        assertNull(DnsParser.parseQuery(compressed, 0, compressed.size))
    }

    @Test
    fun buildsValidNxdomainReplyIpv4() {
        val query = ipv4Udp(dnsQuery("ads.example.net", withEdns = true), 40123, 53)
        val info = PacketParser.parse(query, query.size)!!
        val q = DnsParser.parseQuery(query, info.payloadOffset, info.payloadLength)!!
        val reply = DnsBlockResponder.build(query, info, q)
        assertNotNull(reply); reply!!

        val r = PacketParser.parse(reply, reply.size)!!
        assertArrayEquals(dst4, r.source)
        assertArrayEquals(src4, r.destination)
        assertEquals(53, r.sourcePort)
        assertEquals(40123, r.destinationPort)
        assertEquals(reply.size, u16(reply, 2))
        // IP header checksum verifies to zero.
        assertEquals(0, Checksum.fold(Checksum.sum(reply, 0, 20)))
        // UDP checksum verifies over pseudo-header.
        val udpLen = reply.size - 20
        var sum = Checksum.sum(reply, 12, 8) + 17 + udpLen
        sum = Checksum.sum(reply, 20, udpLen, sum)
        assertEquals(0, Checksum.fold(sum))
        // DNS header: response, NXDOMAIN, same id, 1 question, no answers/additional (EDNS dropped).
        val d = r.payloadOffset
        assertEquals(0x1234, u16(reply, d))
        val flags = u16(reply, d + 2)
        assertTrue(flags and 0x8000 != 0)
        assertEquals(3, flags and 0x000F)
        assertEquals(1, u16(reply, d + 4))
        assertEquals(0, u16(reply, d + 6))
        assertEquals(0, u16(reply, d + 10))
    }

    @Test
    fun buildsValidNxdomainReplyIpv6() {
        val query = ipv6Udp(dnsQuery("example.org"), 5353, 53)
        val info = PacketParser.parse(query, query.size)!!
        assertEquals(6, info.version)
        val q = DnsParser.parseQuery(query, info.payloadOffset, info.payloadLength)!!
        val reply = DnsBlockResponder.build(query, info, q)!!
        val r = PacketParser.parse(reply, reply.size)!!
        assertArrayEquals(info.destination, r.source)
        assertEquals(5353, r.destinationPort)
        val udpLen = reply.size - 40
        var sum = Checksum.sum(reply, 8, 32) + 17 + udpLen
        sum = Checksum.sum(reply, 40, udpLen, sum)
        assertEquals(0, Checksum.fold(sum))
    }
}
