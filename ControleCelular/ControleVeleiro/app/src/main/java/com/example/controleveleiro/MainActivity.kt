package com.example.controleveleiro

import android.animation.ValueAnimator
import android.app.AlertDialog
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.graphics.Color
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.util.Log
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.Button
import android.widget.CheckBox
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.controleveleiro.databinding.ActivityMainBinding
import com.google.android.material.materialswitch.MaterialSwitch
import com.hoho.android.usbserial.driver.UsbSerialPort
import com.hoho.android.usbserial.driver.UsbSerialProber
import com.hoho.android.usbserial.util.SerialInputOutputManager
import java.io.IOException
import java.util.ArrayDeque
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

class MainActivity : AppCompatActivity(), SerialInputOutputManager.Listener, TextToSpeech.OnInitListener {

    private lateinit var binding: ActivityMainBinding
    private lateinit var usbManager: UsbManager
    private lateinit var prefs: SharedPreferences

    private var serialPort: UsbSerialPort? = null
    private var usbConnection: UsbDeviceConnection? = null
    private var usbIoManager: SerialInputOutputManager? = null

    // Estado de pilotagem & assistência
    private var lemeValue = LEME_CENTER
    private var velaValue = 0
    private var trimLeme = 0
    private var autoCenterEnabled = true
    private var isLedOn = false
    private var isTtsEnabled = true

    private var modoAtivo = ModoOperacao.MANUAL
    private var autoVelaEnabled = false
    private var autoGustEnabled = true
    private var failsafeRthEnabled = false
    private var targetAngleDeg = 0

    // Parâmetros salvos e sincronizados com EEPROM do barco
    private var twdManualDeg = 0
    private var gustLimitDeg = 22
    private var axisInvertMask = 0
    private var kpX10 = 18
    private var kdX10 = 12
    private var offsetMagDeg = 0

    // Telemetria mais recente
    private var legacyV1Detected = false
    private var latestTelV2: TelemetryV2? = null
    private var activeRadarView: DeadReckoningRadarView? = null
    private var activeRadarStatusTv: TextView? = null
    private var activeDiagDetailTv: TextView? = null
    private var lastDrUpdateMs = 0L

    // Missão atual em edição
    private var missionLegs = ArrayList<MissionLeg>()
    private var missionLoop = false
    private var missionLegDurSec = 30

    // Estado de calibração 360 ativa no modal
    private var magCalRunning = false
    private var harmCalRunning = false

    private var lemeAnimator: ValueAnimator? = null

    // Fila confiável de comandos 0xC2 por SeqId (1..15)
    private data class PendingConfigCmd(
        val seqId: Int,
        val payload: ByteArray,
        var retriesLeft: Int = 4,
        var lastSentMs: Long = 0L
    )
    private val cfgQueue = ArrayDeque<PendingConfigCmd>()
    private var nextSeqId = 1

    // Diagnóstico e Contadores
    private var txPacketCount = 0
    private var rxTelemetryCount = 0
    private var rxErrorCount = 0
    private var lastUplinkQuality = -1
    private var wdtResetDetected = false
    private var failsafeDetected = false

    // Controle temporal
    private var lastTxTimeMs = 0L
    private var nextAllowedTxTimeMs = 0L
    private var lastTelemetryPollTimeMs = 0L
    private var lastTelemetryRxTimeMs = 0L
    private var txThrottlePending = false

    // TTS
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var lastBatAlertTier = 0
    private var rfLostAlerted = false
    private var lastRfLostSpeakMs = 0L
    private var wdtAlerted = false
    private var lastGustSpeakMs = 0L

    private val rxBuffer = ArrayList<Byte>()
    private val mainHandler = Handler(Looper.getMainLooper())

    private val throttledSendRunnable = Runnable {
        txThrottlePending = false
        enviarComandoAgora()
    }

    private val periodicSendRunnable = object : Runnable {
        override fun run() {
            processarFilaConfig()
            solicitarEnvioComando(imediato = false)
            mainHandler.postDelayed(this, PERIODIC_TX_INTERVAL_MS)
        }
    }

    private val linkMonitorRunnable = object : Runnable {
        override fun run() {
            atualizarMonitorLinkRf()
            atualizarDiagnostico()
            mainHandler.postDelayed(this, 1000L)
        }
    }

    private val usbPermissionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (ACTION_USB_PERMISSION == intent.action) {
                synchronized(this) {
                    val device: UsbDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
                    }
                    if (intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)) {
                        device?.apply { connectToDevice() }
                    } else {
                        Toast.makeText(context, "Permissão USB negada", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    private val usbAttachReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (UsbManager.ACTION_USB_DEVICE_ATTACHED == intent.action && serialPort == null) {
                connectToDevice()
            }
        }
    }

    private val usbDetachReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (UsbManager.ACTION_USB_DEVICE_DETACHED == intent.action) {
                val device: UsbDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
                }
                device?.let {
                    if (serialPort != null && serialPort?.device?.deviceId == it.deviceId) {
                        disconnect()
                    }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        trimLeme = prefs.getInt(KEY_TRIM_LEME, 0).coerceIn(-TRIM_MAX, TRIM_MAX)
        autoCenterEnabled = prefs.getBoolean(KEY_AUTO_CENTER, true)
        isTtsEnabled = prefs.getBoolean(KEY_TTS_ENABLED, true)
        twdManualDeg = prefs.getInt(KEY_TWD, 0).coerceIn(0, 359)
        gustLimitDeg = prefs.getInt(KEY_GUST_LIMIT, 22).coerceIn(12, 35)
        axisInvertMask = prefs.getInt(KEY_AXIS_MASK, 0)
        kpX10 = prefs.getInt(KEY_KP_X10, 18).coerceIn(5, 80)
        kdX10 = prefs.getInt(KEY_KD_X10, 12).coerceIn(0, 60)
        offsetMagDeg = prefs.getInt(KEY_OFFSET_MAG, 0).coerceIn(-180, 180)
        failsafeRthEnabled = prefs.getBoolean(KEY_FS_RTH, false)
        autoGustEnabled = prefs.getBoolean(KEY_AUTO_GUST, true)
        missionLegs.addAll(VeleiroProtocol.presetPatrulhaTraves(missionLegDurSec))

        usbManager = getSystemService(Context.USB_SERVICE) as UsbManager
        tts = TextToSpeech(this, this)

        val flagReceiver = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ContextCompat.RECEIVER_NOT_EXPORTED
        } else {
            0
        }

        registerReceiver(usbPermissionReceiver, IntentFilter(ACTION_USB_PERMISSION), flagReceiver)
        registerReceiver(usbAttachReceiver, IntentFilter(UsbManager.ACTION_USB_DEVICE_ATTACHED), ContextCompat.RECEIVER_EXPORTED)
        registerReceiver(usbDetachReceiver, IntentFilter(UsbManager.ACTION_USB_DEVICE_DETACHED), ContextCompat.RECEIVER_EXPORTED)

