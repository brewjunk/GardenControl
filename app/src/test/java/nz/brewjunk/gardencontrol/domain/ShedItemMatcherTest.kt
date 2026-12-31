package nz.brewjunk.gardencontrol.domain

import nz.brewjunk.gardencontrol.data.local.ShedItemEntity
import nz.brewjunk.gardencontrol.data.model.ShedCategory
import nz.brewjunk.gardencontrol.data.model.StockStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShedItemMatcherTest {

    private val shedInventory = listOf(
        ShedItemEntity(
            id = 1L,
            name = "Nitrophoska Extra",
            brand = "Yates",
            category = ShedCategory.FERTILIZER,
            activeIngredientsOrNpk = "NPK 12-5-14 + Trace",
            stockStatus = StockStatus.IN_STOCK,
        ),
        ShedItemEntity(
            id = 2L,
            name = "Copper Oxychloride",
            brand = "Kiwicare",
            category = ShedCategory.SPRAY_PEST,
            activeIngredientsOrNpk = "500g/kg copper oxychloride",
            stockStatus = StockStatus.LOW,
        ),
        ShedItemEntity(
            id = 3L,
            name = "Pea Straw Mulch",
            category = ShedCategory.SOIL_MULCH,
            stockStatus = StockStatus.EMPTY,
        ),
        ShedItemEntity(
            id = 4L,
            name = "Citrus Fertilizer",
            brand = "Tui",
            category = ShedCategory.FERTILIZER,
            activeIngredientsOrNpk = "NPK 9-4-6",
            stockStatus = StockStatus.IN_STOCK,
        ),
        ShedItemEntity(
            id = 5L,
            name = "Rose Fertilizer",
            brand = "Tui",
            category = ShedCategory.FERTILIZER,
            activeIngredientsOrNpk = "NPK 7-4-8",
            stockStatus = StockStatus.IN_STOCK,
        ),
    )

    @Test
    fun match_exactCaseInsensitiveName_returnsLocalEntity() {
        val matched = ShedItemMatcher.match("  nitrophoska extra  ", shedInventory)

        assertEquals(1L, matched?.id)
    }

    @Test
    fun match_brandPrefixedAndParenthesizedFormats_returnsLocalEntity() {
        val brandFirst = ShedItemMatcher.match("Yates Nitrophoska Extra", shedInventory)
        val brandParens = ShedItemMatcher.match("Copper Oxychloride (Kiwicare)", shedInventory)
        val brandDash = ShedItemMatcher.match("Nitrophoska Extra - Yates", shedInventory)

        assertEquals(1L, brandFirst?.id)
        assertEquals(2L, brandParens?.id)
        assertEquals(1L, brandDash?.id)
    }

    @Test
    fun match_trailingStockStatusTag_stripsSuffixAndMatches() {
        val matchedLow = ShedItemMatcher.match("Copper Oxychloride [LOW]", shedInventory)
        val matchedInStock = ShedItemMatcher.match("Nitrophoska Extra (IN_STOCK)", shedInventory)

        assertEquals(2L, matchedLow?.id)
        assertEquals(1L, matchedInStock?.id)
    }

    @Test
    fun match_emptyStockItem_isExcludedEvenOnExactName() {
        val matched = ShedItemMatcher.match("Pea Straw Mulch", shedInventory)

        assertNull(matched)
    }

    @Test
    fun match_uniqueContainment_returnsSingleMatchingItem() {
        val matched = ShedItemMatcher.match("Nitrophoska", shedInventory)

        assertEquals(1L, matched?.id)
    }

    @Test
    fun match_ambiguousPartialName_returnsNull() {
        val matched = ShedItemMatcher.match("Fertilizer", shedInventory)

        assertNull(matched)
    }

    @Test
    fun match_duplicateNames_prefersInStockOverLow() {
        val duplicates = listOf(
            ShedItemEntity(
                id = 10L,
                name = "Seaweed Tonic",
                stockStatus = StockStatus.LOW,
            ),
            ShedItemEntity(
                id = 11L,
                name = "Seaweed Tonic",
                stockStatus = StockStatus.IN_STOCK,
            ),
        )

        val matched = ShedItemMatcher.match("Seaweed Tonic", duplicates)

        assertEquals(11L, matched?.id)
    }

    @Test
    fun match_blankOrTooShortQuery_returnsNull() {
        assertNull(ShedItemMatcher.match(null, shedInventory))
        assertNull(ShedItemMatcher.match("   ", shedInventory))
        assertNull(ShedItemMatcher.match("NPK", shedInventory))
    }
}
