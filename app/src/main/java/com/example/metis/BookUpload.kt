package com.example.metis

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.Switch
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.Response
import org.json.JSONObject
import java.io.IOException
import okhttp3.Callback

class BookUpload : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_book_upload)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
        val switchTb = findViewById<androidx.appcompat.widget.SwitchCompat>(R.id.switch_tb)
        val courseCodeEditText = findViewById<EditText>(R.id.editTextCourseCode)

        switchTb.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                courseCodeEditText.visibility = View.VISIBLE
            } else {
                courseCodeEditText.visibility = View.GONE
            }
        }

        val button = findViewById<Button>(R.id.buttonSubmit)
        val titleEt = findViewById<EditText>(R.id.editTextTitle)
        val authorEt = findViewById<EditText>(R.id.editTextAuthor)

        button.setOnClickListener {
            val title = titleEt.text.toString().trim()
            val author = authorEt.text.toString().trim()
            val isTextBook = switchTb.isChecked
            val courseCode = if (isTextBook) courseCodeEditText.text.toString().trim() else null

            val bookJson = JSONObject()
            bookJson.put("title", title)
            bookJson.put("author", author)
            if (isTextBook && !courseCode.isNullOrEmpty()) {
                bookJson.put("course_code", courseCode)
            }

            val prefs = getSharedPreferences("auth", MODE_PRIVATE)
            val token = prefs.getString("token", null) ?: ""

            val client = OkHttpClient()
            val body = RequestBody.create("application/json; charset=utf-8".toMediaTypeOrNull(), bookJson.toString())
            val request = Request.Builder()
                .url("http://10.0.2.2:5000/books/upload")
                .addHeader("Authorization", "Bearer $token")
                .post(body)
                .build()

            client.newCall(request).enqueue(object: Callback {
                override fun onFailure(call: Call, e: IOException) {
                    // show error toast
                }
                override fun onResponse(call: Call, response: Response) {
                    val body = response.body
                    val resStr = body?.string()

                    runOnUiThread {
                        try {
                            if (!response.isSuccessful || resStr.isNullOrBlank()) {
                                Toast.makeText(
                                    this@BookUpload,
                                    "Upload failed (${response.code})",
                                    Toast.LENGTH_LONG
                                ).show()
                                return@runOnUiThread
                            }

                            val resJson = JSONObject(resStr)
                            val success = resJson.optBoolean("success", false)

                            if (success) {
                                Toast.makeText(this@BookUpload, "Book uploaded!", Toast.LENGTH_LONG).show()
                            } else {
                                Toast.makeText(this@BookUpload, "Upload failed!", Toast.LENGTH_LONG).show()
                            }
                        } catch (e: Exception) {
                            Toast.makeText(this@BookUpload, "Upload failed (bad response)", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            })
        }
    }
}