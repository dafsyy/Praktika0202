package com.example.libra.ui.onboarding

import android.content.Intent
import android.os.Bundle
import android.view.MotionEvent
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.example.libra.R
import com.example.libra.ui.auth.AuthorizationActivity
import kotlin.math.abs

class OnboardingActivity : AppCompatActivity() {

    private var currentPage = 0

    private val layouts = intArrayOf(
        R.layout.activity_onboarding_1,
        R.layout.activity_onboarding_2,
        R.layout.activity_onboarding_3
    )

    private var startX = 0f
    private var startY = 0f

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        currentPage = savedInstanceState?.getInt("current_page") ?: 0
        showPage()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("current_page", currentPage)
        super.onSaveInstanceState(outState)
    }

    private fun showPage() {
        setContentView(layouts[currentPage])

        val nextButton = findViewById<TextView>(
            if (currentPage == 2) R.id.startButton else R.id.nextButton
        )

        val indicators = findViewById<TextView>(R.id.indicators)

        indicators.text = when (currentPage) {
            0 -> "●  ○  ○"
            1 -> "○  ●  ○"
            else -> "○  ○  ●"
        }

        nextButton.setOnClickListener {
            if (currentPage < 2) {
                currentPage++
                showPage()
            } else {
                finishOnboarding()
            }
        }

        if (currentPage < 2) {
            findViewById<TextView>(R.id.skip).setOnClickListener {
                finishOnboarding()
            }
        }
    }

    private fun finishOnboarding() {
        getSharedPreferences("libra_settings", MODE_PRIVATE)
            .edit()
            .putBoolean("onboarding_completed", true)
            .apply()

        val intent = Intent(this, AuthorizationActivity::class.java)
        startActivity(intent)
        finish()
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                startX = event.x
                startY = event.y
            }

            MotionEvent.ACTION_UP -> {
                val differenceX = event.x - startX
                val differenceY = event.y - startY

                if (
                    abs(differenceX) > 100 &&
                    abs(differenceX) > abs(differenceY) * 1.5f
                ) {
                    if (differenceX < 0 && currentPage < 2) {
                        currentPage++
                        showPage()
                    } else if (differenceX > 0 && currentPage > 0) {
                        currentPage--
                        showPage()
                    }
                }
            }
        }

        return super.dispatchTouchEvent(event)
    }
}