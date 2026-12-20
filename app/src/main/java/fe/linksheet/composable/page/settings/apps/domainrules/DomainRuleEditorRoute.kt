package fe.linksheet.composable.page.settings.apps.domainrules

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.linksheet.compose.page.SaneScaffoldSettingsPage
import fe.android.compose.content.rememberOptionalContent
import fe.android.compose.text.ComposableTextContent.Companion.content
import fe.android.compose.text.StringResourceContent.Companion.textContent
import fe.composekit.component.list.item.ContentPosition
import fe.composekit.component.list.item.default.DefaultTwoLineIconClickableShapeListItem
import fe.composekit.component.list.item.type.RadioButtonListItem
import fe.linksheet.R
import fe.linksheet.module.resolver.domainrule.RuleKind
import fe.linksheet.module.resolver.domainrule.isDomainRulePatternValid
import fe.linksheet.module.resolver.domainrule.validateHostRegex
import fe.linksheet.module.viewmodel.DomainRuleDraft
import fe.linksheet.module.viewmodel.DomainRulesSettingsViewModel
import fe.linksheet.navigation.domainRuleAppPickerRoute
import org.koin.androidx.compose.koinViewModel
import app.linksheet.compose.R as CommonR

/**
 * The page that edits a domain rule.
 *
 * The rule is edited in a page of its own and not in a dialog: the dialog was too cramped for the
 * number of fields on a narrow phone, and the target of the rule could not be read in it.
 *
 * The page shares the view model of the settings screen, so the rule survives the trip to the app
 * picker and back, and a change of the screen does not lose it.
 */
