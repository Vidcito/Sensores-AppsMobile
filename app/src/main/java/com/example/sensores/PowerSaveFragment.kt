package com.example.sensores

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.google.android.material.switchmaterial.SwitchMaterial

class PowerSaveFragment : Fragment(R.layout.fragment_power_save), SensorEventListener {

    private var sensorManager: SensorManager? = null
    private var proximity: Sensor? = null
    private lateinit var tvEstado: TextView
    private lateinit var tvDistancia: TextView
    private lateinit var switchAhorro: SwitchMaterial
    private lateinit var hero: View
    private lateinit var tvIcono: TextView


    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        tvEstado = view.findViewById(R.id.tvEstado)
        tvDistancia = view.findViewById(R.id.tvDistancia)
        switchAhorro = view.findViewById(R.id.switchAhorro)
        hero = view.findViewById(R.id.heroPower)
        tvIcono = view.findViewById(R.id.tvIcono)

        sensorManager = requireContext()
            .getSystemService(Context.SENSOR_SERVICE) as SensorManager
        proximity = sensorManager?.getDefaultSensor(Sensor.TYPE_PROXIMITY)

        // Sin sensor: avisamos y bloqueamos el switch
        if (proximity == null) {
            mostrar(R.drawable.bg_card_locked, "💤", R.string.ahorro_inactivo)
            switchAhorro.isEnabled = false
            return
        }

        switchAhorro.setOnCheckedChangeListener { _, activo ->
            if (activo) {
                registrar()
            } else {
                detener()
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

    override fun onSensorChanged(event: SensorEvent) {
        val distancia = event.values[0]
        val cubierta = distancia < (proximity?.maximumRange ?: 0f)
        if (cubierta) mostrar(R.drawable.bg_card_covered, "🌙", R.string.ahorro_cubierta)
        else mostrar(R.drawable.bg_card_prox, "☀️", R.string.ahorro_libre)
        tvDistancia.text = getString(R.string.ahorro_distancia, distancia)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}