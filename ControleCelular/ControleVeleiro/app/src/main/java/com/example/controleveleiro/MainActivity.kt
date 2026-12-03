package com.example.controleveleiro

import android.animation.ValueAnimator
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
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.SeekBar
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.controleveleiro.databinding.ActivityMainBinding
import com.hoho.android.usbserial.driver.UsbSerialPort
import com.hoho.android.usbserial.driver.UsbSerialProber
import com.hoho.android.usbserial.util.SerialInputOutputManager
import java.io.IOException
import java.util.Locale

class MainActivity : AppCompatActivity(), SerialInputOutputManager.Listener, TextToSpeech.OnInitListener {

    private lateinit var binding: ActivityMainBinding
    private lateinit var usbManager: UsbManager
    private lateinit var prefs: SharedPreferences

    private var serialPort: UsbSerialPort? = null
    private var usbConnection: UsbDeviceConnection? = null
    private var usbIoManager: SerialInputOutputManager? = null

    private var lemeValue = LEME_CENTER
    private var velaValue = 0
    private var trimLeme = 0
    private var autoCenterEnabled = true
    private var isLedOn = false
    private var isTtsEnabled = true

    private var lemeAnimator: ValueAnimator? = null

    // Diagnóstico e Contadores
    private var txPacketCount = 0
    private var rxTelemetryCount = 0
    private var rxErrorCount = 0
    private var rawBytesCount = 0
    private var lastUplinkQuality = -1
    private var wdtResetDetected = false
    private var failsafeDetected = false

    // Controle temporal (20 Hz throttle + polling half-duplex sem colisão + watchdog RF)
    private var lastTxTimeMs = 0L
    private var nextAllowedTxTimeMs = 0L
    private var lastTelemetryPollTimeMs = 0L
    private var lastTelemetryRxTimeMs = 0L
    private var txThrottlePending = false

    // Estados para evitar repetição excessiva de voz TTS
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var lastBatAlertTier = 0 // 0=OK/Aguardando, 1=Alerta, 2=Crítico, 3=Perigo
    private var rfLostAlerted = false
    private var lastRfLostSpeakMs = 0L
    private var wdtAlerted = false

    private val rxBuffer = ArrayList<Byte>()
    private val mainHandler = Handler(Looper.getMainLooper())

    private val throttledSendRunnable = Runnable {
        txThrottlePending = false
        enviarComandoAgora()
    }

    private val periodicSendRunnable = object : Runnable {
        override fun run() {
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
            if (UsbManager.ACTION_USB_DEVICE_ATTACHED == intent.action) {
                Log.d(TAG, "Dispositivo USB conectado ao celular.")
                if (serialPort == null) {
                    connectToDevice()
                }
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
                        Log.d(TAG, "Dispositivo USB desconectado.")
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

        // Presets Táticos de Vela
        binding.content.btnPresetOrca.setOnClickListener { aplicarPresetVela(PRESET_ORCA, "Orça") }
        binding.content.btnPresetTraves.setOnClickListener { aplicarPresetVela(PRESET_TRAVES, "Través") }
        binding.content.btnPresetPopa.setOnClickListener { aplicarPresetVela(PRESET_POPA, "Popa") }

        // Auto-Centro Chaveável e Trim Digital Fino do Leme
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

        // Slider do Leme (0..255, centro exato em 128)
        binding.content.sbLeme.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            private var lastCenterHaptic = false

            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                lemeValue = progress
                binding.content.tvLemeValue.text = (lemeValue - LEME_CENTER).toString()

                if (kotlin.math.abs(lemeValue - LEME_CENTER) <= 3) {
                    if (!lastCenterHaptic) {
                        triggerHaptic()
                        lastCenterHaptic = true
                    }
                } else {
                    lastCenterHaptic = false
                }

                if (fromUser) solicitarEnvioComando(imediato = false)
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {
                lemeAnimator?.cancel()
            }

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                if (autoCenterEnabled) {
                    retornarLemeAoCentro()
                } else {
                    solicitarEnvioComando(imediato = true)
                }
            }
        })

