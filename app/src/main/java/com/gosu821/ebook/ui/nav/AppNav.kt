package com.gosu821.ebook.ui.nav

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.gosu821.ebook.content.Lesson
import com.gosu821.ebook.mentor.MentorViewModel
import com.gosu821.ebook.ui.AppViewModel
import com.gosu821.ebook.ui.components.DotIcon
import com.gosu821.ebook.ui.components.DotIconKind
import com.gosu821.ebook.ui.components.Label
import com.gosu821.ebook.ui.screens.GlossaryScreen
import com.gosu821.ebook.ui.screens.LessonScreen
import com.gosu821.ebook.ui.screens.MentorScreen
import com.gosu821.ebook.ui.screens.NotesScreen
import com.gosu821.ebook.ui.screens.OnboardingScreen
import com.gosu821.ebook.ui.screens.RoadmapScreen
import com.gosu821.ebook.ui.screens.SettingsScreen
import com.gosu821.ebook.ui.screens.TodayScreen
import com.gosu821.ebook.ui.theme.N
import kotlinx.coroutines.flow.StateFlow

@Composable
fun <T> StateFlow<T>.collectAsStateCompat(): State<T> = collectAsState()

class AppActions(
    val shareText: (String) -> Unit,
    val shareLesson: (Lesson) -> Unit,
    val token: () -> String?,
    val saveToken: (String) -> Unit,
    val versionName: String,
    val installUpdate: () -> Unit,
    val exportProgress: () -> Unit,
    val onboarded: Boolean,
    val setOnboarded: () -> Unit,
    val setEink: (Boolean) -> Unit,
    val setAutoSync: (Int) -> Unit,
    val openUrl: (String) -> Unit,
    val assist: AssistActions,
    val deepLink: () -> String?,
    val deepLinkHandled: () -> Unit,
)

/** Permissions and switches for the floating assistant (Settings → Trợ lý nổi). */
class AssistActions(
    val canDrawOverlays: () -> Boolean,
    val accessibilityOn: () -> Boolean,
    val bubbleOn: () -> Boolean,
    val openOverlaySettings: () -> Unit,
    val openAccessibilitySettings: () -> Unit,
    val openAppDetails: () -> Unit,
    val startBubble: () -> Unit,
    val stopBubble: () -> Unit,
)

private data class Tab(val route: String, val label: String, val icon: DotIconKind)

private val tabs = listOf(
    Tab("today", "HÔM NAY", DotIconKind.HOME),
    Tab("roadmap", "LỘ TRÌNH", DotIconKind.ROADMAP),
    Tab("notes", "GHI CHÚ", DotIconKind.NOTES),
    Tab("mentor", "MENTOR", DotIconKind.MENTOR),
)

@Composable
fun AppNav(vm: AppViewModel, mentor: MentorViewModel, actions: AppActions) {
    val state by vm.state.collectAsStateCompat()
    val s = state ?: return
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route.orEmpty()
    val link = actions.deepLink()
    LaunchedEffect(link) {
        if (link != null) { nav.navigate(link); actions.deepLinkHandled() }
    }

    fun go(r: String) = nav.navigate(r) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

    Scaffold(
        containerColor = N.Black,
        topBar = {
            if (route != "onboarding") Box(
                Modifier.fillMaxWidth().statusBarsPadding().padding(top = 4.dp, end = 8.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                IconButton(onClick = { nav.navigate("settings") }) {
                    DotIcon(DotIconKind.SETTINGS)
                }
            }
        },
        bottomBar = {
            if (route != "onboarding") NavigationBar(containerColor = N.Black) {
                tabs.forEach { t ->
                    val selected = route.startsWith(t.route)
                    NavigationBarItem(
                        selected = selected,
                        onClick = { go(t.route) },
                        icon = { DotIcon(t.icon, color = if (selected) N.White else N.Grey) },
                        label = { Label(t.label, color = if (selected) N.White else N.Grey) },
                        colors = NavigationBarItemDefaults.colors(indicatorColor = N.Black),
                    )
                }
            }
        },
    ) { pad ->
        NavHost(nav, startDestination = if (actions.onboarded) "today" else "onboarding", modifier = Modifier.fillMaxSize().padding(pad)) {
            composable("onboarding") {
                OnboardingScreen(
                    onAddAi = { actions.setOnboarded(); nav.navigate("settings") { popUpTo("onboarding") { inclusive = true } } },
                    onStart = { actions.setOnboarded(); nav.navigate("today") { popUpTo("onboarding") { inclusive = true } } },
                )
            }
            composable("today") {
                TodayScreen(s, vm, openLesson = { nav.navigate("lesson/$it") }, openMentor = { id -> nav.navigate(if (id != null) "mentor?lesson=$id" else "mentor") })
            }
            composable("roadmap") { RoadmapScreen(s, vm) { nav.navigate("lesson/$it") } }
            composable("notes") { NotesScreen(s, openLesson = { nav.navigate("lesson/$it") }, openGlossary = { nav.navigate("glossary") }, openUrl = actions.openUrl) }
            composable("glossary") { GlossaryScreen(s) }
            composable("lesson/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) { back ->
                val lesson = s.content.lessons[back.arguments?.getString("id")]
                val appCtx = androidx.compose.ui.platform.LocalContext.current.applicationContext
                // The floating assistant follows the lesson opened in the app.
                LaunchedEffect(lesson?.id) {
                    lesson?.let { appCtx.getSharedPreferences("assist", 0).edit().putString("viewing", it.id).apply() }
                }
                if (lesson == null) Text("Không tìm thấy bài.", Modifier.padding(20.dp))
                else LessonScreen(lesson, s, vm, openMentor = { nav.navigate("mentor?lesson=$it") }, shareToApp = actions.shareLesson, openUrl = actions.openUrl)
            }
            composable(
                "mentor?lesson={lesson}&q={q}",
                arguments = listOf(
                    navArgument("lesson") { type = NavType.StringType; nullable = true; defaultValue = null },
                    navArgument("q") { type = NavType.StringType; nullable = true; defaultValue = null },
                ),
            ) { back ->
                MentorScreen(
                    s, mentor, back.arguments?.getString("lesson")?.takeIf { it.isNotEmpty() }, actions.shareText,
                    initialQuestion = back.arguments?.getString("q"),
                ) { nav.navigate("settings") }
            }
            composable("settings") {
                SettingsScreen(
                    s, vm, mentor, actions.token(), actions.saveToken, actions.versionName,
                    actions.installUpdate, actions.exportProgress, actions.setEink, actions.setAutoSync, actions.assist,
                )
            }
        }
    }
}
