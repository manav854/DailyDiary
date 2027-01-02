package com.cosmic.dailydiary.ui

import android.content.Context
import android.net.Uri
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavGraph
import androidx.navigation.NavGraphNavigator
import androidx.navigation.NavHostController
import androidx.navigation.NavOptions
import androidx.navigation.Navigator
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.Mockito
import java.net.URI

class DiaryNavigationTest {

    @Test
    fun resolveTabNavigation_fromEveryOtherTabBackToToday_popsToToday() {
        val otherTabs = listOf(
            DiaryTab.CALENDAR,
            DiaryTab.GOALS,
            DiaryTab.STATS,
            DiaryTab.SETTINGS
        )
        otherTabs.forEach { tab ->
            assertEquals(
                "Expected tapping Today from ${tab.route} to pop directly to Today",
                TabNavigationAction.PopToToday,
                DiaryNavLogic.resolveTabNavigation(tab.route, DiaryTab.TODAY)
            )
        }
        assertEquals(
            TabNavigationAction.PopToToday,
            DiaryNavLogic.resolveTabNavigation(DiaryNavLogic.TRASH_ROUTE, DiaryTab.TODAY)
        )
    }

    @Test
    fun resolveTabNavigation_handlesParameterizedRoutesAndActiveTabResolution() {
        assertEquals(
            listOf("today", "entries", "goals", "stats", "settings"),
            DiaryTab.entries.map { it.route }
        )
        assertEquals("today", DiaryNavLogic.baseRoute("today?date=2026-12-25"))
        assertEquals("entries", DiaryNavLogic.baseRoute("entries?month=2026-12#top"))
        assertEquals(DiaryTab.TODAY, DiaryNavLogic.resolveActiveTab("today?date=2026-12-25"))
        assertEquals(DiaryTab.CALENDAR, DiaryNavLogic.resolveActiveTab("entries"))
        assertEquals(DiaryTab.GOALS, DiaryNavLogic.resolveActiveTab("goals"))
        assertEquals(DiaryTab.STATS, DiaryNavLogic.resolveActiveTab("stats"))
        assertEquals(DiaryTab.SETTINGS, DiaryNavLogic.resolveActiveTab("settings"))
        assertEquals(DiaryTab.SETTINGS, DiaryNavLogic.resolveActiveTab(DiaryNavLogic.TRASH_ROUTE))

        assertEquals(
            TabNavigationAction.PopToToday,
            DiaryNavLogic.resolveTabNavigation("today?date=2026-12-25", DiaryTab.TODAY)
        )
        assertEquals(
            TabNavigationAction.NoOp,
            DiaryNavLogic.resolveTabNavigation(DiaryTab.TODAY.route, DiaryTab.TODAY)
        )
        assertEquals(
            TabNavigationAction.NavigateToTab(DiaryTab.CALENDAR.route),
            DiaryNavLogic.resolveTabNavigation(DiaryTab.TODAY.route, DiaryTab.CALENDAR)
        )
        assertEquals(
            TabNavigationAction.NoOp,
            DiaryNavLogic.resolveTabNavigation(DiaryTab.SETTINGS.route, DiaryTab.SETTINGS)
        )
        assertEquals(
            TabNavigationAction.NavigateToTab(DiaryTab.SETTINGS.route),
            DiaryNavLogic.resolveTabNavigation(DiaryNavLogic.TRASH_ROUTE, DiaryTab.SETTINGS)
        )
    }

    @Test
    fun navHostController_fromEveryTabBackToToday_alwaysReturnsToToday() {
        withFakeUri {
            val navController = createRealTestNavHostController()
            assertEquals(DiaryTab.TODAY.route, navController.currentDestination?.route)

            val otherTabs = listOf(
                DiaryTab.CALENDAR,
                DiaryTab.GOALS,
                DiaryTab.STATS,
                DiaryTab.SETTINGS
            )
            for (tab in otherTabs) {
                DiaryNavLogic.performTabNavigation(navController, tab)
                assertEquals(
                    "Expected navigation to ${tab.route}",
                    tab.route,
                    navController.currentDestination?.route
                )
                assertEquals(tab, DiaryNavLogic.resolveActiveTab(navController.currentDestination?.route))
                assertBackStackMatches(navController, listOf(DiaryTab.TODAY.route, tab.route))

                DiaryNavLogic.performTabNavigation(navController, DiaryTab.TODAY)
                assertEquals(
                    "Expected tapping Today from ${tab.route} to return to Today",
                    DiaryTab.TODAY.route,
                    navController.currentDestination?.route
                )
                assertEquals(
                    DiaryTab.TODAY,
                    DiaryNavLogic.resolveActiveTab(navController.currentDestination?.route)
                )
                assertBackStackMatches(navController, listOf(DiaryTab.TODAY.route))
            }
        }
    }

