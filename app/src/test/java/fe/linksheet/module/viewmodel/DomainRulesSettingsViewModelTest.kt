package fe.linksheet.module.viewmodel

import android.content.ContextWrapper
import android.os.Build
import android.os.Looper
import androidx.test.ext.junit.runners.AndroidJUnit4
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotEqualTo
import assertk.assertions.isNull
import assertk.assertions.isTrue
import fe.composekit.preference.util.reload
import fe.linksheet.module.preference.app.AppPreferences
import fe.linksheet.module.preference.app.DefaultAppPreferenceRepository
import fe.linksheet.module.resolver.domainrule.DomainRule
import fe.linksheet.module.resolver.domainrule.RuleKind
import fe.linksheet.module.resolver.domainrule.RuleQuery
import fe.linksheet.module.resolver.domainrule.RuleTarget
import fe.linksheet.module.resolver.domainrule.evaluate
import fe.linksheet.navigation.domainRuleAppPickerRoute
import fe.linksheet.navigation.domainRuleEditorRoute
import fe.linksheet.navigation.domainRulesSettingsRoute
import fe.linksheet.testlib.core.BaseUnitTest
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(AndroidJUnit4::class)
@Config(sdk = [Build.VERSION_CODES.BAKLAVA])
class DomainRulesSettingsViewModelTest : BaseUnitTest {

    private lateinit var repository: DefaultAppPreferenceRepository

    private fun viewModel(): DomainRulesSettingsViewModel {
        // Preference writes outlive the test that launched them. Give each view model its own file so
        // a late write from another test cannot populate this one's initial state.
        val preferenceFile = "domain-rules-${UUID.randomUUID()}"
        val context = object : ContextWrapper(applicationContext) {
            override fun getSharedPreferences(name: String, mode: Int) =
                super.getSharedPreferences("$preferenceFile-$name", mode)
        }
        repository = DefaultAppPreferenceRepository(context)
        return DomainRulesSettingsViewModel(
            allAppsUseCase = mockk(relaxed = true),
            launcherService = mockk(relaxed = true),
            preferenceRepository = repository,
        )
    }

    /** The targets the screen shows while the test runs. */
    private fun shownTargets(viewModel: DomainRulesSettingsViewModel): List<RuleTarget> {
        val targets = CopyOnWriteArrayList<RuleTarget>()
        CoroutineScope(Dispatchers.Unconfined).launch {
            viewModel.targets.collect { pairs ->
                targets.clear()
                targets.addAll(pairs.map { it.first })
            }
        }
        return targets
    }

    /** The rules the screen shows while the test runs. */
    private fun shownRules(viewModel: DomainRulesSettingsViewModel): List<DomainRule> {
        val rules = CopyOnWriteArrayList<DomainRule>()
        CoroutineScope(Dispatchers.Unconfined).launch {
            viewModel.rules.collect { pairs ->
                rules.clear()
                rules.addAll(pairs.map { it.first })
            }
        }
        return rules
    }

    /** Waits until the condition holds, running the work of the main looper while it waits. */
    private fun awaitUntil(timeoutMillis: Long = 5_000, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMillis
        while (System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            if (condition()) return
            Thread.sleep(20)
        }
        throw AssertionError("The condition was not met within $timeoutMillis ms")
    }

    @Test
    fun `selecting a fallback browser closes the add rule dialog`() {
        val viewModel = viewModel()

        viewModel.startDraft()
        assertThat(viewModel.draft.value).isNotEqualTo(DomainRuleDraft.Idle)

        viewModel.selectFallbackBrowser("com.browser")

        assertThat(viewModel.draft.value).isEqualTo(DomainRuleDraft.Idle)
    }

    @Test
    fun `starting the fallback picker never opens the add rule dialog`() {
        val viewModel = viewModel()

        viewModel.startFallbackPicker()

        assertThat(viewModel.draft.value).isEqualTo(DomainRuleDraft.Idle)
    }

    @Test
    fun `the picker mode comes from the navigation argument`() {
        assertThat(DomainRulesSettingsViewModel.PickerMode.fromArgument("FallbackBrowser"))
            .isEqualTo(DomainRulesSettingsViewModel.PickerMode.FallbackBrowser)
        assertThat(DomainRulesSettingsViewModel.PickerMode.fromArgument("TargetApp"))
            .isEqualTo(DomainRulesSettingsViewModel.PickerMode.TargetApp)
        assertThat(DomainRulesSettingsViewModel.PickerMode.fromArgument("Target"))
            .isEqualTo(DomainRulesSettingsViewModel.PickerMode.TargetApp)
        assertThat(
            DomainRulesSettingsViewModel.PickerMode.fromArgument("ExistingTarget")
        ).isEqualTo(DomainRulesSettingsViewModel.PickerMode.ExistingTarget)
        assertThat(DomainRulesSettingsViewModel.PickerMode.fromArgument("Source"))
            .isEqualTo(DomainRulesSettingsViewModel.PickerMode.Source)
        assertThat(DomainRulesSettingsViewModel.PickerMode.fromArgument(null))
            .isEqualTo(DomainRulesSettingsViewModel.PickerMode.TargetApp)
        assertThat(DomainRulesSettingsViewModel.PickerMode.fromArgument("nonsense"))
            .isEqualTo(DomainRulesSettingsViewModel.PickerMode.TargetApp)
    }

