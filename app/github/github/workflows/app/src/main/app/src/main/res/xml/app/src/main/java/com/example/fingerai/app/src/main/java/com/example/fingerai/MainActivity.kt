package com.example.fingerai

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.*

class MainActivity : Activity() {
  override fun onCreate(b: Bundle?) {
    super.onCreate(b)
    val key = EditText(this).apply { hint = "API key" }
    val task = EditText(this).apply { hint = "اطلب أي حاجة" }
    val go = Button(this).apply { text = "ابدأ" }
    val stop = Button(this).apply { text = "وقف" }
    val perm = Button(this).apply { text = "فعّل الخدمة" }
    val box = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL; setPadding(40, 40, 40, 40)
      listOf(key, task, go, stop, perm).forEach { addView(it) }
    }
    setContentView(box)
    perm.setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
    go.setOnClickListener {
      FingerService.instance?.let {
        it.apiKey = key.text.toString()
        it.start(task.text.toString())
        moveTaskToBack(true)
      }
    }
    stop.setOnClickListener { FingerService.instance?.stop() }
  }
}
