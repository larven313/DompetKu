package com.sakulokal.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.sakulokal.app.domain.formatter.NominalPolarity

@Composable
fun nominalColorForPolarity(
    polarity: NominalPolarity,
    darkTheme: Boolean = isSystemInDarkTheme()
): Color = when (polarity) {
    NominalPolarity.POSITIVE -> if (darkTheme) NominalPositiveDark else NominalPositiveLight
    NominalPolarity.NEGATIVE -> if (darkTheme) NominalNegativeDark else NominalNegativeLight
    NominalPolarity.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant
}