    @Test
    fun `attaching a named target stores its id and its app as the rule hint`() {
        val viewModel = viewModel()

        viewModel.saveTarget("Work browser", "com.work", existingId = "target-1")
        viewModel.startDraft()
        viewModel.selectExistingTarget("target-1")

        val editing = viewModel.draft.value as DomainRuleDraft.Editing
        assertThat(editing.targetId).isEqualTo("target-1")
        assertThat(editing.packageName).isEqualTo("com.work")
    }

    @Test
    fun `attaching a target that is not in the list changes nothing`() {
        val viewModel = viewModel()

        viewModel.startDraft()
        val before = viewModel.draft.value
        viewModel.selectExistingTarget("gone")

        assertThat(viewModel.draft.value).isEqualTo(before)
    }

    @Test
    fun `deleting a target stops it from being attached`() {
        val viewModel = viewModel()

        viewModel.saveTarget("Work browser", "com.work", existingId = "target-1")
        viewModel.deleteTarget("target-1")
        viewModel.startDraft()
        viewModel.selectExistingTarget("target-1")

        val editing = viewModel.draft.value as DomainRuleDraft.Editing
        assertThat(editing.targetId).isNull()
        assertThat(editing.packageName).isNull()
    }

    @Test
    fun `the rule draft accepts a named target with its hint and refuses one without`() {
        val viewModel = viewModel()

        viewModel.saveTarget("Work browser", "com.work", existingId = "target-1")
        viewModel.startDraft()
        viewModel.updatePattern("example.com")
        viewModel.selectExistingTarget("target-1")
        assertThat(viewModel.saveDraft()).isTrue()
        assertThat(viewModel.draft.value).isEqualTo(DomainRuleDraft.Idle)

        // A dangling target id with no app hint must not create a rule that can never be routed.
        viewModel.draft.value = DomainRuleDraft.Editing(
            pattern = "other.com",
            packageName = null,
            targetId = "gone",
        )
        assertThat(viewModel.saveDraft()).isFalse()
    }

    @Test
    fun `app list modes write the field named by the picker mode`() {
        val viewModel = viewModel()

        viewModel.startDraft()
        viewModel.selectExistingTarget("target-1")
        viewModel.select(DomainRulesSettingsViewModel.PickerMode.TargetApp, "com.browser")
        val afterApp = viewModel.draft.value as DomainRuleDraft.Editing
        assertThat(afterApp.packageName).isEqualTo("com.browser")
        assertThat(afterApp.targetId).isNull()

        viewModel.select(DomainRulesSettingsViewModel.PickerMode.Source, "com.sender")
        val afterSource = viewModel.draft.value as DomainRuleDraft.Editing
        assertThat(afterSource.sourcePackage).isEqualTo("com.sender")

        viewModel.select(DomainRulesSettingsViewModel.PickerMode.Source, null)
        val afterClear = viewModel.draft.value as DomainRuleDraft.Editing
        assertThat(afterClear.sourcePackage).isNull()
    }

    @Test
    fun `picking the app of a new target does not change the rule draft`() {
        val viewModel = viewModel()

        viewModel.startDraft()
        val before = viewModel.draft.value
        viewModel.startCreateTargetAppPicker()
        viewModel.select(DomainRulesSettingsViewModel.PickerMode.TargetApp, "com.work")

        assertThat(viewModel.draft.value).isEqualTo(before)
        assertThat(viewModel.creatingTargetPackageName.value).isEqualTo("com.work")
        assertThat(viewModel.awaitingTargetApp.value).isFalse()

        viewModel.clearCreateTarget()
        assertThat(viewModel.creatingTargetPackageName.value).isNull()
    }

    @Test
    fun `a regex rule that is not safe to match is not saved`() {
        val viewModel = viewModel()

        viewModel.startDraft()
        viewModel.updateKind(RuleKind.Regex)
        viewModel.updatePattern("(a+)+$")
        viewModel.selectApp("com.browser")

        assertThat(viewModel.saveDraft()).isFalse()
        assertThat(viewModel.draft.value).isNotEqualTo(DomainRuleDraft.Idle)
    }

