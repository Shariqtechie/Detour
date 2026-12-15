package fe.linksheet.module.viewmodel

import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotEqualTo
import assertk.assertions.isTrue
import fe.linksheet.module.preference.app.DefaultAppPreferenceRepository
import fe.linksheet.module.resolver.domainrule.RuleKind
import fe.linksheet.testlib.core.BaseUnitTest
import io.mockk.mockk
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [Build.VERSION_CODES.BAKLAVA])
class DomainRulesSettingsViewModelTest : BaseUnitTest {

    private fun viewModel(): DomainRulesSettingsViewModel {
        return DomainRulesSettingsViewModel(
            allAppsUseCase = mockk(relaxed = true),
            launcherService = mockk(relaxed = true),
            preferenceRepository = DefaultAppPreferenceRepository(applicationContext),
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
        assertThat(DomainRulesSettingsViewModel.PickerMode.fromArgument("Target"))
            .isEqualTo(DomainRulesSettingsViewModel.PickerMode.Target)
        assertThat(DomainRulesSettingsViewModel.PickerMode.fromArgument(null))
            .isEqualTo(DomainRulesSettingsViewModel.PickerMode.Target)
        assertThat(DomainRulesSettingsViewModel.PickerMode.fromArgument("nonsense"))
            .isEqualTo(DomainRulesSettingsViewModel.PickerMode.Target)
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
