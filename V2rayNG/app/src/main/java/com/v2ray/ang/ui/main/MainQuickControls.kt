package com.v2ray.ang.ui.main

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.v2ray.ang.R

@Composable
fun MainQuickControls(
    iranDirectEnabled: Boolean,
    operatorFilter: OperatorFilter,
    isTesting: Boolean,
    onAction: (MainAction) -> Unit
) {
    var showIranDialog by rememberSaveable { mutableStateOf(false) }
    val iranLabel = stringResource(R.string.iran_direct_title)
    val iranState = stringResource(
        if (iranDirectEnabled) R.string.iran_direct_on else R.string.iran_direct_off
    )
    val pingLabel = stringResource(
        if (isTesting) R.string.quick_ping_cancel else R.string.quick_ping_description
    )
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        TextButton(
            onClick = { showIranDialog = true },
            modifier = Modifier.widthIn(min = 48.dp).heightIn(min = 48.dp)
                .semantics { contentDescription = iranLabel; stateDescription = iranState },
            contentPadding = PaddingValues(4.dp)
        ) {
            Text(
                stringResource(R.string.quick_ir),
                color = if (iranDirectEnabled) Color(0xFF2E7D32) else Color(0xFFD32F2F)
            )
        }
        TextButton(
            onClick = {
                onAction(if (isTesting) MainAction.CancelTesting else MainAction.TestRealAllServers)
            },
            modifier = Modifier.widthIn(min = 48.dp).heightIn(min = 48.dp)
                .semantics { contentDescription = pingLabel },
            contentPadding = PaddingValues(4.dp)
        ) { Text(stringResource(R.string.quick_ping)) }
        listOf(
            OperatorFilter.MCI to R.string.operator_mci,
            OperatorFilter.IRANCELL to R.string.operator_irancell,
            OperatorFilter.ALL_OPERATORS to R.string.operator_all,
            OperatorFilter.ALL to R.string.operator_full_list
        ).forEach { (filter, label) ->
            TextButton(
                onClick = { onAction(MainAction.SelectOperatorFilter(filter)) },
                modifier = Modifier.heightIn(min = 48.dp)
                    .semantics { selected = operatorFilter == filter },
                contentPadding = PaddingValues(horizontal = 5.dp)
            ) {
                Text(
                    stringResource(label),
                    fontSize = 11.sp,
                    maxLines = 1,
                    color = if (operatorFilter == filter) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
    if (showIranDialog) {
        AlertDialog(
            onDismissRequest = { showIranDialog = false },
            title = { Text(iranLabel) },
            text = {
                Column {
                    Text(stringResource(R.string.iran_direct_description))
                    Row(
                        modifier = Modifier.heightIn(min = 48.dp)
                            .toggleable(
                                value = iranDirectEnabled,
                                role = Role.Switch,
                                onValueChange = { onAction(MainAction.ToggleIranDirect) }
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(iranState, modifier = Modifier.weight(1f))
                        Switch(checked = iranDirectEnabled, onCheckedChange = null)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showIranDialog = false }) {
                    Text(stringResource(android.R.string.ok))
                }
            }
        )
    }
}
