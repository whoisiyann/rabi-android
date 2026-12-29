package com.rabicheck.app

import android.content.res.Configuration
import android.os.Bundle
import android.os.LocaleList
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.navigation.fragment.NavHostFragment
import com.rabicheck.app.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {
    private lateinit var locales: LocaleList
    private var screenLayout = 0

    // Prepare main screen
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val configuration = resources.configuration
        locales = configuration.locales
        screenLayout = configuration.screenLayout
        enableEdgeToEdge()
        val binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        window.setBackgroundDrawableResource(R.color.rabi_paper)
    }

    // Handle language and layout
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val layoutChanged = screenLayout != newConfig.screenLayout
        screenLayout = newConfig.screenLayout
        if (locales == newConfig.locales) {
            if (layoutChanged) {
                recreate()
            }
            return
        }

        locales = newConfig.locales
        val mainFragment = supportFragmentManager.findFragmentById(R.id.main)
        val host = mainFragment as? NavHostFragment
        val currentScreen = host?.navController?.currentDestination
        if (currentScreen?.id != R.id.intro) {
            recreate()
        }
    }
}
