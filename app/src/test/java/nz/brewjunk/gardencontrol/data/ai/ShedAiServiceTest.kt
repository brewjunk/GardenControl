package nz.brewjunk.gardencontrol.data.ai

import nz.brewjunk.gardencontrol.data.model.ShedCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShedAiServiceTest {

    @Test
    fun parseShedLabelResponse_validFullJson_parsesAllFields() {
        val json = """
            {
              "name": "Nitrophoska Extra",
              "brand": "Yates",
              "category": "FERTILIZER",
              "activeIngredientsOrNpk": "NPK 12-5-14 + Trace",
              "usageNotes": "Apply 35g per square metre around fruit trees in spring."
            }
        """.trimIndent()

        val result = parseShedLabelResponse(json).getOrThrow()

        assertEquals("Nitrophoska Extra", result.name)
        assertEquals("Yates", result.brand)
        assertEquals(ShedCategory.FERTILIZER, result.category)
        assertEquals("NPK 12-5-14 + Trace", result.activeIngredientsOrNpk)
        assertEquals("Apply 35g per square metre around fruit trees in spring.", result.usageNotes)
    }

    @Test
    fun parseShedLabelResponse_missingOptionalFieldsAndLowercaseCategory_normalizesGracefully() {
        val json = """
            {
              "name": "  Copper Oxychloride  ",
              "brand": "   ",
              "category": "spray_pest",
              "activeIngredientsOrNpk": null
            }
        """.trimIndent()

        val result = parseShedLabelResponse(json).getOrThrow()

        assertEquals("Copper Oxychloride", result.name)
        assertNull(result.brand)
        assertEquals(ShedCategory.SPRAY_PEST, result.category)
        assertNull(result.activeIngredientsOrNpk)
        assertEquals("", result.usageNotes)
    }

    @Test
    fun parseShedLabelResponse_unknownCategory_fallsBackToOther() {
        val json = """
            {
              "name": "Garden Twine",
              "category": "ACCESSORY",
              "usageNotes": "Soft jute twine for staking tomatoes."
            }
        """.trimIndent()

        val result = parseShedLabelResponse(json).getOrThrow()

        assertEquals(ShedCategory.OTHER, result.category)
    }

    @Test
    fun parseShedLabelResponse_blankName_returnsFailure() {
        val json = """
            {
              "name": "   ",
              "category": "TOOL"
            }
        """.trimIndent()

        val result = parseShedLabelResponse(json)

        assertTrue(result.isFailure)
    }

    @Test
    fun parseShedLabelResponse_malformedJson_returnsFailure() {
        val result = parseShedLabelResponse("not valid json {")

        assertTrue(result.isFailure)
    }
}
