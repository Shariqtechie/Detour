package app.linksheet.feature.shizuku.core

import android.content.Context
import android.content.Intent
import app.linksheet.api.eventbus.BroadcastEventBus
import app.linksheet.api.eventbus.IntentEventHandler
import fe.composekit.core.AndroidVersion
import fe.composekit.mozilla.components.support.base.log.logger.Logger
import fe.linksheet.util.IntentFilters
import fe.std.result.tryCatch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch


class AutoDisableHandler(
    private val eventBus: BroadcastEventBus,
    private val allowed: Flow<Boolean>,
    private val autoDisableLinkHandlers: StateFlow<Boolean>,
    private val scope: CoroutineScope,
    private val isAllowed: () -> Boolean,
    private val ownPackageName: String? = null,
    private val setLinkHandlingAllowed: suspend (String, Boolean) -> Unit = { _, _ -> },
) : IntentEventHandler {
    private val logger = Logger("AutoDisableHandler")

    fun init() = scope.launch {
        try {
            allowed.combine(autoDisableLinkHandlers) { allowed, autoDisable -> allowed && autoDisable }
                .distinctUntilChanged()
                .collect { register ->
                    if (register) {
                        eventBus.register(this@AutoDisableHandler)
                    } else {
                        eventBus.unregister(this@AutoDisableHandler)
                    }
                }
        } finally {
            eventBus.unregister(this@AutoDisableHandler)
        }
    }

    override val filter = IntentFilters.packageState

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_PACKAGE_ADDED) return
        val packageName = intent.data?.schemeSpecificPart ?: return
        if (ownPackageName != null && packageName == ownPackageName) return

        if (!isAllowed()) return
        if (!AndroidVersion.isAtLeastApi31S()) return
        logger.debug { "Disabling link handling for $packageName" }
        scope.launch(Dispatchers.IO) {
            tryCatch {
                setLinkHandlingAllowed(packageName, false)
            }
        }
    }
}
