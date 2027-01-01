package nz.brewjunk.gardencontrol

import android.app.Application
import com.google.firebase.Firebase
import com.google.firebase.initialize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import nz.brewjunk.gardencontrol.di.AppContainer

class GardenControlApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        Firebase.initialize(this)
        AppCheckInstaller.install()
        container = AppContainer(this)
        appScope.launch {
            container.imageStore.sweepStaleCameraCache()
        }
    }
}
