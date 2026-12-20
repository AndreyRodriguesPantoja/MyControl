package com.example.mycontrol.remote

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

@Composable
fun KeyboardDialog(
    onSend: (text: String, submit: Boolean, onResult: (String?) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var sending by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        delay(150)
        runCatching { focusRequester.requestFocus() }
    }

    fun send(submit: Boolean) {
        if (text.isEmpty() || sending) return
        sending = true
        error = null
        onSend(text, submit) { message ->
            sending = false
            if (message == null) {
                if (submit) onDismiss() else text = ""
            } else {
                error = message
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Digitar na TV") },
        text = {
            Column {
                Text(
                    "Na TV, selecione o campo de busca (setas + OK) até o teclado aparecer. " +
                            "Depois digite aqui.",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Texto") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { send(true) }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                )
                error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { send(true) },
                enabled = text.isNotEmpty() && !sending
            ) { Text("Enviar e buscar") }
        },
        dismissButton = {
            Row {
                TextButton(
                    onClick = { send(false) },
                    enabled = text.isNotEmpty() && !sending
                ) { Text("Só enviar") }
                TextButton(onClick = onDismiss) { Text("Fechar") }
            }
        }
    )
}