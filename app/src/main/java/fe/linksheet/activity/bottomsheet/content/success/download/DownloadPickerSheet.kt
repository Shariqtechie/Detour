package fe.linksheet.activity.bottomsheet.content.success.download

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.linksheet.compose.theme.HkGroteskFontFamily
import app.linksheet.feature.app.core.ActivityAppInfo
import fe.linksheet.R
import fe.linksheet.activity.bottomsheet.content.success.appcontent.AppListItemRow
import fe.linksheet.activity.bottomsheet.content.success.appcontent.AppListItemRowDefaults
import fe.linksheet.module.viewmodel.BottomSheetState

@Composable
fun DownloadPickerSheet(
    modifier: Modifier = Modifier,
    state: BottomSheetState.DownloadPicker,
    onSelect: (ActivityAppInfo, Boolean) -> Unit,
) {
    var rememberChoice by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 15.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            modifier = Modifier.padding(bottom = 5.dp),
            text = stringResource(id = R.string.download_picker_title),
            fontFamily = HkGroteskFontFamily,
            fontWeight = FontWeight.SemiBold,
        )

        Text(
            modifier = Modifier.padding(bottom = 5.dp),
            text = stringResource(id = R.string.download_picker_explainer),
            style = MaterialTheme.typography.bodyMedium,
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { rememberChoice = !rememberChoice }
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = rememberChoice,
                onCheckedChange = { rememberChoice = it },
            )
            Text(
                text = stringResource(id = R.string.download_picker_remember_choice),
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            items(
                items = state.managers,
                key = { it.flatComponentName },
            ) { info ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = AppListItemRowDefaults.RowHeight)
                        .clickable { onSelect(info, rememberChoice) }
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppListItemRow(
                        modifier = Modifier.fillMaxWidth(),
                        appInfo = info,
                        preferred = false,
                        showPackage = false,
                    )
                }
            }
        }
    }
}
