package fe.linksheet.module.update

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import app.linksheet.api.preference.AppPreferenceRepository
import fe.linksheet.module.preference.app.AppPreferences
import java.util.concurrent.TimeUnit

object UpdateWorkScheduler {
    const val WORK_NAME = "detour-update-check"

    fun sync(context: Context, preferenceRepository: AppPreferenceRepository) {
        runCatching { syncUnsafe(context, preferenceRepository) }
    }

    private fun syncUnsafe(context: Context, preferenceRepository: AppPreferenceRepository) {
        val workManager = WorkManager.getInstance(context)

        if (!preferenceRepository.get(AppPreferences.updateAutoCheck)) {
            workManager.cancelUniqueWork(WORK_NAME)
            return
        }

        val intervalHours = if (
            effectiveBeta(
                autoCheckOn = preferenceRepository.get(AppPreferences.updateAutoCheck),
                betaPref = preferenceRepository.get(AppPreferences.updateBetaChannel),
            )
        ) 3L else 24L
        val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(intervalHours, TimeUnit.HOURS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.UNMETERED)
                    .setRequiresBatteryNotLow(true)
                    .build()
            )
            .build()

        workManager.enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }
}
