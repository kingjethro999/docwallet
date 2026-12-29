package com.instantdocs.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingFlowTest {
    @Test
    fun onboardingStepProgressesForwardAndClampsAtEnd() {
        assertEquals(OnboardingStep.SurveyCategories, nextOnboardingStep(OnboardingStep.Welcome))
        assertEquals(OnboardingStep.SurveyInput, nextOnboardingStep(OnboardingStep.SurveyCategories))
        assertEquals(OnboardingStep.SurveySetup, nextOnboardingStep(OnboardingStep.SurveyInput))
        assertEquals(OnboardingStep.SurveySetup, nextOnboardingStep(OnboardingStep.SurveySetup))
    }

    @Test
    fun onboardingStepGoesBackAndClampsAtStart() {
        assertEquals(OnboardingStep.Welcome, previousOnboardingStep(OnboardingStep.Welcome))
        assertEquals(OnboardingStep.Welcome, previousOnboardingStep(OnboardingStep.SurveyCategories))
        assertEquals(OnboardingStep.SurveyCategories, previousOnboardingStep(OnboardingStep.SurveyInput))
        assertEquals(OnboardingStep.SurveyInput, previousOnboardingStep(OnboardingStep.SurveySetup))
    }

    @Test
    fun tourStepsCoverAllFourPrimaryTargets() {
        val targets = AppTour.steps.map { it.target }
        assertEquals(4, AppTour.steps.size)
        assertEquals(
            listOf(
                TourTarget.Fab,
                TourTarget.SearchBar,
                TourTarget.CategoryFilter,
                TourTarget.SettingsButton,
            ),
            targets,
        )
        assertTrue(AppTour.steps.all { it.title.isNotBlank() && it.body.isNotBlank() })
    }

    @Test
    fun tourIndexAdvancesAndEndsAtNull() {
        assertEquals(1, nextTourIndex(0))
        assertEquals(2, nextTourIndex(1))
        assertEquals(3, nextTourIndex(2))
        assertNull(nextTourIndex(3))
        assertNull(nextTourIndex(0, total = 0))
    }

    @Test
    fun tourIndexGoesBackAndClampsAtZero() {
        assertEquals(0, previousTourIndex(0))
        assertEquals(0, previousTourIndex(1))
        assertEquals(2, previousTourIndex(3))
        assertEquals(0, previousTourIndex(2, total = 0))
    }

    @Test
    fun defaultOnboardingDataStartsIncomplete() {
        val data = OnboardingData()
        assertFalse(data.onboardingCompleted)
        assertFalse(data.tourCompleted)
        assertTrue(data.preferredCategories.isEmpty())
        assertEquals("both", data.preferredInput)
    }
}
