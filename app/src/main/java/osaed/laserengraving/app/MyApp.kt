package osaed.laserengraving.app

import android.app.Application
import com.google.android.material.color.DynamicColors

class MyApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Apply BEFORE any activity UI inflation
        DynamicColors.applyToActivitiesIfAvailable(this)
    }
}