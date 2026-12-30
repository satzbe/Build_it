package com.example.buildit.ui.common

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.buildit.R

/** The gear in the top bar, the same on every tab. */
@Composable
fun SettingsAction(onClick: () -> Unit) {
    IconButton(onClick = onClick) { Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.settings)) }
}
