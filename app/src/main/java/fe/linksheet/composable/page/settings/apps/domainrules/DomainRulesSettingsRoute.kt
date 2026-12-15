package fe.linksheet.composable.page.settings.apps.domainrules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Rule
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.linksheet.compose.page.SaneScaffoldSettingsPage
import app.linksheet.compose.theme.DialogTitleStyle
import fe.android.compose.content.rememberOptionalContent
import fe.android.compose.icon.iconPainter
import fe.android.compose.text.DefaultContent.Companion.text
import fe.android.compose.text.StringResourceContent.Companion.textContent
import fe.composekit.component.dialog.DialogDefaults
import fe.composekit.component.list.item.ContentPosition
import fe.composekit.component.list.item.default.DefaultTwoLineIconClickableShapeListItem
import fe.composekit.component.list.item.type.RadioButtonListItem
import fe.composekit.component.list.column.shape.ClickableShapeListItem
import fe.linksheet.R
import fe.linksheet.module.resolver.domainrule.DomainRule
import fe.linksheet.module.resolver.domainrule.RuleKind
import fe.linksheet.module.viewmodel.DomainRuleDraft
import fe.linksheet.module.viewmodel.DomainRulesSettingsViewModel
import fe.linksheet.navigation.domainRuleAppPickerRoute
import org.koin.androidx.compose.koinViewModel
import app.linksheet.compose.R as CommonR

