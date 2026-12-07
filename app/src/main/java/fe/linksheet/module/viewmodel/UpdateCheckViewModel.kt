package fe.linksheet.module.viewmodel

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fe.linksheet.BuildConfig
import fe.linksheet.module.update.UpdateCheckException
import fe.linksheet.module.update.UpdateChecker
import fe.linksheet.module.update.UpdateErrorKind
import fe.linksheet.module.update.UpdateRelease
import fe.linksheet.module.update.isNewerVersion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

sealed interface UpdateCheckState {
    object Checking : UpdateCheckState
    object UpToDate : UpdateCheckState
    data class UpdateAvailable(val release: UpdateRelease) : UpdateCheckState
    data class Downloading(val release: UpdateRelease) : UpdateCheckState
    data class ReadyToInstall(val release: UpdateRelease, val file: File) : UpdateCheckState
    data class Error(val kind: UpdateErrorKind) : UpdateCheckState
}

class UpdateCheckViewModel(
    context: Application,
) : ViewModel() {
    private val checker = UpdateChecker(File(context.cacheDir, "updates"))

    private val _state = MutableStateFlow<UpdateCheckState>(UpdateCheckState.Checking)
    val state: StateFlow<UpdateCheckState> = _state.asStateFlow()

    val installedVersion: String = BuildConfig.VERSION_NAME

    private var checkJob: Job? = null
    private var downloadJob: Job? = null

    fun check() {
        if (checkJob?.isActive == true || downloadJob?.isActive == true) return

        _state.value = UpdateCheckState.Checking
        checkJob = viewModelScope.launch {
            _state.value = try {
                val release = checker.fetchLatest(installedVersion)
                when (isNewerVersion(installedVersion, release.tagName)) {
                    true -> UpdateCheckState.UpdateAvailable(release)
                    false -> UpdateCheckState.UpToDate
                    null -> UpdateCheckState.Error(UpdateErrorKind.INVALID_VERSION)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: UpdateCheckException) {
                UpdateCheckState.Error(e.kind)
            } catch (e: Exception) {
                UpdateCheckState.Error(UpdateErrorKind.NETWORK)
            }
        }
    }

    fun download() {
        if (downloadJob?.isActive == true) return
        val release = (_state.value as? UpdateCheckState.UpdateAvailable)?.release ?: return

        _state.value = UpdateCheckState.Downloading(release)
        downloadJob = viewModelScope.launch {
            _state.value = try {
                UpdateCheckState.ReadyToInstall(release, checker.download(release, installedVersion))
            } catch (e: CancellationException) {
                throw e
            } catch (e: UpdateCheckException) {
                UpdateCheckState.Error(e.kind)
            } catch (e: Exception) {
                UpdateCheckState.Error(UpdateErrorKind.DOWNLOAD_FAILED)
            }
        }
    }
}
