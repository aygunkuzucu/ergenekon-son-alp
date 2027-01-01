package com.example.ergenekon.model

import androidx.compose.runtime.Immutable

/**
 * Player-selectable virtual joystick size presets.
 * NORMAL (1.0f) preserves exact Phase 24 default sizing.
 */
enum class JoystickSizePreset(
    val code: String,
    val scaleFactor: Float,
) {
    SMALL("small", 0.86f),
    NORMAL("normal", 1.00f),
    LARGE("large", 1.18f);

    companion object {
        fun fromCode(raw: String?): JoystickSizePreset =
            entries.firstOrNull { it.code.equals(raw?.trim(), ignoreCase = true) } ?: NORMAL
    }
}

/**
 * Horizontal anchor side for customizable touch controls.
 */
enum class ControlSide(val code: String) {
    LEFT("left"),
    RIGHT("right");

    companion object {
        fun fromCode(raw: String?): ControlSide =
            entries.firstOrNull { it.code.equals(raw?.trim(), ignoreCase = true) } ?: LEFT
    }
}

/**
 * Persisted player preferences for touch controls.
 * Defaults match the exact Phase 24 layout (NORMAL size, 1.0 opacity, LEFT joystick, RIGHT skill).
 */
@Immutable
data class ControlPreferences(
    val joystickSize: JoystickSizePreset = JoystickSizePreset.NORMAL,
    val joystickOpacity: Float = DEFAULT_JOYSTICK_OPACITY,
    val joystickSide: ControlSide = ControlSide.LEFT,
    val skillButtonSide: ControlSide = ControlSide.RIGHT,
) {
    fun sanitized(): ControlPreferences {
        val safeOpacity = if (joystickOpacity.isFinite()) {
            joystickOpacity.coerceIn(MIN_JOYSTICK_OPACITY, MAX_JOYSTICK_OPACITY)
        } else {
            DEFAULT_JOYSTICK_OPACITY
        }
        return copy(joystickOpacity = safeOpacity)
    }

    companion object {
        const val MIN_JOYSTICK_OPACITY = 0.35f
        const val MAX_JOYSTICK_OPACITY = 1.0f
        const val DEFAULT_JOYSTICK_OPACITY = 1.0f
        val DEFAULT = ControlPreferences()
    }
}

/**
 * Resolved adaptive geometry (in dp) for the virtual joystick and active skill button.
 * Pure Kotlin so both Compose UI and Robolectric tests share the exact same single source of truth.
 */
@Immutable
data class ResolvedControlLayout(
    val joystickSizeDp: Float,
    val skillSizeDp: Float,
    val sidePadDp: Float,
    val bottomPadDp: Float,
    val joystickSide: ControlSide,
    val skillButtonSide: ControlSide,
    val joystickBottomOffsetDp: Float,
    val skillBottomOffsetDp: Float,
) {
    val isSameSideStacked: Boolean get() = joystickSide == skillButtonSide
    val joystickAlpha: Float get() = 1f
}

fun resolveControlLayout(
    viewportWidthDp: Float,
    preferences: ControlPreferences,
): ResolvedControlLayout {
    val prefs = preferences.sanitized()
    val safeWidth = if (viewportWidthDp.isFinite() && viewportWidthDp > 0f) viewportWidthDp else 412f
    val isCompactWidth = safeWidth < 360f
    val isWideWidth = safeWidth >= 600f

    // Phase 28 ergonomics: ~20-22% larger joystick base while preserving active skill size.
    val baseJoystickDp = when {
        isCompactWidth -> 170f
        isWideWidth -> 220f
        else -> 198f
    }
    val baseSkillDp = when {
        isCompactWidth -> 60f
        isWideWidth -> 74f
        else -> 68f
    }
    val sidePadDp = if (isCompactWidth) 12f else 18f
    val bottomPadDp = if (isCompactWidth) 14f else 18f

    // Clamp scaled joystick size so it stays thumb-friendly while keeping >= 32dp clearance to the skill button.
    val maxAllowedJoystick = if (prefs.joystickSide == prefs.skillButtonSide) {
        (safeWidth * 0.56f).coerceAtLeast(108f)
    } else {
        (safeWidth - baseSkillDp - sidePadDp * 2f - 4f - 32f).coerceAtLeast(108f)
    }
    val scaledJoystickDp = (baseJoystickDp * prefs.joystickSize.scaleFactor)
        .coerceIn(108f, minOf(256f, maxAllowedJoystick))

    val skillSizeDp = baseSkillDp.coerceAtLeast(56f)

    // When both controls share one side, stack the active skill cleanly above the joystick.
    val sameSide = prefs.joystickSide == prefs.skillButtonSide
    val joystickBottomOffset = bottomPadDp
    val skillBottomOffset = if (sameSide) {
        bottomPadDp + scaledJoystickDp + 12f
    } else {
        bottomPadDp + 4f
    }

    return ResolvedControlLayout(
        joystickSizeDp = scaledJoystickDp,
        skillSizeDp = skillSizeDp,
        sidePadDp = sidePadDp,
        bottomPadDp = bottomPadDp,
        joystickSide = prefs.joystickSide,
        skillButtonSide = prefs.skillButtonSide,
        joystickBottomOffsetDp = joystickBottomOffset,
        skillBottomOffsetDp = skillBottomOffset,
    )
}

/**
 * UI element subtly highlighted during a contextual onboarding tutorial step.
 */
enum class TutorialHighlightTarget {
    NONE,
    JOYSTICK,
    XP_BAR,
    LEVEL_UP,
    SKILL_BUTTON,
    BOSS_BAR,
    CHEST_REWARD,
}

/**
 * Ordered 8-step ancient Turkic first-run onboarding tutorial.
 */
enum class TutorialStep(
    val index: Int,
    val highlightTarget: TutorialHighlightTarget,
) {
    WELCOME(0, TutorialHighlightTarget.NONE),
    MOVE_JOYSTICK(1, TutorialHighlightTarget.JOYSTICK),
    AUTO_ATTACK(2, TutorialHighlightTarget.NONE),
    XP_CRYSTALS(3, TutorialHighlightTarget.XP_BAR),
    LEVEL_UP_SELECTION(4, TutorialHighlightTarget.LEVEL_UP),
    CLASS_ABILITY(5, TutorialHighlightTarget.SKILL_BUTTON),
    BOSS_WARNINGS(6, TutorialHighlightTarget.BOSS_BAR),
    CHESTS_EVOLUTIONS(7, TutorialHighlightTarget.CHEST_REWARD);

    companion object {
        val totalSteps: Int get() = entries.size

        fun fromIndex(index: Int): TutorialStep =
            entries.getOrElse(index.coerceIn(0, entries.lastIndex)) { WELCOME }
    }
}

/**
 * Immutable runtime state of the contextual onboarding tutorial.
 */
@Immutable
data class TutorialStateSnapshot(
    val active: Boolean = false,
    val stepIndex: Int = 0,
    val isReplay: Boolean = false,
    val completed: Boolean = false,
) {
    val currentStep: TutorialStep get() = TutorialStep.fromIndex(stepIndex)
    val totalSteps: Int get() = TutorialStep.totalSteps
    val isLastStep: Boolean get() = stepIndex >= TutorialStep.entries.lastIndex
    val highlightTarget: TutorialHighlightTarget
        get() = if (active) currentStep.highlightTarget else TutorialHighlightTarget.NONE
}
