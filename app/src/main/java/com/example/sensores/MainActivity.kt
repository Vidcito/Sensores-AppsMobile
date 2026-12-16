package com.example.sensores

import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.fragment.app.FragmentContainerView
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.navigateUp
import androidx.navigation.ui.setupActionBarWithNavController
import com.google.android.material.appbar.MaterialToolbar

class MainActivity : AppCompatActivity() {

    private lateinit var navController: NavController
    private lateinit var appBarConfig: AppBarConfiguration

    override fun onCreate(savedInstanceState: Bundle?) {
        // El modo oscuro se aplica antes de crear la vista
        AppCompatDelegate.setDefaultNightMode(
            if (isDarkSaved()) AppCompatDelegate.MODE_NIGHT_YES
            else AppCompatDelegate.MODE_NIGHT_NO
        )
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        setSupportActionBar(findViewById<MaterialToolbar>(R.id.toolbar))

        val host = supportFragmentManager
            .findFragmentById(R.id.navHost) as NavHostFragment
        navController = host.navController

        // En la bienvenida no hay flecha "atrás"
        appBarConfig = AppBarConfiguration(setOf(R.id.welcomeFragment))
        setupActionBarWithNavController(navController, appBarConfig)

        navController.addOnDestinationChangedListener { _, destination, _ ->
            if (destination.id == R.id.welcomeFragment) supportActionBar?.hide()
            else supportActionBar?.show()
            invalidateOptionsMenu()
        }
    }

    override fun onSupportNavigateUp(): Boolean =
        navController.navigateUp(appBarConfig) || super.onSupportNavigateUp()

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.main_menu, menu)
        return true
    }

    override fun onPrepareOptionsMenu(menu: Menu): Boolean {
        menu.findItem(R.id.action_oscuro).isChecked = isDarkSaved()
        // "Inicio" no tiene sentido si ya estamos en la bienvenida
        menu.findItem(R.id.action_inicio).isVisible =
            navController.currentDestination?.id != R.id.welcomeFragment
        return super.onPrepareOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean = when (item.itemId) {
        R.id.action_inicio -> {
            navController.popBackStack(R.id.welcomeFragment, false)
            true
        }
        R.id.action_oscuro -> {
            val dark = !item.isChecked
            getSharedPreferences("ajustes", MODE_PRIVATE)
                .edit().putBoolean("oscuro", dark).apply()
            AppCompatDelegate.setDefaultNightMode(
                if (dark) AppCompatDelegate.MODE_NIGHT_YES
                else AppCompatDelegate.MODE_NIGHT_NO
            )
            true
        }
        R.id.action_acerca -> {
            AlertDialog.Builder(this)
                .setTitle(R.string.menu_acerca)
                .setMessage(R.string.acerca_texto)
                .setPositiveButton(R.string.cerrar, null)
                .show()
            true
        }
        else -> super.onOptionsItemSelected(item)
    }

    private fun isDarkSaved() =
        getSharedPreferences("ajustes", MODE_PRIVATE).getBoolean("oscuro", false)
}