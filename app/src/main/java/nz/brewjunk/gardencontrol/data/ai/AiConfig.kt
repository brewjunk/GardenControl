package nz.brewjunk.gardencontrol.data.ai

import com.google.firebase.Firebase
import com.google.firebase.ai.FirebaseAI
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend

object AiConfig {
    const val PLANT_EXPERT_MODEL = "gemini-4-neon"
    const val QUICK_SCAN_MODEL = "gemini-4-hydrogen"
    const val MAP_ARTIST_MODEL = "gemini-nano-banana-3"

    const val MAX_PHOTO_DIMENSION_PX = 1024
    const val PHOTO_JPEG_QUALITY = 85
    const val MAX_MAP_DIMENSION_PX = 1536

    const val DEFAULT_HEMISPHERE = "Southern Hemisphere"
    const val DEFAULT_CLIMATE_ZONE = "Temperate Oceanic — Christchurch, NZ"

    val BUDGET_FIRST_SYSTEM_RULE = """
You are a practical, budget-conscious gardening expert.
Follow this strict priority order for every care recommendation:
1. Prioritize products already listed as IN_STOCK or LOW in the user's shed inventory, naming the exact shed item when recommending a feed, spray, or soil treatment.
2. Suggest low-cost or DIY garden practices second (e.g., pruning, mulching with compost, watering timing, companion care).
3. Only suggest purchasing a new product if nothing in the shed is suitable, and set requiresPurchase = true with a concise explanation of why.
Always align seasonal advice with the provided hemisphere, climate zone, and current calendar month, and tag tenant-handled tasks appropriately.
""".trimIndent()

    val ai: FirebaseAI by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI())
    }
}
