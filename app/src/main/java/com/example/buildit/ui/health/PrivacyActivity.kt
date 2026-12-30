package com.example.buildit.ui.health

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.example.buildit.R
import com.example.buildit.ui.common.AppScreen
import com.example.buildit.ui.common.ScrollColumn
import com.example.buildit.ui.theme.BuildItTheme
import androidx.compose.material3.Text

/** Health Connect opens this to show what the app does with health data. */
class PrivacyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BuildItTheme {
                AppScreen(stringResource(R.string.health_privacy_title), Modifier.safeDrawingPadding(), onBack = ::finish) { padding ->
                    ScrollColumn(padding) { Text(stringResource(R.string.health_privacy_text)) }
                }
            }
        }
    }
}
