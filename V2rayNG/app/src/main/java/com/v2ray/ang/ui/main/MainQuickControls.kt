package com.v2ray.ang.ui.main

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.v2ray.ang.R

@Composable
fun MainQuickControls(
    iranDirectEnabled: Boolean,
    operatorFilter: OperatorFilter,
    isTesting: Boolean,
    onAction: (MainAction) -> Unit
) {
    var showIranDialog by rememberSaveable { mutableStateOf(false) }
    var showOperatorMenu by rememberSaveable { mutableStateOf(false) }
    val iranLabel = stringResource(R.string.iran_direct_title)
    val iranState = stringResource(
        if (iranDirectEnabled) R.string.iran_direct_on else R.string.iran_direct_off
    )
    val pingLabel = stringResource(
        if (isTesting) R.string.quick_ping_cancel else R.string.quick_ping_description
    )
    IconButton(
        onClick = { showIranDialog = true },
        modifier = Modifier.semantics { contentDescription = iranLabel; stateDescription = iranState }
    ) {
        Text(
            stringResource(R.string.quick_ir),
            color = if (iranDirectEnabled) Color(0xFF2E7D32) else Color(0xFFD32F2F),
            modifier = Modifier.clearAndSetSemantics {}
        )
    }
    IconButton(
        onClick = {
            onAction(if (isTesting) MainAction.CancelTesting else MainAction.TestRealAllServers)
        },
        modifier = Modifier.semantics { contentDescription = pingLabel }
    ) { Text(stringResource(R.string.quick_ping), modifier = Modifier.clearAndSetSemantics {}) }
    val filters = operatorMenuOptions()
    val selectedLabel = stringResource(filters.first { it.first == operatorFilter }.second)
    val filterDescription = stringResource(R.string.operator_filter_description)
    Box {
        IconButton(
            onClick = { showOperatorMenu = true },
            modifier = Modifier.semantics {
                contentDescription = filterDescription
                stateDescription = selectedLabel
            }
        ) {
            Icon(painterResource(R.drawable.ic_expand_more_24dp), contentDescription = null)
        }
        DropdownMenu(
            expanded = showOperatorMenu,
            onDismissRequest = { showOperatorMenu = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            filters.forEach { (filter, label) ->
                key(filter) {
                DropdownMenuItem(
                    text = { Text(stringResource(label)) },
                    modifier = Modifier.semantics { selected = operatorFilter == filter },
                    onClick = {
                        showOperatorMenu = false
                        onAction(MainAction.SelectOperatorFilter(filter))
                    }
                )
                }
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

/** The arrow menu's order is independent of server order and persisted selection. */
internal fun operatorMenuOptions(): List<Pair<OperatorFilter, Int>> = listOf(
    OperatorFilter.ALL to R.string.operator_full_list,
    OperatorFilter.MCI to R.string.operator_mci,
    OperatorFilter.IRANCELL to R.string.operator_irancell,
    OperatorFilter.ALL_OPERATORS to R.string.operator_all
)