    @Test
    fun navHostController_complexSequencesAndWriteForDateAndTrash_alwaysReturnToToday() {
        withFakeUri {
            val navController = createRealTestNavHostController()

            // Today -> Settings -> Today -> Settings -> Today (far-left <-> far-right edges)
            repeat(3) {
                DiaryNavLogic.performTabNavigation(navController, DiaryTab.SETTINGS)
                assertEquals(DiaryTab.SETTINGS.route, navController.currentDestination?.route)
                assertEquals(DiaryTab.SETTINGS, DiaryNavLogic.resolveActiveTab(navController.currentDestination?.route))
                assertBackStackMatches(navController, listOf(DiaryTab.TODAY.route, DiaryTab.SETTINGS.route))

                DiaryNavLogic.performTabNavigation(navController, DiaryTab.TODAY)
                assertEquals(DiaryTab.TODAY.route, navController.currentDestination?.route)
                assertEquals(DiaryTab.TODAY, DiaryNavLogic.resolveActiveTab(navController.currentDestination?.route))
                assertBackStackMatches(navController, listOf(DiaryTab.TODAY.route))
            }

            // Today -> Entries -> Stats -> Settings -> Today
            DiaryNavLogic.performTabNavigation(navController, DiaryTab.CALENDAR)
            assertEquals(DiaryTab.CALENDAR.route, navController.currentDestination?.route)
            assertBackStackMatches(navController, listOf(DiaryTab.TODAY.route, DiaryTab.CALENDAR.route))

            DiaryNavLogic.performTabNavigation(navController, DiaryTab.STATS)
            assertEquals(DiaryTab.STATS.route, navController.currentDestination?.route)
            assertBackStackMatches(navController, listOf(DiaryTab.TODAY.route, DiaryTab.STATS.route))

            DiaryNavLogic.performTabNavigation(navController, DiaryTab.SETTINGS)
            assertEquals(DiaryTab.SETTINGS.route, navController.currentDestination?.route)
            assertBackStackMatches(navController, listOf(DiaryTab.TODAY.route, DiaryTab.SETTINGS.route))

            DiaryNavLogic.performTabNavigation(navController, DiaryTab.TODAY)
            assertEquals(DiaryTab.TODAY.route, navController.currentDestination?.route)
            assertBackStackMatches(navController, listOf(DiaryTab.TODAY.route))

            // Entries ("Write for this day") -> Today -> Settings -> Today
            DiaryNavLogic.performTabNavigation(navController, DiaryTab.CALENDAR)
            assertEquals(DiaryTab.CALENDAR.route, navController.currentDestination?.route)
            DiaryNavLogic.performTabNavigation(navController, DiaryTab.TODAY)
            assertEquals(DiaryTab.TODAY.route, navController.currentDestination?.route)
            DiaryNavLogic.performTabNavigation(navController, DiaryTab.SETTINGS)
            assertEquals(DiaryTab.SETTINGS.route, navController.currentDestination?.route)
            DiaryNavLogic.performTabNavigation(navController, DiaryTab.TODAY)
            assertEquals(DiaryTab.TODAY.route, navController.currentDestination?.route)
            assertBackStackMatches(navController, listOf(DiaryTab.TODAY.route))

            // Today -> Settings -> Trash -> Settings and Trash -> Today
            DiaryNavLogic.performTabNavigation(navController, DiaryTab.SETTINGS)
            navController.navigate(DiaryNavLogic.TRASH_ROUTE)
            assertEquals(DiaryNavLogic.TRASH_ROUTE, navController.currentDestination?.route)
            assertEquals(DiaryTab.SETTINGS, DiaryNavLogic.resolveActiveTab(navController.currentDestination?.route))
            DiaryNavLogic.performTabNavigation(navController, DiaryTab.SETTINGS)
            assertEquals(DiaryTab.SETTINGS.route, navController.currentDestination?.route)
            assertBackStackMatches(navController, listOf(DiaryTab.TODAY.route, DiaryTab.SETTINGS.route))

            navController.navigate(DiaryNavLogic.TRASH_ROUTE)
            DiaryNavLogic.performTabNavigation(navController, DiaryTab.TODAY)
            assertEquals(DiaryTab.TODAY.route, navController.currentDestination?.route)
            assertBackStackMatches(navController, listOf(DiaryTab.TODAY.route))

            // Tapping Today while already on Today is a clean no-op with no duplicates
            DiaryNavLogic.performTabNavigation(navController, DiaryTab.TODAY)
            assertEquals(DiaryTab.TODAY.route, navController.currentDestination?.route)
            assertBackStackMatches(navController, listOf(DiaryTab.TODAY.route))

            // Repeated round-trips across all 5 tabs
            repeat(2) {
                for (tab in listOf(
                    DiaryTab.CALENDAR,
                    DiaryTab.GOALS,
                    DiaryTab.STATS,
                    DiaryTab.SETTINGS,
                    DiaryTab.TODAY
                )) {
                    DiaryNavLogic.performTabNavigation(navController, tab)
                    assertEquals(tab.route, navController.currentDestination?.route)
                    assertEquals(tab, DiaryNavLogic.resolveActiveTab(navController.currentDestination?.route))
                }
                assertBackStackMatches(navController, listOf(DiaryTab.TODAY.route))
            }
        }
    }

