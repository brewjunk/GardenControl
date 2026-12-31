package nz.brewjunk.gardencontrol.data.repository

import kotlinx.coroutines.flow.Flow
import nz.brewjunk.gardencontrol.data.local.LocalImageStore
import nz.brewjunk.gardencontrol.data.local.ShedItemDao
import nz.brewjunk.gardencontrol.data.local.ShedItemEntity
import nz.brewjunk.gardencontrol.data.model.ShedCategory
import nz.brewjunk.gardencontrol.data.model.StockStatus

class ShedRepository(
    private val shedItemDao: ShedItemDao,
    private val imageStore: LocalImageStore,
) {
    fun observeItems(category: ShedCategory? = null): Flow<List<ShedItemEntity>> =
        shedItemDao.observeItems(category)

    suspend fun getAvailableItems(): List<ShedItemEntity> =
        shedItemDao.getByStockStatuses(listOf(StockStatus.IN_STOCK, StockStatus.LOW))

    suspend fun getItem(id: Long): ShedItemEntity? = shedItemDao.getById(id)

    suspend fun saveItem(item: ShedItemEntity): Long {
        val now = System.currentTimeMillis()
        val oldPhoto = if (item.id != 0L) shedItemDao.getById(item.id)?.photoPath else null
        val savedId = shedItemDao.insert(item.copy(updatedAt = now))
        if (oldPhoto != null && oldPhoto != item.photoPath) {
            imageStore.deleteFile(oldPhoto)
        }
        return savedId
    }

    suspend fun setStockStatus(id: Long, status: StockStatus) {
        shedItemDao.updateStockStatus(
            id = id,
            status = status,
            updatedAt = System.currentTimeMillis(),
        )
    }

    suspend fun deleteItem(id: Long) {
        val existing = shedItemDao.getById(id) ?: return
        shedItemDao.deleteById(id)
        imageStore.deleteFile(existing.photoPath)
    }
}
