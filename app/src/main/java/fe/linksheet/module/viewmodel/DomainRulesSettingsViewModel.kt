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
import fe.linksheet.module.resolver.domainrule.RuleTarget
import fe.linksheet.module.resolver.domainrule.isDomainRulePatternValid
import fe.linksheet.module.resolver.domainrule.validateHostRegex
import fe.linksheet.module.viewmodel.base.BaseViewModel
import io.viascom.nanoid.NanoId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicReference

class DomainRulesSettingsViewModel(
    private val allAppsUseCase: AllAppsUseCase,
    private val launcherService: PackageLauncherService,
    private val preferenceRepository: AppPreferenceRepository,
) : BaseViewModel(preferenceRepository) {
    private val domainRules = preferenceRepository.asViewModelState(AppPreferences.domainRules.rules)
    private val ruleTargets = preferenceRepository.asViewModelState(AppPreferences.domainRules.targets)

    // The preference's own state flow can show the value from before a user write: its initial
    // load runs in the background and may read the preference before the write and show it
    // afterwards. A write is therefore remembered until it has landed in the preference, and the
    // screen shows what the user saved until then. After the write has landed the preference is
    // read again, so a change from somewhere else (a backup restore, for example) is followed and
    // the screen never stops watching the preference.
    private val lastRuleWrite = AtomicReference<PreferenceWrite?>(null)
    private val lastTargetWrite = AtomicReference<PreferenceWrite?>(null)
    private val _rules = MutableStateFlow(domainRules.value)
    private val _ruleTargets = MutableStateFlow(ruleTargets.value)

    /**
     * Keeps the shown value of a preference and the write which owns it in one step.
     *
     * Reading the preference takes a moment, and a write which starts while it is read must keep
     * the value it wrote - so the check and the assignment have to be atomic with the write which
     * registers itself.
     */
    private val shownValueLock = Any()

    private val fallbackBrowserState =
        preferenceRepository.asViewModelState(AppPreferences.browserMode.routingFallbackBrowser)

    /** Whether a link no rule applies to opens straight in the fallback browser. */
    val bypassSheetForUnruled =
        preferenceRepository.asViewModelState(AppPreferences.browserMode.bypassSheetForUnruled)

    private val _appLabels = MutableStateFlow<Map<String, String>>(emptyMap())
    val appLabels = _appLabels.asStateFlow()

    /** The rules with the label of the app each one points at. */
    val rules = combine(_rules, _appLabels) { rules, labels ->
        rules.map { rule -> rule to labels[rule.packageName] }
    }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList<Pair<DomainRule, String?>>()
        )

    /** The named targets with the label of the app behind each one. */
    val targets = combine(_ruleTargets, _appLabels) { targets, labels ->
        targets.map { target -> target to labels[target.packageName] }
    }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList<Pair<RuleTarget, String?>>()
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

    // The app picked for a new (or edited) named target lives outside the rule draft: the target dialog
    // is not a rule and survives the trip to the app picker through these two transient fields.
    private val _creatingTargetPackageName = MutableStateFlow<String?>(null)
    val creatingTargetPackageName = _creatingTargetPackageName.asStateFlow()

    private val _awaitingTargetApp = MutableStateFlow(false)
    val awaitingTargetApp = _awaitingTargetApp.asStateFlow()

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
            domainRules.stateFlow.collect {
                val write = lastRuleWrite.get()
                // A write which has not landed in the preference yet owns the shown value: the
                // state flow can still carry the value from before it.
                if (write != null && !write.landed) return@collect
                val value = preferenceRepository.get(AppPreferences.domainRules.rules)
                synchronized(shownValueLock) {
                    // A write which started while the preference was read is newer: it must not
                    // be overwritten with the older value.
                    if (lastRuleWrite.get() === write) _rules.value = value
                }
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            ruleTargets.stateFlow.collect {
                val write = lastTargetWrite.get()
                if (write != null && !write.landed) return@collect
                val value = preferenceRepository.get(AppPreferences.domainRules.targets)
                synchronized(shownValueLock) {
                    if (lastTargetWrite.get() === write) _ruleTargets.value = value
                }
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            _appLabels.value = allAppsUseCase.queryAllApps().associate { it.packageName to it.label }
        }
    }

    fun startDraft() {
        appListModel.search(null)
        draft.value = DomainRuleDraft.Editing(
            pattern = "",
            packageName = null,
            picker = PickerMode.TargetApp,
        )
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

    /** Stores a named target. Reusing an id edits that target, so every rule using it changes at once. */
    fun saveTarget(label: String, packageName: String, existingId: String? = null) {
        val name = label.trim()
        val app = packageName.trim()
        if (name.isEmpty() || app.isEmpty()) return

        val id = existingId ?: NanoId.generate()
        val loaded = ruleTargets.value
        val updated = (_ruleTargets.value + loaded)
            .distinctBy { it.id }
            .filterNot { it.id == id } +
            RuleTarget(id = id, label = name, packageName = app)

        writeTargets(updated)
        // The package of a rule is the hint of the target it uses, so a rule keeps routing to the
        // app of its target when the target is deleted. The hint has to follow the target, or the
        // rule would fall back to the app the target pointed at before it was changed.
        refreshTargetHints(id, app)
        clearCreateTarget()
    }

    /** Deletes only the target row: the rules keep their id and their package hint. */
    fun deleteTarget(targetId: String) {
        val updated = (_ruleTargets.value + ruleTargets.value)
            .distinctBy { it.id }
            .filterNot { it.id == targetId }

        writeTargets(updated)
    }

    /**
     * Writes the rule list to the preference and shows it right away.
     *
     * The preference is written before the state flow is reloaded, so every value the state flow
     * shows is a value the preference really holds. The write is remembered until it has landed,
     * so the asynchronous load of the preference cannot roll it back, while a change from
     * somewhere else is still followed.
     */
    private fun writeRules(updated: List<DomainRule>) {
        val write = PreferenceWrite()
        synchronized(shownValueLock) {
            lastRuleWrite.set(write)
            _rules.value = updated
        }
        viewModelScope.launch(Dispatchers.IO) {
            preferenceRepository.put(AppPreferences.domainRules.rules, updated)
            // The write has landed in the preference: every value from now on comes from somewhere
            // else, so it is followed even when it carries the value from before the write.
            write.landed = true
            val value = preferenceRepository.get(AppPreferences.domainRules.rules)
            synchronized(shownValueLock) {
                // A write which started in the meantime is newer and keeps its own value.
                if (lastRuleWrite.get() === write) _rules.value = value
            }
            domainRules.reload()
        }
    }

    /**
     * Writes the target list to the preference and shows it right away.
     *
     * The preference is written before the state flow is reloaded, so every value the state flow
     * shows is a value the preference really holds. The write is remembered until it has landed,
     * so the asynchronous reload of the preference cannot roll it back, while a change from
     * somewhere else is still followed.
     */
    private fun writeTargets(updated: List<RuleTarget>) {
        val write = PreferenceWrite()
        synchronized(shownValueLock) {
            lastTargetWrite.set(write)
            _ruleTargets.value = updated
        }
        viewModelScope.launch(Dispatchers.IO) {
            preferenceRepository.put(AppPreferences.domainRules.targets, updated)
            // The write has landed in the preference: every value from now on comes from somewhere
            // else, so it is followed even when it carries a value from before the write.
            write.landed = true
            val value = preferenceRepository.get(AppPreferences.domainRules.targets)
            synchronized(shownValueLock) {
                // A write which started in the meantime is newer and keeps its own value.
                if (lastTargetWrite.get() === write) _ruleTargets.value = value
            }
            ruleTargets.reload()
        }
    }

    /** Keeps the package hint of the rules which use the target in sync with the target. */
    private fun refreshTargetHints(targetId: String, packageName: String) {
        val rules = _rules.value
        val refreshed = rules.map { rule ->
            if (rule.targetId == targetId) rule.copy(packageName = packageName) else rule
        }
        if (refreshed != rules) writeRules(refreshed)
    }

    /** The Add/Edit target dialog's Choose app button: the next app pick belongs to the target. */
    fun startCreateTargetAppPicker() {
        _awaitingTargetApp.value = true
    }

    fun clearCreateTarget() {
        _creatingTargetPackageName.value = null
        _awaitingTargetApp.value = false
    }

    /**
     * Writes an app-list pick into the field the mode names.
     *
     * TargetApp and Source both pick an app, so a package name is the right payload. ExistingTarget has
     * a different list source (the named targets) and therefore has its own function.
     */
    fun select(mode: PickerMode, packageName: String?) {
        when (mode) {
            PickerMode.TargetApp -> selectTargetApp(packageName)
            PickerMode.Source -> updateDraft { it.copy(sourcePackage = packageName) }
            PickerMode.ExistingTarget -> Unit
            PickerMode.FallbackBrowser -> selectFallbackBrowser(packageName)
        }
    }

    private fun selectTargetApp(packageName: String?) {
        if (_awaitingTargetApp.value) {
            _creatingTargetPackageName.value = packageName?.takeIf { it.isNotBlank() }
            _awaitingTargetApp.value = false
            return
        }
        updateDraft { it.copy(packageName = packageName, targetId = null) }
    }

    /**
     * Attaches an already defined named target to the rule being edited.
     *
     * The target's current app is captured in the rule as a hint, so a later target deletion still routes
     * to that app instead of losing the rule. A target that has since been deleted (a stale picker) is
     * ignored: it must never change the rule behind the user's back.
     */
    fun selectExistingTarget(targetId: String) {
        val target = _ruleTargets.value.firstOrNull { it.id == targetId } ?: return
        updateDraft { it.copy(targetId = target.id, packageName = target.packageName) }
    }

    private fun updateDraft(transform: (DomainRuleDraft.Editing) -> DomainRuleDraft.Editing) {
        val current = draft.value
        if (current is DomainRuleDraft.Editing) {
            draft.value = transform(current)
        }
    }

    /** Kept for callers that already knew the app; choosing an app always clears a named target. */
    fun selectApp(packageName: String) = select(PickerMode.TargetApp, packageName)

    fun saveDraft(): Boolean {
        val current = draft.value
        if (current !is DomainRuleDraft.Editing) return false

        // The kind of the rule decides how the pattern is read: a host name for a domain rule, a
        // regular expression that is safe to match for a regex rule.
        val pattern = current.pattern.trim()
        val valid = when (current.kind) {
            RuleKind.Domain -> isDomainRulePatternValid(pattern)
            RuleKind.Regex -> validateHostRegex(pattern)
        }
        if (!valid) return false

        // A named target's current app is the package stored in the rule; the hint captured when the
        // target was attached is kept so a deleted target still routes somewhere.
        val target = current.targetId?.let { id -> _ruleTargets.value.firstOrNull { it.id == id } }
        val packageName = target?.packageName ?: current.packageName
        if (packageName == null) return false

        // The target key is part of the identity of a rule: the same host can route to two different
        // targets, and a source scoped rule is different from an unscoped one.
        val targetKey = current.targetId ?: packageName
        val existing = _rules.value
        val updated = existing.filterNot { rule ->
            // A host name does not care about the case, so two rules which only differ in it are
            // the same rule. A regular expression is matched as it is written, so its case is part
            // of it and the second rule is a rule of its own.
            val samePattern = if (current.kind == RuleKind.Domain) {
                rule.pattern.equals(pattern, ignoreCase = true)
            } else {
                rule.pattern == pattern
            }
            samePattern &&
                rule.kind == current.kind &&
                (rule.targetId ?: rule.packageName) == targetKey &&
                rule.sourcePackage == current.sourcePackage
        } + DomainRule(
            pattern = pattern,
            packageName = packageName,
            kind = current.kind,
            sourcePackage = current.sourcePackage,
            targetId = current.targetId,
        )

        writeRules(updated)
        draft.value = DomainRuleDraft.Idle
        return true
    }

    fun delete(rule: DomainRule) {
        writeRules(_rules.value - rule)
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

    /** What the picker is used for. The mode travels in the navigation route. */
    enum class PickerMode {
        /** Picking the app of a rule or the app behind a named target (an app list). */
        TargetApp,

        /** Picking the app a rule is scoped to (an app list). */
        Source,

        /** Picking an already defined named target (the targets list, not an app list). */
        ExistingTarget,

        /** Picking the global fallback browser (a browser list). */
        FallbackBrowser;

        companion object {
            /**
             * The mode of the navigation argument. An absent or unknown argument means the target app
             * picker, so the picker never fails over an argument it does not understand.
             */
            fun fromArgument(value: String?): PickerMode {
                if (value == null) return TargetApp
                return entries.firstOrNull { it.name == value } ?: TargetApp
            }
        }
    }
}

/**
 * A write of a preference: whether the write has landed in the preference.
 *
 * The preference's own state flow can show the value from before the write: its initial load runs
 * in the background and may read the preference before the write and show it afterwards. Such a
 * value must not roll the write back - but only until the write has landed in the preference.
 * After that a change that carries one of them comes from somewhere else and has to be followed.
 *
 * The write is also the marker which tells the shown value and a write apart: a write which
 * starts while the preference is read is newer than the value which was read.
 */
private class PreferenceWrite {
    /** Whether the preference holds the written value. */
    @Volatile var landed: Boolean = false
}

sealed interface DomainRuleDraft {
    data object Idle : DomainRuleDraft

    /**
     * The rule that is being edited.
     *
     * [kind] decides how the pattern is read: a host name for a domain rule, a regular expression
     * for a regex rule. [targetId] references a named target, whose current app is captured in
     * [packageName] when the target is attached. [sourcePackage] null means the rule applies to links
     * from any app.
     */
    data class Editing(
        val pattern: String,
        val packageName: String? = null,
        val kind: RuleKind = RuleKind.Domain,
        val targetId: String? = null,
        val sourcePackage: String? = null,
        val picker: DomainRulesSettingsViewModel.PickerMode = DomainRulesSettingsViewModel.PickerMode.TargetApp,
    ) : DomainRuleDraft
}