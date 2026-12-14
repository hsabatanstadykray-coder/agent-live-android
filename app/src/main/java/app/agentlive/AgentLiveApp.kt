package app.agentlive

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import app.agentlive.ui.components.AgentMark
import app.agentlive.ui.screens.ChatScreen
import app.agentlive.ui.screens.ConversationsScreen
import app.agentlive.ui.screens.SettingsScreen
import app.agentlive.ui.screens.WelcomeScreen
import app.agentlive.ui.theme.AgentBg
import app.agentlive.ui.theme.AgentLiveTheme
import app.agentlive.ui.theme.AgentMint
import app.agentlive.ui.theme.AgentViolet
import kotlinx.coroutines.delay

@Composable
fun AgentLiveApp(viewModel: AgentViewModel = viewModel()) {
    var showSplash by rememberSaveable { mutableStateOf(true) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val loggedIn = viewModel.session.jwt.isNotBlank()

    LaunchedEffect(Unit) {
        delay(1050)
        showSplash = false
    }

    val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
    val isDark = when (viewModel.themeMode) {
        app.agentlive.data.ThemeMode.DARK -> true
        app.agentlive.data.ThemeMode.LIGHT -> false
        app.agentlive.data.ThemeMode.SYSTEM -> systemDark
    }
    ApplySystemBars(dark = isDark || showSplash)

    LaunchedEffect(viewModel.errorText) {
        viewModel.errorText?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearError()
        }
    }
    LaunchedEffect(viewModel.noticeText) {
        viewModel.noticeText?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearNotice()
        }
    }

    BackHandler(enabled = showSettings) { showSettings = false }
    BackHandler(enabled = !showSettings && loggedIn && viewModel.currentConversation != null) {
        viewModel.closeConversation()
    }

    AgentLiveTheme(mode = viewModel.themeMode) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Crossfade(targetState = showSplash, animationSpec = tween(360), label = "splash") { splash ->
                if (splash) {
                    AgentSplash()
                } else {
                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHostState) }
                    ) { padding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(padding)
                        ) {
                            when {
                                !loggedIn -> WelcomeScreen(viewModel)
                                showSettings -> SettingsScreen(
                                    viewModel = viewModel,
                                    onBack = { showSettings = false },
                                    onLoggedOut = {
                                        showSettings = false
                                        viewModel.logout()
                                    }
                                )
                                viewModel.currentConversation != null -> ChatScreen(
                                    viewModel = viewModel,
                                    onBack = { viewModel.closeConversation() },
                                    onOpenSettings = { showSettings = true }
                                )
                                else -> ConversationsScreen(
                                    viewModel = viewModel,
                                    onOpenSettings = { showSettings = true }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AgentSplash() {
    val logoScale = remember { Animatable(0.74f) }
    val logoAlpha = remember { Animatable(0f) }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        logoAlpha.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
        logoScale.animateTo(1f, tween(680, easing = FastOutSlowInEasing))
        progress.animateTo(1f, tween(980, easing = FastOutSlowInEasing))
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF070B14), AgentBg, Color(0xFF071712))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawGlow(Offset(size.width * 0.50f, size.height * 0.38f), size.minDimension * 0.60f, AgentViolet)
            drawGlow(Offset(size.width * 0.82f, size.height * 0.76f), size.minDimension * 0.38f, AgentMint)
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 32.dp)
        ) {
            Box(modifier = Modifier.size(136.dp), contentAlignment = Alignment.Center) {
                AgentMark(
                    size = 112.dp,
                    corner = 34.dp,
                    modifier = Modifier.graphicsLayer {
                        scaleX = logoScale.value
                        scaleY = logoScale.value
                        alpha = logoAlpha.value
                    }
                )
            }
            Spacer(Modifier.height(26.dp))
            Text(
                text = "Agent Live",
                color = Color(0xFFF6F8FE),
                fontSize = 35.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.2.sp
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "كل خطوة لدى الوكيل، أمام عينيك",
                color = Color(0xFFA9B2C6),
                fontSize = 15.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(42.dp))
            LinearProgressIndicator(
                progress = { progress.value.coerceIn(0f, 1f) },
                modifier = Modifier.size(width = 138.dp, height = 3.dp),
                color = AgentMint,
                trackColor = Color.White.copy(alpha = 0.08f)
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "بث مباشر · أدوات · ملفات · وضع ليلي",
                color = Color(0xFF6F788D),
                fontSize = 11.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

private fun DrawScope.drawGlow(center: Offset, radius: Float, color: Color) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(color.copy(alpha = 0.22f), Color.Transparent),
            center = center,
            radius = radius
        ),
        radius = radius,
        center = center
    )
}

@Composable
private fun ApplySystemBars(dark: Boolean) {
    val view = LocalView.current
    SideEffect {
        val activity = view.context as? Activity ?: return@SideEffect
        val controller = WindowCompat.getInsetsController(activity.window, view)
        controller.isAppearanceLightStatusBars = !dark
        controller.isAppearanceLightNavigationBars = !dark
    }
}
