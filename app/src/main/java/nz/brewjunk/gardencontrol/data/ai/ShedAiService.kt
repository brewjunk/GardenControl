package nz.brewjunk.gardencontrol.data.ai

import android.graphics.Bitmap
import com.google.firebase.ai.FirebaseAI
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import nz.brewjunk.gardencontrol.data.model.ShedCategory

data class ShedLabelScanResult(
    val name: String,
    val brand: String? = null,
    val category: ShedCategory = ShedCategory.OTHER,
    val activeIngredientsOrNpk: String? = null,
    val usageNotes: String = "",
)

@Serializable
private data class RawShedLabelPayload(
    val name: String? = null,
    val brand: String? = null,
    val category: String? = null,
    val activeIngredientsOrNpk: String? = null,
    val usageNotes: String? = null,
)

private val shedLabelJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
}

internal fun parseShedLabelResponse(rawJson: String): Result<ShedLabelScanResult> = runCatching {
    val payload = shedLabelJson.decodeFromString<RawShedLabelPayload>(rawJson.trim())
    val name = payload.name?.trim().orEmpty()
    require(name.isNotEmpty()) { "AI response did not include a product name." }

    val brand = payload.brand?.trim()?.takeIf { it.isNotEmpty() }
    val active = payload.activeIngredientsOrNpk?.trim()?.takeIf { it.isNotEmpty() }
    val usageNotes = payload.usageNotes?.trim().orEmpty()
    val category = payload.category
        ?.trim()
        ?.uppercase()
        ?.let { raw -> ShedCategory.entries.firstOrNull { it.name == raw } }
        ?: ShedCategory.OTHER

    ShedLabelScanResult(
        name = name,
        brand = brand,
        category = category,
        activeIngredientsOrNpk = active,
        usageNotes = usageNotes,
    )
}

class ShedAiService(
    private val firebaseAi: FirebaseAI,
) {
    private val model by lazy {
        val responseSchema = Schema.obj(
            properties = mapOf(
                "name" to Schema.string(description = "Product name shown on the label."),
                "brand" to Schema.string(
                    description = "Brand or manufacturer name if visible, otherwise null.",
                    nullable = true,
                ),
                "category" to Schema.enumeration(
                    values = ShedCategory.entries.map { it.name },
                    description = "Best matching shed inventory category.",
                ),
                "activeIngredientsOrNpk" to Schema.string(
                    description = "NPK ratio, active chemical ingredients, or key specs if visible, otherwise null.",
                    nullable = true,
                ),
                "usageNotes" to Schema.string(
                    description = "Concise practical usage instructions or application rate summary from the label.",
                ),
            ),
            optionalProperties = listOf("brand", "activeIngredientsOrNpk"),
        )

        firebaseAi.generativeModel(
            modelName = AiConfig.QUICK_SCAN_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                this.responseSchema = responseSchema
                temperature = 0.1f
            },
            systemInstruction = content {
                text(
                    "You extract structured gardening shed inventory details from photos of product labels, bags, bottles, or tools. " +
                        "Only report facts visible on the label or clearly identifiable from the item. Keep usageNotes concise (1-2 sentences)."
                )
            },
        )
    }

    suspend fun scanLabel(bitmap: Bitmap): Result<ShedLabelScanResult> = withContext(Dispatchers.IO) {
        try {
            val prompt = content {
                image(bitmap)
                text(
                    "Identify this gardening product or tool and return name, brand, category, " +
                        "activeIngredientsOrNpk, and usageNotes matching the JSON schema."
                )
            }
            val response = model.generateContent(prompt)
            val text = response.text?.trim().orEmpty()
            if (text.isEmpty()) {
                Result.failure(IllegalStateException("Empty response from label scanner."))
            } else {
                parseShedLabelResponse(text)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (stopped: ResponseStoppedException) {
            Result.failure(
                IllegalStateException(
                    AiConfig.friendlyAiErrorMessage(
                        error = stopped,
                        fallback = "Label scan was interrupted. Try again with a clearer photo.",
                    ),
                    stopped,
                ),
            )
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    AiConfig.friendlyAiErrorMessage(
                        error = e,
                        fallback = "Couldn't scan the label right now. Check your connection or add the item manually.",
                    ),
                    e,
                ),
            )
        }
    }
}
