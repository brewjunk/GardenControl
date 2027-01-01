package nz.brewjunk.gardencontrol.data.ai

import nz.brewjunk.gardencontrol.data.local.ShedItemEntity
import nz.brewjunk.gardencontrol.data.model.CanopySize
import nz.brewjunk.gardencontrol.data.model.HandledBy
import nz.brewjunk.gardencontrol.data.model.PlantArchetype
import nz.brewjunk.gardencontrol.data.model.PropertyType
import nz.brewjunk.gardencontrol.data.model.RecurrenceType
import nz.brewjunk.gardencontrol.data.model.ShedCategory
import nz.brewjunk.gardencontrol.data.model.StockStatus
import nz.brewjunk.gardencontrol.data.model.TaskType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlantAiServiceTest {

    private val sampleShedItems = listOf(
        ShedItemEntity(
            id = 101L,
            name = "Nitrophoska Extra",
            brand = "Yates",
            category = ShedCategory.FERTILIZER,
            activeIngredientsOrNpk = "NPK 12-5-14 + Trace",
            usageNotes = "Apply 35g/m2 around fruit trees.",
            stockStatus = StockStatus.IN_STOCK,
        ),
        ShedItemEntity(
            id = 102L,
            name = "Copper Oxychloride",
            brand = "Kiwicare",
            category = ShedCategory.SPRAY_PEST,
            activeIngredientsOrNpk = "500g/kg copper oxychloride",
            usageNotes = "Spray stone fruit before bud burst.",
            stockStatus = StockStatus.LOW,
        ),
        ShedItemEntity(
            id = 103L,
            name = "Pea Straw Mulch",
            category = ShedCategory.SOIL_MULCH,
            activeIngredientsOrNpk = "Organic pea straw",
            stockStatus = StockStatus.EMPTY,
        ),
    )

    @Test
    fun buildPlantAnalysisPrompt_injectsAvailableShedItemsWithNpkAndExcludesEmpty() {
        val prompt = buildPlantAnalysisPrompt(
            PlantAnalysisContext(
                propertyName = "Cashmere Rental",
                propertyType = PropertyType.RENTAL,
                hemisphere = "Southern Hemisphere",
                climateZone = "Temperate Oceanic — Christchurch, NZ",
                currentMonth = 7,
                tenantHandledTasks = setOf(TaskType.MOW, TaskType.WATER),
                availableShedItems = sampleShedItems,
            ),
        )

        assertTrue(prompt.contains("Southern Hemisphere"))
        assertTrue(prompt.contains("Temperate Oceanic — Christchurch, NZ"))
        assertTrue(prompt.contains("July (month 7, Winter)"))
        assertTrue(prompt.contains("MOW, WATER"))
        assertTrue(prompt.contains("\"<user_data>Nitrophoska Extra</user_data>\""))
        assertTrue(prompt.contains("NPK 12-5-14 + Trace"))
        assertTrue(prompt.contains("status=IN_STOCK"))
        assertTrue(prompt.contains("\"<user_data>Copper Oxychloride</user_data>\""))
        assertTrue(prompt.contains("500g/kg copper oxychloride"))
        assertTrue(prompt.contains("status=LOW"))
        assertFalse(prompt.contains("Pea Straw Mulch"))
    }

    @Test
    fun buildPlantAnalysisPrompt_northernHemisphereAndHomeProperty_setsCorrectSeasonAndNoTenantTasks() {
        val prompt = buildPlantAnalysisPrompt(
            PlantAnalysisContext(
                propertyName = "Home",
                propertyType = PropertyType.HOME,
                hemisphere = "Northern Hemisphere",
                climateZone = "USDA Zone 8b",
                currentMonth = 7,
                tenantHandledTasks = setOf(TaskType.MOW),
                availableShedItems = emptyList(),
            ),
        )

        assertTrue(prompt.contains("July (month 7, Summer)"))
        assertTrue(prompt.contains("Tenant-Handled Task Types: NONE"))
        assertTrue(prompt.contains("None currently in stock"))
    }

    @Test
    fun parsePlantAnalysisResponse_validFullJson_mapsDomainAndMatchesShedItemIds() {
        val rawJson = """
            {
              "commonName": "Meyer Lemon",
              "scientificName": "Citrus × meyeri",
              "confidence": 0.93,
              "archetype": "FRUIT_TREE",
              "primaryColorHex": "#388e3c",
              "accentColorHex": "#fdd835",
              "canopySize": "LARGE",
              "sunNeeds": "Full sun, 6+ hours daily",
              "waterNeeds": "Deep water twice weekly in summer",
              "soilNeeds": "Free-draining slightly acidic soil",
              "pruningGuide": "Lightly thin interior branches in late spring.",
              "feedingGuide": "Feed with Nitrophoska Extra in spring and late summer.",
              "healthStatus": "Healthy",
              "aiSummary": "Vigorous citrus tree suited to sheltered Christchurch sun.",
              "tasks": [
                {
                  "title": "Spring Citrus Feed",
                  "taskType": "FEED",
                  "instructions": "Apply 35g of Nitrophoska Extra around the dripline.",
                  "matchedShedItemName": "Yates Nitrophoska Extra",
                  "requiresPurchase": true,
                  "suggestedProductNote": "Should be cleared because shed item matches",
                  "handledBy": "OWNER",
                  "recurrenceType": "SEASONAL_MONTHS",
                  "activeMonths": [11, 9, 2, 9]
                },
                {
                  "title": "Summer Deep Watering",
                  "taskType": "WATER",
                  "instructions": "Water deeply twice a week during dry spells.",
                  "matchedShedItemName": null,
                  "requiresPurchase": false,
                  "handledBy": "OWNER",
                  "recurrenceType": "INTERVAL_DAYS",
                  "intervalDays": 4
                },
                {
                  "title": "Apply Organic Mulch",
                  "taskType": "MULCH",
                  "instructions": "Spread mulch around base keeping clear of trunk.",
                  "matchedShedItemName": "Pea Straw Mulch",
                  "requiresPurchase": true,
                  "suggestedProductNote": "Your pea straw mulch is currently empty.",
                  "handledBy": "OWNER",
                  "recurrenceType": "ONE_OFF"
                }
              ]
            }
        """.trimIndent()

        val parsed = parsePlantAnalysisResponse(
            rawJson = rawJson,
            availableShedItems = sampleShedItems,
            tenantHandledTasks = setOf(TaskType.WATER, TaskType.MOW),
            propertyType = PropertyType.RENTAL,
        ).getOrThrow()

        assertEquals("Meyer Lemon", parsed.commonName)
        assertEquals("Citrus × meyeri", parsed.scientificName)
        assertEquals(0.93f, parsed.confidence, 0.001f)
        assertEquals(PlantArchetype.FRUIT_TREE, parsed.archetype)
        assertEquals("#388E3C", parsed.primaryColorHex)
        assertEquals("#FDD835", parsed.accentColorHex)
        assertEquals(CanopySize.LARGE, parsed.canopySize)
        assertEquals(3, parsed.tasks.size)

        val feedTask = parsed.tasks[0]
        assertEquals(101L, feedTask.matchedShedItemId)
        assertEquals("Nitrophoska Extra", feedTask.matchedShedItemName)
        assertFalse(feedTask.requiresPurchase)
        assertEquals(HandledBy.OWNER, feedTask.handledBy)
        assertEquals(RecurrenceType.SEASONAL_MONTHS, feedTask.recurrenceType)
        assertEquals(listOf(2, 9, 11), feedTask.activeMonths)

        val waterTask = parsed.tasks[1]
        assertNull(waterTask.matchedShedItemId)
        assertEquals(HandledBy.TENANT, waterTask.handledBy)
        assertEquals(RecurrenceType.INTERVAL_DAYS, waterTask.recurrenceType)
        assertEquals(4, waterTask.intervalDays)

        val mulchTask = parsed.tasks[2]
        assertNull(mulchTask.matchedShedItemId)
        assertTrue(mulchTask.requiresPurchase)
        assertEquals("Your pea straw mulch is currently empty.", mulchTask.suggestedProductNote)
    }

    @Test
    fun parsePlantAnalysisResponse_malformedFieldsAndCodeFences_appliesSafeFallbacks() {
        val fencedJson = """
            ```json
            {
              "commonName": "  Mystery Camellia  ",
              "confidence": 1.8,
              "archetype": "UNKNOWN_TYPE",
              "primaryColorHex": "dark-green",
              "accentColorHex": "#FFEC407A",
              "canopySize": "GIANT",
              "healthStatus": "   ",
              "tasks": [
                {
                  "title": "   ",
                  "taskType": "PRUNE"
                },
                {
                  "title": "Winter Fungicide",
                  "taskType": "invalid-type",
                  "matchedShedItemName": "Copper Oxychloride [LOW]",
                  "handledBy": "TENANT",
                  "recurrenceType": "SEASONAL_MONTHS",
                  "activeMonths": [0, 13, -1]
                },
                {
                  "title": "Check Soil",
                  "taskType": "water",
                  "recurrenceType": "INTERVAL_DAYS",
                  "intervalDays": -5
                }
              ]
            }
            ```
        """.trimIndent()

        val parsed = parsePlantAnalysisResponse(
            rawJson = fencedJson,
            availableShedItems = sampleShedItems,
            propertyType = PropertyType.HOME,
        ).getOrThrow()

        assertEquals("Mystery Camellia", parsed.commonName)
        assertEquals(1.0f, parsed.confidence, 0.001f)
        assertEquals(PlantArchetype.SHRUB_BUSH, parsed.archetype)
        assertEquals("#2E7D32", parsed.primaryColorHex)
        assertEquals("#EC407A", parsed.accentColorHex)
        assertEquals(CanopySize.MEDIUM, parsed.canopySize)
        assertEquals("Healthy", parsed.healthStatus)
        assertEquals(2, parsed.tasks.size)

        val firstTask = parsed.tasks[0]
        assertEquals("Winter Fungicide", firstTask.title)
        assertEquals(TaskType.OTHER, firstTask.taskType)
        assertEquals(102L, firstTask.matchedShedItemId)
        assertEquals(HandledBy.OWNER, firstTask.handledBy)
        assertEquals(RecurrenceType.ONE_OFF, firstTask.recurrenceType)
        assertTrue(firstTask.activeMonths.isEmpty())

        val secondTask = parsed.tasks[1]
        assertEquals(TaskType.WATER, secondTask.taskType)
        assertEquals(RecurrenceType.INTERVAL_DAYS, secondTask.recurrenceType)
        assertEquals(14, secondTask.intervalDays)
    }

    @Test
    fun parsePlantAnalysisResponse_blankCommonNameOrInvalidJson_returnsFailure() {
        val blankNameResult = parsePlantAnalysisResponse("""{"commonName": "  "}""")
        val invalidJsonResult = parsePlantAnalysisResponse("not valid json {")

        assertTrue(blankNameResult.isFailure)
        assertTrue(invalidJsonResult.isFailure)
    }

    @Test
    fun buildHealthRecheckPrompt_injectsPlantContextHemisphereAndAvailableShedItems() {
        val prompt = buildHealthRecheckPrompt(
            PlantHealthRecheckContext(
                plantCommonName = "Meyer Lemon",
                scientificName = "Citrus × meyeri",
                previousHealthStatus = "Mild Chlorosis",
                previousSummary = "Slightly pale lower leaves after cool spring.",
                sunNeeds = "Full sun",
                waterNeeds = "Twice weekly",
                soilNeeds = "Free-draining acidic",
                pruningGuide = "Thin interior branches in late spring.",
                feedingGuide = "Feed with Nitrophoska Extra.",
                propertyName = "Home",
                propertyType = PropertyType.HOME,
                hemisphere = "Southern Hemisphere",
                climateZone = "Temperate Oceanic — Christchurch, NZ",
                currentMonth = 1,
                availableShedItems = sampleShedItems,
            ),
        )

        assertTrue(prompt.contains("Meyer Lemon"))
        assertTrue(prompt.contains("Citrus × meyeri"))
        assertTrue(prompt.contains("Mild Chlorosis"))
        assertTrue(prompt.contains("Slightly pale lower leaves"))
        assertTrue(prompt.contains("Southern Hemisphere"))
        assertTrue(prompt.contains("Temperate Oceanic — Christchurch, NZ"))
        assertTrue(prompt.contains("January (month 1, Summer)"))
        assertTrue(prompt.contains("\"<user_data>Nitrophoska Extra</user_data>\""))
        assertTrue(prompt.contains("\"<user_data>Copper Oxychloride</user_data>\""))
        assertFalse(prompt.contains("Pea Straw Mulch"))
    }

    @Test
    fun parseHealthRecheckResponse_matchesShedItemAndClearsRequiresPurchase() {
        val rawJson = """
            ```json
            {
              "healthStatus": "Improving",
              "healthNote": "New flush looks greener. Apply a light side-dressing.",
              "updatedSummary": "Tree is bouncing back strongly in summer sun.",
              "careAdjustments": "Water deeply before feeding.",
              "matchedShedItemName": "Yates Nitrophoska Extra",
              "requiresPurchase": true,
              "suggestedProductNote": "Should be ignored when shed item matches"
            }
            ```
        """.trimIndent()

        val result = parseHealthRecheckResponse(
            rawJson = rawJson,
            availableShedItems = sampleShedItems,
        ).getOrThrow()

        assertEquals("Improving", result.healthStatus)
        assertEquals("New flush looks greener. Apply a light side-dressing.", result.healthNote)
        assertEquals("Tree is bouncing back strongly in summer sun.", result.updatedSummary)
        assertEquals("Water deeply before feeding.", result.careAdjustments)
        assertEquals(101L, result.matchedShedItemId)
        assertEquals("Nitrophoska Extra", result.matchedShedItemName)
        assertFalse(result.requiresPurchase)
    }

    @Test
    fun parseHealthRecheckResponse_missingBothHealthFieldsOrBadJson_returnsFailure() {
        val emptyResult = parseHealthRecheckResponse("""{"healthStatus": "  ", "healthNote": ""}""")
        val badJson = parseHealthRecheckResponse("{broken")

        assertTrue(emptyResult.isFailure)
        assertTrue(badJson.isFailure)
    }
}
