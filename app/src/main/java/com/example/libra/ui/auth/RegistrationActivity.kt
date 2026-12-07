
package com.example.libra.ui.auth

import android.content.Intent
import android.os.Bundle
import android.text.method.PasswordTransformationMethod
import android.text.method.HideReturnsTransformationMethod
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.libra.MainActivity
import com.example.libra.R
import com.example.libra.data.repository.AuthRepository

class RegistrationActivity : AppCompatActivity() {

    private lateinit var nameInput: EditText
    private lateinit var emailInput: EditText
    private lateinit var passwordInput: EditText
    private lateinit var termsCheckbox: CheckBox
    private lateinit var registerButton: TextView
    private lateinit var loginLink: TextView
    private lateinit var backButton: ImageView
    private lateinit var passwordVisibility: ImageView

    private var passwordVisible = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_registration)

        nameInput = findViewById(R.id.nameInput)
        emailInput = findViewById(R.id.emailInput)
        passwordInput = findViewById(R.id.passwordInput)
        termsCheckbox = findViewById(R.id.termsCheckbox)
        registerButton = findViewById(R.id.registerButton)
        loginLink = findViewById(R.id.loginLink)
        backButton = findViewById(R.id.backButton)
        passwordVisibility = findViewById(R.id.passwordVisibility)

        registerButton.setOnClickListener {
            register()
        }

        loginLink.setOnClickListener {
            openAuthorization()
        }

        backButton.setOnClickListener {
            finish()
        }

        passwordVisibility.setOnClickListener {
            togglePasswordVisibility()
        }
    }

    private fun register() {

        val name = nameInput.text.toString().trim()
        val email = emailInput.text.toString().trim()
        val password = passwordInput.text.toString()

        if (name.isBlank()) {
            nameInput.error = "Введите имя и фамилию"
            nameInput.requestFocus()
            return
        }

        if (email.isBlank() ||
            !android.util.Patterns.EMAIL_ADDRESS
                .matcher(email).matches()
        ) {
            emailInput.error = "Введите корректную почту"
            emailInput.requestFocus()
            return
        }

        if (password.length < 8) {
            passwordInput.error =
                "Пароль должен содержать не менее 8 символов"
            passwordInput.requestFocus()
            return
        }

        if (!termsCheckbox.isChecked) {
            Toast.makeText(
                this,
                "Необходимо принять условия использования",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        registerButton.isEnabled = false
        registerButton.text = "Создание аккаунта..."

        AuthRepository.register(
            context = this,
            name = name,
            email = email,
            password = password
        ) { result ->

            if (isFinishing || isDestroyed) return@register

            registerButton.isEnabled = true
            registerButton.text = "Зарегистрироваться"

            result.onSuccess {
                Toast.makeText(
                    this,
                    "Регистрация прошла успешно! Теперь войдите в аккаунт.",
                    Toast.LENGTH_LONG
                ).show()

                val intent = Intent(
                    this,
                    AuthorizationActivity::class.java
                )

                intent.putExtra("registered_email", email)

                startActivity(intent)
                finish()
            }
            result.onFailure { error ->

                Toast.makeText(
                    this,
                    error.message ?: "Ошибка регистрации",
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

    private fun openAuthorization() {

        startActivity(
            Intent(
                this,
                AuthorizationActivity::class.java
            )
        )

        finish()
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
