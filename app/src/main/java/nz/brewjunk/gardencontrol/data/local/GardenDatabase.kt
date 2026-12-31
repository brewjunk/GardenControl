package nz.brewjunk.gardencontrol.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        PropertyEntity::class,
        GardenZoneEntity::class,
        PlantEntity::class,
        PlantPhotoEntity::class,
        ShedItemEntity::class,
        CareTaskEntity::class,
        CareLogEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(GardenTypeConverters::class)
abstract class GardenDatabase : RoomDatabase() {
    abstract fun propertyDao(): PropertyDao
    abstract fun gardenZoneDao(): GardenZoneDao
    abstract fun plantDao(): PlantDao
    abstract fun shedItemDao(): ShedItemDao
    abstract fun careTaskDao(): CareTaskDao
    abstract fun careLogDao(): CareLogDao

    companion object {
        private const val DB_NAME = "garden_control.db"

        @Volatile
        private var instance: GardenDatabase? = null

        fun getInstance(context: Context): GardenDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    GardenDatabase::class.java,
                    DB_NAME,
                ).build().also { instance = it }
            }
    }
}
