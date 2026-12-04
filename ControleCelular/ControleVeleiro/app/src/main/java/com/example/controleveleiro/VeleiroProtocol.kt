package com.example.controleveleiro

import kotlin.math.abs
import kotlin.math.roundToInt

enum class ModoOperacao(val code: Int, val label: String) {
    MANUAL(0, "MANUAL"),
    RUMO(1, "RUMO"),
    VENTO(2, "VENTO"),
    MISSAO(3, "MISSÃO");

    companion object {
        fun fromCode(code: Int): ModoOperacao = entries.firstOrNull { it.code == (code and 0x03) } ?: MANUAL
    }
}

enum class MagnetState(val code: Int, val label: String) {
    AUSENTE(0, "AUSENTE"),
    IDEAL(1, "IDEAL OK"),
    FRACO(2, "FRACO (Aproxime)"),
    FORTE(3, "FORTE (Afaste)");

    companion object {
        fun fromCode(code: Int): MagnetState = entries.firstOrNull { it.code == (code and 0x03) } ?: AUSENTE
    }
}

data class MissionLeg(
    val tipo: Int, // 0=Rumo Mag, 1=Ângulo Vento, 2=Pairar
    val angulo: Int,
    val duracaoSeg: Int
)

data class TelemetryV1(
    val uplinkQuality: Int,
    val flags: Int,
    val batteryVolts: Float
)

data class TelemetryV2(
    val uplinkQuality: Int,
    val sysFlags: Int,
    val mpuOnline: Boolean,
    val compassOnline: Boolean,
    val as5600Online: Boolean,
    val magnetState: MagnetState,
    val gustAliviando: Boolean,
    val modoAtivo: ModoOperacao,
    val batteryVolts: Float,
    val headingDeg: Float,
    val rollDeg: Float,
    val pitchDeg: Float,
    val awaDeg: Int,
    val windKnots: Float,
    val lemeRealByte: Int,
    val velaRealByte: Int,
    val pernaAtiva: Int, // 0=nenhuma, 1..6=perna, 14=RTH, 15=Calibração 360 ativa
    val lastAckSeq: Int
)

object VeleiroProtocol {
    const val HDR_CMD_V1: Byte = 0xC0.toByte()
    const val HDR_TEL_V1: Byte = 0xC1.toByte()
    const val HDR_CFG_V2: Byte = 0xC2.toByte()
    const val HDR_TEL_V2: Byte = 0xC3.toByte()
    const val HDR_CMD_V2: Byte = 0xC4.toByte()

    const val V1_FLAG_LED_ON = 0x01
    const val V1_FLAG_REQ_TEL = 0x02

    const val V2_FLAG_AUTOVELA = 0x04
    const val V2_FLAG_AUTOGUST = 0x08
    const val V2_FLAG_LED_ON = 0x10
    const val V2_FLAG_REQ_TEL = 0x20
    const val V2_FLAG_FS_RTH = 0x40

    const val SUBCMD_WIND_AXIS = 0x01
    const val SUBCMD_AUTO_TACK = 0x02
    const val SUBCMD_CAL_INSTANT = 0x03
    const val SUBCMD_CAL_MAG = 0x04
    const val SUBCMD_PID_NORTH = 0x05
    const val SUBCMD_MISSION_LEG = 0x06
    const val SUBCMD_MISSION_CTRL = 0x07

    fun wrap180(deg: Float): Float {
        var d = deg
        while (d > 180f) d -= 360f
        while (d <= -180f) d += 360f
        return d
    }

    fun wrap360(deg: Float): Float {
        var d = deg
        while (d >= 360f) d -= 360f
        while (d < 0f) d += 360f
        return d
    }

    fun calcularVelaPolar(awaAbsDeg: Float): Int {
        val a = abs(awaAbsDeg)
        return when {
            a <= 45f -> 240
            a <= 90f -> (240f - ((a - 45f) / 45f) * 105f).roundToInt()
            a <= 135f -> (135f - ((a - 90f) / 45f) * 70f).roundToInt()
            else -> (65f - ((a.coerceAtMost(180f) - 135f) / 45f) * 50f).roundToInt()
        }
    }

