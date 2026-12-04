
package com.example.libra

import android.os.Bundle
import android.util.Log
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.libra.data.remote.PocketBaseClient

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        ViewCompat.setOnApplyWindowInsetsListener(
            findViewById(R.id.main)
        ) { view, insets ->

            val systemBars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars()
            )

            view.setPadding(
                systemBars.left,
                systemBars.top,
                systemBars.right,
                systemBars.bottom
            )

            insets
        }

        // Проверяем подключение к PocketBase
        PocketBaseClient.checkConnection { result ->

            result.onSuccess { response ->
                Log.i(
                    "LIBRA_API",
                    "Подключение успешно! Ответ сервера: $response"
                )
            }

            result.onFailure { error ->
                Log.e(
                    "LIBRA_API",
                    "Ошибка подключения: ${error.message}",
                    error
                )
            }
        }
    }
}
