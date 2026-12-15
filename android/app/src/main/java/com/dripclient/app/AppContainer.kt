package com.dripclient.app

import android.content.Context
import android.os.Build
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.dripclient.app.data.db.DripDatabase
import com.dripclient.app.data.db.LessonRepository
import com.dripclient.app.data.db.MatchRepository
import com.dripclient.app.data.db.PresetRepository
import com.dripclient.app.data.db.TrainingRepository
import com.dripclient.app.data.guide.GuideRepository
import com.dripclient.app.data.license.LicenseApi
import com.dripclient.app.data.license.LicenseRepository
import com.dripclient.app.data.license.LicenseWorker
import com.dripclient.app.data.license.ReceiptVerifier
import com.dripclient.app.data.license.SecureStore
import com.dripclient.app.data.settings.SettingsRepository
import com.dripclient.app.overlay.OverlaySettingsBridge
import com.dripclient.app.util.Clock
import com.dripclient.app.util.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Manual dependency container (no Hilt/kapt, docs/ARCHITECTURE.md 1).
 * One instance per process, owned by [DripApp]; the Activity and the overlay service share it.
 *
 * Everything that touches the disk (Room, WorkManager, the receipt asset) is created lazily so that a
 * cold start only pays for DataStore + the license snapshot, not the whole app (docs/PERF.md).
 */
class AppContainer(private val context: Context) {

    private val appContext: Context = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val dataStore: DataStore<Preferences> = PreferenceDataStoreFactory.create(
        scope = scope,
        produceFile = { appContext.preferencesDataStoreFile("drip_settings") },
    )

    val clock: Clock = SystemClock
    val settingsRepository = SettingsRepository(dataStore)

    /** Room opens on first query, never during Application.onCreate. */
    val database: DripDatabase by lazy { DripDatabase.build(appContext) }

    val presetRepository by lazy { PresetRepository(database.presetDao(), settingsRepository, clock) }
    val matchRepository by lazy { MatchRepository(database.matchDao(), clock) }
    val trainingRepository by lazy { TrainingRepository(database.trainingSessionDao(), clock) }
    val lessonRepository by lazy { LessonRepository(database.lessonProgressDao()) }
    val guideRepository by lazy { GuideRepository(appContext) }

    private val secureStore by lazy { SecureStore(appContext) }
    val receiptVerifier by lazy { ReceiptVerifier(readReceiptPublicKey()) }
    private val licenseApi by lazy { LicenseApi(BuildConfig.API_BASE_URL) }

    val licenseRepository by lazy {
        LicenseRepository(
            settings = settingsRepository,
            api = licenseApi,
            secureStore = secureStore,
            verifier = receiptVerifier,
            clock = clock,
            appVersionCode = BuildConfig.VERSION_CODE,
            deviceLabel = deviceLabel(),
        )
    }

    val overlaySettings: OverlaySettingsBridge by lazy {
        OverlaySettingsBridge(settingsRepository, licenseRepository.state, licenseRepository.ready)
    }

    /**
     * Called once per process from [DripApp]. The license snapshot is read off the main thread and the
     * periodic worker is scheduled on IO, so the first frame is not blocked by disk or WorkManager init.
     */
    fun onAppStart() {
        scope.launch {
            try {
                licenseRepository.revalidateIfNeeded()
            } catch (error: Exception) {
                Log.w("DripLicense", "initial license refresh failed", error)
                licenseRepository.markReady()
            }
        }
        scope.launch(Dispatchers.IO) {
            try {
                LicenseWorker.schedule(appContext)
            } catch (error: Exception) {
                Log.w("DripLicense", "could not schedule the re-validation worker", error)
            }
        }
    }

    /** Called from MainActivity.onResume: cheap state refresh, no network unless the window passed. */
    fun onReturnedToForeground() {
        scope.launch { licenseRepository.revalidateIfNeeded() }
    }

    private fun readReceiptPublicKey(): String = try {
        appContext.assets.open("receipt_public.pem").bufferedReader().use { it.readText() }
    } catch (error: Exception) {
        Log.e("DripLicense", "receipt_public.pem missing; receipts cannot be verified", error)
        ""
    }

    private fun deviceLabel(): String = "Android ${Build.MODEL}".take(40)
}
