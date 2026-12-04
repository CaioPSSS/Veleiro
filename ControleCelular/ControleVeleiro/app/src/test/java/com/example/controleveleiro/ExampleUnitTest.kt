package com.example.controleveleiro

import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun wrapAngles_handlesNegativeAndOver360() {
        assertEquals(0f, VeleiroProtocol.wrap360(360f), 0.01f)
        assertEquals(350f, VeleiroProtocol.wrap360(-10f), 0.01f)
        assertEquals(-90f, VeleiroProtocol.wrap180(270f), 0.01f)
        assertEquals(180f, VeleiroProtocol.wrap180(-180f), 0.01f)
        assertEquals(-170f, VeleiroProtocol.wrap180(190f), 0.01f)
    }

    @Test
    fun calcularVelaPolar_matchesExpectedSailingPoints() {
        assertEquals(240, VeleiroProtocol.calcularVelaPolar(35f))
        assertEquals(240, VeleiroProtocol.calcularVelaPolar(45f))
        assertEquals(135, VeleiroProtocol.calcularVelaPolar(90f))
        assertEquals(65, VeleiroProtocol.calcularVelaPolar(135f))
        assertEquals(15, VeleiroProtocol.calcularVelaPolar(180f))
    }

    @Test
    fun buildCommandV2_encodesSignedTargetAndValidChecksum() {
        val pkt = VeleiroProtocol.buildCommandV2(
            leme = 128,
            vela = 200,
            modo = ModoOperacao.VENTO,
            autoVela = true,
            autoGust = true,
            ledOn = true,
            reqTel = true,
            failsafeRth = false,
            targetAngleDeg = -45
        )
        assertEquals(7, pkt.size)
        assertEquals(VeleiroProtocol.HDR_CMD_V2, pkt[0])
        assertEquals(128.toByte(), pkt[1])
        assertEquals(200.toByte(), pkt[2])
        // mode=2 | autoVela=4 | autoGust=8 | led=16 | reqTel=32 -> 62 (0x3E)
        assertEquals(0x3E.toByte(), pkt[3])
        val decodedTgt = (pkt[4].toInt() and 0xFF) or (pkt[5].toInt() shl 8)
        assertEquals(-45, decodedTgt)
        val sum = (0 until 6).sumOf { pkt[it].toInt() and 0xFF } and 0xFF
        assertEquals(sum, pkt[6].toInt() and 0xFF)
    }

    @Test
    fun buildLegUploadV2_encodesWindAndHeadingLegs() {
        val pkt = VeleiroProtocol.buildLegUploadV2(
            legIdx = 1,
            totalLegs = 3,
            leg = MissionLeg(tipo = 1, angulo = -90, duracaoSeg = 40),
            seqId = 7
        )
        assertEquals(8, pkt.size)
        assertEquals(VeleiroProtocol.HDR_CFG_V2, pkt[0])
        assertEquals(VeleiroProtocol.SUBCMD_MISSION_LEG.toByte(), pkt[1])
        assertEquals(((3 shl 4) or 1).toByte(), pkt[2])
        assertEquals(1.toByte(), pkt[3])
        assertEquals(45.toByte(), pkt[4]) // (-90 + 180) / 2 = 45
        assertEquals(40.toByte(), pkt[5])
        assertEquals(7.toByte(), pkt[6])
    }

    @Test
    fun parseTelemetryV2_decodesNegativeRollAndAwaAndRejectsBadChecksum() {
        val pkt = ByteArray(15)
        pkt[0] = VeleiroProtocol.HDR_TEL_V2
        pkt[1] = 0xA0.toByte() // uplink 10, flags 0
        pkt[2] = ((2 shl 6) or (1 shl 3) or 0x07).toByte() // modo VENTO, magnet IDEAL, 3 sensores online
        pkt[3] = 200.toByte()
        val hd10 = 1855 // 185.5°
        pkt[4] = (hd10 and 0xFF).toByte()
        pkt[5] = (hd10 shr 8).toByte()
        pkt[6] = (-37).toByte() // -18.5°
        pkt[7] = 6.toByte()     // +3.0°
        val awa = -45
        pkt[8] = (awa and 0xFF).toByte()
        pkt[9] = (awa shr 8).toByte()
        pkt[10] = 17.toByte()   // 8.5 kt
        pkt[11] = 140.toByte()
        pkt[12] = 220.toByte()
        pkt[13] = ((9 shl 4) or 2).toByte() // ack=9, perna=2
        pkt[14] = ((0 until 14).sumOf { pkt[it].toInt() and 0xFF } and 0xFF).toByte()

        val parsed = VeleiroProtocol.parseTelemetryV2(pkt)
        assertNotNull(parsed)
        parsed!!
        assertEquals(10, parsed.uplinkQuality)
        assertTrue(parsed.mpuOnline && parsed.compassOnline && parsed.as5600Online)
        assertEquals(MagnetState.IDEAL, parsed.magnetState)
        assertEquals(ModoOperacao.VENTO, parsed.modoAtivo)
        assertEquals(185.5f, parsed.headingDeg, 0.05f)
        assertEquals(-18.5f, parsed.rollDeg, 0.05f)
        assertEquals(3.0f, parsed.pitchDeg, 0.05f)
        assertEquals(-45, parsed.awaDeg)
        assertEquals(8.5f, parsed.windKnots, 0.05f)
        assertEquals(2, parsed.pernaAtiva)
        assertEquals(9, parsed.lastAckSeq)

        // Checksum corrompido deve retornar null
        pkt[14] = (pkt[14].toInt() xor 0xFF).toByte()
        assertNull(VeleiroProtocol.parseTelemetryV2(pkt))
    }

    @Test
    fun missionPresets_returnExpectedLegCounts() {
        assertEquals(2, VeleiroProtocol.presetPatrulhaTraves(30).size)
        assertEquals(3, VeleiroProtocol.presetBarlaSota(30).size)
        assertEquals(3, VeleiroProtocol.presetTriangulo(30).size)
    }
}
