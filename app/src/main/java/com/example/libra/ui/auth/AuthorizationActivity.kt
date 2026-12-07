
package com.example.libra.ui.auth

import android.content.Intent
import android.os.Bundle
import android.text.method.PasswordTransformationMethod
import android.text.method.HideReturnsTransformationMethod
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.libra.MainActivity
import com.example.libra.R
import com.example.libra.data.repository.AuthRepository

class AuthorizationActivity : AppCompatActivity() {

    private lateinit var emailInput: EditText
    private lateinit var passwordInput: EditText
    private lateinit var loginButton: TextView
    private lateinit var registerLink: TextView
    private lateinit var passwordVisibility: ImageView

    private var passwordVisible = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_authorization)

        emailInput = findViewById(R.id.emailInput)
        passwordInput = findViewById(R.id.passwordInput)
        loginButton = findViewById(R.id.loginButton)
        registerLink = findViewById(R.id.registerLink)
        passwordVisibility = findViewById(R.id.passwordVisibility)

        loginButton.setOnClickListener {
            login()
        }

        registerLink.setOnClickListener {
            startActivity(
                Intent(this, RegistrationActivity::class.java)
            )
        }

        passwordVisibility.setOnClickListener {
            togglePasswordVisibility()
        }

        checkSavedSession()
    }

    private fun checkSavedSession() {

        val token = AuthRepository.getToken(this)

        if (token.isNullOrBlank()) {
            return
        }

        loginButton.isEnabled = false
        registerLink.isEnabled = false
        loginButton.text = "Проверка сессии..."

        AuthRepository.refreshSession(this) { result ->

            if (isFinishing || isDestroyed) {
                return@refreshSession
            }

            result.onSuccess {
                openMainScreen()
            }

            result.onFailure {

                loginButton.isEnabled = true
                registerLink.isEnabled = true
                loginButton.text = "Войти"

                if (AuthRepository.getToken(this) == null) {
                    Toast.makeText(
                        this,
                        "Сессия истекла. Войдите снова.",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    Toast.makeText(
                        this,
                        "Не удалось проверить сессию. Проверьте интернет.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    private fun login() {

        val email = emailInput.text.toString().trim()
        val password = passwordInput.text.toString()


        intent.getStringExtra("registered_email")?.let {
            emailInput.setText(it)
        }

        if (email.isBlank()) {
            emailInput.error = "Введите электронную почту"
            emailInput.requestFocus()
            return
        }

        if (password.isBlank()) {
            passwordInput.error = "Введите пароль"
            passwordInput.requestFocus()
            return
        }

        loginButton.isEnabled = false
        loginButton.text = "Выполняется вход..."

        AuthRepository.login(
            context = this,
            identity = email,
            password = password
        ) { result ->

            if (isFinishing || isDestroyed) {
                return@login
            }

            loginButton.isEnabled = true
            loginButton.text = "Войти"

            result.onSuccess {
                openMainScreen()
            }

            result.onFailure { error ->

                Toast.makeText(
                    this,
                    error.message ?: "Не удалось выполнить вход. Проверьте почту и пароль.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun openMainScreen() {

        val intent = Intent(
            this,
            MainActivity::class.java
        )

        intent.flags =
            Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TASK

        startActivity(intent)
    }

    private fun togglePasswordVisibility() {

        passwordVisible = !passwordVisible

        passwordInput.transformationMethod =
            if (passwordVisible) {
                HideReturnsTransformationMethod.getInstance()
            } else {
                PasswordTransformationMethod.getInstance()
            }

        passwordInput.setSelection(
            passwordInput.text.length
        )

        passwordVisibility.contentDescription =
            if (passwordVisible) {
                "Скрыть пароль"
            } else {
                "Показать пароль"
            }
    }
}
