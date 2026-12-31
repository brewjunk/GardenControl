package nz.brewjunk.gardencontrol.ui.shed

import nz.brewjunk.gardencontrol.data.local.ShedItemEntity
import nz.brewjunk.gardencontrol.data.model.ShedCategory
import nz.brewjunk.gardencontrol.data.model.StockStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShedUiStateTest {

    @Test
    fun nextStockStatus_cyclesInStockToLowToEmptyToInStock() {
        assertEquals(StockStatus.LOW, StockStatus.IN_STOCK.next())
        assertEquals(StockStatus.EMPTY, StockStatus.LOW.next())
        assertEquals(StockStatus.IN_STOCK, StockStatus.EMPTY.next())
    }

    @Test
    fun groupShedItems_ordersByEnumDeclarationAndFiltersBySelectedCategory() {
        val items = listOf(
            ShedItemEntity(id = 1, name = "Secateurs", category = ShedCategory.TOOL),
            ShedItemEntity(id = 2, name = "Blood & Bone", category = ShedCategory.FERTILIZER),
            ShedItemEntity(id = 3, name = "Copper Spray", category = ShedCategory.SPRAY_PEST),
            ShedItemEntity(id = 4, name = "Seaweed Tonic", category = ShedCategory.FERTILIZER),
        )

        val allGrouped = groupShedItems(items, selectedCategory = null)
        assertEquals(
            listOf(ShedCategory.FERTILIZER, ShedCategory.SPRAY_PEST, ShedCategory.TOOL),
            allGrouped.keys.toList(),
        )
        assertEquals(listOf("Blood & Bone", "Seaweed Tonic"), allGrouped[ShedCategory.FERTILIZER]?.map { it.name })

        val filtered = groupShedItems(items, selectedCategory = ShedCategory.TOOL)
        assertEquals(listOf(ShedCategory.TOOL), filtered.keys.toList())
        assertEquals(listOf("Secateurs"), filtered[ShedCategory.TOOL]?.map { it.name })
    }

    @Test
    fun validateShedEditor_blankName_returnsError() {
        val editor = ShedItemEditorState(name = "   ")

        val validationError = editor.validateName()

        assertEquals("Enter a product or tool name.", validationError)
    }

    @Test
    fun toEntity_trimsAndNullsOptionalBlankFields() {
        val editor = ShedItemEditorState(
            id = 42L,
            name = "  Blood & Bone  ",
            brand = "   ",
            category = ShedCategory.FERTILIZER,
            activeIngredientsOrNpk = "  NPK 7-7-0  ",
            usageNotes = "  Work gently into topsoil.  ",
            stockStatus = StockStatus.LOW,
            photoPath = "/files/shed/photo.jpg",
        )

        assertNull(editor.validateName())
        val entity = editor.toEntity()
        assertEquals(42L, entity.id)
        assertEquals("Blood & Bone", entity.name)
        assertNull(entity.brand)
        assertEquals(ShedCategory.FERTILIZER, entity.category)
        assertEquals("NPK 7-7-0", entity.activeIngredientsOrNpk)
        assertEquals("Work gently into topsoil.", entity.usageNotes)
        assertEquals(StockStatus.LOW, entity.stockStatus)
        assertEquals("/files/shed/photo.jpg", entity.photoPath)
    }
}
