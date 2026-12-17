package com.example.sensores

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.google.android.material.switchmaterial.SwitchMaterial

class PowerSaveFragment : Fragment(R.layout.fragment_power_save), SensorEventListener {

    private var sensorManager: SensorManager? = null
    private var proximity: Sensor? = null

    private lateinit var hero: View
    private lateinit var overlay: View
    private lateinit var tvIcono: TextView
    private lateinit var tvEstado: TextView
    private lateinit var tvDistancia: TextView
    private lateinit var switchAhorro: SwitchMaterial

    private val handler = Handler(Looper.getMainLooper())
    private val entrarAhorro = Runnable { activarAhorro() }
    private var enAhorro = false

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        hero = view.findViewById(R.id.heroPower)
        overlay = view.findViewById(R.id.overlayAhorro)
        tvIcono = view.findViewById(R.id.tvIcono)
        tvEstado = view.findViewById(R.id.tvEstado)
        tvDistancia = view.findViewById(R.id.tvDistancia)
        switchAhorro = view.findViewById(R.id.switchAhorro)

        // Tocar la pantalla negra sale del modo ahorro
        overlay.setOnClickListener { switchAhorro.isChecked = false }

        sensorManager = requireContext()
            .getSystemService(Context.SENSOR_SERVICE) as SensorManager
        proximity = sensorManager?.getDefaultSensor(Sensor.TYPE_PROXIMITY)

        // Sin sensor: avisamos y bloqueamos el switch
        if (proximity == null) {
            tvEstado.setText(R.string.ahorro_sin_sensor)
            tvIcono.text = "🚫"
            switchAhorro.isEnabled = false
            return
        }

        switchAhorro.setOnCheckedChangeListener { _, activo ->
            if (activo) {
                registrar()
            } else {
                detener()
                salirAhorro()
                mostrar(R.drawable.bg_card_locked, "💤", R.string.ahorro_inactivo)
                tvDistancia.text = ""
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (proximity != null && switchAhorro.isChecked) registrar()
    }

    override fun onPause() {
        super.onPause()
        detener()
        salirAhorro()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        salirAhorro()
    }

    private fun registrar() {
        sensorManager?.registerListener(this, proximity, SensorManager.SENSOR_DELAY_NORMAL)
    }

    private fun detener() {
        sensorManager?.unregisterListener(this)
    }

    private fun mostrar(fondo: Int, icono: String, texto: Int) {
        hero.setBackgroundResource(fondo)
        tvIcono.text = icono
        tvEstado.setText(texto)
    }

    private fun activarAhorro() {
        enAhorro = true
        overlay.visibility = View.VISIBLE
        (activity as? AppCompatActivity)?.supportActionBar?.hide()
        setBrillo(0f)
    }

    private fun salirAhorro() {
        handler.removeCallbacks(entrarAhorro)
        if (!enAhorro) return
        enAhorro = false
        overlay.visibility = View.GONE
        (activity as? AppCompatActivity)?.supportActionBar?.show()
        setBrillo(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE)
    }

    private fun setBrillo(valor: Float) {
        activity?.window?.let { w ->
            val lp = w.attributes
            lp.screenBrightness = valor
            w.attributes = lp
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        val distancia = event.values[0]
        val cubierta = distancia < (proximity?.maximumRange ?: 0f)

        if (cubierta) {
            mostrar(R.drawable.bg_card_covered, "🌙", R.string.ahorro_cubierta)
            if (!enAhorro) {
                handler.removeCallbacks(entrarAhorro)
                handler.postDelayed(entrarAhorro, 1500) // evita activaciones accidentales
            }
        } else {
            mostrar(R.drawable.bg_card_prox, "☀️", R.string.ahorro_libre)
            salirAhorro()
        }
        tvDistancia.text = getString(R.string.ahorro_distancia, distancia)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}