    @Test
    fun `a regex rule that is safe to match is saved`() {
        val viewModel = viewModel()

        viewModel.startDraft()
        viewModel.updateKind(RuleKind.Regex)
        viewModel.updatePattern("^(.+\\.)?example\\.com$")
        viewModel.selectApp("com.browser")

        assertThat(viewModel.saveDraft()).isTrue()
        assertThat(viewModel.draft.value).isEqualTo(DomainRuleDraft.Idle)
    }

    @Test
    fun `the screen follows the target preference again after a local change`() {
        val viewModel = viewModel()
        val shown = shownTargets(viewModel)

        viewModel.saveTarget("Work browser", "com.work", existingId = "target-1")
        awaitUntil { repository.get(AppPreferences.domainRules.targets).any { it.id == "target-1" } }
        awaitUntil { shown.any { it.id == "target-1" } }

        // A backup restore writes the preference behind the screen's back. The screen has to follow
        // it, otherwise the resolver routes to a different target than the one on the screen.
        repository.put(
            AppPreferences.domainRules.targets,
            listOf(RuleTarget("restored", "Restored browser", "com.restored")),
        )
        repository.reload(AppPreferences.domainRules.targets.key)

        awaitUntil { shown.any { it.id == "restored" } }
        assertThat(shown.map { it.id }).containsExactly("restored")
    }

    @Test
    fun `a restore to the value from before the write is followed`() {
        val viewModel = viewModel()
        val shown = shownTargets(viewModel)

        viewModel.saveTarget("Work browser", "com.work", existingId = "target-1")
        // The write has landed in the preference: from here on every value comes from somewhere else.
        awaitUntil { repository.get(AppPreferences.domainRules.targets).any { it.id == "target-1" } }
        awaitUntil { shown.any { it.id == "target-1" } }

        // A backup taken before the target existed restores exactly the list from before the write.
        // It is a change from somewhere else, so the screen has to follow it - the resolver reads
        // the same preference and would route to a target the screen does not show otherwise.
        repository.put(AppPreferences.domainRules.targets, emptyList())
        repository.reload(AppPreferences.domainRules.targets.key)

        awaitUntil { shown.isEmpty() }
    }

    @Test
    fun `a target which is saved while the preference is still loading is kept`() {
        val viewModel = viewModel()
        val shown = shownTargets(viewModel)

        // The preference's own load runs in the background. A target saved before it has read the
        // preference must not be replaced by the value the load brings.
        viewModel.saveTarget("Work browser", "com.work", existingId = "target-1")

        awaitUntil { shown.any { it.id == "target-1" } }
        assertThat(shown.map { it.id }).containsExactly("target-1")
    }

    @Test
    fun `the screen follows the rule preference again after a local change`() {
        val viewModel = viewModel()
        val rules = shownRules(viewModel)

        viewModel.startDraft()
        viewModel.updatePattern("example.com")
        viewModel.selectApp("com.browser")
        assertThat(viewModel.saveDraft()).isTrue()
        // The write has landed in the preference: from here on every value comes from somewhere else.
        awaitUntil { repository.get(AppPreferences.domainRules.rules).any { it.pattern == "example.com" } }
        awaitUntil { rules.any { it.pattern == "example.com" } }

        // A backup restore writes the preference behind the screen's back. The screen has to follow
        // it, otherwise the resolver routes by a rule the screen does not show.
        repository.put(AppPreferences.domainRules.rules, emptyList())
        repository.reload(AppPreferences.domainRules.rules.key)

        awaitUntil { rules.isEmpty() }
    }

    @Test
    fun `a rule which is saved while the preference is still loading is kept`() {
        val viewModel = viewModel()
        val rules = shownRules(viewModel)

        // The preference's own load runs in the background. A rule saved before it has read the
        // preference must not be replaced by the value the load brings.
        viewModel.startDraft()
        viewModel.updatePattern("example.com")
        viewModel.selectApp("com.browser")
        assertThat(viewModel.saveDraft()).isTrue()

        awaitUntil { rules.any { it.pattern == "example.com" } }
        assertThat(rules.map { it.pattern }).containsExactly("example.com")
    }

    @Test
    fun `a rule of a re-pointed target keeps the app of the target when the target is deleted`() {
        val viewModel = viewModel()
        val rules = shownRules(viewModel)

        viewModel.saveTarget("Work browser", "com.work", existingId = "target-1")
        viewModel.startDraft()
        viewModel.updatePattern("example.com")
        viewModel.selectExistingTarget("target-1")
        assertThat(viewModel.saveDraft()).isTrue()
        awaitUntil { rules.any { it.targetId == "target-1" } }

        // The target is pointed at another app and is deleted afterwards.
        viewModel.saveTarget("Work browser", "com.other", existingId = "target-1")
        viewModel.deleteTarget("target-1")

        // The rule falls back to the app the target points at now, not to the one it pointed at
        // before it was changed.
        awaitUntil { rules.any { it.packageName == "com.other" } }
        val rule = rules.single { it.targetId == "target-1" }
        assertThat(rule.packageName).isEqualTo("com.other")

        val evaluation = evaluate(
            RuleQuery(
                host = "example.com",
                sourcePackage = null,
                viablePackages = setOf("com.other"),
            ),
            listOf(rule),
            emptyList(),
        )
        assertThat(evaluation.applied?.effectivePackage).isEqualTo("com.other")
    }

