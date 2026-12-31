package nz.brewjunk.gardencontrol.ui.map

import nz.brewjunk.gardencontrol.data.ai.AiConfig
import nz.brewjunk.gardencontrol.data.ai.mapStopReasonToUserMessage
import nz.brewjunk.gardencontrol.data.local.GardenJsonCodec
import nz.brewjunk.gardencontrol.data.local.PropertyEntity
import nz.brewjunk.gardencontrol.data.model.PropertyType
import nz.brewjunk.gardencontrol.data.model.TaskType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PropertyFormStateTest {
    @Test
    fun defaults_useSouthernHemisphereChristchurchAndHomeType() {
        val form = PropertyFormState()

        assertEquals(PropertyType.HOME, form.propertyType)
        assertEquals(AiConfig.DEFAULT_HEMISPHERE, form.hemisphere)
        assertEquals(AiConfig.DEFAULT_CLIMATE_ZONE, form.climateZone)
        assertTrue(form.tenantHandledTasks.isEmpty())
    }

    @Test
    fun validateName_rejectsBlankAndAcceptsTrimmedValue() {
        assertNotNull(PropertyFormState(name = "   ").validateName())
        assertNull(PropertyFormState(name = "  Home  ").validateName())
    }

    @Test
    fun rentalProperty_serializesAndRestoresTenantHandledTasksDeterministically() {
        val created = PropertyFormState(name = "Cashmere Rental")
            .withPropertyType(PropertyType.RENTAL)
            .toggleTenantTask(TaskType.PRUNE)

        assertEquals(setOf(TaskType.MOW, TaskType.WATER, TaskType.PRUNE), created.effectiveTenantTasks())
        assertEquals("[\"MOW\",\"PRUNE\",\"WATER\"]", created.encodedTenantTasksJson())

        val entity = PropertyEntity(
            id = 42L,
            name = "Cashmere Rental",
            propertyType = PropertyType.RENTAL,
            tenantHandledTasksJson = created.encodedTenantTasksJson(),
            notes = "Lock side gate",
        )

        val restored = PropertyFormState.fromEntity(entity)
        assertEquals(42L, restored.id)
        assertEquals(PropertyType.RENTAL, restored.propertyType)
        assertEquals(setOf(TaskType.MOW, TaskType.WATER, TaskType.PRUNE), restored.tenantHandledTasks)
        assertEquals("Lock side gate", restored.notes)
    }

    @Test
    fun homeProperty_clearsEffectiveTenantTasksWhenSerialized() {
        val form = PropertyFormState(name = "Home")
            .withPropertyType(PropertyType.RENTAL)
            .withPropertyType(PropertyType.HOME)

        assertTrue(form.effectiveTenantTasks().isEmpty())
        assertEquals("[]", form.encodedTenantTasksJson())
    }

    @Test
    fun decodeTaskTypes_ignoresUnknownOrMalformedEntriesGracefully() {
        val decoded = GardenJsonCodec.decodeTaskTypes("[\"MOW\",\"UNKNOWN_JOB\",\"WATER\"]")
        assertEquals(setOf(TaskType.MOW, TaskType.WATER), decoded)
        assertTrue(GardenJsonCodec.decodeTaskTypes("not-json").isEmpty())
    }

    @Test
    fun mapStopReasonToUserMessage_handlesNoImageSafetyAndFallback() {
        assertTrue(mapStopReasonToUserMessage("NO_IMAGE").contains("didn't return an image", ignoreCase = true))
        assertTrue(mapStopReasonToUserMessage("IMAGE_SAFETY").contains("safety", ignoreCase = true))
        assertTrue(mapStopReasonToUserMessage(null).isNotBlank())
    }
}
