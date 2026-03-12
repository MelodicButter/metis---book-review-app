package com.example.metis

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import org.json.JSONObject
import java.io.IOException
import androidx.core.content.edit

val client = OkHttpClient()

fun login(email: String, password: String, callback: (Boolean, String?, JSONObject?) -> Unit) {
    val json = JSONObject()
    json.put("email", email)
    json.put("password", password)

    val requestBody = RequestBody.create(
        "application/json; charset=utf-8".toMediaTypeOrNull(),
        json.toString()
    )

    val request = Request.Builder()
        .url("http://10.0.2.2:5000/auth/login") // Use your server URL; 10.0.2.2 for localhost from emulator
        .post(requestBody)
        .build()

    client.newCall(request).enqueue(object: Callback {
        override fun onFailure(call: Call, e: IOException) {
            // Network/server error
            callback(false, "Network error: ${e.message}", null)
        }

        override fun onResponse(call: Call, response: Response) {
            val bodyString = response.body?.string()
            if (!response.isSuccessful || bodyString == null) {
                callback(false, "Login failed", null)
                return
            }

            val jsonResponse = JSONObject(bodyString)
            if (jsonResponse.has("error")) {
                callback(false, jsonResponse.getString("error"), null)
            } else {
                // Success: get token and user info
                val token = jsonResponse.optString("token")
                val user = jsonResponse.optJSONObject("user")
                callback(true, token, user)
            }
        }
    })
}

class LoginActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        val sharedPrefs = getSharedPreferences("auth", MODE_PRIVATE)
        val token = sharedPrefs.getString("token", null)
        if (token != null) {
            // Token exists: user already logged in, skip to MainActivity
            val intent = Intent(this, MainActivity::class.java)
            startActivity(intent)
            finish()
            return // Important: stop further execution
        }


        setContentView(R.layout.activity_login)

        val loginButton = findViewById<Button>(R.id.loginButton)
        val emailEditText = findViewById<EditText>(R.id.emailEditText)
        val passwordEditText = findViewById<EditText>(R.id.passwordEditText)

        loginButton.setOnClickListener {
            val email = emailEditText.text.toString()
            val password = passwordEditText.text.toString()

            // Call your login() function
            login(email, password) { success, tokenOrError, userInfo ->
                runOnUiThread {
                    if (success) {
                        val sharedPrefs = getSharedPreferences("auth", MODE_PRIVATE)
                        sharedPrefs.edit {
                            putString("token", tokenOrError) // Save JWT token
                                .putString("username", userInfo?.getString("username"))
                                .putString("email", userInfo?.getString("email"))
                                .putInt("user_id", userInfo?.getInt("id") ?: -1)
                        }

                        val intent = Intent(this, MainActivity::class.java)
                        startActivity(intent)
                        finish()
                    } else {
                        // Show error to user using a Toast or dialog
                        Toast.makeText(this, "Login failed: $tokenOrError", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }
}


/*@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) {
    Text(
        text = "Hello $name!",
        modifier = modifier
    )
}

@Preview(showBackground = true)
@Composable
fun GreetingPreview() {
    MetisTheme {
        Greeting("Android")
    }
}*/