package nz.brewjunk.gardencontrol.data.ai

import android.graphics.Bitmap
import com.google.firebase.ai.FirebaseAI
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import nz.brewjunk.gardencontrol.data.model.CanopySize
import nz.brewjunk.gardencontrol.data.model.HandledBy
import nz.brewjunk.gardencontrol.data.model.PlantArchetype
import nz.brewjunk.gardencontrol.data.model.RecurrenceType
import nz.brewjunk.gardencontrol.data.model.TaskType

class PlantAiService(
    private val firebaseAi: FirebaseAI,
) {
    private val model by lazy {
        val taskSchema = Schema.obj(
            properties = mapOf(
                "title" to Schema.string(description = "Short actionable task title, e.g., Winter Prune or Spring Citrus Feed."),
                "taskType" to Schema.enumeration(
                    values = TaskType.entries.map { it.name },
                    description = "Care task category.",
                ),
                "instructions" to Schema.string(
                    description = "Concise practical instructions (1-2 sentences). Name the matched shed item if applicable.",
                ),
                "matchedShedItemName" to Schema.string(
                    description = "Exact name of the matching IN_STOCK or LOW shed item from the provided inventory, or null if none used.",
                    nullable = true,
                ),
                "requiresPurchase" to Schema.boolean(
                    description = "True only if no suitable shed item or DIY practice covers this task and a purchase is needed.",
                ),
                "suggestedProductNote" to Schema.string(
                    description = "Concise note explaining what to buy and why when requiresPurchase is true, otherwise null.",
                    nullable = true,
                ),
                "handledBy" to Schema.enumeration(
                    values = HandledBy.entries.map { it.name },
                    description = "OWNER or TENANT based on the property's tenant-handled task rules.",
                ),
                "recurrenceType" to Schema.enumeration(
                    values = RecurrenceType.entries.map { it.name },
                    description = "How this care task recurs.",
                ),
                "intervalDays" to Schema.integer(
                    description = "Days between repetitions when recurrenceType is INTERVAL_DAYS, otherwise null.",
                    nullable = true,
                ),
                "activeMonths" to Schema.array(
                    items = Schema.integer(description = "Calendar month number 1..12."),
                    description = "Active calendar months (1..12) when recurrenceType is SEASONAL_MONTHS, otherwise null.",
                    nullable = true,
                ),
            ),
            optionalProperties = listOf(
                "matchedShedItemName",
                "suggestedProductNote",
                "intervalDays",
                "activeMonths",
            ),
        )

        val responseSchema = Schema.obj(
            properties = mapOf(
                "commonName" to Schema.string(description = "Common plant name, e.g., Meyer Lemon or Iceberg Rose."),
                "scientificName" to Schema.string(
                    description = "Botanical/Latin name if identifiable.",
                    nullable = true,
                ),
                "confidence" to Schema.double(
                    description = "Identification confidence from 0.0 to 1.0.",
                ),
                "archetype" to Schema.enumeration(
                    values = PlantArchetype.entries.map { it.name },
                    description = "Best matching cartoon map icon archetype for this plant.",
                ),
                "primaryColorHex" to Schema.string(
                    description = "Primary foliage or bloom hex color (#RRGGBB) for the cartoon map marker.",
                ),
                "accentColorHex" to Schema.string(
                    description = "Secondary fruit/flower/highlight hex color (#RRGGBB) for the cartoon map marker.",
                ),
                "canopySize" to Schema.enumeration(
                    values = CanopySize.entries.map { it.name },
                    description = "Relative map marker canopy size (SMALL, MEDIUM, or LARGE).",
                ),
                "sunNeeds" to Schema.string(description = "Concise sunlight requirement (e.g., Full sun, 6+ hrs/day)."),
                "waterNeeds" to Schema.string(description = "Concise watering guidance for the property's climate."),
                "soilNeeds" to Schema.string(description = "Concise soil and drainage guidance."),
                "pruningGuide" to Schema.string(description = "Hemisphere-accurate pruning timing and method."),
                "feedingGuide" to Schema.string(description = "Budget-first feeding routine referencing owned shed items when suitable."),
                "healthStatus" to Schema.string(description = "Short visible health assessment (e.g., Healthy, Mild Chlorosis, Needs Pruning)."),
                "aiSummary" to Schema.string(description = "2-3 sentence field-journal summary tailored to the photo and climate."),
                "tasks" to Schema.array(
                    items = taskSchema,
                    description = "2 to 5 initial care tasks tailored to the plant, hemisphere, shed inventory, and tenant rules.",
                ),
            ),
            optionalProperties = listOf("scientificName"),
        )

        firebaseAi.generativeModel(
            modelName = AiConfig.PLANT_EXPERT_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                this.responseSchema = responseSchema
                temperature = 0.2f
                maxOutputTokens = MAX_OUTPUT_TOKENS
            },
            systemInstruction = content {
                text("${AiConfig.BUDGET_FIRST_SYSTEM_RULE}\n\n$UNTRUSTED_USER_DATA_RULE")
            },
        )
    }

    private val healthRecheckModel by lazy {
        val responseSchema = Schema.obj(
            properties = mapOf(
                "healthStatus" to Schema.string(
                    description = "Concise 2-4 word health status (e.g., Healthy, Mild Chlorosis, Needs Pruning).",
                ),
                "healthNote" to Schema.string(
                    description = "1-3 sentence visual observation and immediate next step.",
                ),
                "updatedSummary" to Schema.string(
                    description = "Optional refreshed 1-2 sentence field-journal summary for this plant.",
                    nullable = true,
                ),
                "careAdjustments" to Schema.string(
                    description = "Recommended seasonal watering, feeding, or pest treatment adjustments.",
                    nullable = true,
                ),
                "matchedShedItemName" to Schema.string(
                    description = "Exact name of a matching IN_STOCK or LOW shed item if applicable, otherwise null.",
                    nullable = true,
                ),
                "requiresPurchase" to Schema.boolean(
                    description = "True only if no suitable shed item or DIY option covers the issue.",
                ),
                "suggestedProductNote" to Schema.string(
                    description = "Brief note on what to buy and why when requiresPurchase is true, otherwise null.",
                    nullable = true,
                ),
            ),
            optionalProperties = listOf(
                "updatedSummary",
                "careAdjustments",
                "matchedShedItemName",
                "suggestedProductNote",
            ),
        )

        firebaseAi.generativeModel(
            modelName = AiConfig.PLANT_EXPERT_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                this.responseSchema = responseSchema
                temperature = 0.2f
                maxOutputTokens = MAX_OUTPUT_TOKENS
            },
            systemInstruction = content {
                text("${AiConfig.BUDGET_FIRST_SYSTEM_RULE}\n\n$UNTRUSTED_USER_DATA_RULE")
            },
        )
    }

    suspend fun analyzePlant(
        bitmap: Bitmap,
        context: PlantAnalysisContext,
    ): Result<PlantAnalysisResult> = withContext(Dispatchers.IO) {
        try {
            val promptText = buildPlantAnalysisPrompt(context)
            val prompt = content {
                image(bitmap)
                text(promptText)
            }
            val response = withTimeout(AI_TEXT_TIMEOUT_MS) {
                model.generateContent(prompt)
            }
            val text = response.text?.trim().orEmpty()
            if (text.isEmpty()) {
                Result.failure(IllegalStateException("Empty response from plant identification model."))
            } else {
                parsePlantAnalysisResponse(
                    rawJson = text,
                    availableShedItems = context.availableShedItems,
                    tenantHandledTasks = context.tenantHandledTasks,
                    propertyType = context.propertyType,
                )
            }
        } catch (timeout: TimeoutCancellationException) {
            Result.failure(
                IllegalStateException(
                    "Plant analysis timed out. Check your connection and try again, or enter details manually.",
                    timeout,
                ),
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (stopped: ResponseStoppedException) {
            Result.failure(
                IllegalStateException(
                    AiConfig.friendlyAiErrorMessage(
                        error = stopped,
                        fallback = "Plant analysis was interrupted. Try again with a clearer photo.",
                    ),
                    stopped,
                ),
            )
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    AiConfig.friendlyAiErrorMessage(
                        error = e,
                        fallback = "Couldn't analyze the plant photo right now. Check your connection or enter details manually.",
                    ),
                    e,
                ),
            )
        }
    }

    suspend fun recheckPlantHealth(
        bitmap: Bitmap,
        context: PlantHealthRecheckContext,
    ): Result<PlantHealthRecheckResult> = withContext(Dispatchers.IO) {
        try {
            val promptText = buildHealthRecheckPrompt(context)
            val prompt = content {
                image(bitmap)
                text(promptText)
            }
            val response = withTimeout(AI_TEXT_TIMEOUT_MS) {
                healthRecheckModel.generateContent(prompt)
            }
            val text = response.text?.trim().orEmpty()
            if (text.isEmpty()) {
                Result.failure(IllegalStateException("Empty response from plant health model."))
            } else {
                parseHealthRecheckResponse(
                    rawJson = text,
                    availableShedItems = context.availableShedItems,
                )
            }
        } catch (timeout: TimeoutCancellationException) {
            Result.failure(
                IllegalStateException(
                    "Health re-check timed out. Your plant record is safe offline — try again when connected.",
                    timeout,
                ),
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (stopped: ResponseStoppedException) {
            Result.failure(
                IllegalStateException(
                    AiConfig.friendlyAiErrorMessage(
                        error = stopped,
                        fallback = "Health re-check was interrupted. Try again with a clearer photo.",
                    ),
                    stopped,
                ),
            )
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    AiConfig.friendlyAiErrorMessage(
                        error = e,
                        fallback = "Couldn't run the health re-check right now. Your plant record is safe offline.",
                    ),
                    e,
                ),
            )
        }
    }

    companion object {
        private const val MAX_OUTPUT_TOKENS = 2048
        private const val AI_TEXT_TIMEOUT_MS = 45_000L
    }
}
