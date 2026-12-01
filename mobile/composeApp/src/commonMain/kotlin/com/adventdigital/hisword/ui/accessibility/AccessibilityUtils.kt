package com.adventdigital.hisword.ui.accessibility

import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp

/**
 * WCAG 2.1 AA Accessibility helpers for Compose Multiplatform (PS.12).
 */
object AccessibilityUtils {
    /** Ensures minimum 48×48dp touch target per WCAG / Material guidelines. */
    fun Modifier.minTouchTarget(): Modifier = this.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)

    fun Modifier.sectionHeading(): Modifier = this.semantics { heading() }

    fun Modifier.verseSemantics(bookName: String, chapter: Int, verse: Int, isSelected: Boolean = false): Modifier =
        this.semantics {
            contentDescription = "$bookName chapter $chapter verse $verse"
            if (isSelected) stateDescription = "Selected"
        }

    fun Modifier.actionButtonSemantics(label: String): Modifier =
        this.semantics {
            contentDescription = label
            role = Role.Button
        }
}
