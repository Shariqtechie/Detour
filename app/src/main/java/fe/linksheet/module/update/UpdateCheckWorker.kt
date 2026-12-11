package fe.linksheet.module.update

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class UpdateCheckWorker(
    context: Context,
    parameters: WorkerParameters,
) : CoroutineWorker(context, parameters), KoinComponent {
    private val manager: UpdateManager by inject()

    override suspend fun doWork(): Result {
        return try {
            manager.performBackgroundCheck()
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}
