package fe.linksheet.module.viewmodel

import android.content.ComponentName
import androidx.lifecycle.viewModelScope
import app.linksheet.api.preference.AppPreferenceRepository
import app.linksheet.feature.app.applist.AppListModel
import app.linksheet.feature.app.core.IAppInfo
import app.linksheet.feature.app.core.PackageLauncherService
import app.linksheet.feature.app.usecase.AllAppsUseCase
import fe.kotlin.extension.iterable.mapToSet
import fe.linksheet.module.preference.app.AppPreferences
import fe.linksheet.module.resolver.domainrule.DomainRule
import fe.linksheet.module.resolver.domainrule.RuleKind
import fe.linksheet.module.resolver.domainrule.isDomainRulePatternValid
import fe.linksheet.module.resolver.domainrule.validateHostRegex
import fe.linksheet.module.viewmodel.base.BaseViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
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

    private val fallbackBrowserState =
        preferenceRepository.asViewModelState(AppPreferences.browserMode.routingFallbackBrowser)

    private val _appLabels = MutableStateFlow<Map<String, String>>(emptyMap())
    val appLabels = _appLabels.asStateFlow()

    val rules = domainRules.stateFlow
        .map { rules -> rules.map { rule -> rule to _appLabels.value[rule.packageName] } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList<Pair<DomainRule, String?>>()
        )

    /** The package of the global fallback browser, null when no fallback is set. */
    val fallbackBrowser = fallbackBrowserState.stateFlow
        .map { packageName -> packageName?.takeIf { it.isNotBlank() } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    /** The label of the fallback browser, null when no fallback is set or its app is unknown. */
    val fallbackBrowserLabel = combine(fallbackBrowser, _appLabels) { packageName, labels ->
        packageName?.let { labels[it] }
    }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    val draft = MutableStateFlow<DomainRuleDraft>(DomainRuleDraft.Idle)

    val appListModel by lazy {
        AppListModel<IAppInfo>(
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

    /** Changes the kind of the rule that is being edited. */
    fun updateKind(kind: RuleKind) {
        val current = draft.value
        if (current is DomainRuleDraft.Editing) {
            draft.value = current.copy(kind = kind)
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

        // The kind of the rule decides how the pattern is read: a host name for a domain rule, a
        // regular expression that is safe to match for a regex rule.
        val pattern = current.pattern
        val valid = when (current.kind) {
            RuleKind.Domain -> isDomainRulePatternValid(pattern)
            RuleKind.Regex -> validateHostRegex(pattern)
        }
        if (!valid) return false
        if (current.packageName == null) return false

        val existing = domainRules.value
        val updated = existing.filterNot {
            it.pattern.equals(current.pattern.trim(), ignoreCase = true) &&
                it.kind == current.kind &&
                it.packageName == current.packageName
        } + DomainRule(current.pattern.trim(), current.packageName, kind = current.kind)

        domainRules(updated)
        draft.value = DomainRuleDraft.Idle
        return true
    }

    fun delete(rule: DomainRule) {
        domainRules(domainRules.value - rule)
    }

    /**
     * Stores the global fallback browser. A null package clears the fallback.
     *
     * The fallback is not part of a rule, so it never opens the add rule dialog: the draft stays idle
     * and coming back from the picker does not resurrect it.
     */
    fun selectFallbackBrowser(packageName: String?) {
        fallbackBrowserState(packageName?.takeIf { it.isNotBlank() } ?: "")
        draft.value = DomainRuleDraft.Idle
    }

    /** Opens the fallback picker. The picker mode comes from the navigation route, not from the draft. */
    fun startFallbackPicker() {
        draft.value = DomainRuleDraft.Idle
    }

    /** What the app picker is used for. The mode travels in the navigation route. */
    enum class PickerMode {
        /** Picking the app of a new rule. */
        Target,

        /** Picking the global fallback browser. */
        FallbackBrowser;

        companion object {
            /**
             * The mode of the navigation argument. An absent or unknown argument means the target
             * picker, so the picker never fails over an argument it does not understand.
             */
            fun fromArgument(value: String?): PickerMode {
                if (value == null) return Target
                return entries.firstOrNull { it.name == value } ?: Target
            }
        }
    }
}

sealed interface DomainRuleDraft {
    data object Idle : DomainRuleDraft

    /**
     * The rule that is being edited.
     *
     * [kind] decides how the pattern is read: a host name for a domain rule, a regular expression
     * for a regex rule.
     */
    data class Editing(
        val pattern: String,
        val packageName: String?,
        val kind: RuleKind = RuleKind.Domain,
    ) : DomainRuleDraft
}