
package com.example.libra

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.example.libra.data.repository.AuthRepository
import com.example.libra.data.repository.ProfileData
import com.example.libra.data.repository.ProfileRepository
import com.example.libra.ui.auth.AuthorizationActivity
import com.yalantis.ucrop.UCrop
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

class ProfileActivity : AppCompatActivity() {

    private lateinit var avatar: ImageView
    private lateinit var profileName: TextView
    private lateinit var profileEmail: TextView

    private lateinit var nameOption: TextView
    private lateinit var emailOption: TextView
    private lateinit var phoneOption: TextView
    private lateinit var notificationsOption: TextView
    private lateinit var logoutButton: TextView

    private var currentProfile: ProfileData? = null

    private val imagePicker =
        registerForActivityResult(
            ActivityResultContracts.GetContent()
        ) { uri ->
            uri?.let { openCropper(it) }
        }

    private val cropLauncher =
        registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->

            if (result.resultCode == RESULT_OK) {
                val croppedUri = UCrop.getOutput(result.data!!)

                croppedUri?.let {
                    uploadAvatar(it)
                }
            } else if (result.resultCode == UCrop.RESULT_ERROR) {
                val error = UCrop.getError(result.data!!)

                Toast.makeText(
                    this,
                    error?.message ?: "Ошибка обрезки фотографии",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_profile)

        initializeViews()
        setupListeners()
        setupNavigation()
        loadProfile()
    }

    private fun initializeViews() {
        avatar = findViewById(R.id.ivProfileAvatar)
        avatar.clipToOutline = true
        avatar.scaleType = ImageView.ScaleType.CENTER_CROP

        profileName = findViewById(R.id.tvProfileName)
        profileEmail = findViewById(R.id.tvProfileEmail)

        nameOption = findViewById(R.id.optionProfileName)
        emailOption = findViewById(R.id.optionProfileEmail)
        phoneOption = findViewById(R.id.optionProfilePhone)

        notificationsOption =
            findViewById(R.id.optionNotifications)

        logoutButton = findViewById(R.id.btnLogout)

        // Электронная почта доступна только для просмотра.
        emailOption.isClickable = false
        emailOption.isFocusable = false
        emailOption.isLongClickable = false
    }

    private fun setupListeners() {

        avatar.setOnClickListener {
            imagePicker.launch("image/*")
        }

        // Изменение имени и фамилии.
        nameOption.setOnClickListener {
            showEditDialog(
                title = "Изменить имя и фамилию",
                currentValue = currentProfile?.name.orEmpty(),
                hint = "Имя и фамилия",
                inputType = InputType.TYPE_CLASS_TEXT
            ) { value ->
                updateProfile(name = value)
            }
        }

        // Электронная почта намеренно не редактируется.

        // Изменение телефона.
        phoneOption.setOnClickListener {
            showEditDialog(
                title = "Изменить телефон",
                currentValue = currentProfile?.phone.orEmpty(),
                hint = "+7 000 000-00-00",
                inputType = InputType.TYPE_CLASS_PHONE
            ) { value ->
                updateProfile(phone = value)
            }
        }

        notificationsOption.setOnClickListener {
            showNotificationsDialog()
        }

        logoutButton.setOnClickListener {
            showLogoutDialog()
        }
    }

    private fun setupNavigation() {
        BottomNavigation.setup(
            this,
            BottomNavigation.Tab.MY_BOOKS
        )
    }

