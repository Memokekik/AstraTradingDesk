package com.astra.tradingdesk.core

import android.content.Context
import com.arm.aichat.AiChat
import com.arm.aichat.InferenceEngine
import kotlinx.coroutines.flow.toList

/**
 * Small Java-friendly bridge around the official llama.cpp Android binding.
 * All suspend work is invoked from the app's background executor.
 */
class AstraInferenceBridge(context: Context) {
    private val engine: InferenceEngine = AiChat.getInferenceEngine(context.applicationContext)

    suspend fun loadModel(path: String) {
        engine.loadModel(path)
        engine.setSystemPrompt(
            "Sen ASTRA adlı Türkçe finansal piyasa yardımcı ajanısın. " +
            "Yalnızca verilen piyasa verilerine dayan. Veri yoksa uydurma. " +
            "AL/SAT/BEKLE kararını kesin kazanç gibi sunma. " +
            "Teknik analiz puanlarını olasılık veya garanti diye tanımlama. " +
            "Gerçek emir gönderme; yalnızca analiz ve eğitim amaçlı açıklama yap."
        )
    }

    suspend fun ask(prompt: String, maxTokens: Int): String {
        if (engine.state.value !is InferenceEngine.State.ModelReady) {
            throw IllegalStateException("Yerel model henüz hazır değil.")
        }
        return engine.sendUserPrompt(prompt, maxTokens).toList().joinToString("")
    }

    fun isReady(): Boolean = engine.state.value is InferenceEngine.State.ModelReady

    fun destroy() {
        engine.destroy()
    }
}
