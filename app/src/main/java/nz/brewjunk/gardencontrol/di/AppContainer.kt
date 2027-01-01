package nz.brewjunk.gardencontrol.di

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.google.firebase.ai.FirebaseAI
import nz.brewjunk.gardencontrol.data.ai.AiConfig
import nz.brewjunk.gardencontrol.data.ai.MapCartoonizerService
import nz.brewjunk.gardencontrol.data.ai.PlantAiService
import nz.brewjunk.gardencontrol.data.ai.ShedAiService
import nz.brewjunk.gardencontrol.data.local.GardenDatabase
import nz.brewjunk.gardencontrol.data.local.LocalImageStore
import nz.brewjunk.gardencontrol.data.map.AerialTileFetcher
import nz.brewjunk.gardencontrol.data.repository.PlantRepository
import nz.brewjunk.gardencontrol.data.repository.PropertyRepository
import nz.brewjunk.gardencontrol.data.repository.ScheduleRepository
import nz.brewjunk.gardencontrol.data.repository.ShedRepository

/**
 * Lightweight manual dependency container instantiated once in [nz.brewjunk.gardencontrol.GardenControlApp].
 */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext

    val firebaseAi: FirebaseAI
        get() = AiConfig.ai

    val database: GardenDatabase by lazy {
        GardenDatabase.getInstance(appContext)
    }

    val imageStore: LocalImageStore by lazy {
        LocalImageStore(appContext)
    }

    val propertyRepository: PropertyRepository by lazy {
        PropertyRepository(
            propertyDao = database.propertyDao(),
            gardenZoneDao = database.gardenZoneDao(),
            plantDao = database.plantDao(),
            imageStore = imageStore,
        )
    }

    val plantRepository: PlantRepository by lazy {
        PlantRepository(
            database = database,
            plantDao = database.plantDao(),
            careTaskDao = database.careTaskDao(),
            careLogDao = database.careLogDao(),
            imageStore = imageStore,
        )
    }

    val shedRepository: ShedRepository by lazy {
        ShedRepository(
            shedItemDao = database.shedItemDao(),
            imageStore = imageStore,
        )
    }

    val shedAiService: ShedAiService by lazy {
        ShedAiService(firebaseAi)
    }

    val plantAiService: PlantAiService by lazy {
        PlantAiService(firebaseAi)
    }

    val mapCartoonizerService: MapCartoonizerService by lazy {
        MapCartoonizerService(firebaseAi)
    }

    val aerialTileFetcher: AerialTileFetcher by lazy {
        AerialTileFetcher(appContext)
    }

    val scheduleRepository: ScheduleRepository by lazy {
        ScheduleRepository(
            database = database,
            careTaskDao = database.careTaskDao(),
            careLogDao = database.careLogDao(),
        )
    }
}

/**
 * Creates a type-checked [ViewModelProvider.Factory] for manual DI without repeating boilerplate.
 */
internal inline fun <reified VM : ViewModel> createViewModelFactory(
    crossinline creator: () -> VM,
): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        require(modelClass.isAssignableFrom(VM::class.java)) {
            "Unknown ViewModel class: ${modelClass.name}"
        }
        return creator() as T
    }
}