    @Navigator.Name("composable")
    private class StubComposableNavigator : Navigator<NavDestination>() {
        override fun createDestination(): NavDestination = NavDestination(this)

        override fun navigate(
            entries: List<NavBackStackEntry>,
            navOptions: NavOptions?,
            navigatorExtras: Extras?
        ) {
            entries.forEach { state.push(it) }
        }

        override fun popBackStack(popUpTo: NavBackStackEntry, savedState: Boolean) {
            state.pop(popUpTo, savedState)
        }
    }

    private fun createRealTestNavHostController(): NavHostController {
        val context = Mockito.mock(Context::class.java, Mockito.RETURNS_DEFAULTS)
        Mockito.`when`(context.applicationContext).thenReturn(context)
        val navController = NavHostController(context)
        val composableNavigator = StubComposableNavigator()
        navController.navigatorProvider.addNavigator(composableNavigator)

        val graphNavigator = navController.navigatorProvider.getNavigator(NavGraphNavigator::class.java)
        val graph = NavGraph(graphNavigator).apply {
            setStartDestination(DiaryTab.TODAY.route)
            DiaryTab.entries.forEach { tab ->
                addDestination(composableNavigator.createDestination().apply { route = tab.route })
            }
            addDestination(composableNavigator.createDestination().apply { route = DiaryNavLogic.TRASH_ROUTE })
        }
        navController.graph = graph
        return navController
    }

    private fun assertBackStackMatches(navController: NavController, expectedRoutes: List<String>) {
        val actualRoutes = navController.currentBackStack.value
            .mapNotNull { it.destination.route }
        assertEquals(expectedRoutes, actualRoutes)
    }