        setupUI()
    }

    override fun onResume() {
        super.onResume()
        if (serialPort == null) connectToDevice()
        mainHandler.post(periodicSendRunnable)
        mainHandler.post(linkMonitorRunnable)
    }

    override fun onPause() {
        super.onPause()
        mainHandler.removeCallbacks(periodicSendRunnable)
        mainHandler.removeCallbacks(linkMonitorRunnable)
        mainHandler.removeCallbacks(throttledSendRunnable)
        txThrottlePending = false
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(usbPermissionReceiver)
        unregisterReceiver(usbAttachReceiver)
        unregisterReceiver(usbDetachReceiver)
        disconnect()
        tts?.stop()
        tts?.shutdown()
        tts = null
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val res = tts?.setLanguage(Locale("pt", "BR"))
            ttsReady = (res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED)
        }
    }

    private fun falarAlerta(mensagem: String) {
        if (!isTtsEnabled || !ttsReady) return
        tts?.speak(mensagem, TextToSpeech.QUEUE_FLUSH, null, "veleiro_tts")
    }

    private fun setupUI() {
        binding.content.btnConectar.setOnClickListener {
            triggerHaptic()
            if (serialPort == null) connectToDevice() else disconnect()
        }

        binding.content.btnTtsToggle.setOnClickListener {
            triggerHaptic()
            isTtsEnabled = !isTtsEnabled
            prefs.edit().putBoolean(KEY_TTS_ENABLED, isTtsEnabled).apply()
            atualizarBotaoTts()
            if (isTtsEnabled) falarAlerta("Avisos de voz ativados")
        }

        binding.content.switchLeds.setOnCheckedChangeListener { _, isChecked ->
            triggerHaptic()
            isLedOn = isChecked
            solicitarEnvioComando(imediato = true)
        }

        binding.content.btnEmergencia.setOnClickListener {
            triggerHaptic()
            acionarEmergencia()
        }

        binding.content.btnMissoes.setOnClickListener {
            triggerHaptic()
            abrirDialogMissoes()
        }

        binding.content.btnCalibrar.setOnClickListener {
            triggerHaptic()
            abrirDialogCalibracao()
        }

        // Assistências de Vela
        binding.content.switchAutoVela.isChecked = autoVelaEnabled
        binding.content.switchAutoVela.setOnCheckedChangeListener { _, isChecked ->
            triggerHaptic()
            autoVelaEnabled = isChecked
            solicitarEnvioComando(imediato = true)
            if (isChecked) falarAlerta("Vela automática ativada")
        }

        binding.content.switchAutoGust.isChecked = autoGustEnabled
        binding.content.switchAutoGust.setOnCheckedChangeListener { _, isChecked ->
            triggerHaptic()
            autoGustEnabled = isChecked
            prefs.edit().putBoolean(KEY_AUTO_GUST, isChecked).apply()
            solicitarEnvioComando(imediato = true)
        }

        binding.content.btnPresetOrca.setOnClickListener { aplicarPresetVela(PRESET_ORCA, "Orça") }
        binding.content.btnPresetTraves.setOnClickListener { aplicarPresetVela(PRESET_TRAVES, "Través") }
        binding.content.btnPresetPopa.setOnClickListener { aplicarPresetVela(PRESET_POPA, "Popa") }

        // Modos do Cockpit Central
        binding.content.btnModeManual.setOnClickListener {
            triggerHaptic()
            selecionarModo(ModoOperacao.MANUAL)
        }
        binding.content.btnModeRumo.setOnClickListener {
            triggerHaptic()
            selecionarModo(ModoOperacao.RUMO)
        }
        binding.content.btnModeVento.setOnClickListener {
            triggerHaptic()
            selecionarModo(ModoOperacao.VENTO)
        }

        binding.content.btnTgtM10.setOnClickListener { ajustarAlvo(-10) }
        binding.content.btnTgtM2.setOnClickListener { ajustarAlvo(-2) }
        binding.content.btnTgtP2.setOnClickListener { ajustarAlvo(+2) }
        binding.content.btnTgtP10.setOnClickListener { ajustarAlvo(+10) }
        binding.content.btnTgtLock.setOnClickListener {
            triggerHaptic()
            val t = latestTelV2
            if (t != null) {
                if (modoAtivo == ModoOperacao.VENTO) {
                    targetAngleDeg = t.awaDeg
                } else {
                    targetAngleDeg = t.headingDeg.roundToInt() % 360
                }
                atualizarUiModos()
                solicitarEnvioComando(imediato = true)
                Toast.makeText(this, "Alvo travado em ${targetAngleDeg}°", Toast.LENGTH_SHORT).show()
            }
        }

        // Manobras Auto-Tack (1-toque)
        binding.content.btnTackBB.setOnClickListener {
            triggerHaptic()
            enfileirarConfigV2(VeleiroProtocol.SUBCMD_AUTO_TACK, 1, 90, 0, 0)
            falarAlerta("Cambada a bombordo")
        }
        binding.content.btnTackEB.setOnClickListener {
            triggerHaptic()
            enfileirarConfigV2(VeleiroProtocol.SUBCMD_AUTO_TACK, 2, 90, 0, 0)
            falarAlerta("Cambada a estibordo")
        }

        // Auto-Centro & Trim Leme
        binding.content.switchAutoCenter.isChecked = autoCenterEnabled
        binding.content.switchAutoCenter.setOnCheckedChangeListener { _, isChecked ->
            triggerHaptic()
            autoCenterEnabled = isChecked
            prefs.edit().putBoolean(KEY_AUTO_CENTER, autoCenterEnabled).apply()
            if (autoCenterEnabled && lemeValue != LEME_CENTER) {
                retornarLemeAoCentro()
            }
        }

        binding.content.btnTrimMenos.setOnClickListener { ajustarTrim(-2) }
        binding.content.btnTrimMais.setOnClickListener { ajustarTrim(+2) }
        binding.content.tvTrimValue.setOnClickListener {
            triggerHaptic()
            trimLeme = 0
            prefs.edit().putInt(KEY_TRIM_LEME, 0).apply()
            atualizarTextoTrim()
            solicitarEnvioComando(imediato = true)
        }

        // Slider do Leme (com Override Manual Instantâneo)
        binding.content.sbLeme.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            private var lastCenterHaptic = false

            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                lemeValue = progress
                binding.content.tvLemeValue.text = (lemeValue - LEME_CENTER).toString()

                if (abs(lemeValue - LEME_CENTER) <= 3) {
                    if (!lastCenterHaptic) {
                        triggerHaptic()
                        lastCenterHaptic = true
                    }
                } else {
                    lastCenterHaptic = false
                }

                if (fromUser) {
                    if (modoAtivo != ModoOperacao.MANUAL) {
                        modoAtivo = ModoOperacao.MANUAL
                        atualizarUiModos()
                        falarAlerta("Controle manual")
                    }
                    solicitarEnvioComando(imediato = false)
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {
                lemeAnimator?.cancel()
                if (modoAtivo != ModoOperacao.MANUAL) {
                    modoAtivo = ModoOperacao.MANUAL
                    atualizarUiModos()
                    falarAlerta("Controle manual")
                    solicitarEnvioComando(imediato = true)
                }
            }

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                if (autoCenterEnabled) {
                    retornarLemeAoCentro()
                } else {
                    solicitarEnvioComando(imediato = true)
                }
            }
        })

        // Slider da Vela (desativa Auto-Vela ao arrastar manualmente)
        binding.content.sbVela.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                velaValue = progress
                atualizarTextoVela()
                if (fromUser) {
                    if (autoVelaEnabled) {
                        autoVelaEnabled = false
                        binding.content.switchAutoVela.isChecked = false
                    }
                    solicitarEnvioComando(imediato = false)
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                solicitarEnvioComando(imediato = true)
            }
        })

        // Estado Inicial
        atualizarBotaoTts()
        atualizarTextoTrim()
        binding.content.sbLeme.progress = lemeValue
        binding.content.tvLemeValue.text = "0"
        binding.content.sbVela.progress = velaValue
        atualizarTextoVela()
        binding.content.switchLeds.isChecked = isLedOn
        atualizarUiModos()
        atualizarPillsSensores(null)
        atualizarMonitorLinkRf()
        atualizarDiagnostico()
    }

    private fun selecionarModo(novo: ModoOperacao) {
        if (legacyV1Detected && novo != ModoOperacao.MANUAL) {
            Toast.makeText(this, "Firmware v15.0 detectado — atualize o Arduino p/ v16.0!", Toast.LENGTH_SHORT).show()
            return
        }
        val t = latestTelV2
        if (novo == ModoOperacao.RUMO && t != null) {
            targetAngleDeg = t.headingDeg.roundToInt() % 360
        } else if (novo == ModoOperacao.VENTO && t != null) {
            targetAngleDeg = t.awaDeg
        }
        modoAtivo = novo
        atualizarUiModos()
        solicitarEnvioComando(imediato = true)
        when (novo) {
            ModoOperacao.MANUAL -> falarAlerta("Modo manual")
            ModoOperacao.RUMO -> falarAlerta("Piloto de rumo, ${targetAngleDeg} graus")
            ModoOperacao.VENTO -> falarAlerta("Piloto de vento")
            ModoOperacao.MISSAO -> falarAlerta("Missão autônoma iniciada")
        }
    }

    private fun ajustarAlvo(delta: Int) {
        triggerHaptic()
        if (modoAtivo == ModoOperacao.MANUAL) {
            selecionarModo(ModoOperacao.RUMO)
        }
        targetAngleDeg = if (modoAtivo == ModoOperacao.VENTO) {
            VeleiroProtocol.wrap180((targetAngleDeg + delta).toFloat()).roundToInt()
        } else {
            VeleiroProtocol.wrap360((targetAngleDeg + delta).toFloat()).roundToInt() % 360
        }
        atualizarUiModos()
        solicitarEnvioComando(imediato = true)
    }

    private fun atualizarUiModos() {
        val activeColor = ContextCompat.getColor(this, R.color.accent_blue)
        val idleColor = ContextCompat.getColor(this, R.color.dark_card_elevated)
        val missionColor = ContextCompat.getColor(this, R.color.status_green)

        binding.content.btnModeManual.setBackgroundColor(if (modoAtivo == ModoOperacao.MANUAL) activeColor else idleColor)
        binding.content.btnModeRumo.setBackgroundColor(if (modoAtivo == ModoOperacao.RUMO) activeColor else idleColor)
        binding.content.btnModeVento.setBackgroundColor(if (modoAtivo == ModoOperacao.VENTO) activeColor else idleColor)
        binding.content.btnMissoes.setBackgroundColor(if (modoAtivo == ModoOperacao.MISSAO) missionColor else idleColor)

        val alvoText = when (modoAtivo) {
            ModoOperacao.RUMO -> String.format("RUMO: %03d°", VeleiroProtocol.wrap360(targetAngleDeg.toFloat()).roundToInt() % 360)
            ModoOperacao.VENTO -> "VENTO: ${if (targetAngleDeg >= 0) "+" else ""}${targetAngleDeg}°"
            ModoOperacao.MISSAO -> {
                val p = latestTelV2?.pernaAtiva ?: 0
                if (p in 1..6) "MISSÃO P$p" else "MISSÃO"
            }
            ModoOperacao.MANUAL -> "TRAVAR PROA"
        }
        binding.content.btnTgtLock.text = alvoText
        binding.content.cockpitView.modoOperacao = modoAtivo
        binding.content.cockpitView.targetAngleDeg = targetAngleDeg
        binding.content.cockpitView.twdDeg = twdManualDeg.toFloat()
    }

    private fun atualizarPillsSensores(t: TelemetryV2?) {
        val green = ContextCompat.getColor(this, R.color.status_green)
        val amber = ContextCompat.getColor(this, R.color.status_yellow)
        val red = ContextCompat.getColor(this, R.color.emergency_red)
        val off = ContextCompat.getColor(this, R.color.pill_off)
        val white = Color.WHITE
        val gray = ContextCompat.getColor(this, R.color.text_secondary)

        if (t == null) {
            binding.content.pillImu.setBackgroundColor(off)
            binding.content.pillImu.setTextColor(gray)
            binding.content.pillMag.setBackgroundColor(off)
            binding.content.pillMag.setTextColor(gray)
            binding.content.pillVento.setBackgroundColor(off)
            binding.content.pillVento.setTextColor(gray)
            binding.content.tvGustBadge.visibility = View.GONE
            return
        }

        binding.content.pillImu.setBackgroundColor(if (t.mpuOnline) green else off)
        binding.content.pillImu.setTextColor(if (t.mpuOnline) white else gray)

        binding.content.pillMag.setBackgroundColor(
            when {
                t.pernaAtiva == 15 -> amber
                t.compassOnline -> green
                else -> off
            }
        )
        binding.content.pillMag.setTextColor(if (t.compassOnline || t.pernaAtiva == 15) white else gray)

        val ventoColor = when {
            !t.as5600Online -> off
            t.magnetState == MagnetState.IDEAL -> green
            t.magnetState == MagnetState.AUSENTE -> red
            else -> amber
        }
        binding.content.pillVento.setBackgroundColor(ventoColor)
        binding.content.pillVento.setTextColor(if (t.as5600Online) white else gray)

        binding.content.tvGustBadge.visibility = if (t.gustAliviando) View.VISIBLE else View.GONE
    }

    private fun atualizarBotaoTts() {
        binding.content.btnTtsToggle.text = getString(if (isTtsEnabled) R.string.label_tts_on else R.string.label_tts_off)
    }

    private fun atualizarTextoVela() {
        val pct = (velaValue * 100) / 255
        binding.content.tvVelaValue.text = "$velaValue ($pct%)"
    }

    private fun atualizarTextoTrim() {
        val sinal = if (trimLeme > 0) "+$trimLeme" else trimLeme.toString()
        binding.content.tvTrimValue.text = "Trim: $sinal"
    }

    private fun ajustarTrim(delta: Int) {
        triggerHaptic()
        trimLeme = (trimLeme + delta).coerceIn(-TRIM_MAX, TRIM_MAX)
        prefs.edit().putInt(KEY_TRIM_LEME, trimLeme).apply()
        atualizarTextoTrim()
        solicitarEnvioComando(imediato = true)
    }

    private fun aplicarPresetVela(valor: Int, nome: String) {
        triggerHaptic()
        autoVelaEnabled = false
        binding.content.switchAutoVela.isChecked = false
        velaValue = valor.coerceIn(0, 255)
        binding.content.sbVela.progress = velaValue
        atualizarTextoVela()
        solicitarEnvioComando(imediato = true)
        Toast.makeText(this, "Vela: $nome ($velaValue)", Toast.LENGTH_SHORT).show()
    }

    private fun acionarEmergencia() {
        lemeAnimator?.cancel()
        modoAtivo = ModoOperacao.MANUAL
        autoVelaEnabled = false
        binding.content.switchAutoVela.isChecked = false
        lemeValue = LEME_CENTER
        velaValue = 0
        binding.content.sbLeme.progress = LEME_CENTER
        binding.content.sbVela.progress = 0
        binding.content.tvLemeValue.text = "0"
        atualizarTextoVela()
        atualizarUiModos()
        enfileirarConfigV2(VeleiroProtocol.SUBCMD_MISSION_CTRL, 0, 0, 0, 0)
        solicitarEnvioComando(imediato = true)
        falarAlerta("Emergência acionada")
        Toast.makeText(this, "EMERGÊNCIA: Modo manual, leme ao centro e velas soltas!", Toast.LENGTH_SHORT).show()
    }

    private fun retornarLemeAoCentro() {
        lemeAnimator?.cancel()
        val startVal = lemeValue
        if (startVal == LEME_CENTER) return

        lemeAnimator = ValueAnimator.ofInt(startVal, LEME_CENTER).apply {
            duration = 180
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                val v = anim.animatedValue as Int
                lemeValue = v
                binding.content.sbLeme.progress = v
                binding.content.tvLemeValue.text = (lemeValue - LEME_CENTER).toString()
                solicitarEnvioComando(imediato = (v == LEME_CENTER))
            }
            start()
        }
    }

    private fun triggerHaptic() {
        binding.root.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }

    // =========================================================================
    // DIÁLOGOS: MISSÕES NÍVEL 2 + RADAR DR  e  CALIBRAÇÃO + VENTO + PID
    // =========================================================================
    private fun abrirDialogMissoes() {
        val view = layoutInflater.inflate(R.layout.dialog_missions, null)
        val radar = view.findViewById<DeadReckoningRadarView>(R.id.radarView)
        val tvRadarStatus = view.findViewById<TextView>(R.id.tvRadarStatus)
        val btnResetDr = view.findViewById<Button>(R.id.btnResetDrOrigin)
        val btnPatrulha = view.findViewById<Button>(R.id.btnPresetPatrulha)
        val btnBarla = view.findViewById<Button>(R.id.btnPresetBarlaSota)
        val btnTri = view.findViewById<Button>(R.id.btnPresetTriangulo)
        val tvDur = view.findViewById<TextView>(R.id.tvLegDurLabel)
        val sbDur = view.findViewById<SeekBar>(R.id.sbLegDur)
        val swLoop = view.findViewById<MaterialSwitch>(R.id.switchMissionLoop)
        val swFsRth = view.findViewById<MaterialSwitch>(R.id.switchFailsafeRth)
        val tvSummary = view.findViewById<TextView>(R.id.tvMissionSummary)
        val btnAddLeg = view.findViewById<Button>(R.id.btnAddCustomLeg)
        val btnClear = view.findViewById<Button>(R.id.btnClearLegs)
        val btnStart = view.findViewById<Button>(R.id.btnStartMission)
        val btnAbort = view.findViewById<Button>(R.id.btnAbortMission)

        activeRadarView = radar
        activeRadarStatusTv = tvRadarStatus
        radar.resetOrigin()

        fun refreshSummary() {
            if (missionLegs.isEmpty()) {
                tvSummary.text = "(Nenhuma perna configurada — toque em um preset acima)"
                return
            }
            tvSummary.text = missionLegs.mapIndexed { idx, leg ->
                val tStr = when (leg.tipo) {
                    1 -> "Vento ${if (leg.angulo >= 0) "+" else ""}${leg.angulo}°"
                    2 -> "Pairar"
                    else -> "Rumo ${leg.angulo}°"
                }
                "${idx + 1}) $tStr • ${leg.duracaoSeg}s"
            }.joinToString("\n")
        }

        sbDur.progress = missionLegDurSec.coerceIn(10, 120)
        tvDur.text = "Tempo/Perna: ${sbDur.progress}s"
        sbDur.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                missionLegDurSec = p.coerceAtLeast(5)
                tvDur.text = "Tempo/Perna: ${missionLegDurSec}s"
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })

        swLoop.isChecked = missionLoop
        swLoop.setOnCheckedChangeListener { _, chk -> missionLoop = chk }

        swFsRth.isChecked = failsafeRthEnabled
        swFsRth.setOnCheckedChangeListener { _, chk ->
            failsafeRthEnabled = chk
            prefs.edit().putBoolean(KEY_FS_RTH, chk).apply()
            solicitarEnvioComando(imediato = true)
        }

        btnResetDr.setOnClickListener {
            radar.resetOrigin()
            enfileirarConfigV2(VeleiroProtocol.SUBCMD_MISSION_CTRL, 3, 0, 0, 0)
        }

        btnPatrulha.setOnClickListener {
            missionLegs.clear()
            missionLegs.addAll(VeleiroProtocol.presetPatrulhaTraves(missionLegDurSec))
            refreshSummary()
        }
        btnBarla.setOnClickListener {
            missionLegs.clear()
            missionLegs.addAll(VeleiroProtocol.presetBarlaSota(missionLegDurSec))
            refreshSummary()
        }
        btnTri.setOnClickListener {
            missionLegs.clear()
            missionLegs.addAll(VeleiroProtocol.presetTriangulo(missionLegDurSec))
            refreshSummary()
        }

        btnAddLeg.setOnClickListener {
            if (missionLegs.size >= 6) {
                Toast.makeText(this, "Máximo de 6 pernas por missão", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val tipo = if (modoAtivo == ModoOperacao.VENTO) 1 else 0
            val ang = if (tipo == 1) {
                latestTelV2?.awaDeg ?: targetAngleDeg
            } else {
                (latestTelV2?.headingDeg?.roundToInt() ?: targetAngleDeg) % 360
            }
            missionLegs.add(MissionLeg(tipo, ang, missionLegDurSec))
            refreshSummary()
        }

        btnClear.setOnClickListener {
            missionLegs.clear()
            refreshSummary()
        }

        refreshSummary()

        val dialog = AlertDialog.Builder(this)
            .setTitle("🎯 Missões Autônomas Nível 2 & Radar")
            .setView(view)
            .setNegativeButton("Fechar", null)
            .create()

        dialog.setOnDismissListener {
            activeRadarView = null
            activeRadarStatusTv = null
        }

        btnStart.setOnClickListener {
            if (missionLegs.isEmpty()) {
                Toast.makeText(this, "Escolha um preset ou adicione pernas!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val total = missionLegs.size.coerceAtMost(6)
            for (i in 0 until total) {
                val seq = allocSeqId()
                val pkt = VeleiroProtocol.buildLegUploadV2(i, total, missionLegs[i], seq)
                cfgQueue.addLast(PendingConfigCmd(seq, pkt))
            }
            enfileirarConfigV2(VeleiroProtocol.SUBCMD_MISSION_CTRL, 1, if (missionLoop) 1 else 0, 0, 0)
            modoAtivo = ModoOperacao.MISSAO
            atualizarUiModos()
            processarFilaConfig()
            falarAlerta("Missão enviada com $total pernas")
            dialog.dismiss()
        }

        btnAbort.setOnClickListener {
            enfileirarConfigV2(VeleiroProtocol.SUBCMD_MISSION_CTRL, 0, 0, 0, 0)
            modoAtivo = ModoOperacao.MANUAL
            atualizarUiModos()
            solicitarEnvioComando(imediato = true)
            falarAlerta("Missão abortada")
        }

        dialog.show()
    }

    private fun abrirDialogCalibracao() {
        val view = layoutInflater.inflate(R.layout.dialog_calibration, null)
        val tvDiag = view.findViewById<TextView>(R.id.tvSensorDiagDetail)
        val tvTwd = view.findViewById<TextView>(R.id.tvTwdLabel)
        val sbTwd = view.findViewById<SeekBar>(R.id.sbTwdManual)
        val btnSetTwdHdg = view.findViewById<Button>(R.id.btnSetTwdFromHeading)
        val tvGust = view.findViewById<TextView>(R.id.tvGustLimitLabel)
        val sbGust = view.findViewById<SeekBar>(R.id.sbGustLimit)
        val btnCalImu = view.findViewById<Button>(R.id.btnCalImuZero)
        val btnCalBiruta = view.findViewById<Button>(R.id.btnCalBirutaZero)
        val btnReset = view.findViewById<Button>(R.id.btnCalResetFactory)
        val btnMagCal = view.findViewById<Button>(R.id.btnMagCalToggle)
        val btnHarmCal = view.findViewById<Button>(R.id.btnHarmCalToggle)
        val cbInvLeme = view.findViewById<CheckBox>(R.id.cbInvLeme)
        val cbInvRoll = view.findViewById<CheckBox>(R.id.cbInvRoll)
        val cbInvGyro = view.findViewById<CheckBox>(R.id.cbInvGyro)
        val cbInvBiruta = view.findViewById<CheckBox>(R.id.cbInvBiruta)
        val cbSwapImu = view.findViewById<CheckBox>(R.id.cbSwapImuXY)
        val tvPid = view.findViewById<TextView>(R.id.tvPidLabel)
        val sbKp = view.findViewById<SeekBar>(R.id.sbKp)
        val sbKd = view.findViewById<SeekBar>(R.id.sbKd)
        val btnSalvar = view.findViewById<Button>(R.id.btnAplicarConfig)

        activeDiagDetailTv = tvDiag
        atualizarTextoDiagModal(latestTelV2)

        sbTwd.progress = twdManualDeg
        tvTwd.text = String.format("Vento Real (TWD): %03d°", twdManualDeg)
        sbTwd.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                twdManualDeg = p
                tvTwd.text = String.format("Vento Real (TWD): %03d°", twdManualDeg)
                binding.content.cockpitView.twdDeg = twdManualDeg.toFloat()
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })

        btnSetTwdHdg.setOnClickListener {
            val h = latestTelV2?.headingDeg?.roundToInt()?.rem(360) ?: twdManualDeg
            twdManualDeg = h
            sbTwd.progress = h
            tvTwd.text = String.format("Vento Real (TWD): %03d°", h)
            binding.content.cockpitView.twdDeg = h.toFloat()
            Toast.makeText(this, "Vento gravado na proa atual ($h°)", Toast.LENGTH_SHORT).show()
        }

        sbGust.progress = (gustLimitDeg - 12).coerceIn(0, 23)
        tvGust.text = "Limite Anti-Rajada: ${gustLimitDeg}°"
        sbGust.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                gustLimitDeg = 12 + p
                tvGust.text = "Limite Anti-Rajada: ${gustLimitDeg}°"
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })

        cbInvLeme.isChecked = (axisInvertMask and 0x01) != 0
        cbInvRoll.isChecked = (axisInvertMask and 0x02) != 0
        cbInvGyro.isChecked = (axisInvertMask and 0x04) != 0
        cbInvBiruta.isChecked = (axisInvertMask and 0x08) != 0
        cbSwapImu.isChecked = (axisInvertMask and 0x10) != 0

        sbKp.progress = (kpX10 - 5).coerceIn(0, 75)
        sbKd.progress = kdX10.coerceIn(0, 60)
        fun updatePidTxt() {
            tvPid.text = String.format(Locale.US, "Kp: %.1f | Kd: %.1f", kpX10 / 10f, kdX10 / 10f)
        }
        updatePidTxt()

        sbKp.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) { kpX10 = 5 + p; updatePidTxt() }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        sbKd.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) { kdX10 = p; updatePidTxt() }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })

        btnCalImu.setOnClickListener {
            enfileirarConfigV2(VeleiroProtocol.SUBCMD_CAL_INSTANT, 1, 0, 0, 0)
            Toast.makeText(this, "Nível zero da IMU gravado!", Toast.LENGTH_SHORT).show()
        }
        btnCalBiruta.setOnClickListener {
            enfileirarConfigV2(VeleiroProtocol.SUBCMD_CAL_INSTANT, 2, 0, 0, 0)
            Toast.makeText(this, "Proa zero da Biruta gravada!", Toast.LENGTH_SHORT).show()
        }
        btnReset.setOnClickListener {
            enfileirarConfigV2(VeleiroProtocol.SUBCMD_CAL_INSTANT, 4, 0, 0, 0)
            Toast.makeText(this, "Calibrações resetadas para fábrica", Toast.LENGTH_SHORT).show()
        }

        btnMagCal.text = if (magCalRunning) "Salvar Bússola 360°" else "Iniciar Bússola 360°"
        btnMagCal.setOnClickListener {
            if (!magCalRunning) {
                magCalRunning = true
                enfileirarConfigV2(VeleiroProtocol.SUBCMD_CAL_MAG, 1, 0, 0, 0)
                btnMagCal.text = "Salvar Bússola 360°"
                Toast.makeText(this, "Gire o barco em 360° nos 3 eixos por 10s e clique em Salvar", Toast.LENGTH_LONG).show()
            } else {
                magCalRunning = false
                enfileirarConfigV2(VeleiroProtocol.SUBCMD_CAL_MAG, 2, 0, 0, 0)
                btnMagCal.text = "Iniciar Bússola 360°"
                Toast.makeText(this, "Calibração magnética salva na EEPROM!", Toast.LENGTH_SHORT).show()
            }
        }

        btnHarmCal.text = if (harmCalRunning) "Salvar Harmônica Biruta" else "Iniciar Harmônica Biruta 360°"
        btnHarmCal.setOnClickListener {
            if (!harmCalRunning) {
                harmCalRunning = true
                enfileirarConfigV2(VeleiroProtocol.SUBCMD_CAL_MAG, 3, 0, 0, 0)
                btnHarmCal.text = "Salvar Harmônica Biruta"
                Toast.makeText(this, "Com o barco parado, gire apenas a biruta 360° devagar e clique em Salvar", Toast.LENGTH_LONG).show()
            } else {
                harmCalRunning = false
                enfileirarConfigV2(VeleiroProtocol.SUBCMD_CAL_MAG, 4, 0, 0, 0)
                btnHarmCal.text = "Iniciar Harmônica Biruta 360°"
                Toast.makeText(this, "Compensação do ímã da biruta salva!", Toast.LENGTH_SHORT).show()
            }
        }

        btnSalvar.setOnClickListener {
            var mask = 0
            if (cbInvLeme.isChecked) mask = mask or 0x01
            if (cbInvRoll.isChecked) mask = mask or 0x02
            if (cbInvGyro.isChecked) mask = mask or 0x04
            if (cbInvBiruta.isChecked) mask = mask or 0x08
            if (cbSwapImu.isChecked) mask = mask or 0x10
            axisInvertMask = mask

            prefs.edit()
                .putInt(KEY_TWD, twdManualDeg)
                .putInt(KEY_GUST_LIMIT, gustLimitDeg)
                .putInt(KEY_AXIS_MASK, axisInvertMask)
                .putInt(KEY_KP_X10, kpX10)
                .putInt(KEY_KD_X10, kdX10)
                .apply()

            enfileirarConfigV2(
                VeleiroProtocol.SUBCMD_WIND_AXIS,
                twdManualDeg and 0xFF,
                (twdManualDeg shr 8) and 0xFF,
                gustLimitDeg,
                axisInvertMask
            )
            enfileirarConfigV2(
                VeleiroProtocol.SUBCMD_PID_NORTH,
                kpX10,
                kdX10,
                offsetMagDeg and 0xFF,
                (offsetMagDeg shr 8) and 0xFF
            )
            Toast.makeText(this, "Configurações enviadas para EEPROM do barco!", Toast.LENGTH_SHORT).show()
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle("🧭 Calibração, Sensores & Vento")
            .setView(view)
            .setNegativeButton("Fechar", null)
            .create()

        dialog.setOnDismissListener { activeDiagDetailTv = null }
        dialog.show()
    }

    private fun atualizarTextoDiagModal(t: TelemetryV2?) {
        val tv = activeDiagDetailTv ?: return
        if (t == null) {
            tv.text = "Aguardando telemetria v2.0 (0xC3) do veleiro..."
            return
        }
        val imuS = if (t.mpuOnline) "OK" else "OFF"
        val magS = if (t.compassOnline) "OK" else "OFF"
        val asS = if (t.as5600Online) "OK" else "OFF"
        tv.text = String.format(
            Locale.US,
            "IMU: %s | MAG: %s | AS5600: %s | Ímã: %s\nRumo: %.1f° | Roll: %.1f° | Pitch: %.1f° | AWA: %d°",
            imuS, magS, asS, t.magnetState.label, t.headingDeg, t.rollDeg, t.pitchDeg, t.awaDeg
        )
    }

    // =========================================================================
    // FILA CONFIÁVEL 0xC2 & SERIAL USB OTG
    // =========================================================================
    private fun allocSeqId(): Int {
        val s = nextSeqId
        nextSeqId = if (nextSeqId >= 15) 1 else nextSeqId + 1
        return s
    }

    private fun enfileirarConfigV2(subCmd: Int, p0: Int, p1: Int, p2: Int, p3: Int) {
        if (serialPort == null) return
        val seq = allocSeqId()
        val pkt = VeleiroProtocol.buildConfigV2(subCmd, p0, p1, p2, p3, seq)
        cfgQueue.addLast(PendingConfigCmd(seq, pkt))
        processarFilaConfig()
    }

    private fun processarFilaConfig() {
        val port = serialPort ?: return
        val head = cfgQueue.firstOrNull() ?: return
        val now = SystemClock.elapsedRealtime()
        if (now < nextAllowedTxTimeMs) return
        if (head.lastSentMs == 0L || (now - head.lastSentMs) >= 350L) {
            if (head.retriesLeft <= 0) {
                cfgQueue.removeFirst()
                return
            }
            try {
                port.write(head.payload, 50)
                head.lastSentMs = now
                head.retriesLeft--
                lastTxTimeMs = now
                nextAllowedTxTimeMs = now + HALF_DUPLEX_GUARD_MS
                txPacketCount++
            } catch (e: IOException) {
                Log.e(TAG, "Erro ao enviar config 0xC2", e)
            }
        }
    }

    private fun connectToDevice() {
        val availableDrivers = UsbSerialProber.getDefaultProber().findAllDrivers(usbManager)
        if (availableDrivers.isEmpty()) {
            atualizarMonitorLinkRf()
            return
        }
        val driver = availableDrivers[0]
        val device = driver.device

        if (!usbManager.hasPermission(device)) {
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_IMMUTABLE else 0
            val permissionIntent = PendingIntent.getBroadcast(this, 0, Intent(ACTION_USB_PERMISSION), flags)
            usbManager.requestPermission(device, permissionIntent)
            return
        }

        try {
            usbConnection = usbManager.openDevice(device) ?: return
            serialPort = driver.ports[0].apply {
                open(usbConnection)
                setParameters(9600, 8, UsbSerialPort.STOPBITS_1, UsbSerialPort.PARITY_NONE)
                try { dtr = true; rts = true } catch (_: Exception) {}
            }

            usbIoManager = SerialInputOutputManager(serialPort, this).apply {
                readTimeout = 100
                start()
            }

            lastTelemetryRxTimeMs = 0L
            lastTelemetryPollTimeMs = 0L
            rfLostAlerted = false
            legacyV1Detected = false
            atualizarMonitorLinkRf()
            solicitarEnvioComando(imediato = true)
            Toast.makeText(this, "USB conectado! Aguardando sinal do veleiro...", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao conectar USB", e)
            disconnect()
        }
    }

    private fun disconnect() {
        try {
            usbIoManager?.listener = null
            usbIoManager?.stop()
            serialPort?.close()
            usbConnection?.close()
        } catch (_: Exception) {}
        usbIoManager = null
        serialPort = null
        usbConnection = null
        lastTelemetryRxTimeMs = 0L
        rfLostAlerted = false
        latestTelV2 = null
        cfgQueue.clear()
        atualizarPillsSensores(null)
        atualizarMonitorLinkRf()
    }

    private fun atualizarMonitorLinkRf() {
        if (serialPort == null) {
            binding.content.btnConectar.text = getString(R.string.btn_conectar)
            binding.content.tvStatusConexao.text = getString(R.string.status_desconectado)
            binding.content.tvStatusConexao.setTextColor(ContextCompat.getColor(this, R.color.emergency_red))
            binding.content.tvStatusConexao.setBackgroundColor(Color.parseColor("#33E53935"))
            return
        }

        binding.content.btnConectar.text = getString(R.string.btn_desconectar)
        val now = SystemClock.elapsedRealtime()

        if (lastTelemetryRxTimeMs == 0L) {
            binding.content.tvStatusConexao.text = getString(R.string.status_conectado)
            binding.content.tvStatusConexao.setTextColor(ContextCompat.getColor(this, R.color.status_yellow))
            binding.content.tvStatusConexao.setBackgroundColor(Color.parseColor("#33FFC107"))
        } else if ((now - lastTelemetryRxTimeMs) <= RF_TIMEOUT_MS) {
            binding.content.tvStatusConexao.text = getString(R.string.status_rf_ok)
            binding.content.tvStatusConexao.setTextColor(ContextCompat.getColor(this, R.color.status_green))
            binding.content.tvStatusConexao.setBackgroundColor(Color.parseColor("#334CAF50"))
            rfLostAlerted = false
        } else {
            binding.content.tvStatusConexao.text = getString(R.string.status_rf_lost)
            binding.content.tvStatusConexao.setTextColor(ContextCompat.getColor(this, R.color.emergency_red))
            binding.content.tvStatusConexao.setBackgroundColor(Color.parseColor("#4DE53935"))
            if (!rfLostAlerted || (now - lastRfLostSpeakMs) > 25000L) {
                rfLostAlerted = true
                lastRfLostSpeakMs = now
                triggerHaptic()
                falarAlerta("Atenção, sinal de rádio perdido")
            }
        }
    }

    private fun solicitarEnvioComando(imediato: Boolean) {
        if (serialPort == null) return
        val now = SystemClock.elapsedRealtime()
        val earliestTx = maxOf(lastTxTimeMs + MIN_TX_INTERVAL_MS, nextAllowedTxTimeMs)

        if (imediato && now >= nextAllowedTxTimeMs) {
            mainHandler.removeCallbacks(throttledSendRunnable)
            txThrottlePending = false
            enviarComandoAgora()
            return
        }

        if (now >= earliestTx) {
            mainHandler.removeCallbacks(throttledSendRunnable)
            txThrottlePending = false
            enviarComandoAgora()
        } else if (!txThrottlePending) {
            txThrottlePending = true
            mainHandler.postDelayed(throttledSendRunnable, earliestTx - now)
        }
    }

    private fun enviarComandoAgora() {
        val port = serialPort ?: return
        val now = SystemClock.elapsedRealtime()
        val requestTelemetry = (now - lastTelemetryPollTimeMs) >= TELEMETRY_POLL_INTERVAL_MS
        val effectiveLeme = (lemeValue + trimLeme).coerceIn(0, 255)

        val command = if (legacyV1Detected) {
            VeleiroProtocol.buildCommandV1(effectiveLeme, velaValue, isLedOn, requestTelemetry)
        } else {
            VeleiroProtocol.buildCommandV2(
                leme = effectiveLeme,
                vela = velaValue,
                modo = modoAtivo,
                autoVela = autoVelaEnabled,
                autoGust = autoGustEnabled,
                ledOn = isLedOn,
                reqTel = requestTelemetry,
                failsafeRth = failsafeRthEnabled,
                targetAngleDeg = targetAngleDeg
            )
        }

        try {
            port.write(command, 50)
            lastTxTimeMs = now
            txPacketCount++
            if (requestTelemetry) {
                lastTelemetryPollTimeMs = now
                nextAllowedTxTimeMs = now + HALF_DUPLEX_GUARD_MS
            }
            atualizarDiagnostico()
        } catch (e: IOException) {
            Log.e(TAG, "Erro de escrita serial", e)
            mainHandler.post {
                Toast.makeText(this, "Conexão USB perdida ao transmitir!", Toast.LENGTH_SHORT).show()
                disconnect()
            }
        }
    }

    // =========================================================================
    // RECEPÇÃO DE TELEMETRIA v1 (4B) & v2 (15B)
    // =========================================================================
    override fun onNewData(data: ByteArray) {
        mainHandler.post {
            for (b in data) rxBuffer.add(b)
            processarTelemetria()
            atualizarDiagnostico()
        }
    }

    override fun onRunError(e: Exception) {
        mainHandler.post { disconnect() }
    }

    private fun processarTelemetria() {
        while (rxBuffer.isNotEmpty()) {
            val hdr = rxBuffer[0]
            if (hdr == VeleiroProtocol.HDR_TEL_V2) {
                if (rxBuffer.size < 15) break
                val slice = ByteArray(15) { rxBuffer[it] }
                val tel = VeleiroProtocol.parseTelemetryV2(slice)
                if (tel != null) {
                    repeat(15) { rxBuffer.removeAt(0) }
                    legacyV1Detected = false
                    tratarTelemetriaV2(tel)
                } else {
                    rxErrorCount++
                    rxBuffer.removeAt(0)
                }
            } else if (hdr == VeleiroProtocol.HDR_TEL_V1) {
                if (rxBuffer.size < 4) break
                val slice = ByteArray(4) { rxBuffer[it] }
                val tel = VeleiroProtocol.parseTelemetryV1(slice)
                if (tel != null) {
                    repeat(4) { rxBuffer.removeAt(0) }
                    legacyV1Detected = true
                    tratarTelemetriaV1(tel)
                } else {
                    rxErrorCount++
                    rxBuffer.removeAt(0)
                }
            } else {
                rxBuffer.removeAt(0)
            }
        }
    }

    private fun tratarTelemetriaV1(t: TelemetryV1) {
        val estavaSemLink = (lastTelemetryRxTimeMs == 0L || rfLostAlerted)
        lastTelemetryRxTimeMs = SystemClock.elapsedRealtime()
        nextAllowedTxTimeMs = 0L
        rxTelemetryCount++
        lastUplinkQuality = t.uplinkQuality
        wdtResetDetected = (t.flags and 0x04) != 0
        failsafeDetected = (t.flags and 0x08) != 0
        atualizarDisplayBateria(t.batteryVolts, t.flags)
        atualizarMonitorLinkRf()
        if (estavaSemLink) falarAlerta("Telemetria v1 conectada")
    }

    private fun tratarTelemetriaV2(t: TelemetryV2) {
        val now = SystemClock.elapsedRealtime()
        val estavaSemLink = (lastTelemetryRxTimeMs == 0L || rfLostAlerted)
        lastTelemetryRxTimeMs = now
        nextAllowedTxTimeMs = 0L
        rxTelemetryCount++
        latestTelV2 = t

        // Confirmação ACK da fila 0xC2
        val head = cfgQueue.firstOrNull()
        if (head != null && head.seqId == t.lastAckSeq) {
            cfgQueue.removeFirst()
            processarFilaConfig()
        }

        lastUplinkQuality = t.uplinkQuality
        wdtResetDetected = (t.sysFlags and 0x04) != 0
        failsafeDetected = (t.sysFlags and 0x08) != 0

        // Sincroniza saída natural de missão (ex. fim da última perna)
        if (modoAtivo == ModoOperacao.MISSAO && t.modoAtivo == ModoOperacao.MANUAL) {
            modoAtivo = ModoOperacao.MANUAL
            falarAlerta("Missão concluída")
        }

        // Atualiza Cockpit Naval
        binding.content.cockpitView.apply {
            headingDeg = t.headingDeg
            awaDeg = t.awaDeg.toFloat()
            twdDeg = twdManualDeg.toFloat()
            rollDeg = t.rollDeg
            windKnots = t.windKnots
            lemeRealByte = t.lemeRealByte
            velaRealByte = t.velaRealByte
            gustAliviando = t.gustAliviando
            sensorsActive = (t.mpuOnline || t.compassOnline || t.as5600Online)
        }

        // Atualiza Radar Dead-Reckoning se diálogo de missões estiver aberto
        if (lastDrUpdateMs == 0L) lastDrUpdateMs = now
        val dtSec = ((now - lastDrUpdateMs) / 1000f).coerceIn(0f, 3f)
        lastDrUpdateMs = now
        activeRadarView?.let { radar ->
            val speed = if (t.windKnots > 2.5f) (0.18f + 0.055f * t.windKnots).coerceIn(0.25f, 0.76f) else 0.35f
            val rad = Math.toRadians(t.headingDeg.toDouble())
            radar.pushStep(
                dxMeters = (speed * sin(rad) * dtSec).toFloat(),
                dyMeters = (speed * cos(rad) * dtSec).toFloat(),
                heading = t.headingDeg,
                twd = twdManualDeg.toFloat()
            )
            activeRadarStatusTv?.text = when (t.pernaAtiva) {
                in 1..6 -> "Radar DR • Executando Perna ${t.pernaAtiva}"
                14 -> "Radar DR • FAILSAFE RTH ATIVO"
                else -> "Radar DR • ${t.modoAtivo.label}"
            }
        }

        atualizarTextoDiagModal(t)
        atualizarPillsSensores(t)
        atualizarUiModos()
        atualizarDisplayBateria(t.batteryVolts, t.sysFlags)
        atualizarMonitorLinkRf()

        if (estavaSemLink) {
            falarAlerta("Telemetria conectada")
        } else if (wdtResetDetected && !wdtAlerted) {
            wdtAlerted = true
            falarAlerta("Aviso, barco reiniciou por watchdog")
        } else if (t.gustAliviando && (now - lastGustSpeakMs) > 12000L) {
            lastGustSpeakMs = now
            falarAlerta("Rajada, aliviando vela")
        }
    }

    private fun atualizarDisplayBateria(volts: Float, flags: Int) {
        binding.content.tvBateriaVolts.text = String.format(Locale.US, "%.2f V", volts)
        val isDanger = (flags and 0x02) != 0 || volts < 7.0f
        val isCritical = (flags and 0x01) != 0 || volts < 7.1f

        when {
            isDanger -> {
                binding.content.tvBateriaStatus.text = "PERIGO!"
                binding.content.tvBateriaStatus.setTextColor(ContextCompat.getColor(this, R.color.emergency_red))
                binding.content.tvIconeBateria.text = "🚨 "
                if (lastBatAlertTier < 3) {
                    lastBatAlertTier = 3
                    falarAlerta("Perigo, bateria em nível mínimo, retorne imediatamente")
                }
            }
            isCritical -> {
                binding.content.tvBateriaStatus.text = "CRÍTICO!"
                binding.content.tvBateriaStatus.setTextColor(ContextCompat.getColor(this, R.color.emergency_red))
                binding.content.tvIconeBateria.text = "🪫 "
                if (lastBatAlertTier < 2) {
                    lastBatAlertTier = 2
                    falarAlerta("Bateria crítica, retorne à margem")
                }
            }
            volts < 7.4f -> {
                binding.content.tvBateriaStatus.text = "ALERTA"
                binding.content.tvBateriaStatus.setTextColor(ContextCompat.getColor(this, R.color.status_orange))
                binding.content.tvIconeBateria.text = "⚠️ "
                if (lastBatAlertTier < 1) {
                    lastBatAlertTier = 1
                    falarAlerta("Bateria em alerta")
                }
            }
            volts < 7.6f -> {
                binding.content.tvBateriaStatus.text = "NOMINAL"
                binding.content.tvBateriaStatus.setTextColor(ContextCompat.getColor(this, R.color.status_yellow))
                binding.content.tvIconeBateria.text = "🔋 "
                lastBatAlertTier = 0
            }
            else -> {
                binding.content.tvBateriaStatus.text = "EXCELENTE"
                binding.content.tvBateriaStatus.setTextColor(ContextCompat.getColor(this, R.color.status_green))
                binding.content.tvIconeBateria.text = "🔋 "
                lastBatAlertTier = 0
            }
        }
    }

    private fun atualizarDiagnostico() {
        val idadeStr = if (lastTelemetryRxTimeMs == 0L) "--" else "${(SystemClock.elapsedRealtime() - lastTelemetryRxTimeMs) / 1000L}s"
        val upStr = if (lastUplinkQuality >= 0) "$lastUplinkQuality/15" else "--"
        val t = latestTelV2
        val sensorExtra = if (t != null) {
            String.format(Locale.US, " | HDG %03d° | Roll %.1f° | %.1fkt", t.headingDeg.roundToInt() % 360, t.rollDeg, t.windKnots)
        } else if (legacyV1Detected) " | Modo Legado v15" else ""
        val extra = buildString {
            if (wdtResetDetected) append(" | WDT!")
            if (failsafeDetected) append(" | FS")
        }
        binding.content.tvDiagnostico.text =
            "TX: $txPacketCount | Tel: $rxTelemetryCount ($idadeStr) | Up: $upStr | Err: $rxErrorCount$sensorExtra$extra"
    }

    companion object {
        private const val TAG = "MainActivity"
        private const val ACTION_USB_PERMISSION = "com.example.controleveleiro.USB_PERMISSION"
        private const val PREFS_NAME = "veleiro_prefs"
        private const val KEY_TRIM_LEME = "trim_leme"
        private const val KEY_AUTO_CENTER = "auto_center"
        private const val KEY_TTS_ENABLED = "tts_enabled"
        private const val KEY_TWD = "twd_manual"
        private const val KEY_GUST_LIMIT = "gust_limit"
        private const val KEY_AXIS_MASK = "axis_mask"
        private const val KEY_KP_X10 = "kp_x10"
        private const val KEY_KD_X10 = "kd_x10"
        private const val KEY_OFFSET_MAG = "offset_mag"
        private const val KEY_FS_RTH = "fs_rth"
        private const val KEY_AUTO_GUST = "auto_gust"

        private const val LEME_CENTER = 128
        private const val TRIM_MAX = 30
        private const val PRESET_ORCA = 235
        private const val PRESET_TRAVES = 135
        private const val PRESET_POPA = 15

        private const val MIN_TX_INTERVAL_MS = 50L
        private const val PERIODIC_TX_INTERVAL_MS = 200L
        private const val TELEMETRY_POLL_INTERVAL_MS = 1000L
        private const val HALF_DUPLEX_GUARD_MS = 85L
        private const val RF_TIMEOUT_MS = 8000L
    }
}
