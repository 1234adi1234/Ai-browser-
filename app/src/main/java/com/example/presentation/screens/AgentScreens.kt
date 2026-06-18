package com.example.presentation.screens

import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.rememberAsyncImagePainter
import com.example.domain.agent.AgentExecutionEngine
import com.example.domain.models.AgentSettings
import com.example.domain.models.AgentStep
import com.example.domain.models.WorkflowRun
import com.example.presentation.viewmodel.BrowserAgentViewModel
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

// --- SCREEN ROTATION / TAB SELECTION ENUM ---
enum class AppTab(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    DASHBOARD("Dashboard", Icons.Default.Home),
    BROWSER("AI Browser", Icons.Default.PlayArrow),
    HISTORY("History", Icons.Default.List),
    SETTINGS("Settings", Icons.Default.Settings)
}

enum class SplitLayoutMode {
    NONE,
    VERTICAL,
    HORIZONTAL
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentAppMainView(viewModel: BrowserAgentViewModel) {
    var activeTab by remember { mutableStateOf(AppTab.DASHBOARD) }
    val context = LocalContext.current

    val runIdState by viewModel.currentRunId.collectAsStateWithLifecycle()
    val engineState by viewModel.engineStatus.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = "AI Logo",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text(
                            text = "AIBrowser Agent",
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                    }
                },
                actions = {
                    if (engineState is AgentExecutionEngine.EngineStatus.Running) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .size(24.dp)
                                .padding(end = 8.dp),
                            strokeWidth = 2.5.dp
                        )
                        Text(
                            text = "Running...",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(end = 16.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp)
                )
            )
        },
        bottomBar = {
            NavigationBar(
                windowInsets = WindowInsets.navigationBars
            ) {
                AppTab.values().forEach { tab ->
                    NavigationBarItem(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        icon = { Icon(imageVector = tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                        modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                    )
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (activeTab) {
                AppTab.DASHBOARD -> DashboardScreen(
                    viewModel = viewModel,
                    navigateToBrowser = { activeTab = AppTab.BROWSER }
                )
                AppTab.BROWSER -> BrowserScreen(viewModel = viewModel)
                AppTab.HISTORY -> HistoryScreen(viewModel = viewModel)
                AppTab.SETTINGS -> SettingsScreen(viewModel = viewModel)
            }
        }
    }
}

// ==========================================
// 1. DASHBOARD SCREEN
// ==========================================
@Composable
fun DashboardScreen(
    viewModel: BrowserAgentViewModel,
    navigateToBrowser: () -> Unit
) {
    val objectiveInput by viewModel.objectiveInput.collectAsStateWithLifecycle()
    val engineState by viewModel.engineStatus.collectAsStateWithLifecycle()
    val isRunning = engineState is AgentExecutionEngine.EngineStatus.Running
    val context = LocalContext.current

    val suggestions = listOf(
        "Search Wikipedia for 'Generative Artificial Intelligence' and click on the first link.",
        "Go to news.ycombinator.com, click on the first story, and scroll down.",
        "Open google.com and search for the latest tech news feeds."
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero / Visual Rich section
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Autonomous Browser Automation",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Provide a high-level task, and the AI agent will automatically plan steps, browse pages, click elements, fill input forms, and fetch output logs in real-time.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    )
                }
            }
        }

        // Objective Inputs Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Configure Goal Objective",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = objectiveInput,
                        onValueChange = { viewModel.updateObjective(it) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                            .testTag("objective_text_input"),
                        placeholder = { Text("What would you like the browser agent to do?") },
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (objectiveInput.isNotBlank()) {
                                    viewModel.startAutomationRun(objectiveInput)
                                    navigateToBrowser()
                                } else {
                                    Toast.makeText(context, "Please enter an objective first!", Toast.LENGTH_SHORT).show()
                                }
                            },
                            enabled = !isRunning && objectiveInput.isNotBlank(),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("start_btn"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = "Run")
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Run Agent")
                        }

                        if (isRunning) {
                            Button(
                                onClick = { viewModel.cancelActiveAutomation() },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("cancel_btn"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Stop")
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Cancel")
                            }
                        }
                    }
                }
            }
        }

        // Suggestions Box
        item {
            Column {
                Text(
                    text = "Suggested Workflows",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                suggestions.forEach { prompt ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .clickable { viewModel.updateObjective(prompt) },
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = "Lightbulb",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = prompt,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// 2. AI BROWSER SCREEN
// ==========================================
@Composable
fun BrowserScreen(viewModel: BrowserAgentViewModel) {
    val currentUrl by viewModel.browserController.currentUrl.collectAsStateWithLifecycle()
    val isLoading by viewModel.browserController.isLoading.collectAsStateWithLifecycle()
    val displayTitle by viewModel.browserController.pageTitle.collectAsStateWithLifecycle()
    val tabs by viewModel.browserController.tabs.collectAsStateWithLifecycle()
    val activeTabIdx by viewModel.browserController.activeTabIdx.collectAsStateWithLifecycle()

    val engineState by viewModel.engineStatus.collectAsStateWithLifecycle()
    val activeRunId by viewModel.currentRunId.collectAsStateWithLifecycle()

    var showCommandPalette by remember { mutableStateOf(false) }
    var showTerminalDrawer by remember { mutableStateOf(true) }
    var splitMode by remember { mutableStateOf(SplitLayoutMode.HORIZONTAL) }

    val context = LocalContext.current

    Column(modifier = Modifier.fillMaxSize()) {
        // Tabs Layout
        ScrollableTabRow(
            selectedTabIndex = activeTabIdx,
            edgePadding = 8.dp,
            containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(1.dp)
        ) {
            tabs.forEachIndexed { index, url ->
                Tab(
                    selected = activeTabIdx == index,
                    onClick = { viewModel.browserController.switchTab(index) },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (url.length > 15) url.substring(12, 22) + "..." else url,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (tabs.size > 1) {
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Close",
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clickable { viewModel.browserController.closeTab(index) }
                                )
                            }
                        }
                    }
                )
            }
            // Add tab button
            IconButton(onClick = { viewModel.browserController.addNewTab() }) {
                Icon(Icons.Default.Add, contentDescription = "Add Tab")
            }
        }

        // Toolbar Layout
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceColorAtElevation(2.dp))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(onClick = { viewModel.browserController.navigateBack() }) {
                Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "Back")
            }
            IconButton(onClick = { viewModel.browserController.navigateForward() }) {
                Icon(Icons.Default.KeyboardArrowRight, contentDescription = "Forward")
            }
            IconButton(onClick = { viewModel.browserController.refreshPage() }) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh")
            }

            // Url text field
            var urlFieldInput by remember(currentUrl) { mutableStateOf(currentUrl) }
            OutlinedTextField(
                value = urlFieldInput,
                onValueChange = { urlFieldInput = it },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("browser_url_input"),
                textStyle = LocalTextStyle.current.copy(fontSize = 13.sp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                singleLine = true,
                trailingIcon = {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    }
                },
                placeholder = { Text("https://www.google.com") },
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                )
            )

            IconButton(onClick = { viewModel.browserController.loadUrl(urlFieldInput) }) {
                Icon(Icons.Default.Send, contentDescription = "Go", tint = MaterialTheme.colorScheme.primary)
            }

            IconButton(
                onClick = { showCommandPalette = true },
                modifier = Modifier.testTag("palette_btn")
            ) {
                Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Manual Tools", tint = MaterialTheme.colorScheme.secondary)
            }

            Row(
                modifier = Modifier.padding(start = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { splitMode = SplitLayoutMode.NONE },
                    modifier = Modifier.size(32.dp).testTag("btn_mode_none")
                ) {
                    Icon(
                        imageVector = Icons.Default.Fullscreen,
                        contentDescription = "Full Screen",
                        tint = if (splitMode == SplitLayoutMode.NONE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = { splitMode = SplitLayoutMode.VERTICAL },
                    modifier = Modifier.size(32.dp).testTag("btn_mode_vertical")
                ) {
                    Icon(
                        imageVector = Icons.Default.HorizontalSplit,
                        contentDescription = "Vertical Split",
                        tint = if (splitMode == SplitLayoutMode.VERTICAL) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = { splitMode = SplitLayoutMode.HORIZONTAL },
                    modifier = Modifier.size(32.dp).testTag("btn_mode_horizontal")
                ) {
                    Icon(
                        imageVector = Icons.Default.VerticalSplit,
                        contentDescription = "Side-by-Side Split",
                        tint = if (splitMode == SplitLayoutMode.HORIZONTAL) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Natural Language Autopilot Bar (Prominent prompt field at the top of the browser screen)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            tonalElevation = 1.dp,
            color = MaterialTheme.colorScheme.surfaceColorAtElevation(1.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val isRunning = engineState is AgentExecutionEngine.EngineStatus.Running
                val objectiveInput by viewModel.objectiveInput.collectAsStateWithLifecycle()

                OutlinedTextField(
                    value = objectiveInput,
                    onValueChange = { viewModel.updateObjective(it) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("browser_autopilot_input"),
                    placeholder = { Text("What natural language task should the AI do?", fontSize = 13.sp) },
                    textStyle = LocalTextStyle.current.copy(fontSize = 13.sp),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Autopilot",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    )
                )

                if (isRunning) {
                    Button(
                        onClick = { viewModel.cancelActiveAutomation() },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("browser_autopilot_cancel_btn"),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Cancel running task", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Stop", fontSize = 13.sp)
                    }
                } else {
                    Button(
                        onClick = {
                            if (objectiveInput.trim().isNotBlank()) {
                                viewModel.startAutomationRun(objectiveInput)
                            } else {
                                Toast.makeText(context, "Please enter an objective first!", Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("browser_autopilot_run_btn"),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Run task", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Run", fontSize = 13.sp)
                    }
                }
            }
        }

        when (splitMode) {
            SplitLayoutMode.NONE -> {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Real WebView Component
                    AndroidBrowserWebView(
                        url = currentUrl,
                        controller = viewModel.browserController,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Overlapping AI Terminal Drawer
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showTerminalDrawer,
                        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                    ) {
                        TerminalOverlayLayout(
                            engineState = engineState,
                            activeRunId = activeRunId,
                            viewModel = viewModel,
                            modifier = Modifier.fillMaxWidth().height(260.dp),
                            onClose = { showTerminalDrawer = false }
                        )
                    }

                    if (!showTerminalDrawer) {
                        FloatingActionButton(
                            onClick = { showTerminalDrawer = true },
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(16.dp)
                                .testTag("toggle_terminal"),
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Icon(Icons.Default.Build, contentDescription = "Open Terminal")
                        }
                    }
                }
            }
            SplitLayoutMode.VERTICAL -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.weight(0.55f).fillMaxWidth()) {
                        AndroidBrowserWebView(
                            url = currentUrl,
                            controller = viewModel.browserController,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(0.45f)
                            .fillMaxWidth()
                            .border(width = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        TerminalOverlayLayout(
                            engineState = engineState,
                            activeRunId = activeRunId,
                            viewModel = viewModel,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
            SplitLayoutMode.HORIZONTAL -> {
                Row(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.weight(0.45f).fillMaxHeight()) {
                        AndroidBrowserWebView(
                            url = currentUrl,
                            controller = viewModel.browserController,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(0.55f)
                            .fillMaxHeight()
                            .border(width = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        TerminalOverlayLayout(
                            engineState = engineState,
                            activeRunId = activeRunId,
                            viewModel = viewModel,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }

    // Command Palette Dialog Component
    if (showCommandPalette) {
        CommandPaletteDialog(
            onDismiss = { showCommandPalette = false },
            viewModel = viewModel
        )
    }
}

@Composable
fun AndroidBrowserWebView(
    url: String,
    controller: com.example.domain.browser.BrowserController,
    modifier: Modifier = Modifier
) {
    AndroidView(
        factory = { context ->
            WebView(context).apply {
                layoutParams = android.view.ViewGroup.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT
                )

                // Safe system settings
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.databaseEnabled = true
                settings.setSupportMultipleWindows(false)
                settings.loadWithOverviewMode = true
                settings.useWideViewPort = true
                settings.userAgentString = "Mozilla/5.0 (Linux; Android 10; Mobile) AI Browser Automation/1.0"

                webViewClient = object : WebViewClient() {
                    override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                        super.onPageStarted(view, url, favicon)
                        controller.updateLoading(true)
                        if (url != null) controller.updateUrl(url)
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        controller.updateLoading(false)
                        if (url != null) controller.updateUrl(url)
                        view?.title?.let { controller.updateTitle(it) }
                    }

                    override fun shouldOverrideUrlLoading(view: WebView?, request: android.webkit.WebResourceRequest?): Boolean {
                        val requestUrl = request?.url?.toString()
                        if (requestUrl != null) {
                            view?.loadUrl(requestUrl)
                            controller.updateUrl(requestUrl)
                        }
                        return true
                    }
                }

                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                        super.onProgressChanged(view, newProgress)
                        controller.updateLoading(newProgress < 100)
                    }

                    override fun onReceivedTitle(view: WebView?, title: String?) {
                        super.onReceivedTitle(view, title)
                        if (title != null) controller.updateTitle(title)
                    }
                }

                setDownloadListener { url, userAgent, contentDisposition, mimetype, contentLength ->
                    val fileName = url.substringAfterLast("/")
                    controller.logDownload(fileName)
                    Toast.makeText(context, "Completed download: $fileName", Toast.LENGTH_SHORT).show()
                }

                controller.bindWebView(this)
                loadUrl(url)
            }
        },
        update = { webView ->
            // Active url synchronization if needed
        },
        modifier = modifier,
        onRelease = {
            controller.unbindWebView()
        }
    )
}

@Composable
fun TerminalOverlayLayout(
    engineState: AgentExecutionEngine.EngineStatus,
    activeRunId: Long?,
    viewModel: BrowserAgentViewModel,
    modifier: Modifier = Modifier,
    onClose: (() -> Unit)? = null
) {
    val steps = if (activeRunId != null) {
        viewModel.getStepsForRun(activeRunId).collectAsStateWithLifecycle(emptyList()).value
    } else emptyList()

    Card(
        modifier = modifier,
        shape = if (onClose != null) RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp) else RoundedCornerShape(0.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF0F172A) // Dark dark slate
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(
                                if (engineState is AgentExecutionEngine.EngineStatus.Running) Color(0xFFEF4444)
                                else if (engineState is AgentExecutionEngine.EngineStatus.Success) Color(0xFF10B981)
                                else Color(0xFF64748B)
                            )
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "AI Agent Live Console",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (engineState is AgentExecutionEngine.EngineStatus.Running) {
                        IconButton(onClick = { viewModel.cancelActiveAutomation() }, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Cancel", tint = Color.Red, modifier = Modifier.size(18.dp))
                        }
                    }
                    if (onClose != null) {
                        IconButton(onClick = onClose, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Minimize", tint = Color.LightGray, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            Divider(color = Color.DarkGray, modifier = Modifier.padding(vertical = 8.dp))

            // Console text / Steps listing
            Box(modifier = Modifier.weight(1f)) {
                if (steps.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = when (engineState) {
                                is AgentExecutionEngine.EngineStatus.Idle -> "Terminal is idle. Trigger an objective from the Dashboard tab."
                                is AgentExecutionEngine.EngineStatus.Running -> "Engine analyzing... Fetching next AI step..."
                                else -> "Engine status: $engineState"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF94A3B8),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        reverseLayout = true
                    ) {
                        // Show steps newest first inside active reverse layout list
                        items(steps.reversed()) { step ->
                            TerminalStepItem(step = step)
                        }
                    }
                }
            }

            // Footer state indicator
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                shape = RoundedCornerShape(4.dp),
                color = Color(0xFF1E293B)
            ) {
                Text(
                    text = when (engineState) {
                        is AgentExecutionEngine.EngineStatus.Running -> ">> Step ${engineState.step}: ${engineState.description}"
                        is AgentExecutionEngine.EngineStatus.Success -> ">> SUCCESS: ${engineState.summary}"
                        is AgentExecutionEngine.EngineStatus.Failure -> ">> ERROR: ${engineState.error}"
                        is AgentExecutionEngine.EngineStatus.Cancelled -> ">> Process cancelled by user request."
                        is AgentExecutionEngine.EngineStatus.Idle -> ">> Idle. Waiting for instructions..."
                    },
                    modifier = Modifier.padding(6.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = when (engineState) {
                        is AgentExecutionEngine.EngineStatus.Running -> Color(0xFF38BDF8)
                        is AgentExecutionEngine.EngineStatus.Success -> Color(0xFF34D399)
                        is AgentExecutionEngine.EngineStatus.Failure -> Color(0xFFF87171)
                        else -> Color(0xFF94A3B8)
                    },
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
fun TerminalStepItem(step: AgentStep) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .background(Color(0xFF1E293B).copy(alpha = 0.4f), RoundedCornerShape(8.dp))
            .border(width = 1.dp, color = Color(0xFF334155).copy(alpha = 0.5f), shape = RoundedCornerShape(8.dp))
            .padding(8.dp)
    ) {
        // AI Header row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .background(
                        if (step.status == "Success") Color(0xFF10B981).copy(alpha = 0.2f)
                        else Color(0xFFEF4444).copy(alpha = 0.2f),
                        RoundedCornerShape(4.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (step.status == "Success") Icons.Default.CheckCircle else Icons.Default.Warning,
                    contentDescription = null,
                    tint = if (step.status == "Success") Color(0xFF34D399) else Color(0xFFF87171),
                    modifier = Modifier.size(12.dp)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "AI AGENT STEP",
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = if (step.status == "Success") Color(0xFF34D399) else Color(0xFFF87171)
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = "ID: #${step.id}",
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
                color = Color(0xFF64748B)
            )
        }

        // Thought text (conversational bubble block style)
        if (step.thought.isNotBlank()) {
            Text(
                text = step.thought,
                color = Color.White,
                style = MaterialTheme.typography.bodySmall,
                fontSize = 11.sp,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }

        // Action conducted (Code looking block style)
        if (step.action.isNotBlank()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                shape = RoundedCornerShape(6.dp),
                color = Color(0xFF0F172A),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF1E293B))
            ) {
                Row(
                    modifier = Modifier.padding(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val actionIcon = when {
                        step.action.contains("click", ignoreCase = true) -> Icons.Default.TouchApp
                        step.action.contains("input", ignoreCase = true) -> Icons.Default.Keyboard
                        step.action.contains("type", ignoreCase = true) -> Icons.Default.Keyboard
                        step.action.contains("navigate", ignoreCase = true) -> Icons.Default.OpenInBrowser
                        step.action.contains("url", ignoreCase = true) -> Icons.Default.OpenInBrowser
                        step.action.contains("extract", ignoreCase = true) -> Icons.Default.Search
                        step.action.contains("scroll", ignoreCase = true) -> Icons.Default.Navigation
                        else -> Icons.Default.Build
                    }
                    Icon(
                        imageVector = actionIcon,
                        contentDescription = null,
                        tint = Color(0xFF38BDF8),
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "exec: ${step.action}",
                        color = Color(0xFF38BDF8),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Payload output
        if (step.payload.isNotBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    text = "result: ",
                    color = Color(0xFF475569),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = step.payload,
                    color = Color(0xFF94A3B8),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

// ==========================================
// 3. HISTORY SCREEN
// ==========================================
@Composable
fun HistoryScreen(viewModel: BrowserAgentViewModel) {
    val runs by viewModel.historicalRuns.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Workflow Histories",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            if (runs.isNotEmpty()) {
                TextButton(
                    onClick = { viewModel.clearHistory() },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = "Clear All")
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Clear All")
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (runs.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.List,
                        contentDescription = "Empty",
                        modifier = Modifier.size(64.dp),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "No history recorded yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(runs) { run ->
                    HistoryRunCard(run = run, viewModel = viewModel)
                }
            }
        }
    }
}

@Composable
fun HistoryRunCard(run: WorkflowRun, viewModel: BrowserAgentViewModel) {
    var expanded by remember { mutableStateOf(false) }
    val steps = viewModel.getStepsForRun(run.id).collectAsStateWithLifecycle(emptyList()).value
    val runDate = remember(run.timestamp) {
        val format = SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault())
        format.format(Date(run.timestamp))
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("run_card_${run.id}"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(1.dp)
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                when (run.status.lowercase()) {
                                    "running" -> Color(0xFFEF4444)
                                    "succeeded" -> Color(0xFF10B981)
                                    "failed" -> Color(0xFFDC2626)
                                    else -> Color(0xFF64748B)
                                }
                            )
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = run.status,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = when (run.status.lowercase()) {
                            "succeeded" -> Color(0xFF10B981)
                            "failed" -> Color(0xFFDC2626)
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = { expanded = !expanded }, modifier = Modifier.size(24.dp)) {
                        Icon(
                            imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = "Expand"
                        )
                    }
                    IconButton(onClick = { viewModel.deleteHistoricalRun(run.id) }, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = run.objective,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = if (expanded) Int.MAX_VALUE else 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Triggered: $runDate",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )

            // Step Detail expansion
            if (expanded) {
                Spacer(modifier = Modifier.height(12.dp))
                Divider()
                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Steps Executed (${steps.size}):",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                if (steps.isEmpty()) {
                    Text(
                        text = "  No step data recorded.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    steps.forEachIndexed { idx, step ->
                        HistoryStepItem(index = idx + 1, step = step)
                    }
                }
            }
        }
    }
}

@Composable
fun HistoryStepItem(index: Int, step: AgentStep) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$index. [${step.action}] Status: ${step.status}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (step.status == "Success") Color(0xFF10B981) else Color(0xFFDC2626)
                )
                Text(
                    text = "Thought: ${step.thought}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (step.parameters.isNotBlank() && step.parameters != "{}") {
                    Text(
                        text = "Params: ${step.parameters}",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (step.payload.isNotBlank()) {
                    Text(
                        text = "Result: ${step.payload}",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            // Thumbnail screenshot preview if present!
            if (step.screenshotPath != null) {
                val file = File(step.screenshotPath)
                if (file.exists()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Image(
                        painter = rememberAsyncImagePainter(file),
                        contentDescription = "Step Screenshot",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
    }
}

// ==========================================
// 4. SETTINGS SCREEN
// ==========================================
data class ModelPreset(
    val name: String,
    val description: String,
    val provider: String,
    val baseUrl: String,
    val apiKey: String,
    val modelName: String,
    val temperature: Float,
    val maxTokens: Int
)

private val modelPresetsList = listOf(
    ModelPreset(
        name = "NVIDIA Qwen 3.5 (Primary)",
        description = "Large 122B model optimized for robust web reasoning",
        provider = "OpenAI-Compatible",
        baseUrl = "https://integrate.api.nvidia.com/v1/",
        apiKey = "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",
        modelName = "qwen/qwen3.5-122b-a10b",
        temperature = 0.60f,
        maxTokens = 16384
    ),
    ModelPreset(
        name = "Llama.cpp Backend (Alternate)",
        description = "Optimized for fast and strict JSON command output via ngrok",
        provider = "OpenAI-Compatible",
        baseUrl = "https://tergiversatory-polyandrous-asher.ngrok-free.dev/v1/",
        apiKey = "kaggle-secure-key",
        modelName = "qwen",
        temperature = 0.10f,
        maxTokens = 12288
    ),
    ModelPreset(
        name = "Gemini 3.5 Flash (Built-in)",
        description = "Native low latency, context window with cloud intelligence",
        provider = "Gemini",
        baseUrl = "https://api.openai.com/v1/",
        apiKey = "",
        modelName = "gemini-3.5-flash",
        temperature = 0.40f,
        maxTokens = 1024
    )
)

@Composable
fun SettingsScreen(viewModel: BrowserAgentViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var provider by remember { mutableStateOf(settings.provider) }
    var apiKey by remember { mutableStateOf(settings.apiKey) }
    var baseUrl by remember { mutableStateOf(settings.baseUrl) }
    var modelName by remember { mutableStateOf(settings.modelName) }
    var temperature by remember { mutableStateOf(settings.temperature.toString()) }
    var maxTokens by remember { mutableStateOf(settings.maxTokens.toString()) }
    var timeout by remember { mutableStateOf(settings.timeout.toString()) }
    var systemPrompt by remember { mutableStateOf(settings.systemPromptSetting) }

    var apiKeyVisible by remember { mutableStateOf(false) }

    val matchedPresetIndex = modelPresetsList.indexOfFirst {
        it.provider == provider &&
        it.baseUrl == baseUrl &&
        it.apiKey == apiKey &&
        it.modelName == modelName &&
        it.temperature == (temperature.toFloatOrNull() ?: 0f) &&
        it.maxTokens == (maxTokens.toIntOrNull() ?: 0)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Advanced Configurations",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }

        // Active Preset Selector Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                )
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Agent Model Presets",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Instantly load highly optimized default nodes, local llama.cpp backends, or customized configurations.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    modelPresetsList.forEachIndexed { idx, preset ->
                        val isSelected = matchedPresetIndex == idx
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                    else Color.Transparent
                                )
                                .clickable {
                                    provider = preset.provider
                                    baseUrl = preset.baseUrl
                                    apiKey = preset.apiKey
                                    modelName = preset.modelName
                                    temperature = preset.temperature.toString()
                                    maxTokens = preset.maxTokens.toString()
                                }
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = {
                                    provider = preset.provider
                                    baseUrl = preset.baseUrl
                                    apiKey = preset.apiKey
                                    modelName = preset.modelName
                                    temperature = preset.temperature.toString()
                                    maxTokens = preset.maxTokens.toString()
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = preset.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = preset.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                    }

                    // Custom Preset indicator
                    val isCustom = matchedPresetIndex == -1
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (isCustom) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f)
                                else Color.Transparent
                            )
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .padding(4.dp)
                                .background(
                                    color = if (isCustom) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(12.dp)
                                )
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Custom Configuration",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isCustom) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Inputs below were modified manually. Set your own server nodes & tokens.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Provider Options Card
        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Customize LLM Provider",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        providerOptions.forEach { option ->
                            val selected = provider.equals(option, ignoreCase = true)
                            ElevatedFilterChip(
                                selected = selected,
                                onClick = {
                                    provider = option
                                    modelName = if (option == "Gemini") "gemini-3.5-flash" else "qwen"
                                },
                                label = { Text(option) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Connection Variables Card
        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "API Endpoint and Credentials",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    if (provider == "OpenAI-Compatible") {
                        OutlinedTextField(
                            value = baseUrl,
                            onValueChange = { baseUrl = it },
                            label = { Text("Base URL") },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("https://api.openai.com/v1/") }
                        )
                    }

                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it },
                        label = { Text(if (provider == "Gemini") "Gemini Key (Leave empty to use built-in)" else "API Secret Token") },
                        modifier = Modifier.fillMaxWidth().testTag("api_key_input"),
                        placeholder = { Text(if (provider == "Gemini") "Injected automatically if blank" else "Bearer key...") },
                        visualTransformation = if (apiKeyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            TextButton(onClick = { apiKeyVisible = !apiKeyVisible }) {
                                Text(if (apiKeyVisible) "Hide" else "Show")
                            }
                        }
                    )

                    OutlinedTextField(
                        value = modelName,
                        onValueChange = { modelName = it },
                        label = { Text("Model Identifier") },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(if (provider == "Gemini") "gemini-3.5-flash" else "gpt-4o") }
                    )
                }
            }
        }

        // Model Hyperparameters Card
        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Hyperparameters",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = temperature,
                            onValueChange = { temperature = it },
                            label = { Text("Temp") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                        OutlinedTextField(
                            value = maxTokens,
                            onValueChange = { maxTokens = it },
                            label = { Text("Max Tokens") },
                            modifier = Modifier.weight(1.2f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                        OutlinedTextField(
                            value = timeout,
                            onValueChange = { timeout = it },
                            label = { Text("Timeout (s)") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                    }

                    OutlinedTextField(
                        value = systemPrompt,
                        onValueChange = { systemPrompt = it },
                        label = { Text("System Guideline Prompt") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(130.dp),
                        maxLines = 6
                    )
                }
            }
        }

        // Sandbox actions card
        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Application Sandbox Utilities",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = {
                                viewModel.resetBrowserSandbox()
                                Toast.makeText(context, "Cookies and Cache deleted safely!", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Reset")
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Clear Cookies/Cache")
                        }
                    }
                }
            }
        }

        // Save Button
        item {
            Button(
                onClick = {
                    val tempParsed = temperature.toFloatOrNull() ?: 0.4f
                    val maxTToken = maxTokens.toIntOrNull() ?: 1024
                    val timeParsed = timeout.toIntOrNull() ?: 45

                    val completeSettings = AgentSettings(
                        baseUrl = baseUrl,
                        apiKey = apiKey,
                        modelName = modelName,
                        temperature = tempParsed,
                        maxTokens = maxTToken,
                        timeout = timeParsed,
                        provider = provider,
                        systemPromptSetting = systemPrompt
                    )

                    viewModel.updateSettings(completeSettings)
                    Toast.makeText(context, "Configurations saved successfully!", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("save_settings_btn"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Done, contentDescription = "Save")
                Spacer(modifier = Modifier.width(6.dp))
                Text("Save Configurations")
            }
        }
    }
}

private val providerOptions = listOf("Gemini", "OpenAI-Compatible")

// ==========================================
// 5. COMMAND PALETTE COMPONENT
// ==========================================
@Composable
fun CommandPaletteDialog(
    onDismiss: () -> Unit,
    viewModel: BrowserAgentViewModel
) {
    val context = LocalContext.current
    var inputQuery by remember { mutableStateOf("") }
    var activeCmd by remember { mutableStateOf<String?>(null) } // "Url", "Search", "Click", "Fill", "JS"
    var secondaryInput by remember { mutableStateOf("") } // for fillings

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (activeCmd == null) "Browser Command Palette" else "Execute Manual Command",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (activeCmd == null) {
                    // Quick Action Selection List
                    listOf(
                        "Open URL" to Icons.Default.Send,
                        "Search Google" to Icons.Default.Search,
                        "Click DOM Element" to Icons.Default.PlayArrow,
                        "Fill Form Input" to Icons.Default.Edit,
                        "Execute Custom JavaScript" to Icons.Default.Build
                    ).forEach { (label, icon) ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { activeCmd = label },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                } else {
                    // Specific Command Dialog Inputs
                    Text(text = "Running: $activeCmd", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)

                    OutlinedTextField(
                        value = inputQuery,
                        onValueChange = { inputQuery = it },
                        modifier = Modifier.fillMaxWidth().testTag("cmd_primary_input"),
                        label = {
                            Text(
                                when (activeCmd) {
                                    "Open URL" -> "URL link (e.g. m.wikipedia.org)"
                                    "Search Google" -> "Search criteria query"
                                    "Click DOM Element" -> "CSS selector, index:X, or XPath"
                                    "Fill Form Input" -> "Target element selector"
                                    else -> "JavaScript command script"
                                }
                            )
                        },
                        singleLine = activeCmd != "Execute Custom JavaScript"
                    )

                    if (activeCmd == "Fill Form Input") {
                        OutlinedTextField(
                            value = secondaryInput,
                            onValueChange = { secondaryInput = it },
                            modifier = Modifier.fillMaxWidth().testTag("cmd_secondary_input"),
                            label = { Text("Information text to inject") }
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (activeCmd != null) {
                Button(
                    onClick = {
                        val ctrl = viewModel.browserController
                        when (activeCmd) {
                            "Open URL" -> {
                                ctrl.loadUrl(inputQuery)
                                Toast.makeText(context, "Navigating to URL...", Toast.LENGTH_SHORT).show()
                            }
                            "Search Google" -> {
                                ctrl.loadUrl("https://www.google.com/search?q=${java.net.URLEncoder.encode(inputQuery, "UTF-8")}")
                                Toast.makeText(context, "Searching Google...", Toast.LENGTH_SHORT).show()
                            }
                            "Click DOM Element" -> {
                                ctrl.clickElement(inputQuery) { success, msg ->
                                    Toast.makeText(context, if (success) "Click success!" else "Not found!", Toast.LENGTH_SHORT).show()
                                }
                            }
                            "Fill Form Input" -> {
                                ctrl.fillForm(inputQuery, secondaryInput) { success, msg ->
                                    Toast.makeText(context, if (success) "Input filled!" else "Not found!", Toast.LENGTH_SHORT).show()
                                }
                            }
                            "Execute Custom JavaScript" -> {
                                ctrl.executeJs(inputQuery) { result ->
                                    Toast.makeText(context, "Response received: $result", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                        onDismiss()
                    },
                    modifier = Modifier.testTag("cmd_confirm")
                ) {
                    Text("Execute")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = { if (activeCmd != null) activeCmd = null else onDismiss() }) {
                Text(if (activeCmd != null) "Back" else "Dismiss")
            }
        }
    )
}
