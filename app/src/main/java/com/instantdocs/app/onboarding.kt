package com.instantdocs.app

import android.content.Context
import androidx.annotation.DrawableRes
import com.instantdocs.app.ui.icons.AppleSymbols

enum class TourTarget {
    Fab,
    SearchBar,
    CategoryFilter,
    SettingsButton,
}

data class TourStep(
    val target: TourTarget,
    val title: String,
    val body: String,
    @param:DrawableRes val icon: Int,
)

object AppTour {
    val steps: List<TourStep> =
        listOf(
            TourStep(
                target = TourTarget.Fab,
                title = "Add or Quick-Scan",
                body =
                    "Tap + New to scan or import a document. " +
                        "Long press anytime for instant Scan and Upload shortcuts.",
                icon = AppleSymbols.Scanner,
            ),
            TourStep(
                target = TourTarget.SearchBar,
                title = "Search by What It Says",
                body =
                    "Type plain words like diploma, contract, or exam receipt. " +
                        "Offline OCR searches inside every saved file.",
                icon = AppleSymbols.MagnifyingGlass,
            ),
            TourStep(
                target = TourTarget.CategoryFilter,
                title = "Filter by Category",
                body = "Jump straight to Identity, Education, Work, Receipts, or Other documents in one tap.",
                icon = AppleSymbols.DocText,
            ),
            TourStep(
                target = TourTarget.SettingsButton,
                title = "Settings and Replay",
                body = "Manage camera access, adjust your document preferences, or replay this tour anytime.",
                icon = AppleSymbols.Settings,
            ),
        )
}

enum class OnboardingStep {
    Welcome,
    SurveyCategories,
    SurveyInput,
    SurveySetup,
}

data class OnboardingData(
    val onboardingCompleted: Boolean = false,
    val tourCompleted: Boolean = false,
    val preferredCategories: Set<String> = emptySet(),
    val preferredInput: String = "both",
)

fun nextOnboardingStep(current: OnboardingStep): OnboardingStep =
    when (current) {
        OnboardingStep.Welcome -> OnboardingStep.SurveyCategories
        OnboardingStep.SurveyCategories -> OnboardingStep.SurveyInput
        OnboardingStep.SurveyInput -> OnboardingStep.SurveySetup
        OnboardingStep.SurveySetup -> OnboardingStep.SurveySetup
    }

fun previousOnboardingStep(current: OnboardingStep): OnboardingStep =
    when (current) {
        OnboardingStep.Welcome -> OnboardingStep.Welcome
        OnboardingStep.SurveyCategories -> OnboardingStep.Welcome
        OnboardingStep.SurveyInput -> OnboardingStep.SurveyCategories
        OnboardingStep.SurveySetup -> OnboardingStep.SurveyInput
    }

fun nextTourIndex(
    current: Int,
    total: Int = AppTour.steps.size,
): Int? {
    if (total <= 0) return null
    val next = current + 1
    return if (next >= total) null else next
}

fun previousTourIndex(
    current: Int,
    total: Int = AppTour.steps.size,
): Int {
    if (total <= 0) return 0
    return (current - 1).coerceIn(0, total - 1)
}

class OnboardingPrefs(
    context: Context,
) {
    private val prefs =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): OnboardingData =
        OnboardingData(
            onboardingCompleted = prefs.getBoolean(KEY_ONBOARDING_COMPLETED, false),
            tourCompleted = prefs.getBoolean(KEY_TOUR_COMPLETED, false),
            preferredCategories = prefs.getStringSet(KEY_PREFERRED_CATEGORIES, emptySet())?.toSet() ?: emptySet(),
            preferredInput = prefs.getString(KEY_PREFERRED_INPUT, "both") ?: "both",
        )

    fun save(data: OnboardingData) {
        prefs
            .edit()
            .putBoolean(KEY_ONBOARDING_COMPLETED, data.onboardingCompleted)
            .putBoolean(KEY_TOUR_COMPLETED, data.tourCompleted)
            .putStringSet(KEY_PREFERRED_CATEGORIES, data.preferredCategories)
            .putString(KEY_PREFERRED_INPUT, data.preferredInput)
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "instant_docs_prefs"
        const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
        const val KEY_TOUR_COMPLETED = "tour_completed"
        const val KEY_PREFERRED_CATEGORIES = "preferred_categories"
        const val KEY_PREFERRED_INPUT = "preferred_input"
    }
}