    private fun withFakeUri(block: () -> Unit) {
        Mockito.mockStatic(android.os.Looper::class.java).use { looperStatic ->
            val fakeLooper = Mockito.mock(android.os.Looper::class.java)
            Mockito.`when`(fakeLooper.thread).thenReturn(Thread.currentThread())
            looperStatic.`when`<android.os.Looper> { android.os.Looper.getMainLooper() }.thenReturn(fakeLooper)
            looperStatic.`when`<android.os.Looper> { android.os.Looper.myLooper() }.thenReturn(fakeLooper)

            val bundleStores = java.util.WeakHashMap<android.os.Bundle, MutableMap<String, Any?>>()
            Mockito.mockConstruction(android.os.Bundle::class.java) { bundle, _ ->
                val map = mutableMapOf<String, Any?>()
                bundleStores[bundle] = map
                Mockito.doAnswer { inv ->
                    val other = inv.getArgument<android.os.Bundle?>(0)
                    if (other != null) {
                        bundleStores[other]?.let { map.putAll(it) }
                    }
                    null
                }.`when`(bundle).putAll(Mockito.any(android.os.Bundle::class.java))
                Mockito.doAnswer { inv ->
                    map[inv.getArgument(0)] = inv.getArgument(1)
                    null
                }.`when`(bundle).putString(Mockito.anyString(), Mockito.any())
                Mockito.`when`(bundle.getString(Mockito.anyString())).thenAnswer { inv ->
                    map[inv.getArgument<String>(0)] as? String
                }
                Mockito.`when`(bundle.containsKey(Mockito.anyString())).thenAnswer { inv ->
                    map.containsKey(inv.getArgument<String>(0))
                }
                Mockito.`when`(bundle.keySet()).thenAnswer { map.keys.toSet() }
                Mockito.`when`(bundle.isEmpty).thenAnswer { map.isEmpty() }
                Mockito.`when`(bundle.size()).thenAnswer { map.size }
            }.use {
                val intentStores = java.util.WeakHashMap<android.content.Intent, Array<Any?>>()
                Mockito.mockConstruction(android.content.Intent::class.java) { intent, _ ->
                    // [0]=data Uri, [1]=type String, [2]=action String
                    val slot = arrayOfNulls<Any?>(3)
                    intentStores[intent] = slot
                    Mockito.`when`(intent.setDataAndType(Mockito.any(), Mockito.any())).thenAnswer { inv ->
                        slot[0] = inv.getArgument(0)
                        slot[1] = inv.getArgument(1)
                        intent
                    }
                    Mockito.`when`(intent.setData(Mockito.any())).thenAnswer { inv ->
                        slot[0] = inv.getArgument(0)
                        intent
                    }
                    Mockito.`when`(intent.setType(Mockito.any())).thenAnswer { inv ->
                        slot[1] = inv.getArgument(0)
                        intent
                    }
                    Mockito.`when`(intent.setAction(Mockito.any())).thenAnswer { inv ->
                        slot[2] = inv.getArgument(0)
                        intent
                    }
                    Mockito.`when`(intent.data).thenAnswer { slot[0] as? Uri }
                    Mockito.`when`(intent.type).thenAnswer { slot[1] as? String }
                    Mockito.`when`(intent.action).thenAnswer { slot[2] as? String }
                }.use {
                    Mockito.mockStatic(Uri::class.java).use { uriStatic ->
                        uriStatic.`when`<Uri> { Uri.parse(Mockito.anyString()) }.thenAnswer { invocation ->
                            val raw = invocation.getArgument<String>(0)
                            fakeUri(raw)
                        }
                        uriStatic.`when`<String> { Uri.encode(Mockito.anyString()) }.thenAnswer { invocation ->
                            java.net.URLEncoder.encode(invocation.getArgument<String>(0), Charsets.UTF_8.name())
                        }
                        block()
                    }
                }
            }
        }
    }

    private fun fakeUri(raw: String): Uri {
        val uri = Mockito.mock(Uri::class.java)
        val parsed = runCatching { URI(raw) }.getOrNull()
        Mockito.`when`(uri.toString()).thenReturn(raw)
        Mockito.`when`(uri.scheme).thenReturn(parsed?.scheme)
        Mockito.`when`(uri.authority).thenReturn(parsed?.authority)
        Mockito.`when`(uri.host).thenReturn(parsed?.host)
        Mockito.`when`(uri.path).thenReturn(parsed?.path ?: raw)
        Mockito.`when`(uri.encodedPath).thenReturn(parsed?.rawPath ?: raw)
        Mockito.`when`(uri.query).thenReturn(parsed?.query)
        Mockito.`when`(uri.encodedQuery).thenReturn(parsed?.rawQuery)
        Mockito.`when`(uri.fragment).thenReturn(parsed?.fragment)
        Mockito.`when`(uri.queryParameterNames).thenReturn(emptySet())
        Mockito.`when`(uri.pathSegments).thenReturn(
            (parsed?.path ?: raw).split('/').filter { it.isNotEmpty() }
        )
        return uri
    }
}
