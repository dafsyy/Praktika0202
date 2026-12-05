package com.example.libra.ui.onboarding

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.libra.ui.auth.AuthorizationActivity

class StartActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val preferences = getSharedPreferences(
            "libra_settings",
            MODE_PRIVATE
        )

        val onboardingCompleted = preferences.getBoolean(
            "onboarding_completed",
            false
        )

        val destination = if (onboardingCompleted) {
            AuthorizationActivity::class.java
        } else {
            OnboardingActivity::class.java
        }

        startActivity(Intent(this, destination))
        finish()
    }
}