    private fun loadProfile() {

        val savedUser = AuthRepository.getSavedUser(this)

        if (savedUser != null) {
            profileName.text = savedUser.name
            profileEmail.text = savedUser.email
        }

        ProfileRepository.loadProfile(this) { result ->

            if (isFinishing || isDestroyed) return@loadProfile

            result.onSuccess { profile ->
                currentProfile = profile
                displayProfile(profile)
            }

            result.onFailure { error ->
                Toast.makeText(
                    this,
                    error.message ?: "Не удалось загрузить профиль",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun displayProfile(profile: ProfileData) {

        currentProfile = profile

        profileName.text = profile.name
        profileEmail.text = profile.email

        nameOption.text =
            "Имя и фамилия: ${profile.name}"

        emailOption.text =
            "Электронная почта: ${profile.email}"

        phoneOption.text =
            if (profile.phone.isBlank()) {
                "Телефон: не указан"
            } else {
                "Телефон: ${profile.phone}"
            }

        loadAvatar(profile)
    }

    private fun showEditDialog(
        title: String,
        currentValue: String,
        hint: String,
        inputType: Int,
        onSave: (String) -> Unit
    ) {

        val input = EditText(this).apply {
            setSingleLine(true)
            this.hint = hint
            this.inputType = inputType
            setText(currentValue)
            setSelection(text.length)
            setPadding(48, 24, 48, 24)
        }

        val container = android.widget.FrameLayout(this).apply {
            setPadding(24, 8, 24, 0)
            addView(input)
        }

        AlertDialog.Builder(this)
            .setTitle(title)
            .setView(container)
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Сохранить") { _, _ ->

                val value = input.text.toString().trim()

                if (value.isBlank()) {
                    Toast.makeText(
                        this,
                        "Поле не должно быть пустым",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@setPositiveButton
                }

                onSave(value)
            }
            .show()
    }

    private fun updateProfile(
        name: String? = null,
        phone: String? = null
    ) {

        val current = currentProfile ?: return

        val newName = name ?: current.name
        val newPhone = phone ?: current.phone

        ProfileRepository.updateProfile(
            context = this,
            name = newName,
            phone = newPhone
        ) { result ->

            if (isFinishing || isDestroyed) return@updateProfile

            result.onSuccess { profile ->
                displayProfile(profile)

                Toast.makeText(
                    this,
                    "Данные успешно сохранены",
                    Toast.LENGTH_SHORT
                ).show()
            }

            result.onFailure { error ->
                Toast.makeText(
                    this,
                    error.message ?: "Не удалось сохранить данные",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun openCropper(sourceUri: Uri) {

        val destinationFile = File(
            cacheDir,
            "libra_avatar_${System.currentTimeMillis()}.jpg"
        )

        val destinationUri = Uri.fromFile(destinationFile)

        val options = UCrop.Options().apply {

            setCompressionFormat(
                android.graphics.Bitmap.CompressFormat.JPEG
            )

            setCompressionQuality(90)
            setCircleDimmedLayer(true)
            setShowCropFrame(false)
            setShowCropGrid(false)

            setToolbarTitle("Обрезка фотографии")

            setToolbarColor(
                android.graphics.Color.parseColor("#F5EFE5")
            )

            setToolbarWidgetColor(
                android.graphics.Color.parseColor("#194D35")
            )

            setActiveControlsWidgetColor(
                android.graphics.Color.parseColor("#194D35")
            )

            setRootViewBackgroundColor(
                android.graphics.Color.parseColor("#F5EFE5")
            )

            setDimmedLayerColor(
                android.graphics.Color.parseColor("#99000000")
            )
        }

        val cropIntent = UCrop.of(
            sourceUri,
            destinationUri
        )
            .withAspectRatio(1f, 1f)
            .withMaxResultSize(800, 800)
            .withOptions(options)
            .getIntent(this)

        cropLauncher.launch(cropIntent)
    }

    private fun uploadAvatar(uri: Uri) {

        avatar.setImageURI(uri)

        ProfileRepository.updateAvatar(
            this,
            uri
        ) { result ->

            if (isFinishing || isDestroyed) return@updateAvatar

            result.onSuccess { profile ->
                displayProfile(profile)

                Toast.makeText(
                    this,
                    "Аватар обновлён",
                    Toast.LENGTH_SHORT
                ).show()
            }

            result.onFailure { error ->
                Toast.makeText(
                    this,
                    error.message ?: "Не удалось загрузить аватар",
                    Toast.LENGTH_LONG
                ).show()

                currentProfile?.let { loadAvatar(it) }
            }
        }
    }

    private fun loadAvatar(profile: ProfileData) {

        val imageUrl = ProfileRepository.getAvatarUrl(profile)
            ?: return

        Thread {
            try {
                val connection =
                    URL(imageUrl).openConnection() as HttpURLConnection

                try {
                    connection.connectTimeout = 10000
                    connection.readTimeout = 15000

                    if (connection.responseCode in 200..299) {

                        val bitmap = connection.inputStream.use {
                            BitmapFactory.decodeStream(it)
                        }

                        runOnUiThread {
                            if (!isFinishing &&
                                !isDestroyed &&
                                bitmap != null
                            ) {
                                avatar.setImageBitmap(bitmap)
                            }
                        }
                    }
                } finally {
                    connection.disconnect()
                }

            } catch (e: Exception) {
                android.util.Log.e(
                    "LIBRA_PROFILE",
                    "Ошибка загрузки аватара",
                    e
                )
            }
        }.start()
    }

    private fun showNotificationsDialog() {

        val preferences = getSharedPreferences(
            "libra_profile_settings",
            MODE_PRIVATE
        )

        val enabled = preferences.getBoolean(
            "notifications_enabled",
            true
        )

        AlertDialog.Builder(this)
            .setTitle("Настройки уведомлений")
            .setSingleChoiceItems(
                arrayOf(
                    "Уведомления включены",
                    "Уведомления выключены"
                ),
                if (enabled) 0 else 1
            ) { dialog, which ->

                preferences.edit()
                    .putBoolean(
                        "notifications_enabled",
                        which == 0
                    )
                    .apply()

                dialog.dismiss()

                Toast.makeText(
                    this,
                    if (which == 0) {
                        "Уведомления включены"
                    } else {
                        "Уведомления выключены"
                    },
                    Toast.LENGTH_SHORT
                ).show()
            }
            .setNegativeButton("Закрыть", null)
            .show()
    }

    private fun showLogoutDialog() {

        AlertDialog.Builder(this)
            .setTitle("Выход из аккаунта")
            .setMessage("Вы действительно хотите выйти?")
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Выйти") { _, _ ->
                logout()
            }
            .show()
    }

    private fun logout() {

        AuthRepository.logout(this)

        val intent = Intent(
            this,
            AuthorizationActivity::class.java
        ).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TASK
        }

        startActivity(intent)
        finish()
    }
}
