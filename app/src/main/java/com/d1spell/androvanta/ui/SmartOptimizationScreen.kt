package com.d1spell.androvanta.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.d1spell.androvanta.R
import com.d1spell.androvanta.core.GeminiOptimizationAnalysis
import com.d1spell.androvanta.core.GeminiOptimizationRecommendation

@Composable
fun SmartOptimizationScreen(
    hasApiKey: Boolean,
    isAnalyzing: Boolean,
    analysis: GeminiOptimizationAnalysis?,
    error: String?,
    onSaveApiKey: (String) -> Boolean,
    onDeleteApiKey: () -> Unit,
    onAnalyze: () -> Unit,
    onAddToPlan: (GeminiOptimizationRecommendation, String) -> Unit
) {
    val context = LocalContext.current
    var apiKeyDraft by rememberSaveable { mutableStateOf("") }
    var showConsent by rememberSaveable { mutableStateOf(false) }
    var saveMessage by rememberSaveable { mutableStateOf<Int?>(null) }

    Column(
        Modifier.fillMaxWidth().padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(stringResource(R.string.smart_opt_intro), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.smart_opt_api_key), modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    AssistChip(
                        onClick = {},
                        enabled = false,
                        label = { Text(stringResource(if (hasApiKey) R.string.smart_opt_key_saved else R.string.smart_opt_key_missing)) }
                    )
                }
                OutlinedTextField(
                    value = apiKeyDraft,
                    onValueChange = { apiKeyDraft = it; saveMessage = null },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(stringResource(R.string.smart_opt_api_key_hint)) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    supportingText = { Text(stringResource(R.string.smart_opt_key_storage)) }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val saved = onSaveApiKey(apiKeyDraft.trim())
                            saveMessage = if (saved) R.string.smart_opt_key_saved_message else R.string.smart_opt_key_save_failed
                            if (saved) apiKeyDraft = ""
                        },
                        enabled = apiKeyDraft.trim().length >= 20,
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.smart_opt_save_key)) }
                    OutlinedButton(
                        onClick = { onDeleteApiKey(); apiKeyDraft = ""; saveMessage = R.string.smart_opt_key_removed },
                        enabled = hasApiKey
                    ) { Text(stringResource(R.string.smart_opt_remove_key)) }
                }
                TextButton(onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey")))
                    }
                }) { Text(stringResource(R.string.smart_opt_get_key)) }
                saveMessage?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.primary) }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text(stringResource(R.string.smart_opt_analysis_title), fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.smart_opt_analysis_description), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(
                    onClick = { showConsent = true },
                    enabled = hasApiKey && !isAnalyzing,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isAnalyzing) {
                        CircularProgressIndicator(strokeWidth = 2.dp)
                        Spacer(Modifier.padding(2.dp))
                    }
                    Text(stringResource(if (isAnalyzing) R.string.smart_opt_analyzing else R.string.smart_opt_analyze))
                }
                if (!hasApiKey) {
                    Text(stringResource(R.string.smart_opt_add_key_first), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        error?.let {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Text(it, Modifier.padding(14.dp), color = MaterialTheme.colorScheme.onErrorContainer)
            }
        }

        analysis?.let { result ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.smart_opt_result_title), fontWeight = FontWeight.SemiBold)
                    Text(result.summary)
                    Text(
                        stringResource(R.string.smart_opt_review_note),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            result.recommendations.forEach { recommendation ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        val recommendationTitle = stringResource(actionTitleResource(recommendation.actionId))
                        Text(recommendationTitle, fontWeight = FontWeight.SemiBold)
                        Text(recommendation.rationale, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedButton(onClick = { onAddToPlan(recommendation, recommendationTitle) }, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.smart_opt_add_to_plan))
                        }
                    }
                }
            }
            if (result.recommendations.isEmpty()) {
                Text(stringResource(R.string.smart_opt_no_recommendations), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    if (showConsent) {
        AlertDialog(
            onDismissRequest = { showConsent = false },
            title = { Text(stringResource(R.string.smart_opt_consent_title)) },
            text = { Text(stringResource(R.string.smart_opt_consent_description)) },
            confirmButton = {
                TextButton(onClick = { showConsent = false; onAnalyze() }) {
                    Text(stringResource(R.string.smart_opt_consent_continue))
                }
            },
            dismissButton = {
                TextButton(onClick = { showConsent = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

private fun actionTitleResource(id: String): Int = when (id) {
    "animations_half" -> R.string.smart_action_animations
    "window_blur_off" -> R.string.smart_action_blur
    "mobile_data_always_on_off" -> R.string.smart_action_mobile_data
    "wifi_scan_off" -> R.string.smart_action_wifi_scan
    "ble_scan_off" -> R.string.smart_action_ble_scan
    "refresh_adaptive" -> R.string.smart_action_adaptive_refresh
    else -> R.string.smart_action_generic
}