    @Test
    fun `a regex rule which only differs in the case is a rule of its own`() {
        val viewModel = viewModel()
        val rules = shownRules(viewModel)

        viewModel.startDraft()
        viewModel.updateKind(RuleKind.Regex)
        viewModel.updatePattern("^Example\\.com$")
        viewModel.selectApp("com.browser")
        assertThat(viewModel.saveDraft()).isTrue()
        awaitUntil { rules.size == 1 }

        viewModel.startDraft()
        viewModel.updateKind(RuleKind.Regex)
        viewModel.updatePattern("^example\\.com$")
        viewModel.selectApp("com.browser")
        assertThat(viewModel.saveDraft()).isTrue()

        awaitUntil { rules.size == 2 }
        assertThat(rules.map { it.pattern }).containsExactly("^Example\\.com$", "^example\\.com$")
    }

    @Test
    fun `a domain rule which only differs in the case replaces the first one`() {
        val viewModel = viewModel()
        val rules = shownRules(viewModel)

        viewModel.startDraft()
        viewModel.updatePattern("Example.com")
        viewModel.selectApp("com.browser")
        assertThat(viewModel.saveDraft()).isTrue()
        awaitUntil { rules.size == 1 }

        viewModel.startDraft()
        viewModel.updatePattern("example.com")
        viewModel.selectApp("com.browser")
        assertThat(viewModel.saveDraft()).isTrue()

        awaitUntil { rules.any { it.pattern == "example.com" } }
        assertThat(rules.map { it.pattern }).containsExactly("example.com")
    }

    @Test
    fun `the editor keeps the draft while the app picker is open`() {
        val viewModel = viewModel()

        viewModel.startDraft()
        viewModel.updatePattern("example.com")

        // The picker is a page of its own, so the draft has to survive the trip to it and back.
        viewModel.select(DomainRulesSettingsViewModel.PickerMode.TargetApp, "com.browser")

        val editing = viewModel.draft.value as DomainRuleDraft.Editing
        assertThat(editing.pattern).isEqualTo("example.com")
        assertThat(editing.packageName).isEqualTo("com.browser")
    }

    @Test
    fun `the editor refuses to save a rule without a target and keeps the draft`() {
        val viewModel = viewModel()

        viewModel.startDraft()
        viewModel.updatePattern("example.com")

        // A rule without a target can never be routed, so the editor keeps the draft and asks
        // for a target instead of closing the page.
        assertThat(viewModel.saveDraft()).isFalse()
        assertThat(viewModel.draft.value).isNotEqualTo(DomainRuleDraft.Idle)
    }

    @Test
    fun `cancelling the editor throws the draft away`() {
        val viewModel = viewModel()

        viewModel.startDraft()
        viewModel.updatePattern("example.com")
        viewModel.cancelDraft()

        assertThat(viewModel.draft.value).isEqualTo(DomainRuleDraft.Idle)
    }

    @Test
    fun `the kind of the editor decides how the pattern is read`() {
        val viewModel = viewModel()

        viewModel.startDraft()
        viewModel.updatePattern("*.example.com")
        viewModel.selectApp("com.browser")
        assertThat(viewModel.saveDraft()).isTrue()

        // The same text is a host name for a domain rule and not a safe pattern for a regex rule.
        viewModel.startDraft()
        viewModel.updateKind(RuleKind.Regex)
        viewModel.updatePattern("*.example.com")
        viewModel.selectApp("com.browser")
        assertThat(viewModel.saveDraft()).isFalse()
        assertThat(viewModel.draft.value).isNotEqualTo(DomainRuleDraft.Idle)
    }

    @Test
    fun `the editor is a page of its own`() {
        assertThat(domainRuleEditorRoute).isNotEqualTo(domainRulesSettingsRoute)
        assertThat(domainRuleEditorRoute).isNotEqualTo(domainRuleAppPickerRoute)
    }

    @Test
    fun `the picker mode survives the route of the picker`() {
        DomainRulesSettingsViewModel.PickerMode.entries.forEach { mode ->
            val route = domainRuleAppPickerRoute(mode)
            val argument = route.substringAfterLast('/')
            assertThat(DomainRulesSettingsViewModel.PickerMode.fromArgument(argument)).isEqualTo(mode)
        }
    }
}
