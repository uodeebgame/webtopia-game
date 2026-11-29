package com.example.ui.util

import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

object HapticHelper {
    fun perform(
        hapticFeedback: HapticFeedback,
        enabled: Boolean,
        type: HapticFeedbackType = HapticFeedbackType.TextHandleMove
    ) {
        if (!enabled) return
        try {
            hapticFeedback.performHapticFeedback(type)
        } catch (_: Throwable) {
            // Safe no-op on devices/tests without haptic hardware
        }
    }
}