@Composable
fun DomainRulesSettingsRoute(
    onBackPressed: () -> Unit,
    navigate: (String) -> Unit,
    viewModel: DomainRulesSettingsViewModel = koinViewModel(),
) {
    val rules by viewModel.rules.collectAsStateWithLifecycle()
    val appLabels by viewModel.appLabels.collectAsStateWithLifecycle()
    val fallbackBrowser by viewModel.fallbackBrowser.collectAsStateWithLifecycle()
    val fallbackBrowserLabel by viewModel.fallbackBrowserLabel.collectAsStateWithLifecycle()
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    var invalid by remember { mutableStateOf(false) }

    SaneScaffoldSettingsPage(
        headline = stringResource(id = R.string.domain_rules_title),
        onBackPressed = onBackPressed
    ) {
        group(size = 2) {
            item(key = R.string.domain_rules_fallback_browser) { padding, shape ->
                DefaultTwoLineIconClickableShapeListItem(
                    shape = shape,
                    padding = padding,
                    headlineContent = textContent(R.string.domain_rules_fallback_browser),
                    supportingContent = text(
                        fallbackBrowserLabel
                            ?: fallbackBrowser
                            ?: stringResource(id = R.string.domain_rules_fallback_browser_none)
                    ),
                    icon = Icons.Outlined.Language.iconPainter,
                    onClick = {
                        viewModel.startFallbackPicker()
                        navigate(
                            domainRuleAppPickerRoute(DomainRulesSettingsViewModel.PickerMode.FallbackBrowser)
                        )
                    }
                )
            }

            item(key = R.string.domain_rules_fallback_browser_explainer) { padding, _ ->
                Text(
                    modifier = Modifier.padding(padding),
                    text = stringResource(id = R.string.domain_rules_fallback_browser_explainer),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        group(size = rules.size + 1) {
            item(key = R.string.domain_rules_add) { padding, shape ->
                DefaultTwoLineIconClickableShapeListItem(
                    shape = shape,
                    padding = padding,
                    headlineContent = textContent(R.string.domain_rules_add),
                    supportingContent = textContent(R.string.domain_rules_add_explainer),
                    icon = Icons.Outlined.Add.iconPainter,
                    onClick = viewModel::startDraft
                )
            }

            rules.forEach { rule ->
                item(key = "${rule.first.pattern}|${rule.first.kind}|${rule.first.packageName}") { padding, shape ->
                    DomainRuleListItem(
                        rule = rule.first,
                        appLabel = rule.second ?: rule.first.packageName,
                        shape = shape,
                        padding = padding,
                        onDelete = { viewModel.delete(rule.first) }
                    )
                }
            }
        }

        item(key = "domain_rules_dialog") {
            if (draft !is DomainRuleDraft.Idle) {
                AddDomainRuleDialog(
                    draft = draft,
                    appLabel = (draft as? DomainRuleDraft.Editing)?.packageName?.let { appLabels[it] },
                    invalid = invalid,
                    onPatternChange = {
                        invalid = false
                        viewModel.updatePattern(it)
                    },
                    onKindChange = {
                        invalid = false
                        viewModel.updateKind(it)
                    },
                    onChooseApp = {
                        navigate(domainRuleAppPickerRoute(DomainRulesSettingsViewModel.PickerMode.TargetApp))
                    },
                    onDismiss = {
                        invalid = false
                        viewModel.cancelDraft()
                    },
                    onSave = {
                        invalid = !viewModel.saveDraft()
                    }
                )
            }
        }
    }
}

@Composable
private fun DomainRuleListItem(
    rule: DomainRule,
    appLabel: String,
    shape: androidx.compose.ui.graphics.Shape,
    padding: PaddingValues,
    onDelete: () -> Unit,
) {
    ClickableShapeListItem(
        shape = shape,
        padding = padding,
        position = ContentPosition.Leading,
        onClick = {},
        headlineContent = text(rule.pattern),
        supportingContent = text(appLabel),
        otherContent = rememberOptionalContent(true) {
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(id = R.string.domain_rules_delete)
                )
            }
        }
    )
}

@Composable
private fun AddDomainRuleDialog(
    draft: DomainRuleDraft,
    appLabel: String?,
    invalid: Boolean,
    onPatternChange: (String) -> Unit,
    onKindChange: (RuleKind) -> Unit,
    onChooseApp: () -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
) {
    val editing = draft as? DomainRuleDraft.Editing ?: return
    var pattern by remember { mutableStateOf(editing.pattern) }
    var showKindDialog by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Outlined.Add,
                contentDescription = stringResource(id = R.string.domain_rules_add)
            )
        },
        title = {
            Text(
                text = stringResource(id = R.string.domain_rules_dialog_title),
                style = DialogTitleStyle,
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        modifier = Modifier.weight(1f),
                        text = stringResource(id = R.string.domain_rules_kind),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    TextButton(onClick = { showKindDialog = true }) {
                        Text(text = stringResource(id = kindLabel(editing.kind)))
                    }
                }

                OutlinedTextField(
                    value = pattern,
                    onValueChange = {
                        pattern = it
                        onPatternChange(it)
                    },
                    label = { Text(text = stringResource(id = R.string.domain_rules_pattern)) },
                    isError = invalid,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (invalid) {
                    Text(
                        modifier = Modifier.padding(top = 4.dp),
                        text = stringResource(
                            id = if (editing.kind == RuleKind.Regex) {
                                R.string.domain_rules_regex_invalid
                            } else {
                                R.string.domain_rules_pattern_invalid
                            }
                        ),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Text(
                    modifier = Modifier.padding(top = 16.dp),
                    text = stringResource(
                        id = if (editing.kind == RuleKind.Regex) {
                            R.string.domain_rules_kind_explainer
                        } else {
                            R.string.domain_rules_domain_explainer
                        }
                    ),
                    style = MaterialTheme.typography.bodySmall
                )

                TextButton(
                    modifier = Modifier.padding(top = 8.dp),
                    onClick = onChooseApp
                ) {
                    Text(
                        text = appLabel ?: stringResource(id = R.string.domain_rules_choose_app),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(id = CommonR.string.generic__button_text_cancel))
            }
        },
        confirmButton = {
            TextButton(onClick = onSave) {
                Text(text = stringResource(id = R.string.save))
            }
        }
    )

    if (showKindDialog) {
        RuleKindDialog(
            current = editing.kind,
            onDismiss = { showKindDialog = false },
            onConfirm = {
                showKindDialog = false
                onKindChange(it)
            },
        )
    }
}

/**
 * The dialog that picks the kind of the rule.
 *
 * A domain rule reads its pattern as a host name, a regex rule reads it as a regular expression
 * that is matched against the host of a link.
 */
@Composable
private fun RuleKindDialog(
    current: RuleKind,
    onDismiss: () -> Unit,
    onConfirm: (RuleKind) -> Unit,
) {
    var selected by remember { mutableStateOf(current) }
    val title = stringResource(id = R.string.domain_rules_kind)

    AlertDialog(
        icon = { Icon(imageVector = Icons.AutoMirrored.Outlined.Rule, contentDescription = title) },
        title = {
            Text(
                text = title,
                style = DialogTitleStyle,
            )
        },
        text = {
            LazyColumn(modifier = Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                items(items = RuleKind.entries, key = { it.name }) { kind ->
                    RadioButtonListItem(
                        selected = selected == kind,
                        onSelect = { selected = kind },
                        position = ContentPosition.Leading,
                        headlineContent = textContent(kindLabel(kind)),
                        otherContent = null,
                        width = DialogDefaults.RadioButtonWidth,
                        innerPadding = DialogDefaults.ListItemInnerPadding,
                        textOptions = DialogDefaults.ListItemTextOptions,
                        colors = DialogDefaults.ListItemColors
                    )
                }
            }
        },
        onDismissRequest = onDismiss,
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(id = CommonR.string.generic__button_text_cancel))
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(selected) }) {
                Text(text = stringResource(id = R.string.save))
            }
        }
    )
}

/** The name of the kind of a rule. */
private fun kindLabel(kind: RuleKind): Int = when (kind) {
    RuleKind.Domain -> R.string.domain_rules_kind_domain
    RuleKind.Regex -> R.string.domain_rules_kind_regex
}