@Composable
fun DomainRuleEditorRoute(
    onBackPressed: () -> Unit,
    navigate: (String) -> Unit,
    viewModelStoreOwner: ViewModelStoreOwner,
    viewModel: DomainRulesSettingsViewModel = koinViewModel(viewModelStoreOwner = viewModelStoreOwner),
) {
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val appLabels by viewModel.appLabels.collectAsStateWithLifecycle()
    val targets by viewModel.targets.collectAsStateWithLifecycle()

    // The settings screen starts the rule before it opens this page. A draft that is still idle
    // means the page was opened without one, so a new rule is started instead.
    LaunchedEffect(viewModel) {
        if (viewModel.draft.value is DomainRuleDraft.Idle) viewModel.startDraft()
    }

    val editing = draft as? DomainRuleDraft.Editing
    var invalid by rememberSaveable { mutableStateOf(false) }

    val targetLabel = editing?.targetId?.let { id ->
        targets.firstOrNull { it.first.id == id }?.first?.label
    }
    val appLabel = editing?.packageName?.let { appLabels[it] }
    val sourceLabel = editing?.sourcePackage?.let { appLabels[it] ?: it }

    // A named target points at an app as well. The app is only shown on the row of the app itself
    // when the rule does not use a named target, so the two rows never show the same choice.
    val directAppLabel = if (editing?.targetId == null) appLabel else null
    val targetChosen = editing?.targetId != null || editing?.packageName != null
    val kind = editing?.kind ?: RuleKind.Domain
    val patternValid = when (kind) {
        RuleKind.Domain -> isDomainRulePatternValid(editing?.pattern.orEmpty().trim())
        RuleKind.Regex -> validateHostRegex(editing?.pattern.orEmpty().trim())
    }

    fun cancel() {
        viewModel.cancelDraft()
        onBackPressed()
    }

    fun save() {
        invalid = true
        if (viewModel.saveDraft()) onBackPressed()
    }

    // The system back gesture leaves the page without the button of the app bar, so the draft has
    // to be thrown away here as well - otherwise the rule of the last page would still be there.
    BackHandler { cancel() }

    SaneScaffoldSettingsPage(
        headline = stringResource(id = R.string.domain_rules_dialog_title),
        onBackPressed = { cancel() },
        actions = {
            TextButton(onClick = { cancel() }) {
                Text(text = stringResource(id = CommonR.string.generic__button_text_cancel))
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                modifier = Modifier.padding(paddingValues = WindowInsets.navigationBars.asPaddingValues()),
                text = { Text(text = stringResource(id = CommonR.string.generic__button_text_save)) },
                icon = {
                    Icon(
                        imageVector = Icons.Outlined.Save,
                        contentDescription = null,
                    )
                },
                onClick = { save() },
            )
        },
    ) {
        divider(id = R.string.domain_rules_kind, key = "divider|domain_rules_kind")
        group(size = RuleKind.entries.size) {
            RuleKind.entries.forEach { ruleKind ->
                item(key = "kind|${ruleKind.name}") { padding, shape ->
                    RadioButtonListItem(
                        shape = shape,
                        padding = padding,
                        selected = kind == ruleKind,
                        onSelect = {
                            invalid = false
                            viewModel.updateKind(ruleKind)
                        },
                        position = ContentPosition.Leading,
                        headlineContent = textContent(kindLabel(ruleKind)),
                        otherContent = null,
                    )
                }
            }
        }

        divider(id = kindLabel(kind), key = "divider|kind|${kindLabel(kind)}")

        item(key = "domain_rules_pattern") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                OutlinedTextField(
                    value = editing?.pattern.orEmpty(),
                    onValueChange = {
                        invalid = false
                        viewModel.updatePattern(it)
                    },
                    label = { Text(text = stringResource(id = kindLabel(kind))) },
                    isError = invalid && !patternValid,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (invalid && !patternValid) {
                    Text(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        text = stringResource(
                            id = if (kind == RuleKind.Regex) {
                                R.string.domain_rules_regex_invalid
                            } else {
                                R.string.domain_rules_pattern_invalid
                            }
                        ),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                Text(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    text = stringResource(
                        id = if (kind == RuleKind.Regex) {
                            R.string.domain_rules_kind_explainer
                        } else {
                            R.string.domain_rules_domain_explainer
                        }
                    ),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        divider(id = R.string.domain_rules_target, key = "divider|domain_rules_target")
        group(size = 2) {
            item(key = R.string.domain_rules_choose_app) { padding, shape ->
                DefaultTwoLineIconClickableShapeListItem(
                    shape = shape,
                    padding = padding,
                    headlineContent = textContent(R.string.domain_rules_choose_app),
                    // The value is on one line: a long name of an app must not push the row of the
                    // named target out of the card.
                    supportingContent = content {
                        Text(
                            text = directAppLabel ?: stringResource(id = R.string.none),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    onClick = {
                        navigate(
                            domainRuleAppPickerRoute(DomainRulesSettingsViewModel.PickerMode.TargetApp)
                        )
                    },
                    otherContent = rememberOptionalContent(directAppLabel != null) {
                        Icon(imageVector = Icons.Outlined.Check, contentDescription = null)
                    },
                )
            }

            item(key = R.string.domain_rules_choose_named_target) { padding, shape ->
                DefaultTwoLineIconClickableShapeListItem(
                    shape = shape,
                    padding = padding,
                    headlineContent = textContent(R.string.domain_rules_choose_named_target),
                    supportingContent = content {
                        Text(
                            text = targetLabel ?: stringResource(id = R.string.domain_rules_target_none),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    onClick = {
                        navigate(
                            domainRuleAppPickerRoute(DomainRulesSettingsViewModel.PickerMode.ExistingTarget)
                        )
                    },
                    otherContent = rememberOptionalContent(targetLabel != null) {
                        Icon(imageVector = Icons.Outlined.Check, contentDescription = null)
                    },
                )
            }
        }

        if (invalid && patternValid && !targetChosen) {
            item(key = "domain_rules_target_error") {
                Text(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                    text = stringResource(id = R.string.domain_rules_target_required),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        divider(id = R.string.domain_rules_source_app, key = "divider|domain_rules_source_app")
        group(size = 1) {
            item(key = R.string.domain_rules_source_app) { padding, shape ->
                DefaultTwoLineIconClickableShapeListItem(
                    shape = shape,
                    padding = padding,
                    headlineContent = textContent(R.string.domain_rules_source_app),
                    supportingContent = content {
                        Text(
                            text = sourceLabel ?: stringResource(id = R.string.domain_rules_source_app_any),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    onClick = {
                        navigate(domainRuleAppPickerRoute(DomainRulesSettingsViewModel.PickerMode.Source))
                    },
                    otherContent = rememberOptionalContent(editing?.sourcePackage != null) {
                        IconButton(
                            onClick = {
                                viewModel.select(DomainRulesSettingsViewModel.PickerMode.Source, null)
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = stringResource(
                                    id = R.string.domain_rules_source_app_clear
                                ),
                            )
                        }
                    },
                )
            }
        }
    }
}
