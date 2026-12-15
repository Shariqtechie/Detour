package fe.linksheet.module.viewmodel

import android.content.ContextWrapper
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotEqualTo
import assertk.assertions.isNull
import assertk.assertions.isTrue
import fe.linksheet.module.preference.app.DefaultAppPreferenceRepository
import fe.linksheet.module.resolver.domainrule.RuleKind
import fe.linksheet.testlib.core.BaseUnitTest
import io.mockk.mockk
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.util.UUID

@RunWith(AndroidJUnit4::class)
@Config(sdk = [Build.VERSION_CODES.BAKLAVA])
class DomainRulesSettingsViewModelTest : BaseUnitTest {

    private fun viewModel(): DomainRulesSettingsViewModel {
        // Preference writes outlive the test that launched them. Give each view model its own file so
        // a late write from another test cannot populate this one's initial state.
        val preferenceFile = "domain-rules-${UUID.randomUUID()}"
        val context = object : ContextWrapper(applicationContext) {
            override fun getSharedPreferences(name: String, mode: Int) =
                super.getSharedPreferences("$preferenceFile-$name", mode)
        }
        return DomainRulesSettingsViewModel(
            allAppsUseCase = mockk(relaxed = true),
            launcherService = mockk(relaxed = true),
            preferenceRepository = DefaultAppPreferenceRepository(context),
        )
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
}
