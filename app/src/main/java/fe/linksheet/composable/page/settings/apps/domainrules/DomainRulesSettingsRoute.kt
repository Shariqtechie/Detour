package fe.linksheet.composable.page.settings.apps.domainrules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.linksheet.compose.page.SaneScaffoldSettingsPage
import app.linksheet.compose.theme.DialogTitleStyle
import app.linksheet.compose.list.item.PreferenceSwitchListItem
import fe.android.compose.content.rememberOptionalContent
import fe.android.compose.icon.iconPainter
import fe.android.compose.text.ComposableTextContent.Companion.content
import fe.android.compose.text.DefaultContent.Companion.text
import fe.android.compose.text.StringResourceContent.Companion.textContent
import fe.composekit.component.ContentType
import fe.composekit.component.dialog.DialogDefaults
import fe.composekit.component.list.item.ContentPosition
import fe.composekit.component.list.item.default.DefaultTwoLineIconClickableShapeListItem
import fe.composekit.component.list.item.toEnabledContentSet
import fe.composekit.component.list.item.type.RadioButtonListItem
import fe.composekit.component.list.column.shape.ClickableShapeListItem
import fe.linksheet.R
import fe.linksheet.module.resolver.domainrule.DomainRule
import fe.linksheet.module.resolver.domainrule.RuleKind
import fe.linksheet.module.resolver.domainrule.RuleTarget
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
    val targets by viewModel.targets.collectAsStateWithLifecycle()
    val appLabels by viewModel.appLabels.collectAsStateWithLifecycle()
    val fallbackBrowser by viewModel.fallbackBrowser.collectAsStateWithLifecycle()
    val fallbackBrowserLabel by viewModel.fallbackBrowserLabel.collectAsStateWithLifecycle()
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val creatingTargetPackageName by viewModel.creatingTargetPackageName.collectAsStateWithLifecycle()
    var invalid by remember { mutableStateOf(false) }

    var showTargetDialog by rememberSaveable { mutableStateOf(false) }
    var editingTargetId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingDeleteTargetId by rememberSaveable { mutableStateOf<String?>(null) }

    val editingTarget = targets.firstOrNull { it.first.id == editingTargetId }?.first
    val pendingDeleteTarget = targets.firstOrNull { it.first.id == pendingDeleteTargetId }?.first
    val editingDraft = draft as? DomainRuleDraft.Editing
    val targetLabel = editingDraft?.targetId?.let { id ->
        targets.firstOrNull { it.first.id == id }?.first?.label
    }
    val appLabel = editingDraft?.packageName?.let { appLabels[it] }
    val sourceLabel = editingDraft?.sourcePackage?.let { appLabels[it] ?: it }

    fun openTargetDialog(target: RuleTarget?) {
        viewModel.cancelDraft()
        viewModel.clearCreateTarget()
        editingTargetId = target?.id
        showTargetDialog = true
    }

    fun openTargetAppPicker() {
        viewModel.startCreateTargetAppPicker()
        navigate(domainRuleAppPickerRoute(DomainRulesSettingsViewModel.PickerMode.TargetApp))
    }

    fun closeTargetDialog() {
        showTargetDialog = false
        editingTargetId = null
        viewModel.clearCreateTarget()
    }

    SaneScaffoldSettingsPage(
        headline = stringResource(id = R.string.domain_rules_title),
        onBackPressed = onBackPressed
    ) {
        // The fallback browser and the switch are two cards of their own. A switch glued to the row
        // above it reads as one control, and the text of the fallback browser belongs inside its
        // card instead of floating on the background of the page.
        group(size = 1) {
            item(key = R.string.domain_rules_fallback_browser) { padding, shape ->
                DefaultTwoLineIconClickableShapeListItem(
                    shape = shape,
                    padding = padding,
                    headlineContent = textContent(R.string.domain_rules_fallback_browser),
                    // The chosen browser sits above the title, so the explanation can have the
                    // whole width of the card - even on a narrow screen.
                    overlineContent = content {
                        Text(
                            text = fallbackBrowserLabel
                                ?: fallbackBrowser
                                ?: stringResource(id = R.string.domain_rules_fallback_browser_none),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    supportingContent = textContent(R.string.domain_rules_fallback_browser_explainer),
                    icon = Icons.Outlined.Language.iconPainter,
                    onClick = {
                        viewModel.startFallbackPicker()
                        navigate(
                            domainRuleAppPickerRoute(DomainRulesSettingsViewModel.PickerMode.FallbackBrowser)
                        )
                    }
                )
            }
        }

        item(key = "domain_rules_fallback_spacing", contentType = ContentType.Divider) {
            Spacer(modifier = Modifier.height(8.dp))
        }

        group(size = 1) {
            item(key = R.string.bypass_sheet_for_unruled) { padding, shape ->
                PreferenceSwitchListItem(
                    enabled = (fallbackBrowser?.isNotBlank() == true).toEnabledContentSet(),
                    shape = shape,
                    padding = padding,
                    statePreference = viewModel.bypassSheetForUnruled,
                    headlineContent = textContent(R.string.bypass_sheet_for_unruled),
                    supportingContent = textContent(R.string.bypass_sheet_for_unruled_explainer),
                )
            }
        }

        divider(id = R.string.domain_rules_targets_title)

        group(size = targets.size + 1) {
            item(key = R.string.domain_rules_targets_add) { padding, shape ->
                DefaultTwoLineIconClickableShapeListItem(
                    shape = shape,
                    padding = padding,
                    headlineContent = textContent(R.string.domain_rules_targets_add),
                    supportingContent = textContent(R.string.domain_rules_targets_add_explainer),
                    icon = Icons.Outlined.Add.iconPainter,
                    onClick = { openTargetDialog(null) }
                )
            }

            targets.forEach { (target, targetAppLabel) ->
                item(key = "target|${target.id}") { padding, shape ->
                    DefaultTwoLineIconClickableShapeListItem(
                        shape = shape,
                        padding = padding,
                        headlineContent = text(target.label),
                        supportingContent = text(targetAppLabel ?: target.packageName),
                        icon = Icons.AutoMirrored.Outlined.Rule.iconPainter,
                        onClick = { openTargetDialog(target) },
                        otherContent = rememberOptionalContent(true) {
                            IconButton(onClick = { pendingDeleteTargetId = target.id }) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = stringResource(
                                        id = R.string.domain_rules_target_delete
                                    )
                                )
                            }
                        }
                    )
                }
            }
        }

        divider(id = R.string.domain_rules_rules_title)

        group(size = rules.size + 1) {
            item(key = R.string.domain_rules_add) { padding, shape ->
                DefaultTwoLineIconClickableShapeListItem(
                    shape = shape,
                    padding = padding,
                    headlineContent = textContent(R.string.domain_rules_add),
                    supportingContent = textContent(R.string.domain_rules_add_explainer),
                    icon = Icons.Outlined.Add.iconPainter,
                    onClick = {
                        closeTargetDialog()
                        viewModel.startDraft()
                    }
                )
            }

            rules.forEach { (rule, ruleAppLabel) ->
                item(
                    key = "${rule.pattern}|${rule.kind}|${rule.targetId ?: rule.packageName}|${rule.sourcePackage}"
                ) { padding, shape ->
                    val referencedTargetLabel = rule.targetId?.let { id ->
                        targets.firstOrNull { it.first.id == id }?.first?.label
                    }
                    val ruleTargetLabel = referencedTargetLabel ?: ruleAppLabel ?: rule.packageName
                    val ruleSourceLabel = rule.sourcePackage?.let { appLabels[it] ?: it }
                    val parts = listOfNotNull(
                        if (rule.kind == RuleKind.Regex) stringResource(id = kindLabel(rule.kind)) else null,
                        ruleTargetLabel,
                        ruleSourceLabel?.let { stringResource(id = R.string.domain_rules_from_app, it) },
                    )

                    DomainRuleListItem(
                        rule = rule,
                        supportingText = parts.joinToString(separator = " | "),
                        shape = shape,
                        padding = padding,
                        onDelete = { viewModel.delete(rule) }
                    )
                }
            }
        }

        item(key = "domain_rules_dialog") {
            if (draft !is DomainRuleDraft.Idle) {
                AddDomainRuleDialog(
                    draft = draft,
                    appLabel = appLabel,
                    targetLabel = targetLabel,
                    sourceLabel = sourceLabel,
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
                    onChooseNamedTarget = {
                        navigate(domainRuleAppPickerRoute(DomainRulesSettingsViewModel.PickerMode.ExistingTarget))
                    },
                    onChooseSource = {
                        navigate(domainRuleAppPickerRoute(DomainRulesSettingsViewModel.PickerMode.Source))
                    },
                    onClearSource = {
                        viewModel.select(DomainRulesSettingsViewModel.PickerMode.Source, null)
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

        item(key = "domain_rules_target_dialog") {
            if (showTargetDialog) {
                TargetDialog(
                    target = editingTarget,
                    selectedPackageName = creatingTargetPackageName,
                    onChooseApp = ::openTargetAppPicker,
                    onDismiss = ::closeTargetDialog,
                    onSave = { label, packageName ->
                        viewModel.saveTarget(label, packageName, editingTarget?.id)
                        showTargetDialog = false
                        editingTargetId = null
                    },
                )
            }
        }

        item(key = "domain_rules_target_delete_dialog") {
            pendingDeleteTarget?.let { target ->
                AlertDialog(
                    onDismissRequest = { pendingDeleteTargetId = null },
                    title = {
                        Text(
                            text = stringResource(id = R.string.domain_rules_target_delete_title),
                            style = DialogTitleStyle,
                        )
                    },
                    text = {
                        Text(text = stringResource(id = R.string.domain_rules_target_delete_explainer))
                    },
                    dismissButton = {
                        TextButton(onClick = { pendingDeleteTargetId = null }) {
                            Text(text = stringResource(id = CommonR.string.generic__button_text_cancel))
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            viewModel.deleteTarget(target.id)
                            pendingDeleteTargetId = null
                            if (editingTargetId == target.id) {
                                showTargetDialog = false
                                editingTargetId = null
                            }
                        }) {
                            Text(text = stringResource(id = R.string.domain_rules_target_delete))
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun DomainRuleListItem(
    rule: DomainRule,
    supportingText: String,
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
        supportingContent = text(supportingText),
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
    targetLabel: String?,
    sourceLabel: String?,
    invalid: Boolean,
    onPatternChange: (String) -> Unit,
    onKindChange: (RuleKind) -> Unit,
    onChooseApp: () -> Unit,
    onChooseNamedTarget: () -> Unit,
    onChooseSource: () -> Unit,
    onClearSource: () -> Unit,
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        modifier = Modifier.weight(1f),
                        text = stringResource(id = R.string.domain_rules_target),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    TextButton(onClick = onChooseApp) {
                        Text(
                            text = if (editing.targetId == null) {
                                appLabel ?: stringResource(id = R.string.domain_rules_choose_app)
                            } else {
                                stringResource(id = R.string.domain_rules_choose_app)
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(onClick = onChooseNamedTarget) {
                        Text(
                            text = targetLabel ?: stringResource(id = R.string.domain_rules_choose_named_target),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        modifier = Modifier.weight(1f),
                        text = stringResource(id = R.string.domain_rules_source_app),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    TextButton(onClick = onChooseSource) {
                        Text(
                            text = sourceLabel ?: stringResource(id = R.string.domain_rules_source_app_any),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (editing.sourcePackage != null) {
                        TextButton(onClick = onClearSource) {
                            Text(text = stringResource(id = R.string.domain_rules_source_app_clear))
                        }
                    }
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

@Composable
private fun TargetDialog(
    target: RuleTarget?,
    selectedPackageName: String?,
    onChooseApp: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var label by remember(target?.id) { mutableStateOf(target?.label ?: "") }
    val packageName = selectedPackageName ?: target?.packageName
    val chosenAppLabel = packageName ?: stringResource(id = R.string.domain_rules_choose_app)

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.Rule,
                contentDescription = stringResource(id = R.string.domain_rules_target_dialog_title)
            )
        },
        title = {
            Text(
                text = stringResource(id = R.string.domain_rules_target_dialog_title),
                style = DialogTitleStyle,
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text(text = stringResource(id = R.string.domain_rules_target_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(onClick = onChooseApp) {
                    Text(
                        text = chosenAppLabel,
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
            TextButton(
                enabled = label.isNotBlank() && packageName != null,
                onClick = { if (packageName != null) onSave(label.trim(), packageName) }
            ) {
                Text(text = stringResource(id = R.string.save))
            }
        }
    )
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
