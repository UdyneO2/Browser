package com.udyneos.kalenderhijriah.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.security.MessageDigest

fun hashPin(pin: String): String = MessageDigest.getInstance("SHA-256")
    .digest("kalender-hijriah:$pin".toByteArray())
    .joinToString("") { "%02x".format(it) }

@Composable
fun PinField(value: String, onChange: (String) -> Unit, label: String) {
    OutlinedTextField(
        value,
        { onChange(it.filter(Char::isDigit).take(6)) },
        label = { Text(label) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
    )
}

/** Dialog layar penuh supaya juga menutupi bottom sheet yang sedang terbuka. */
@Composable
fun LockScreen(hash: String, leave: () -> Unit, unlock: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    Dialog(leave, DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.padding(32.dp), Arrangement.Center, Alignment.CenterHorizontally) {
                Text("Masukkan PIN", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(16.dp))
                PinField(pin, { pin = it; wrong = false }, "PIN")
                if (wrong) Text("PIN belum cocok.", color = MaterialTheme.colorScheme.error)
                Spacer(Modifier.height(16.dp))
                PressButton({ if (hashPin(pin) == hash) unlock() else { wrong = true; pin = "" } }) { Text("Buka") }
            }
        }
    }
}
