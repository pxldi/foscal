package app.foscal.ui.home

import app.foscal.core.data.FakePreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StartViewTest {

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `no view is chosen before the settings are read`() {
        assertNull(BehaviourViewModel(FakePreferences()).state.value.resolvedStartView)
    }

    @Test
    fun `the last used view opens again`() = runTest {
        val prefs = FakePreferences()
        prefs.setLastUsedView(CalendarView.Week.name)
        val opened = BehaviourViewModel(prefs).state.first { it.loaded }.resolvedStartView
        assertEquals(CalendarView.Week, opened)
    }

    @Test
    fun `a chosen start view wins over the last used one`() = runTest {
        val prefs = FakePreferences()
        prefs.setLastUsedView(CalendarView.Week.name)
        prefs.setStartView(CalendarView.Agenda.name)
        val opened = BehaviourViewModel(prefs).state.first { it.loaded }.resolvedStartView
        assertEquals(CalendarView.Agenda, opened)
    }
}
