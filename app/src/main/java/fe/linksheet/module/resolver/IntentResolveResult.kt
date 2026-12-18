package fe.linksheet.module.resolver

import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Stable
import app.linksheet.feature.app.core.ActivityAppInfo
import app.linksheet.feature.downloader.core.DownloadCheckResult
import app.linksheet.feature.engine.core.step.EngineStepId
import app.linksheet.feature.libredirect.LibRedirectResult
import fe.linksheet.util.intent.parser.UriException
import fe.std.uri.StdUrl
import me.saket.unfurl.UnfurlResult

sealed interface IntentResolveResult {
    data object Pending : IntentResolveResult

    data class WebSearch(
        val query: String, val newIntent: Intent, val resolvedList: List<ActivityAppInfo>,
    ) : IntentResolveResult

    class IntentResult(val intent: Intent) : IntentResolveResult
    class OtherProfile(val url: StdUrl) : IntentResolveResult

    @Stable
    class Default(
        val intent: Intent,
        val uri: Uri?,
        val referrer: Uri?,
        val unfurlResult: UnfurlResult?,
        val referringPackageName: String?,
        val resolved: List<ActivityAppInfo>,
        val filteredItem: ActivityAppInfo?,
        // TODO: Make it more obvious that this refers to "always" / "auto-launch"
        val isRegularPreferredApp: Boolean,
        val hasSingleMatchingOption: Boolean = false,
        val resolveModuleStatus: ResolveModuleStatus,
        val libRedirectResult: LibRedirectResult? = null,
        val downloadable: DownloadCheckResult? = DownloadCheckResult.NonDownloadable,
        val customTab: Boolean = false,
        // True while the download check is still running, so the sheet can show
        // that the download button is on its way instead of hiding it.
        val isDownloadCheckRunning: Boolean = false,
        val changedUrlFeatures: Set<EngineStepId> = emptySet(),
    ) : IntentResolveResult {
        val app = filteredItem ?: resolved.firstOrNull()

        val hasAutoLaunchApp = (isRegularPreferredApp || hasSingleMatchingOption)
                && (referringPackageName == null || app?.packageName != referringPackageName)

        /**
         * A copy of this result with the answers of the download check and the preview.
         *
         * The metadata update only carries the answers which took time: everything else stays as it
         * is. The app the sheet opens - the app of an "always" choice or the fallback browser of the
         * bypass - is carried over on purpose, so a late answer can never turn the sheet back into
         * the ordinary app list or cancel the auto launch.
         */
        fun withMetadata(
            downloadable: DownloadCheckResult?,
            unfurlResult: UnfurlResult?,
            isDownloadCheckRunning: Boolean,
        ): Default = Default(
            intent = intent,
            uri = uri,
            referrer = referrer,
            unfurlResult = unfurlResult,
            referringPackageName = referringPackageName,
            resolved = resolved,
            filteredItem = filteredItem,
            isRegularPreferredApp = isRegularPreferredApp,
            hasSingleMatchingOption = hasSingleMatchingOption,
            resolveModuleStatus = resolveModuleStatus,
            libRedirectResult = libRedirectResult,
            downloadable = downloadable,
            customTab = customTab,
            isDownloadCheckRunning = isDownloadCheckRunning,
            changedUrlFeatures = changedUrlFeatures,
        )
    }

    data class IntentParseFailed(val exception: UriException) : IntentResolveResult
    data object UrlModificationFailed : IntentResolveResult
    data object ResolveUrlFailed : IntentResolveResult
    data object NoScenarioFound : IntentResolveResult
}