    fun buildCommandV1(leme: Int, vela: Int, ledOn: Boolean, reqTel: Boolean): ByteArray {
        val l = leme.coerceIn(0, 255)
        val v = vela.coerceIn(0, 255)
        val flags = (if (ledOn) V1_FLAG_LED_ON else 0) or (if (reqTel) V1_FLAG_REQ_TEL else 0)
        val chk = ((HDR_CMD_V1.toInt() and 0xFF) + l + v + flags) and 0xFF
        return byteArrayOf(HDR_CMD_V1, l.toByte(), v.toByte(), flags.toByte(), chk.toByte())
    }

    fun buildCommandV2(
        leme: Int,
        vela: Int,
        modo: ModoOperacao,
        autoVela: Boolean,
        autoGust: Boolean,
        ledOn: Boolean,
        reqTel: Boolean,
        failsafeRth: Boolean,
        targetAngleDeg: Int
    ): ByteArray {
        val l = leme.coerceIn(0, 255)
        val v = vela.coerceIn(0, 255)
        val mf = (modo.code and 0x03) or
            (if (autoVela) V2_FLAG_AUTOVELA else 0) or
            (if (autoGust) V2_FLAG_AUTOGUST else 0) or
            (if (ledOn) V2_FLAG_LED_ON else 0) or
            (if (reqTel) V2_FLAG_REQ_TEL else 0) or
            (if (failsafeRth) V2_FLAG_FS_RTH else 0)
        val tgtL = targetAngleDeg and 0xFF
        val tgtH = (targetAngleDeg shr 8) and 0xFF
        val chk = ((HDR_CMD_V2.toInt() and 0xFF) + l + v + mf + tgtL + tgtH) and 0xFF
        return byteArrayOf(HDR_CMD_V2, l.toByte(), v.toByte(), mf.toByte(), tgtL.toByte(), tgtH.toByte(), chk.toByte())
    }

    fun buildConfigV2(subCmd: Int, p0: Int, p1: Int, p2: Int, p3: Int, seqId: Int): ByteArray {
        val s = subCmd and 0xFF
        val b2 = p0 and 0xFF
        val b3 = p1 and 0xFF
        val b4 = p2 and 0xFF
        val b5 = p3 and 0xFF
        val seq = seqId and 0x0F
        val chk = ((HDR_CFG_V2.toInt() and 0xFF) + s + b2 + b3 + b4 + b5 + seq) and 0xFF
        return byteArrayOf(HDR_CFG_V2, s.toByte(), b2.toByte(), b3.toByte(), b4.toByte(), b5.toByte(), seq.toByte(), chk.toByte())
    }

    fun buildLegUploadV2(legIdx: Int, totalLegs: Int, leg: MissionLeg, seqId: Int): ByteArray {
        val p0 = (legIdx.coerceIn(0, 5)) or ((totalLegs.coerceIn(1, 6)) shl 4)
        val p1 = leg.tipo.coerceIn(0, 2)
        val p2 = if (p1 == 1) {
            ((leg.angulo.coerceIn(-180, 180) + 180) / 2).coerceIn(0, 180)
        } else {
            (wrap360(leg.angulo.toFloat()).roundToInt() / 2).coerceIn(0, 179)
        }
        val p3 = leg.duracaoSeg.coerceIn(1, 250)
        return buildConfigV2(SUBCMD_MISSION_LEG, p0, p1, p2, p3, seqId)
    }

