package com.example.ui.components

import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import java.util.Locale
import java.util.UUID

@Stable
class TtsController(
    private val tts: TextToSpeech?,
) {
    var activeMessageKey by mutableStateOf<String?>(null)
        internal set
    var isReady by mutableStateOf(false)
        internal set

    fun toggleSpeak(key: String, text: String) {
        val engine = tts ?: return
        if (!isReady) return
        if (activeMessageKey == key) {
            stop()
            return
        }
        val cleaned = text
            .replace(Regex("```[\\s\\S]*?```"), " code block omitted. ")
            .replace(Regex("[*_`#>]"), "")
            .trim()
        if (cleaned.isEmpty()) return
        activeMessageKey = key
        engine.speak(cleaned, TextToSpeech.QUEUE_FLUSH, null, key)
    }

    fun stop() {
        tts?.stop()
        activeMessageKey = null
    }
}

@Composable
fun rememberTtsController(): TtsController {
    val context = LocalContext.current
    var controller by remember { mutableStateOf(TtsController(null)) }

    DisposableEffect(context) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.language = Locale.getDefault()
                controller.isReady = true
            }
        }
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                if (controller.activeMessageKey == utteranceId) {
                    controller.activeMessageKey = null
                }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                if (controller.activeMessageKey == utteranceId) {
                    controller.activeMessageKey = null
                }
            }
        })
        controller = TtsController(engine)
        onDispose {
            engine.stop()
            engine.shutdown()
        }
    }
    return controller
}
