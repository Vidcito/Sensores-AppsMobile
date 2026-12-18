package com.example.sensores

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.os.CountDownTimer
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.switchmaterial.SwitchMaterial
import kotlin.math.sqrt

class FallDetectorFragment : Fragment(R.layout.fragment_fall_detector), SensorEventListener {

    private var sensorManager: SensorManager? = null
    private var accel: Sensor? = null

    private lateinit var hero: View
    private lateinit var tvIcono: TextView
    private lateinit var tvEstado: TextView
    private lateinit var tvX: TextView
    private lateinit var tvY: TextView
    private lateinit var tvZ: TextView
    private lateinit var tvMag: TextView
    private lateinit var tvPicos: TextView
    private lateinit var switchMonitoreo: SwitchMaterial

    private val detector = FallDetectorLogic { mostrarAlerta() }
    private var dialogo: AlertDialog? = null
    private var cuenta: CountDownTimer? = null
    private var ringtone: Ringtone? = null

    private var minMag = Float.MAX_VALUE
    private var maxMag = 0f

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        hero = view.findViewById(R.id.heroFall)
        tvIcono = view.findViewById(R.id.tvIcono)
        tvEstado = view.findViewById(R.id.tvEstado)
        tvX = view.findViewById(R.id.tvX)
        tvY = view.findViewById(R.id.tvY)
        tvZ = view.findViewById(R.id.tvZ)
        tvMag = view.findViewById(R.id.tvMag)
        tvPicos = view.findViewById(R.id.tvPicos)
        switchMonitoreo = view.findViewById(R.id.switchMonitoreo)

        view.findViewById<View>(R.id.btnSimular).setOnClickListener { mostrarAlerta() }

        sensorManager = requireContext()
            .getSystemService(Context.SENSOR_SERVICE) as SensorManager
        accel = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        // Sin acelerómetro: avisamos y bloqueamos el switch
        if (accel == null) {
            tvEstado.setText(R.string.fall_sin_sensor)
            tvIcono.text = "🚫"
            switchMonitoreo.isEnabled = false
            return
        }

        switchMonitoreo.setOnCheckedChangeListener { _, activo ->
            if (activo) {
                minMag = Float.MAX_VALUE
                maxMag = 0f
                mostrar(R.drawable.bg_card_accel, R.string.estado_activo)
                registrar()
            } else {
                detener()
                mostrar(R.drawable.bg_card_locked, R.string.estado_inactivo)
                limpiarLecturas()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (accel != null && switchMonitoreo.isChecked) registrar()
    }

    override fun onPause() {
        super.onPause()
        detener()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        cancelarAlerta()
    }

    private fun registrar() {
        sensorManager?.registerListener(this, accel, SensorManager.SENSOR_DELAY_FASTEST)
    }

    private fun detener() {
        sensorManager?.unregisterListener(this)
    }

    private fun mostrar(fondo: Int, texto: Int) {
        hero.setBackgroundResource(fondo)
        tvEstado.setText(texto)
    }

    private fun limpiarLecturas() {
        tvX.text = "0.00"
        tvY.text = "0.00"
        tvZ.text = "0.00"
        tvMag.text = "0.00"
        minMag = Float.MAX_VALUE
        maxMag = 0f
        tvPicos.text = getString(R.string.fall_picos, 0f, 0f)
    }

    override fun onSensorChanged(event: SensorEvent) {
        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]
        val magnitud = sqrt(x * x + y * y + z * z)

        minMag = minOf(minMag, magnitud)
        maxMag = maxOf(maxMag, magnitud)

        tvX.text = "%.2f".format(x)
        tvY.text = "%.2f".format(y)
        tvZ.text = "%.2f".format(z)
        tvMag.text = "%.2f".format(magnitud)
        tvPicos.text = getString(R.string.fall_picos, minMag, maxMag)

        detector.process(x, y, z, event.timestamp / 1_000_000)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    // ---------- Alerta ----------

    private fun mostrarAlerta() {
        if (dialogo?.isShowing == true) return
        mostrar(R.drawable.bg_card_alert, R.string.estado_caida)
        tvIcono.text = "🚨"
        iniciarSonidoYVibracion()

        val d = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.alerta_titulo)
            .setMessage(getString(R.string.alerta_msg, 10))
            .setCancelable(false)
            .setPositiveButton(R.string.alerta_ok) { _, _ -> cancelarAlerta() }
            .create()
        d.show()
        dialogo = d

        cuenta = object : CountDownTimer(10_000, 1_000) {
            override fun onTick(ms: Long) {
                d.setMessage(getString(R.string.alerta_msg, ((ms + 999) / 1000).toInt()))
            }

            override fun onFinish() {
                d.setMessage(getString(R.string.alerta_enviada))
                d.getButton(AlertDialog.BUTTON_POSITIVE).setText(R.string.entendido)
            }
        }.start()
    }

    private fun cancelarAlerta() {
        cuenta?.cancel(); cuenta = null
        ringtone?.stop(); ringtone = null
        vibrator()?.cancel()
        dialogo?.dismiss(); dialogo = null
        tvIcono.text = "🛡️"
        if (switchMonitoreo.isChecked) mostrar(R.drawable.bg_card_accel, R.string.estado_activo)
        else mostrar(R.drawable.bg_card_locked, R.string.estado_inactivo)
    }

    private fun iniciarSonidoYVibracion() {
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        ringtone = RingtoneManager.getRingtone(requireContext(), uri)?.apply {
            if (Build.VERSION.SDK_INT >= 28) isLooping = true
            play()
        }
        val patron = longArrayOf(0, 500, 300)
        if (Build.VERSION.SDK_INT >= 26) {
            vibrator()?.vibrate(VibrationEffect.createWaveform(patron, 0))
        } else {
            @Suppress("DEPRECATION")
            vibrator()?.vibrate(patron, 0)
        }
    }

    private fun vibrator(): Vibrator? =
        if (Build.VERSION.SDK_INT >= 31) {
            (requireContext().getSystemService(Context.VIBRATOR_MANAGER_SERVICE)
                    as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            requireContext().getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
}