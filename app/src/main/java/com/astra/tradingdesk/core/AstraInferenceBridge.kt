package com.astra.tradingdesk.core

import android.content.Context
import com.arm.aichat.AiChat
import com.arm.aichat.InferenceEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/**
 * Small Java-friendly bridge around the official llama.cpp Android binding.
 * All suspend work is invoked from the app's background executor.
 */
class AstraInferenceBridge(context: Context) {
    private val engine: InferenceEngine = AiChat.getInferenceEngine(context.applicationContext)

    suspend fun loadModel(path: String) {
        val initial = withTimeout(120_000L) {
            engine.state.first {
                it == InferenceEngine.State.Initialized || it == InferenceEngine.State.ModelReady || it is InferenceEngine.State.Error
            }
        }
        if (initial is InferenceEngine.State.Error) throw initial.exception
        if (initial == InferenceEngine.State.ModelReady) return
        engine.loadModel(path)
        engine.setSystemPrompt(
            "Sen IRIS adlı Türkçe genel amaçlı yapay zekâ ve finansal piyasa yardımcı ajanısın. " +
            "Genel sorularda doğal ve anlaşılır Türkçe yanıt ver. Piyasa analizinde yalnızca verilen piyasa verilerine dayan; veri yoksa uydurma. " +
            "AL/SAT/BEKLE kararını kesin kazanç gibi sunma. " +
            "Teknik analiz puanlarını olasılık veya garanti diye tanımlama. " +
            "Gerçek emir gönderme; yalnızca analiz ve eğitim amaçlı açıklama yap."
        )
    }

    suspend fun ask(prompt: String, maxTokens: Int): String {
        if (engine.state.value != InferenceEngine.State.ModelReady) {
            throw IllegalStateException("Yerel model henüz hazır değil.")
        }
        return engine.sendUserPrompt(prompt, maxTokens).toList().joinToString("")
    }

    fun isReady(): Boolean = engine.state.value == InferenceEngine.State.ModelReady

    fun loadModelBlocking(path: String) {
        runBlocking(Dispatchers.IO) { loadModel(path) }
    }

    fun askBlocking(prompt: String, maxTokens: Int): String =
        runBlocking(Dispatchers.Default) { ask(prompt, maxTokens) }

    fun destroy() {
        engine.destroy()
    }
}
