package fe.linksheet.module.viewmodel

import android.content.ComponentName
import androidx.lifecycle.viewModelScope
import app.linksheet.api.preference.AppPreferenceRepository
import app.linksheet.feature.app.applist.AppListModel
import app.linksheet.feature.app.core.PackageLauncherService
import app.linksheet.feature.app.usecase.AllAppsUseCase
import fe.kotlin.extension.iterable.mapToSet
import fe.linksheet.module.preference.app.AppPreferences
import fe.linksheet.module.resolver.domainrule.DomainRule
import fe.linksheet.module.resolver.domainrule.isDomainRulePatternValid
import fe.linksheet.module.viewmodel.base.BaseViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class DomainRulesSettingsViewModel(
    private val allAppsUseCase: AllAppsUseCase,
    private val launcherService: PackageLauncherService,
    preferenceRepository: AppPreferenceRepository,
) : BaseViewModel(preferenceRepository) {
    private val domainRules = preferenceRepository.asViewModelState(AppPreferences.domainRules.rules)

    private val _appLabels = MutableStateFlow<Map<String, String>>(emptyMap())
    val appLabels = _appLabels.asStateFlow()

    val rules = domainRules.stateFlow
        .map { rules -> rules.map { rule -> rule to _appLabels.value[rule.packageName] } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList<Pair<DomainRule, String?>>()
        )

    val draft = MutableStateFlow<DomainRuleDraft>(DomainRuleDraft.Idle)

    val appListModel by lazy {
        AppListModel(
            queryApps = {
                val apps = allAppsUseCase.queryAllApps()
                val launcherComponents = launcherService.hasLauncher(apps.mapToSet { it.packageName }).first
                val launcherPackages = launcherComponents.mapToSet {
                    ComponentName.unflattenFromString(it)?.packageName ?: it
                }
                apps.filter { it.packageName in launcherPackages }
            },
            scope = viewModelScope
        )
    }

    init {
        viewModelScope.launch(Dispatchers.IO) {
            _appLabels.value = allAppsUseCase.queryAllApps().associate { it.packageName to it.label }
        }
    }

    fun startDraft() {
        appListModel.search(null)
        draft.value = DomainRuleDraft.Editing(pattern = "", packageName = null)
    }

    fun cancelDraft() {
        draft.value = DomainRuleDraft.Idle
    }

    fun updatePattern(pattern: String) {
        val current = draft.value
        if (current is DomainRuleDraft.Editing) {
            draft.value = current.copy(pattern = pattern)
        }
    }

    fun selectApp(packageName: String) {
        val current = draft.value
        if (current is DomainRuleDraft.Editing) {
            draft.value = current.copy(packageName = packageName)
        }
    }

    fun saveDraft(): Boolean {
        val current = draft.value
        if (current !is DomainRuleDraft.Editing) return false
        if (!isDomainRulePatternValid(current.pattern)) return false
        if (current.packageName == null) return false

        val existing = domainRules.value
        val updated = existing.filterNot {
            it.pattern.equals(current.pattern.trim(), ignoreCase = true) && it.packageName == current.packageName
        } + DomainRule(current.pattern.trim(), current.packageName)

        domainRules(updated)
        draft.value = DomainRuleDraft.Idle
        return true
    }

    fun delete(rule: DomainRule) {
        domainRules(domainRules.value - rule)
    }
}

sealed interface DomainRuleDraft {
    data object Idle : DomainRuleDraft
    data class Editing(val pattern: String, val packageName: String?) : DomainRuleDraft
}