    fun parseTelemetryV1(pkt: ByteArray, offset: Int = 0): TelemetryV1? {
        if (offset + 4 > pkt.size) return null
        if (pkt[offset] != HDR_TEL_V1) return null
        val b0 = pkt[offset].toInt() and 0xFF
        val st = pkt[offset + 1].toInt() and 0xFF
        val bt = pkt[offset + 2].toInt() and 0xFF
        val chk = pkt[offset + 3].toInt() and 0xFF
        if (((b0 + st + bt) and 0xFF) != chk) return null
        val volts = 6.5f + (bt / 255.0f) * (8.4f - 6.5f)
        return TelemetryV1(
            uplinkQuality = (st ushr 4) and 0x0F,
            flags = st and 0x0F,
            batteryVolts = volts
        )
    }

    fun parseTelemetryV2(pkt: ByteArray, offset: Int = 0): TelemetryV2? {
        if (offset + 15 > pkt.size) return null
        if (pkt[offset] != HDR_TEL_V2) return null
        var sum = 0
        for (i in 0 until 14) {
            sum += (pkt[offset + i].toInt() and 0xFF)
        }
        val chk = pkt[offset + 14].toInt() and 0xFF
        if ((sum and 0xFF) != chk) return null

        val b1 = pkt[offset + 1].toInt() and 0xFF
        val b2 = pkt[offset + 2].toInt() and 0xFF
        val b3 = pkt[offset + 3].toInt() and 0xFF
        val hdRaw = (pkt[offset + 4].toInt() and 0xFF) or ((pkt[offset + 5].toInt() and 0xFF) shl 8)
        val rollSigned = pkt[offset + 6].toInt() // byte já vem signed (-128..127)
        val pitchSigned = pkt[offset + 7].toInt()
        val awaRawUnsigned = (pkt[offset + 8].toInt() and 0xFF) or ((pkt[offset + 9].toInt() and 0xFF) shl 8)
        val awaSigned = if (awaRawUnsigned >= 32768) awaRawUnsigned - 65536 else awaRawUnsigned
        val windX2 = pkt[offset + 10].toInt() and 0xFF
        val lemeReal = pkt[offset + 11].toInt() and 0xFF
        val velaReal = pkt[offset + 12].toInt() and 0xFF
        val b13 = pkt[offset + 13].toInt() and 0xFF

        return TelemetryV2(
            uplinkQuality = (b1 ushr 4) and 0x0F,
            sysFlags = b1 and 0x0F,
            mpuOnline = (b2 and 0x01) != 0,
            compassOnline = (b2 and 0x02) != 0,
            as5600Online = (b2 and 0x04) != 0,
            magnetState = MagnetState.fromCode((b2 ushr 3) and 0x03),
            gustAliviando = (b2 and 0x20) != 0,
            modoAtivo = ModoOperacao.fromCode((b2 ushr 6) and 0x03),
            batteryVolts = 6.5f + (b3 / 255.0f) * (8.4f - 6.5f),
            headingDeg = (hdRaw.coerceIn(0, 3599)) / 10.0f,
            rollDeg = rollSigned / 2.0f,
            pitchDeg = pitchSigned / 2.0f,
            awaDeg = awaSigned.coerceIn(-180, 180),
            windKnots = windX2 / 2.0f,
            lemeRealByte = lemeReal,
            velaRealByte = velaReal,
            pernaAtiva = b13 and 0x0F,
            lastAckSeq = (b13 ushr 4) and 0x0F
        )
    }

    fun presetPatrulhaTraves(duracaoSeg: Int): List<MissionLeg> = listOf(
        MissionLeg(1, 90, duracaoSeg),
        MissionLeg(1, -90, duracaoSeg)
    )

    fun presetBarlaSota(duracaoSeg: Int): List<MissionLeg> {
        val dUp = (duracaoSeg * 0.65f).roundToInt().coerceIn(5, 250)
        return listOf(
            MissionLeg(1, 46, dUp),
            MissionLeg(1, -46, dUp),
            MissionLeg(1, 165, duracaoSeg)
        )
    }

    fun presetTriangulo(duracaoSeg: Int): List<MissionLeg> = listOf(
        MissionLeg(1, 48, duracaoSeg),
        MissionLeg(1, 130, duracaoSeg),
        MissionLeg(1, -100, duracaoSeg)
    )
}
