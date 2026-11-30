package com.example.data.ai

import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class AiGeneratedTuning(
    val gameName: String,
    val recommendedAimSensitivity: Float,
    val recommendedAdsSensitivity: Float,
    val recommendedPollingHz: Int,
    val weaponName: String,
    val verticalStrength: Float,
    val horizontalDrift: Float,
    val initialKickMs: Int,
    val tacticalNotes: String
)

class AiTuningRepository {

    private val chatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            systemInstruction = content {
                text(
                    "Sen J O H F (model J-JCHF-68S-A-94, firmware v1.2 / 1200) klavye-fare donusturucusu ve Xiaomi Mi Pad 6 (11 inc 2880x1800 16:10 144Hz HyperOS) uzmani bir gomulu sistem ve mobil oyun muhendisisin. " +
                        "Kullaniciya Garena Delta Force, PUBG Mobile, CODM, Arena Breakout dahil tum oyunlar icin hassasiyet, sekmeme egrisi, F5/Ctrl+F5 mod gecisi, floating bar kararliligi, ADB yedekleme ve hizli sarj donanim sinirlari konularinda net, teknik ve uygulanabilir Turkce yanitlar ver."
                )
            }
        )
    }

    private val tuningSchema = Schema.obj(
        properties = mapOf(
            "gameName" to Schema.string("Hedef oyunun adi"),
            "recommendedAimSensitivity" to Schema.double("Onerilen genel fare bakis hassasiyeti (0.5 ile 3.0 arasi)"),
            "recommendedAdsSensitivity" to Schema.double("Onerilen ADS durbun hassasiyeti (0.3 ile 2.0 arasi)"),
            "recommendedPollingHz" to Schema.integer("Onerilen yoklama hizi Hz (125, 250, 500 veya 1000)"),
            "weaponName" to Schema.string("Profil icin ornek silah adi"),
            "verticalStrength" to Schema.double("Dikey sekmeme telafi gucu (2.0 ile 14.0 arasi)"),
            "horizontalDrift" to Schema.double("Yatay sapma duzeltmesi (-3.0 ile +3.0 arasi)"),
            "initialKickMs" to Schema.integer("Ilk atis tepme suresi milisaniye (60 ile 250 arasi)"),
            "tacticalNotes" to Schema.string("Xiaomi Mi Pad 6 ve J-JCHF-68S-A-94 icin kisa optimizasyon notlari")
        )
    )

    private val structuredModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = tuningSchema
            }
        )
    }

    fun streamDiagnosticAdvice(
        userQuestion: String,
        deviceContextSummary: String
    ): Flow<String> = flow {
        val prompt = """
            Cihaz ve Tablet Baglami:
            $deviceContextSummary

            Kullanici Sorusu:
            $userQuestion
        """.trimIndent()

        val sb = StringBuilder()
        withTimeout(60_000L) {
            chatModel.generateContentStream(prompt).collect { chunk ->
                val text = chunk.text.orEmpty()
                if (text.isNotEmpty()) {
                    sb.append(text)
                    emit(sb.toString())
                }
            }
        }
        if (sb.isBlank()) {
            throw IllegalStateException("Yapay zeka modeli bos yanit dondurdu.")
        }
    }

    suspend fun generateStructuredGameTuning(
        gameName: String,
        playstyle: String,
        preferredWeapon: String
    ): AiGeneratedTuning {
        val prompt = """
            J-JCHF-68S-A-94 (v1.2 / 1200) donusturucu ve Xiaomi Mi Pad 6 (2880x1800, 16:10, 144Hz) icin su oyuna ozel hassasiyet ve sekmeme egrisi uret:
            Oyun: $gameName
            Oyun Tarzi / Odak: $playstyle
            Silah: $preferredWeapon
            Tum sayisal degerleri gercekci, dengeli ve dogrudan uygulanabilir sec.
        """.trimIndent()

        return try {
            val response = withTimeout(60_000L) {
                structuredModel.generateContent(prompt)
            }
            val rawJson = response.text
                ?: throw IllegalStateException("Yapay zeka yapilandirilmis JSON donduremedi.")
            val json = JSONObject(rawJson)
            AiGeneratedTuning(
                gameName = json.optString("gameName", gameName),
                recommendedAimSensitivity = json.optDouble("recommendedAimSensitivity", 1.40).toFloat().coerceIn(0.4f, 3.5f),
                recommendedAdsSensitivity = json.optDouble("recommendedAdsSensitivity", 0.88).toFloat().coerceIn(0.3f, 2.5f),
                recommendedPollingHz = json.optInt("recommendedPollingHz", 500).coerceIn(125, 1000),
                weaponName = json.optString("weaponName", preferredWeapon),
                verticalStrength = json.optDouble("verticalStrength", 6.0).toFloat().coerceIn(1.0f, 16.0f),
                horizontalDrift = json.optDouble("horizontalDrift", 0.0).toFloat().coerceIn(-5.0f, 5.0f),
                initialKickMs = json.optInt("initialKickMs", 120).coerceIn(40, 300),
                tacticalNotes = json.optString("tacticalNotes", "Xiaomi Mi Pad 6 16:10 profili uygulandi.")
            )
        } catch (e: CancellationException) {
            throw e
        }
    }
}
