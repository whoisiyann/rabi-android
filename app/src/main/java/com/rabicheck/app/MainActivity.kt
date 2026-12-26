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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        locales = resources.configuration.locales
        screenLayout = resources.configuration.screenLayout
        enableEdgeToEdge()
        val binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        window.setBackgroundDrawableResource(R.color.rabi_paper)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val layoutChanged = screenLayout != newConfig.screenLayout
        screenLayout = newConfig.screenLayout
        if (locales == newConfig.locales) {
            if (layoutChanged) recreate()
            return
        }
        locales = newConfig.locales
        val host = supportFragmentManager.findFragmentById(R.id.main) as? NavHostFragment
        if (host?.navController?.currentDestination?.id != R.id.intro) recreate()
    }
}
