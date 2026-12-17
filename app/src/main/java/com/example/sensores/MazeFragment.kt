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
import com.google.android.material.button.MaterialButton
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.switchmaterial.SwitchMaterial

import java.util.Locale

class MazeFragment : Fragment(R.layout.fragment_maze), SensorEventListener {

    private var sensorManager: SensorManager? = null
    private var gyroscope: Sensor? = null

    private lateinit var mazeView: MazeView
    private lateinit var tvEstado: TextView
    private lateinit var tvIcono: TextView
    private lateinit var heroMaze: View
    private lateinit var switchGyro: SwitchMaterial
    private lateinit var tvGyroX: TextView
    private lateinit var tvGyroY: TextView
    private lateinit var tvGyroZ: TextView
    private lateinit var btnReiniciar: MaterialButton

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        mazeView = view.findViewById(R.id.mazeView)
        tvEstado = view.findViewById(R.id.tvEstado)
        tvIcono = view.findViewById(R.id.tvIcono)
        heroMaze = view.findViewById(R.id.heroMaze)
        switchGyro = view.findViewById(R.id.switchGyro)
        tvGyroX = view.findViewById(R.id.tvGyroX)
        tvGyroY = view.findViewById(R.id.tvGyroY)
        tvGyroZ = view.findViewById(R.id.tvGyroZ)
        btnReiniciar = view.findViewById(R.id.btnReiniciar)

        sensorManager = requireContext().getSystemService(Context.SENSOR_SERVICE) as SensorManager
        gyroscope = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

        if (gyroscope == null) {
            heroMaze.setBackgroundResource(R.drawable.bg_card_locked)
            tvIcono.text = "🔒"
            tvEstado.setText(R.string.maze_sin_sensor)
            switchGyro.isEnabled = false
            mazeView.setGameActive(false)
            return
        }

        switchGyro.setOnCheckedChangeListener { _, activo ->
            if (activo) {
                registrar()
                heroMaze.setBackgroundResource(R.drawable.bg_card_gyro)
                tvIcono.text = "🌀"
                tvEstado.setText(R.string.maze_activo)
                mazeView.setGameActive(true)
            } else {
                detener()
                heroMaze.setBackgroundResource(R.drawable.bg_card_locked)
                tvIcono.text = "💤"
                tvEstado.setText(R.string.maze_inactivo)
                mazeView.setGameActive(false)
                limpiarLecturas()
            }
        }

        btnReiniciar.setOnClickListener {
            mazeView.resetGame()
        }

        mazeView.onGoalReachedListener = {
            Snackbar.make(view, R.string.maze_ganaste, Snackbar.LENGTH_LONG).show()
        }

        mazeView.onHoleFellListener = {
            Snackbar.make(view, R.string.maze_trampa, Snackbar.LENGTH_SHORT).show()
        }
    }

    override fun onResume() {
        super.onResume()
        if (gyroscope != null && switchGyro.isChecked) {
            registrar()
            mazeView.setGameActive(true)
        }
    }

    override fun onPause() {
        super.onPause()
        detener()
        mazeView.setGameActive(false)
    }

    private fun registrar() {
        sensorManager?.registerListener(this, gyroscope, SensorManager.SENSOR_DELAY_GAME)
    }

    private fun detener() {
        sensorManager?.unregisterListener(this)
    }

    private fun limpiarLecturas() {
        tvGyroX.text = "0.00"
        tvGyroY.text = "0.00"
        tvGyroZ.text = "0.00"
        mazeView.resetTilt()
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type == Sensor.TYPE_GYROSCOPE) {
            val gx = event.values[0]
            val gy = event.values[1]
            val gz = event.values[2]

            tvGyroX.text = String.format(Locale.getDefault(), "%.2f", gx)
            tvGyroY.text = String.format(Locale.getDefault(), "%.2f", gy)
            tvGyroZ.text = String.format(Locale.getDefault(), "%.2f", gz)

            mazeView.setGyroValues(gx, gy, event.timestamp)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}