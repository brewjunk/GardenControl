package nz.brewjunk.gardencontrol.domain

import nz.brewjunk.gardencontrol.data.local.ShedItemEntity
import nz.brewjunk.gardencontrol.data.model.StockStatus

/**
 * Pure Kotlin matcher that maps an AI-returned `matchedShedItemName` back to an eligible
 * (`IN_STOCK` or `LOW`) local [ShedItemEntity].
 */
object ShedItemMatcher {
    private val trailingStatusRegex = Regex(
        pattern = """\s*[\(\[]\s*(?:in[_\s-]*stock|low(?:[_\s-]*stock)?|empty)\s*[\)\]]\s*$""",
        option = RegexOption.IGNORE_CASE,
    )
    private val nonAlphanumericRegex = Regex("""[^a-z0-9]+""")

    fun match(
        matchedName: String?,
        shedItems: List<ShedItemEntity>,
    ): ShedItemEntity? {
        val cleanedQuery = cleanRawQuery(matchedName) ?: return null
        val eligible = shedItems
            .filter { it.stockStatus == StockStatus.IN_STOCK || it.stockStatus == StockStatus.LOW }
            .sortedWith(
                compareBy<ShedItemEntity> { if (it.stockStatus == StockStatus.IN_STOCK) 0 else 1 }
                    .thenBy { it.id },
            )
        if (eligible.isEmpty()) return null

        // Tier 1: exact case-insensitive match on item name
        eligible.firstOrNull { it.name.trim().equals(cleanedQuery, ignoreCase = true) }
            ?.let { return it }

        // Tier 2: exact case-insensitive match on common brand + name combinations
        eligible.firstOrNull { item ->
            val brand = item.brand?.trim().orEmpty()
            brand.isNotEmpty() && listOf(
                "$brand ${item.name.trim()}",
                "${item.name.trim()} ($brand)",
                "${item.name.trim()} - $brand",
            ).any { it.equals(cleanedQuery, ignoreCase = true) }
        }?.let { return it }

        val normalizedQuery = normalizeKey(cleanedQuery)
        if (normalizedQuery.isEmpty()) return null

        // Tier 3: normalized alphanumeric match on name or brand+name
        eligible.firstOrNull { item ->
            val normName = normalizeKey(item.name)
            val normBrandName = item.brand?.trim()?.takeIf { it.isNotEmpty() }
                ?.let { normalizeKey("$it ${item.name}") }
            normName == normalizedQuery || normBrandName == normalizedQuery
        }?.let { return it }

        // Tier 4: unambiguous containment match (requires meaningful token length >= 4)
        if (normalizedQuery.length < 4) return null
        val containmentMatches = eligible.filter { item ->
            val normName = normalizeKey(item.name)
            val normBrandName = item.brand?.trim()?.takeIf { it.isNotEmpty() }
                ?.let { normalizeKey("$it ${item.name}") }
                .orEmpty()
            val nameContained = normName.length >= 4 &&
                (normName.contains(normalizedQuery) || normalizedQuery.contains(normName))
            val brandNameContained = normBrandName.length >= 4 &&
                (normBrandName.contains(normalizedQuery) || normalizedQuery.contains(normBrandName))
            nameContained || brandNameContained
        }
        return containmentMatches.singleOrNull()
    }

    internal fun cleanRawQuery(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val stripped = trailingStatusRegex.replace(raw.trim(), "").trim()
        return stripped.takeIf { it.isNotEmpty() }
    }

    internal fun normalizeKey(raw: String): String =
        nonAlphanumericRegex.replace(raw.lowercase(), " ").trim()
}
