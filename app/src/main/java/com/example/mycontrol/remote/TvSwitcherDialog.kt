package com.example.mycontrol.remote

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.mycontrol.data.SavedTv

@Composable
fun TvSwitcherDialog(
    tvs: List<SavedTv>,
    activeName: String,
    onSelect: (SavedTv) -> Unit,
    onDelete: (SavedTv) -> Unit,
    onAdd: () -> Unit,
    onDismiss: () -> Unit
) {
    var toDelete by remember { mutableStateOf<SavedTv?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Suas TVs") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                tvs.forEach { tv ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(tv) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = tv.name == activeName, onClick = { onSelect(tv) })
                        Column(Modifier.weight(1f)) {
                            Text(tv.name, style = MaterialTheme.typography.titleMedium)
                            Text(tv.ip, style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton(onClick = { toDelete = tv }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Remover ${tv.name}")
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onAdd) { Text("Adicionar nova TV") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Fechar") } }
    )

    toDelete?.let { tv ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Remover ${tv.name}?") },
            text = {
                Text("A TV some da lista do app. Para controlá-la de novo, será preciso parear outra vez.")
            },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(tv)
                    toDelete = null
                }) { Text("Remover") }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancelar") } }
        )
    }
}