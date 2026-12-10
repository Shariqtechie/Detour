package fe.linksheet.module.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class UpdateInstallReceiver : BroadcastReceiver(), KoinComponent {
    private val manager: UpdateManager by inject()

    override fun onReceive(context: Context, intent: Intent) {
        runCatching {
            val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
            manager.onInstallStatus(status, intent)
        }
    }
}

class UpdateCancelReceiver : BroadcastReceiver(), KoinComponent {
    private val manager: UpdateManager by inject()

    override fun onReceive(context: Context, intent: Intent) {
        runCatching { manager.cancelDownload() }
    }
}

class UpdatePackageReplacedReceiver : BroadcastReceiver(), KoinComponent {
    private val manager: UpdateManager by inject()

    override fun onReceive(context: Context, intent: Intent) {
        runCatching { manager.onPackageReplaced() }
    }
}
