package fe.linksheet.module.resolver.domainrule

import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.linksheet.feature.backup.api.ImportSettings
import app.linksheet.feature.backup.api.RestoreMode
import app.linksheet.feature.backup.impl.BackupFeatureModule
import app.linksheet.feature.backup.impl.core.BackupConfiguration
import app.linksheet.feature.backup.impl.core.PreferenceRepositoryBackup
import app.linksheet.feature.backup.impl.core.PreferenceType
import app.linksheet.feature.backup.impl.usecase.RestoreUseCase
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import fe.android.preference.helper.PreferenceRepository
import fe.linksheet.module.preference.app.AppPreferences
import fe.linksheet.testlib.core.BaseUnitTest
import fe.std.result.assert.assertSuccess
import kotlinx.coroutines.test.runTest
import okio.Buffer
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [Build.VERSION_CODES.BAKLAVA])
internal class DomainRuleRestoreTest : BaseUnitTest {

    private val repository = object : PreferenceRepository(applicationContext) {}

    private val useCase: RestoreUseCase = koinApplication {
        modules(
            module {
                single<BackupConfiguration> {
                    BackupConfiguration(
                        preferenceBackups = listOf(
                            PreferenceRepositoryBackup(
                                type = PreferenceType.Preferences,
                                repository = repository,
                                definition = AppPreferences,
                            )
                        )
                    )
                }
            },
            BackupFeatureModule(),
        )
    }.koin.get()

    private suspend fun restore(backup: String) {
        val result = useCase.import(
            Buffer().writeUtf8(backup),
            ImportSettings(RestoreMode.Replace),
        )

        assertSuccess(result)
    }

    @Test
    fun `a v1 backup restores the rules unchanged`() = runTest {
        restore(
            """
            {
              "preferences": [
                {
                  "name": "domain_rules",
                  "value": "example.com|com.android.chrome\n*.youtube.com|com.google.android.youtube"
                }
              ]
            }
            """.trimIndent()
        )

        val rules = repository.get(AppPreferences.domainRules.rules)

        assertThat(rules).containsExactly(
            DomainRule("example.com", "com.android.chrome"),
            DomainRule("*.youtube.com", "com.google.android.youtube"),
        )
        assertThat(serializeDomainRules(rules)).isEqualTo(
            "example.com|com.android.chrome\n*.youtube.com|com.google.android.youtube"
        )
    }

    @Test
    fun `a new format backup restores rules and targets`() = runTest {
        restore(
            """
            {
              "preferences": [
                {
                  "name": "domain_rules",
                  "value": "example.com|com.android.chrome|kind=regex|source=com.whatsapp|target=t7fq2a9c"
                },
                {
                  "name": "domain_rule_targets",
                  "value": "t7fq2a9c|Work browser|com.android.chrome"
                }
              ]
            }
            """.trimIndent()
        )

        val rules = repository.get(AppPreferences.domainRules.rules)
        val targets = repository.get(AppPreferences.domainRules.targets)

        assertThat(rules).containsExactly(
            DomainRule(
                pattern = "example.com",
                packageName = "com.android.chrome",
                kind = RuleKind.Regex,
                sourcePackage = "com.whatsapp",
                targetId = "t7fq2a9c",
            ),
        )
        assertThat(targets).containsExactly(
            RuleTarget("t7fq2a9c", "Work browser", "com.android.chrome"),
        )
    }

    @Test
    fun `a backup without targets leaves the targets empty`() = runTest {
        restore(
            """
            {
              "preferences": [
                {
                  "name": "domain_rules",
                  "value": "example.org|com.android.chrome"
                }
              ]
            }
            """.trimIndent()
        )

        val rules = repository.get(AppPreferences.domainRules.rules)
        val targets = repository.get(AppPreferences.domainRules.targets)

        assertThat(rules).containsExactly(DomainRule("example.org", "com.android.chrome"))
        assertThat(targets).isEmpty()
    }

    @Test
    fun `a backup with an invalid pattern restores the valid rules only`() = runTest {
        restore(
            """
            {
              "preferences": [
                {
                  "name": "domain_rules",
                  "value": "com|com.evil.app\na*a*a*a*a*b|com.evil.app|kind=regex\nexample.com|com.android.chrome"
                }
              ]
            }
            """.trimIndent()
        )

        val rules = repository.get(AppPreferences.domainRules.rules)

        assertThat(rules).containsExactly(DomainRule("example.com", "com.android.chrome"))
    }
}
