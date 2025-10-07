package osaed.laserengraving.app.activities

import android.os.Bundle
import android.view.View
import android.view.WindowInsets
import android.widget.RadioGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.color.DynamicColors
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.radiobutton.MaterialRadioButton
import osaed.laserengraving.app.R
import osaed.laserengraving.app.processor.DitheringMode
import osaed.laserengraving.app.utils.SettingsPrefs

class SettingsActivity : AppCompatActivity() {
    private lateinit var themeRadioGroup: RadioGroup
    private lateinit var radioDark: MaterialRadioButton
    private lateinit var radioLight: MaterialRadioButton
    private lateinit var topAppBar: MaterialToolbar
    private lateinit var radioSystem: MaterialRadioButton
    private lateinit var switchInstantDithering: MaterialSwitch

    override fun onCreate(savedInstanceState: Bundle?) {
        DynamicColors.applyToActivitiesIfAvailable(this@SettingsActivity.application)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        themeRadioGroup = findViewById(R.id.themeRadioGroup)
        radioDark = findViewById(R.id.radioDark)
        radioLight = findViewById(R.id.radioLight)
        topAppBar = findViewById(R.id.topAppBar)
        radioSystem = findViewById(R.id.radioSystem)
        switchInstantDithering = findViewById(R.id.switchInstantDithering)

        switchInstantDithering.setOnCheckedChangeListener { _, isChecked ->
            SettingsPrefs.setInstantDithering(this, isChecked)
        }

        val rootView = findViewById<View>(R.id.rootLayout)

        applyBottomInsetsTo(rootView)
        window.statusBarColor = ContextCompat.getColor(this, R.color.md_theme_primary_variant)
        val currentMode = AppCompatDelegate.getDefaultNightMode()
        when (currentMode) {
            AppCompatDelegate.MODE_NIGHT_NO -> radioLight.isChecked = true
            AppCompatDelegate.MODE_NIGHT_YES -> radioDark.isChecked = true
            else -> radioSystem.isChecked = true
        }

        themeRadioGroup.setOnCheckedChangeListener { _, checkedId ->
            val selectedTheme = when (checkedId) {
                radioLight.id -> SettingsPrefs.ThemeMode.LIGHT
                radioDark.id -> SettingsPrefs.ThemeMode.DARK
                radioSystem.id -> SettingsPrefs.ThemeMode.SYSTEM
                else -> SettingsPrefs.ThemeMode.SYSTEM
            }

            SettingsPrefs.setThemeMode(this, selectedTheme)
            AppCompatDelegate.setDefaultNightMode(selectedTheme.value)
        }
        topAppBar.setNavigationOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }
    }

    private fun applyBottomInsetsTo(target: View) {
        val topInsetSpacing = findViewById<View>(R.id.topInsetSpacing)
        val bottomInsetSpacing = findViewById<View>(R.id.bottomInsetSpacing)
        val params = topInsetSpacing.layoutParams
        val bottomParams = bottomInsetSpacing.layoutParams
        ViewCompat.setOnApplyWindowInsetsListener(target) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            bottomParams.height = systemBars.bottom
            params.height = systemBars.top
            WindowInsetsCompat.CONSUMED
        }
        bottomInsetSpacing.layoutParams = bottomParams
        topInsetSpacing.layoutParams = params
    }

}