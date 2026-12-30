package com.example.fingerai

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Bitmap
import android.graphics.Path
import android.util.Base64
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.resume

class FingerService : AccessibilityService() {
  companion object { var instance: FingerService? = null }
  private val scope = CoroutineScope(Dispatchers.Default)
  private var job: Job? = null
  var apiKey = ""

  override fun onServiceConnected() { instance = this }
  override fun onAccessibilityEvent(e: AccessibilityEvent?) {}
  override fun onInterrupt() {}

  fun stop() { job?.cancel() }

  fun start(task: String) {
    job?.cancel()
    job = scope.launch {
      val history = JSONArray()
      repeat(30) {
        val shot = screenshot() ?: return@launch
        val action = askClaude(task, shot, history) ?: return@launch
        if (action.getString("type") == "done") return@launch
        history.put(action)
        perform(action)
        delay(1200)
      }
    }
  }

  private suspend fun screenshot(): Bitmap? = suspendCancellableCoroutine { c ->
    takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor,
      object : TakeScreenshotCallback {
        override fun onSuccess(r: ScreenshotResult) {
          val hw = r.hardwareBuffer
          val bmp = Bitmap.wrapHardwareBuffer(hw, r.colorSpace)
            ?.copy(Bitmap.Config.ARGB_8888, false)
          hw.close(); c.resume(bmp)
        }
        override fun onFailure(code: Int) { c.resume(null) }
      })
  }

  private fun askClaude(task: String, bmp: Bitmap, history: JSONArray): JSONObject? {
    val small = Bitmap.createScaledBitmap(bmp, bmp.width / 2, bmp.height / 2, true)
    val out = ByteArrayOutputStream()
    small.compress(Bitmap.CompressFormat.JPEG, 70, out)
    val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    val system = "You control an Android phone like a human finger. " +
      "The screenshot is " + small.width + "x" + small.height + " pixels. " +
      "Reply with ONE JSON object only. Types: " +
      "tap {x,y}; swipe {x1,y1,x2,y2,ms}; draw {points:[[x,y],...],ms}; " +
      "back; home; done. Coordinates are in screenshot pixels."
    val body = JSONObject()
      .put("model", "claude-sonnet-4-5")
      .put("max_tokens", 500)
      .put("system", system)
      .put("messages", JSONArray().put(JSONObject()
        .put("role", "user")
        .put("content", JSONArray()
          .put(JSONObject().put("type", "image").put("source", JSONObject()
            .put("type", "base64").put("media_type", "image/jpeg").put("data", b64)))
          .put(JSONObject().put("type", "text")
            .put("text", "Task: " + task + "\nActions so far: " +
