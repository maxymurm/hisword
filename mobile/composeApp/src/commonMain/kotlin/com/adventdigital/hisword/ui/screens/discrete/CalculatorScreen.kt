package com.adventdigital.hisword.ui.screens.discrete

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.adventdigital.hisword.util.CalculatorEvaluator
import com.adventdigital.hisword.util.DiscreteModeStateHolder

/**
 * Functional Calculator Disguise Overlay (AN.13 — AndBible CalculatorActivity parity).
 * Works as a real everyday calculator (`+`, `-`, `×`, `÷`, `%`, `()`, `.`),
 * and silently unlocks HisWord ONLY when the user enters the bare numeric PIN and taps `=`.
 */
@Composable
fun CalculatorDisguiseOverlay() {
    var display by remember { mutableStateOf("") }
    var lastResult by remember { mutableStateOf("0") }

    val buttons = listOf(
        listOf("C", "(", ")", "\u00F7"),
        listOf("7", "8", "9", "\u00D7"),
        listOf("4", "5", "6", "-"),
        listOf("1", "2", "3", "+"),
        listOf("0", ".", "\u232B", "="),
    )

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Calculator",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.Bottom,
                horizontalAlignment = Alignment.End,
            ) {
                Text(
                    text = display.ifEmpty { "0" },
                    fontSize = 44.sp,
                    fontWeight = FontWeight.Light,
                    textAlign = TextAlign.End,
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = lastResult,
                    fontSize = 22.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(24.dp))
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                buttons.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        row.forEach { key ->
                            val isEquals = key == "="
                            val isOp = key in listOf("\u00F7", "\u00D7", "-", "+", "C", "(", ")")
                            val modifier = Modifier.weight(1f).height(64.dp)

                            val onClick = {
                                when (key) {
                                    "C" -> {
                                        display = ""
                                        lastResult = "0"
                                    }
                                    "\u232B" -> {
                                        if (display.isNotEmpty()) display = display.dropLast(1)
                                    }
                                    "=" -> {
                                        if (DiscreteModeStateHolder.tryUnlock(display)) {
                                            display = ""
                                        } else {
                                            val evaluated = CalculatorEvaluator.evaluate(display)
                                            lastResult = evaluated
                                            display = if (evaluated == "Error") "" else evaluated
                                        }
                                    }
                                    else -> {
                                        display += key
                                    }
                                }
                            }

                            when {
                                isEquals -> Button(
                                    onClick = onClick,
                                    modifier = modifier,
                                    shape = RoundedCornerShape(16.dp),
                                ) { Text(key, fontSize = 24.sp, fontWeight = FontWeight.Bold) }
                                isOp -> FilledTonalButton(
                                    onClick = onClick,
                                    modifier = modifier,
                                    shape = RoundedCornerShape(16.dp),
                                ) { Text(key, fontSize = 22.sp, fontWeight = FontWeight.SemiBold) }
                                else -> OutlinedButton(
                                    onClick = onClick,
                                    modifier = modifier,
                                    shape = RoundedCornerShape(16.dp),
                                ) { Text(key, fontSize = 22.sp) }
                            }
                        }
                    }
                }
            }
        }
    }
}
