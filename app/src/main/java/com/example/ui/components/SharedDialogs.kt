package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.model.UpiPrefs
import com.example.ui.theme.OrbitronFamily
import com.example.util.QrHelper
import com.example.util.ShareAndDialHelper

@Composable
fun QuickCalculatorDialog(
    initialExpr: String = "",
    onDismiss: () -> Unit,
    onApplyResult: ((Double) -> Unit)? = null
) {
    var display by remember { mutableStateOf(initialExpr.ifBlank { "0" }) }

    fun evalExpr(raw: String): Double? {
        val clean = raw.replace("×", "*").replace("÷", "/").trim()
        if (clean.isBlank()) return null
        return runCatching {
            val tokens = mutableListOf<String>()
            var num = StringBuilder()
            clean.forEachIndexed { idx, ch ->
                if (ch.isDigit() || ch == '.' || (ch == '-' && (idx == 0 || clean[idx - 1] in "+-*/"))) {
                    num.append(ch)
                } else if (ch in "+-*/") {
                    if (num.isNotEmpty()) {
                        tokens.add(num.toString())
                        num = StringBuilder()
                    }
                    tokens.add(ch.toString())
                }
            }
            if (num.isNotEmpty()) tokens.add(num.toString())
            if (tokens.isEmpty()) return null

            // Pass 1: * and /
            val afterMul = mutableListOf<String>()
            var i = 0
            while (i < tokens.size) {
                val t = tokens[i]
                if ((t == "*" || t == "/") && afterMul.isNotEmpty() && i + 1 < tokens.size) {
                    val left = afterMul.removeAt(afterMul.lastIndex).toDouble()
                    val right = tokens[i + 1].toDouble()
                    val res = if (t == "*") left * right else if (right != 0.0) left / right else 0.0
                    afterMul.add(res.toString())
                    i += 2
                } else {
                    afterMul.add(t)
                    i++
                }
            }
            // Pass 2: + and -
            var acc = afterMul.first().toDouble()
            var j = 1
            while (j + 1 < afterMul.size) {
                val op = afterMul[j]
                val rhs = afterMul[j + 1].toDouble()
                acc = if (op == "+") acc + rhs else acc - rhs
                j += 2
            }
            acc
        }.getOrNull()
    }

    fun appendToken(tok: String) {
        display = if (display == "0" && tok !in listOf("+", "-", "×", "÷", ".")) tok else display + tok
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), tonalElevation = 8.dp) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Shop Calculator", style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close Calculator")
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(14.dp))
                        .padding(16.dp),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Text(
                        text = display,
                        fontFamily = OrbitronFamily,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2
                    )
                }

                val rows = listOf(
                    listOf("C", "⌫", "÷", "×"),
                    listOf("7", "8", "9", "-"),
                    listOf("4", "5", "6", "+"),
                    listOf("1", "2", "3", "="),
                    listOf("0", "00", ".", "OK")
                )
                rows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        row.forEach { key ->
                            val isAccent = key in listOf("=", "OK", "+", "-", "×", "÷")
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("calc_key_$key")
                                    .clickable {
                                        when (key) {
                                            "C" -> display = "0"
                                            "⌫" -> display = if (display.length <= 1) "0" else display.dropLast(1)
                                            "=" -> {
                                                val v = evalExpr(display)
                                                if (v != null) {
                                                    display = if (v % 1.0 == 0.0) v.toLong().toString()
                                                    else String.format(java.util.Locale.US, "%.2f", v)
                                                }
                                            }
                                            "OK" -> {
                                                val v = evalExpr(display) ?: 0.0
                                                if (onApplyResult != null) onApplyResult(v)
                                                onDismiss()
                                            }
                                            else -> appendToken(key)
                                        }
                                    },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isAccent) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = key,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isAccent) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun UpiQrDialog(
    upiPrefs: UpiPrefs,
    defaultAmount: Double? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var amountStr by remember { mutableStateOf(defaultAmount?.takeIf { it > 0 }?.toInt()?.toString().orEmpty()) }
    var noteStr by remember { mutableStateOf("Sumaiya Telecom") }

    val amountVal = amountStr.toDoubleOrNull()
    val upiUri = remember(upiPrefs, amountVal, noteStr) {
        QrHelper.buildUpiUri(upiPrefs.upiId, upiPrefs.upiName, amountVal, noteStr)
    }
    val qrBitmap = remember(upiUri) { QrHelper.generateQrBitmap(upiUri, 540) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), tonalElevation = 8.dp) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("UPI Payment QR", style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close QR")
                    }
                }

                Text(
                    text = upiPrefs.upiName.ifBlank { "Sumaiya Telecom" },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = upiPrefs.upiId,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (qrBitmap != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = androidx.compose.ui.graphics.Color.White,
                        modifier = Modifier.padding(4.dp)
                    ) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "UPI QR code for ${upiPrefs.upiId}",
                            modifier = Modifier
                                .size(220.dp)
                                .padding(12.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Optional Amount (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = noteStr,
                    onValueChange = { noteStr = it },
                    label = { Text("Payment Remark") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            ShareAndDialHelper.sharePlainText(
                                context,
                                "Share UPI Payment",
                                "Pay ${upiPrefs.upiName} via UPI: ${upiPrefs.upiId}${if (amountVal != null) " | Amount: ₹${amountVal.toInt()}" else ""}"
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Share")
                    }
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Done")
                    }
                }
            }
        }
    }
}

@Composable
fun PinVerifyDialog(
    title: String = "Owner Security PIN",
    subtitle: String = "Enter your 4–6 digit PIN to unlock protected cash & finance edits.",
    onDismiss: () -> Unit,
    onSubmitPin: (String) -> Boolean
) {
    var pin by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Lock, contentDescription = null) },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = pin,
                    onValueChange = {
                        if (it.length <= 6 && it.all(Char::isDigit)) {
                            pin = it
                            err = null
                        }
                    },
                    label = { Text("4–6 Digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pin_verify_input")
                )
                if (err != null) {
                    Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (onSubmitPin(pin)) onDismiss() else err = "Incorrect PIN. Try again."
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("pin_verify_submit")
            ) {
                Text("Unlock")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text("Cancel")
            }
        }
    )
}
