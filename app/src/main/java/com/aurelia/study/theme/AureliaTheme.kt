package com.aurelia.study.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import org.koin.androidx.compose.koinViewModel

/** Typography is shared by every theme so switching themes never reflows text. */
val AppTypography = Typography()

/**
 * Root theme for the app. Wraps the entire Compose hierarchy and applies the
 * currently selected palette from [ThemeViewModel].
 */
@Composable
fun AureliaTheme(
    viewModel: ThemeViewModel = koinViewModel(),
    content: @Composable () -> Unit,
) {
    val theme by viewModel.theme.collectAsState()

    MaterialTheme(
        colorScheme = theme.scheme,
        typography = AppTypography,
        content = content,
    )
}