        // Slider da Vela (0..255)
        binding.content.sbVela.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                velaValue = progress
                atualizarTextoVela()
                if (fromUser) solicitarEnvioComando(imediato = false)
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
        atualizarMonitorLinkRf()
        atualizarDiagnostico()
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
        binding.content.tvTrimValue.text = "Trim: $sinal (zerar)"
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
        velaValue = valor.coerceIn(0, 255)
        binding.content.sbVela.progress = velaValue
        atualizarTextoVela()
        solicitarEnvioComando(imediato = true)
        Toast.makeText(this, "Vela: $nome ($velaValue)", Toast.LENGTH_SHORT).show()
    }

    private fun acionarEmergencia() {
        lemeAnimator?.cancel()
        lemeValue = LEME_CENTER
        velaValue = 0
        binding.content.sbLeme.progress = LEME_CENTER
        binding.content.sbVela.progress = 0
        binding.content.tvLemeValue.text = "0"
        atualizarTextoVela()
        solicitarEnvioComando(imediato = true)
        falarAlerta("Emergência acionada")
        Toast.makeText(this, "EMERGÊNCIA: Leme ao centro e velas soltas!", Toast.LENGTH_SHORT).show()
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
                try {
                    dtr = true
                    rts = true
                } catch (e: Exception) {
                    Log.w(TAG, "Aviso ao definir DTR/RTS: ${e.message}")
                }
            }

            usbIoManager = SerialInputOutputManager(serialPort, this).apply {
                readTimeout = 100
                start()
            }

            lastTelemetryRxTimeMs = 0L
            lastTelemetryPollTimeMs = 0L
            rfLostAlerted = false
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
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao desconectar", e)
        }
        usbIoManager = null
        serialPort = null
        usbConnection = null
        lastTelemetryRxTimeMs = 0L
        rfLostAlerted = false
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
        val flags = (if (isLedOn) FLAG_LED_ON else 0) or (if (requestTelemetry) FLAG_REQ_TELEMETRY else 0)

        val header = HEADER.toInt() and 0xFF
        val effectiveLeme = (lemeValue + trimLeme).coerceIn(0, 255)
        val vela = velaValue and 0xFF
        val checksum = (header + effectiveLeme + vela + flags) and 0xFF

        val command = byteArrayOf(HEADER, effectiveLeme.toByte(), vela.toByte(), flags.toByte(), checksum.toByte())

        try {
            port.write(command, 50)
            lastTxTimeMs = now
            txPacketCount++
            if (requestTelemetry) {
                lastTelemetryPollTimeMs = now
                // Reserva janela half-duplex silenciosa (60ms) para resposta 0xC1 sem colisão no HC-12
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
    // RECEPÇÃO DE TELEMETRIA VIA SerialInputOutputManager.Listener
    // =========================================================================
    override fun onNewData(data: ByteArray) {
        rawBytesCount += data.size
        Log.d(TAG, "RX ${data.size} bytes: ${data.joinToString(" ") { "%02X".format(it) }}")
        mainHandler.post {
            for (b in data) {
                rxBuffer.add(b)
            }
            processarTelemetria()
            atualizarDiagnostico()
        }
    }

    override fun onRunError(e: Exception) {
        Log.e(TAG, "Erro na thread de leitura serial", e)
        mainHandler.post {
            disconnect()
        }
    }

    private fun processarTelemetria() {
        while (rxBuffer.size >= 4) {
            if (rxBuffer[0] != HEADER_STATUS) {
                rxBuffer.removeAt(0)
                continue
            }

            val header = rxBuffer[0].toInt() and 0xFF
            val statusHex = rxBuffer[1].toInt() and 0xFF
            val batByte = rxBuffer[2].toInt() and 0xFF
            val checksumRecebido = rxBuffer[3].toInt() and 0xFF

            val checksumCalculado = (header + statusHex + batByte) and 0xFF

            if (checksumCalculado == checksumRecebido) {
                val estavaSemLink = (lastTelemetryRxTimeMs == 0L || rfLostAlerted)
                lastTelemetryRxTimeMs = SystemClock.elapsedRealtime()
                nextAllowedTxTimeMs = 0L // Telemetria recebida: libera canal TX imediatamente!
                rxTelemetryCount++

                val flags = statusHex and 0x0F
                lastUplinkQuality = (statusHex ushr 4) and 0x0F
                wdtResetDetected = (flags and 0x04) != 0
                failsafeDetected = (flags and 0x08) != 0

                val voltagem = 6.5f + (batByte / 255.0f) * (8.4f - 6.5f)
                atualizarDisplayBateria(voltagem, flags)
                atualizarMonitorLinkRf()

                if (estavaSemLink) {
                    falarAlerta("Telemetria conectada")
                } else if (wdtResetDetected && !wdtAlerted) {
                    wdtAlerted = true
                    falarAlerta("Aviso, barco reiniciou por watchdog")
                }

                repeat(4) { rxBuffer.removeAt(0) }
            } else {
                rxErrorCount++
                rxBuffer.removeAt(0)
            }
        }
    }

    private fun atualizarDisplayBateria(volts: Float, flags: Int) {
        binding.content.tvBateriaVolts.text = String.format(Locale.US, "%.2f V", volts)
        val isDanger = (flags and 0x02) != 0 || volts < 7.0f
        val isCritical = (flags and 0x01) != 0 || volts < 7.1f

        when {
            isDanger -> {
                binding.content.tvBateriaStatus.text = "PERIGO! <7.0V"
                binding.content.tvBateriaStatus.setTextColor(ContextCompat.getColor(this, R.color.emergency_red))
                binding.content.tvIconeBateria.text = "🚨 "
                if (lastBatAlertTier < 3) {
                    lastBatAlertTier = 3
                    falarAlerta("Perigo, bateria em nível mínimo, retorne imediatamente")
                }
            }
            isCritical -> {
                binding.content.tvBateriaStatus.text = "CRÍTICO! Retorne"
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
        val idadeStr = if (lastTelemetryRxTimeMs == 0L) {
            "--"
        } else {
            val seg = (SystemClock.elapsedRealtime() - lastTelemetryRxTimeMs) / 1000L
            "${seg}s"
        }
        val upStr = if (lastUplinkQuality >= 0) "$lastUplinkQuality/15" else "--"
        val extra = buildString {
            if (wdtResetDetected) append(" | WDT!")
            if (failsafeDetected) append(" | FS")
        }
        binding.content.tvDiagnostico.text =
            "TX: $txPacketCount | Tel: $rxTelemetryCount (há $idadeStr) | Uplink: $upStr | Err: $rxErrorCount$extra"
    }

    companion object {
        private const val TAG = "MainActivity"
        private const val ACTION_USB_PERMISSION = "com.example.controleveleiro.USB_PERMISSION"
        private const val PREFS_NAME = "veleiro_prefs"
        private const val KEY_TRIM_LEME = "trim_leme"
        private const val KEY_AUTO_CENTER = "auto_center"
        private const val KEY_TTS_ENABLED = "tts_enabled"

        private const val HEADER = 0xC0.toByte()
        private const val HEADER_STATUS = 0xC1.toByte()
        private const val FLAG_LED_ON = 0x01
        private const val FLAG_REQ_TELEMETRY = 0x02

        private const val LEME_CENTER = 128
        private const val TRIM_MAX = 30
        private const val PRESET_ORCA = 235
        private const val PRESET_TRAVES = 135
        private const val PRESET_POPA = 15

        private const val MIN_TX_INTERVAL_MS = 50L          // Máx 20 Hz (zero saturação UART/HC-12)
        private const val PERIODIC_TX_INTERVAL_MS = 200L    // Heartbeat 5 Hz
        private const val TELEMETRY_POLL_INTERVAL_MS = 2500L
        private const val HALF_DUPLEX_GUARD_MS = 60L
        private const val RF_TIMEOUT_MS = 8000L
    }
}
