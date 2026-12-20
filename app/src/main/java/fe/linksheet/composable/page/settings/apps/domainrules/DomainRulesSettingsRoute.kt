package fe.linksheet.composable.page.settings.apps.domainrules

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.linksheet.compose.list.item.PreferenceSwitchListItem
import app.linksheet.compose.page.SaneScaffoldSettingsPage
import app.linksheet.compose.theme.DialogTitleStyle
import fe.android.compose.content.rememberOptionalContent
import fe.android.compose.icon.iconPainter
import fe.android.compose.text.ComposableTextContent.Companion.content
import fe.android.compose.text.DefaultContent.Companion.text
import fe.android.compose.text.StringResourceContent.Companion.textContent
import fe.composekit.component.ContentType
import fe.composekit.component.list.column.shape.ClickableShapeListItem
import fe.composekit.component.list.item.ContentPosition
import fe.composekit.component.list.item.default.DefaultTwoLineIconClickableShapeListItem
import fe.composekit.component.list.item.toEnabledContentSet
import fe.linksheet.R
import fe.linksheet.module.resolver.domainrule.DomainRule
import fe.linksheet.module.resolver.domainrule.RuleKind
import fe.linksheet.module.resolver.domainrule.RuleTarget
import fe.linksheet.module.viewmodel.DomainRulesSettingsViewModel
import fe.linksheet.navigation.domainRuleAppPickerRoute
import fe.linksheet.navigation.domainRuleEditorRoute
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
    val creatingTargetPackageName by viewModel.creatingTargetPackageName.collectAsStateWithLifecycle()

    var showTargetDialog by rememberSaveable { mutableStateOf(false) }
    var editingTargetId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingDeleteTargetId by rememberSaveable { mutableStateOf<String?>(null) }

    val editingTarget = targets.firstOrNull { it.first.id == editingTargetId }?.first
    val pendingDeleteTarget = targets.firstOrNull { it.first.id == pendingDeleteTargetId }?.first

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

        divider(id = R.string.domain_rules_targets_title, key = "divider|domain_rules_targets_title")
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

        divider(id = R.string.domain_rules_rules_title, key = "divider|domain_rules_rules_title")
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
                        navigate(domainRuleEditorRoute)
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

/** The name of the kind of a rule. */
internal fun kindLabel(kind: RuleKind): Int = when (kind) {
    RuleKind.Domain -> R.string.domain_rules_kind_domain
    RuleKind.Regex -> R.string.domain_rules_kind_regex
}
