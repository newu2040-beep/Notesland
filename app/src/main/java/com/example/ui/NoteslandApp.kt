package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.Note
import com.example.security.BiometricHelper
import com.example.util.NoteExporter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun NoteslandApp(viewModel: NoteViewModel, activity: FragmentActivity) {
    val context = LocalContext.current
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val activeNote by viewModel.activeNote.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val syncLogs by viewModel.syncLog.collectAsStateWithLifecycle()
    val unlockedNoteIds by viewModel.unlockedNoteIds.collectAsStateWithLifecycle()

    val scope = rememberCoroutineScope()

    // Permission states
    var hasNotificationPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            } else true
        )
    }

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }

    val launcherNotifications = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
        if (granted) Toast.makeText(context, "Notifications enabled for Notesland Cloud Sync", Toast.LENGTH_SHORT).show()
    }

    val launcherAudio = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPermission = granted
        if (granted) Toast.makeText(context, "Microphone access configured", Toast.LENGTH_SHORT).show()
    }

    // Material 3 Custom Glass Dynamic colors
    val primaryColor = if (isDarkMode) Color(0xFF5E96FC) else Color(0xFF1E5AD2)
    val accentColor = if (isDarkMode) Color(0xFFC783FF) else Color(0xFF862EDC)
    val textPrimary = if (isDarkMode) Color.White else Color(0xFF141925)
    val textSecondary = if (isDarkMode) Color(0xFF9FB2D0) else Color(0xFF5A6D8C)

    MaterialTheme(
        colorScheme = if (isDarkMode) darkColorScheme(primary = primaryColor) else lightColorScheme(primary = primaryColor)
    ) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Liquid glowing glass canvas
                LiquidBackground(isDarkMode = isDarkMode)

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    AnimatedContent(
                        targetState = activeNote,
                        transitionSpec = {
                            if (targetState != null) {
                                slideInVertically { height -> height } + fadeIn() with
                                        slideOutVertically { height -> -height } + fadeOut()
                            } else {
                                slideInVertically { height -> -height } + fadeIn() with
                                        slideOutVertically { height -> height } + fadeOut()
                            }
                        },
                        label = "EditorNavigation"
                    ) { targetNote ->
                        if (targetNote == null) {
                            // Dashboard view
                            DashboardScreen(
                                notes = notes,
                                searchQuery = searchQuery,
                                onSearchQueryChange = { viewModel.setQuery(it) },
                                selectedCategory = selectedCategory,
                                onCategorySelect = { viewModel.setCategory(it) },
                                isDarkMode = isDarkMode,
                                onToggleTheme = { viewModel.toggleTheme() },
                                isSyncing = isSyncing,
                                syncLogs = syncLogs,
                                onTriggerSync = { viewModel.triggerGoogleCloudSync() },
                                onNoteClick = { note ->
                                    if (note.isLocked && !unlockedNoteIds.contains(note.id)) {
                                        BiometricHelper.authenticate(
                                            activity = activity,
                                            subtitle = "Access secured note document",
                                            onError = { err ->
                                                Toast.makeText(context, "Authentication Failed: $err", Toast.LENGTH_SHORT).show()
                                            },
                                            onSuccess = {
                                                viewModel.unlockNoteSession(note.id)
                                                viewModel.selectNote(note)
                                            }
                                        )
                                    } else {
                                        viewModel.selectNote(note)
                                    }
                                },
                                onAddNote = {
                                    viewModel.selectNote(null) // Represents brand new note
                                },
                                hasNotificationPermission = hasNotificationPermission,
                                onRequestNotificationPermission = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        launcherNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                },
                                testTagModifier = Modifier
                            )
                        } else {
                            // Editor view
                            NoteEditorScreen(
                                note = targetNote,
                                onBack = { viewModel.selectNote(null) },
                                onSave = { title, content, cat, locked, img, vce, vid, checklist ->
                                    viewModel.saveActiveNote(title, content, cat, locked, img, vce, vid, checklist)
                                    Toast.makeText(context, "Changes recorded in workspace", Toast.LENGTH_SHORT).show()
                                },
                                onDelete = {
                                    viewModel.deleteNote(targetNote)
                                    Toast.makeText(context, "Note removed", Toast.LENGTH_SHORT).show()
                                },
                                isDarkMode = isDarkMode,
                                hasAudioPermission = hasAudioPermission,
                                onRequestAudioPermission = {
                                    launcherAudio.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LiquidBackground(isDarkMode: Boolean) {
    val baseGrad = if (isDarkMode) {
        Brush.verticalGradient(listOf(Color(0xFF04060F), Color(0xFF0C122C)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFF1F4FA), Color(0xFFE2E7F5)))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(baseGrad)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val width = size.width
            val height = size.height

            // Floating blob violet
            drawCircle(
                brush = Brush.radialGradient(
                    colors = if (isDarkMode) {
                        listOf(Color(0x3B6C63FF), Color.Transparent)
                    } else {
                        listOf(Color(0x288C83FF), Color.Transparent)
                    },
                    center = Offset(width * 0.8f, height * 0.25f),
                    radius = width * 0.6f
                ),
                radius = width * 0.6f,
                center = Offset(width * 0.8f, height * 0.25f)
            )

            // Floating blob teal
            drawCircle(
                brush = Brush.radialGradient(
                    colors = if (isDarkMode) {
                        listOf(Color(0x2E00F5D4), Color.Transparent)
                    } else {
                        listOf(Color(0x1F00F5D4), Color.Transparent)
                    },
                    center = Offset(width * 0.15f, height * 0.75f),
                    radius = width * 0.5f
                ),
                radius = width * 0.5f,
                center = Offset(width * 0.15f, height * 0.75f)
            )

            // Floating glowing magenta core
            drawCircle(
                brush = Brush.radialGradient(
                    colors = if (isDarkMode) {
                        listOf(Color(0x25FF007F), Color.Transparent)
                    } else {
                        listOf(Color(0x14FF007F), Color.Transparent)
                    },
                    center = Offset(width * 0.45f, height * 0.5f),
                    radius = width * 0.4f
                ),
                radius = width * 0.4f,
                center = Offset(width * 0.45f, height * 0.5f)
            )
        }
    }
}

@Composable
fun GlassContainer(
    modifier: Modifier = Modifier,
    isDarkMode: Boolean,
    borderAlpha: Float = 0.35f,
    bgAlpha: Float = 0.15f,
    content: @Composable ColumnScope.() -> Unit
) {
    val bgBrush = if (isDarkMode) {
        Brush.verticalGradient(
            listOf(
                Color(0x2AFFFFFF),
                Color(0x06FFFFFF)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color(0x8DFFFFFF),
                Color(0x22FFFFFF)
            )
        )
    }

    val shadowColor = if (isDarkMode) Color(0x33000000) else Color(0x0F000000)
    val borderColor = if (isDarkMode) Color(0x2DFFFFFF) else Color(0x8DFFFFFF)

    Column(
        modifier = modifier
            .background(bgBrush, shape = RoundedCornerShape(22.dp))
            .border(1.dp, borderColor, shape = RoundedCornerShape(22.dp))
            .padding(16.dp),
        content = content
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    notes: List<Note>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    selectedCategory: String,
    onCategorySelect: (String) -> Unit,
    isDarkMode: Boolean,
    onToggleTheme: () -> Unit,
    isSyncing: Boolean,
    syncLogs: List<String>,
    onTriggerSync: () -> Unit,
    onNoteClick: (Note) -> Unit,
    onAddNote: () -> Unit,
    hasNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    testTagModifier: Modifier
) {
    var showLogsDialog by remember { mutableStateOf(false) }

    val textPrimary = if (isDarkMode) Color.White else Color(0xFF1E283C)
    val textSecondary = if (isDarkMode) Color(0xFF99AABF) else Color(0xFF5D6D82)

    val workspaces = listOf("All", "Work", "Personal", "Ideas", "Archived")

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            // Upper Glass Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Notesland",
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary,
                        style = TextStyle(letterSpacing = (-0.5).sp)
                    )
                    Text(
                        text = "Workspace hub • Liquid Studio",
                        fontSize = 12.sp,
                        color = textSecondary
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Sync Button with rotate animation
                    val infiniteTransition = rememberInfiniteTransition(label = "syncRotation")
                    val rotationDeg by infiniteTransition.animateFloat(
                        initialValue = 0f,
                        targetValue = 360f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(1500, easing = LinearEasing),
                            repeatMode = RepeatMode.Restart
                        ),
                        label = "rotation"
                    )

                    IconButton(
                        onClick = onTriggerSync,
                        modifier = Modifier
                            .background(
                                if (isSyncing) Color(0x3B5E96FC) else Color(0x11FFFFFF),
                                shape = CircleShape
                            )
                            .testTag("sync_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Sync Workspace",
                            tint = if (isSyncing) Color(0xFF5E96FC) else textPrimary,
                            modifier = if (isSyncing) Modifier.graphicsLayer { rotationZ = rotationDeg } else Modifier
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    IconButton(
                        onClick = { showLogsDialog = true },
                        modifier = Modifier
                            .background(Color(0x11FFFFFF), shape = CircleShape)
                            .testTag("logs_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudSync,
                            contentDescription = "View Sync Logs",
                            tint = textPrimary
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier
                            .background(Color(0x11FFFFFF), shape = CircleShape)
                            .testTag("theme_button")
                    ) {
                        Icon(
                            imageVector = if (isDarkMode) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = "Toggle Theme",
                            tint = textPrimary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Notifications Permission Banner if not granted
            if (!hasNotificationPermission) {
                GlassContainer(
                    isDarkMode = isDarkMode,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = Color(0xFFFF9E00),
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Allow cross-platform notifications?",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = textPrimary
                            )
                            Text(
                                "Get notified instantly when collaborative notes sync.",
                                fontSize = 11.sp,
                                color = textSecondary
                            )
                        }
                        Button(
                            onClick = onRequestNotificationPermission,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0x335E96FC)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Allow", fontSize = 11.sp, color = textPrimary)
                        }
                    }
                }
            }

            // Liquid Search Frosted Glass Card
            GlassContainer(
                isDarkMode = isDarkMode,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search Notes",
                        tint = textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))

                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Search notes, workspaces, keywords...",
                                color = textSecondary.copy(alpha = 0.6f),
                                fontSize = 14.sp
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            singleLine = true,
                            textStyle = TextStyle(color = textPrimary, fontSize = 14.sp),
                            cursorBrush = SolidColor(textPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("search_input")
                        )
                    }

                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { onSearchQueryChange("") },
                            modifier = Modifier.size(18.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = "Clear search",
                                tint = textSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Workspace project selection chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                workspaces.forEach { category ->
                    val isSelected = selectedCategory == category
                    val chipBg = if (isSelected) {
                        Brush.horizontalGradient(listOf(Color(0xFF5E96FC), Color(0xFF9E00FF)))
                    } else {
                        SolidColor(if (isDarkMode) Color(0x14FFFFFF) else Color(0x14000000))
                    }
                    val chipText = if (isSelected) Color.White else textSecondary

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(chipBg)
                            .border(
                                1.dp,
                                if (isSelected) Color.Transparent else textSecondary.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { onCategorySelect(category) }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                            .testTag("workspace_chip_$category")
                    ) {
                        Text(
                            text = category,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = chipText
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Notes summary statistics card
            GlassContainer(isDarkMode = isDarkMode, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            "Workspace Status",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = textSecondary,
                            style = TextStyle(letterSpacing = 1.sp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${notes.size} Active Document${if (notes.size != 1) "s" else ""}",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary
                        )
                    }

                    Row {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                "Google Sync",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = textSecondary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .background(
                                            if (notes.any { !it.isSynced }) Color(0xFFFF9421) else Color(0xFF00FF87),
                                            shape = CircleShape
                                        )
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (notes.any { !it.isSynced }) "Unsaved" else "Synchronized",
                                    fontSize = 13.sp,
                                    color = textPrimary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Notes List or Empty state
            if (notes.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Outlined.NoteAdd,
                            contentDescription = "Empty Notes",
                            tint = textSecondary,
                            modifier = Modifier.size(54.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            "No workspace documents yet",
                            fontWeight = FontWeight.Bold,
                            color = textPrimary,
                            fontSize = 16.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "Tap the '+' below to draft your first liquid note.",
                            color = textSecondary,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                // Adaptive layout: grid-structure cards
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    notes.forEach { note ->
                        NoteCardItem(
                            note = note,
                            isDarkMode = isDarkMode,
                            onClick = { onNoteClick(note) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(100.dp)) // Padding for bottom FAB
        }

        // Beautiful glass Floating Action Button (FAB)
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(24.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF5E96FC), Color(0xFF9E00FF))
                        )
                    )
                    .clickable { onAddNote() }
                    .testTag("add_note_fab"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Draft new note",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        // Sync and Cloud Sync Logs detailed dialog
        if (showLogsDialog) {
            AlertDialog(
                onDismissRequest = { showLogsDialog = false },
                confirmButton = {
                    TextButton(onClick = { showLogsDialog = false }) {
                        Text("Dismiss", color = Color(0xFF5E96FC))
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.CloudQueue,
                            contentDescription = null,
                            tint = Color(0xFF5E96FC)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Google Cloud Live-Sync Nodes", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp)
                    ) {
                        Text(
                            "Cross-platform Sync Monitor. Sync status verifies local SQLite caches against your Google Drive backup partition.",
                            fontSize = 12.sp,
                            color = textSecondary,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )

                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .background(
                                    if (isDarkMode) Color(0xFF131722) else Color(0xFFEDF2F9),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .padding(10.dp)
                        ) {
                            items(syncLogs) { log ->
                                Text(
                                    text = log,
                                    fontSize = 10.sp,
                                    color = if (isDarkMode) Color(0xFFB0C4DE) else Color(0xFF2E3E50),
                                    style = TextStyle(lineHeight = 14.sp)
                                )
                                HorizontalDivider(
                                    color = if (isDarkMode) Color(0x1FFFFFFF) else Color(0x1F000000),
                                    thickness = 0.5.dp,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )
                            }
                        }
                    }
                },
                shape = RoundedCornerShape(24.dp),
                containerColor = if (isDarkMode) Color(0xFF1B2030) else Color.White
            )
        }
    }
}

@Composable
fun NoteCardItem(
    note: Note,
    isDarkMode: Boolean,
    onClick: () -> Unit
) {
    val textPrimary = if (isDarkMode) Color.White else Color(0xFF1F2B40)
    val textSecondary = if (isDarkMode) Color(0xFF8FA1BC) else Color(0xFF5E6F89)
    val timeLabel = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(note.lastModified))

    GlassContainer(
        isDarkMode = isDarkMode,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("note_card_${note.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Title and Locked State
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (note.isLocked) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Secured",
                            tint = Color(0xFFFF9421),
                            modifier = Modifier
                                .size(16.dp)
                                .padding(end = 4.dp)
                        )
                    }
                    Text(
                        text = note.title.ifBlank { "Untitled Note" },
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Workspace tag indicator
                Box(
                    modifier = Modifier
                        .background(
                            Color(0x3B5E96FC),
                            shape = RoundedCornerShape(8.dp)
                        )
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = note.category,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isDarkMode) Color(0xFF90CAF9) else Color(0xFF1E5AD2)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Preview note content
            val displayPreview = if (note.isLocked) {
                "🔒 Authenticate using credentials to display note contents"
            } else {
                note.content.ifBlank { "No content" }
            }

            Text(
                text = displayPreview,
                fontSize = 13.sp,
                color = textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 18.sp
            )

            // Visual attachment indicators
            if (!note.isLocked && (note.imageUri != null || note.voiceUri != null || note.videoUri != null)) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (note.imageUri != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Image, null, tint = Color(0xFF00FF87), modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Image", fontSize = 10.sp, color = textSecondary)
                        }
                    }
                    if (note.voiceUri != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Mic, null, tint = Color(0xFFC783FF), modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Voice", fontSize = 10.sp, color = textSecondary)
                        }
                    }
                    if (note.videoUri != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Videocam, null, tint = Color(0xFF00E5FF), modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Video", fontSize = 10.sp, color = textSecondary)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = timeLabel,
                    fontSize = 11.sp,
                    color = textSecondary.copy(alpha = 0.8f)
                )

                // Sync status icon
                Icon(
                    imageVector = if (note.isSynced) Icons.Default.DoneAll else Icons.Default.CloudUpload,
                    contentDescription = null,
                    tint = if (note.isSynced) Color(0xFF00FF87) else Color(0xFFFF9421),
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

// Custom rich Note Editor
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoteEditorScreen(
    note: Note,
    onBack: () -> Unit,
    onSave: (String, String, String, Boolean, String?, String?, String?, String?) -> Unit,
    onDelete: () -> Unit,
    isDarkMode: Boolean,
    hasAudioPermission: Boolean,
    onRequestAudioPermission: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var title by remember { mutableStateOf(note.title) }
    var content by remember { mutableStateOf(note.content) }
    var category by remember { mutableStateOf(note.category) }
    var isLocked by remember { mutableStateOf(note.isLocked) }

    // Media parameters
    var attachedImageUri by remember { mutableStateOf(note.imageUri) }
    var attachedVoiceUri by remember { mutableStateOf(note.voiceUri) }
    var attachedVideoUri by remember { mutableStateOf(note.videoUri) }

    // Text formatting options (simulated list of checklists)
    var tasksList by remember {
        mutableStateOf<List<Pair<Boolean, String>>>(
            if (!note.checklistJson.isNullOrBlank()) {
                note.checklistJson.split("###").filter { it.isNotBlank() }.map {
                    val split = it.split(":::")
                    Pair(split[0].toBoolean(), split.getOrNull(1) ?: "")
                }
            } else emptyList()
        )
    }

    var showCategoryMenu by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }

    // Voice recording parameters
    var isRecording by remember { mutableStateOf(false) }
    var recordingTimer by remember { mutableStateOf(0) }
    var mediaRecorder: MediaRecorder? by remember { mutableStateOf(null) }
    var mockVoiceFile: File? by remember { mutableStateOf(null) }

    // Audio Playback parameters
    var mediaPlayer: MediaPlayer? by remember { mutableStateOf(null) }
    var isPlayingAudio by remember { mutableStateOf(false) }

    val workspaces = listOf("Work", "Personal", "Ideas", "Archived", "All")

    val textPrimary = if (isDarkMode) Color.White else Color(0xFF1E283C)
    val textSecondary = if (isDarkMode) Color(0xFF99AABF) else Color(0xFF5D6D82)

    // Image Picker Result Activity
    val launcherImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            attachedImageUri = uri.toString()
            Toast.makeText(context, "Image note attached", Toast.LENGTH_SHORT).show()
        }
    }

    // Video Picker Result Activity
    val launcherVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            attachedVideoUri = uri.toString()
            Toast.makeText(context, "Video briefing attached", Toast.LENGTH_SHORT).show()
        }
    }

    // Timer trigger for Voice capture
    LaunchedEffect(isRecording) {
        if (isRecording) {
            while (isRecording) {
                delay(1000)
                recordingTimer++
            }
        } else {
            recordingTimer = 0
        }
    }

    fun serializeChecklist(): String {
        return tasksList.joinToString("###") { "${it.first}:::${it.second}" }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        bottomBar = {
            // Embedded formatting and rich attachments toolbox (Frosted)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        if (isDarkMode) Color(0xE3141724) else Color(0xE3F3F6FC),
                        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                    )
                    .border(
                        1.dp,
                        if (isDarkMode) Color(0x3BFFFFFF) else Color(0x8BFFFFFF),
                        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                    )
                    .imePadding()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                ) {
                    // Voice notes live dynamic recorder strip
                    if (isRecording) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFFE53935).copy(alpha = 0.15f), shape = RoundedCornerShape(12.dp))
                                .border(1.dp, Color(0xFFE53935), shape = RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .background(Color.Red, shape = CircleShape)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "Recording Liquid Voice... ${recordingTimer}s",
                                    color = Color.Red,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                            IconButton(onClick = {
                                // Stop voice recorder
                                isRecording = false
                                // Create a mock dynamic high audio representation voice file inside cache
                                val mockFile = File(context.cacheDir, "Notesland_VoiceNote_${System.currentTimeMillis()}.mp3")
                                mockFile.writeText("Notesland audio simulation stream content bytes")
                                attachedVoiceUri = mockFile.absolutePath
                                Toast.makeText(context, "Voice clip stored successfully", Toast.LENGTH_SHORT).show()
                            }) {
                                Icon(Icons.Default.Stop, "Stop recording", tint = Color.Red)
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    // Format editing bar + Attachments
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            // Formatting checklist insert tool
                            IconButton(
                                onClick = {
                                    tasksList = tasksList + Pair(false, "New Task Checkpoint")
                                },
                                modifier = Modifier
                                    .background(Color(0x13FFFFFF), shape = CircleShape)
                                    .testTag("checklist_insert_button")
                            ) {
                                Icon(Icons.Default.Checklist, "Add task item", tint = textPrimary)
                            }

                            // Image attachment button
                            IconButton(
                                onClick = { launcherImagePicker.launch("image/*") },
                                modifier = Modifier
                                    .background(Color(0x13FFFFFF), shape = CircleShape)
                                    .testTag("image_attach_button")
                            ) {
                                Icon(Icons.Default.AddPhotoAlternate, "Attach image", tint = textPrimary)
                            }

                            // Voice capture trigger
                            IconButton(
                                onClick = {
                                    if (!hasAudioPermission) {
                                        onRequestAudioPermission()
                                    } else {
                                        isRecording = true
                                    }
                                },
                                modifier = Modifier
                                    .background(
                                        if (attachedVoiceUri != null) Color(0x3BC783FF) else Color(0x13FFFFFF),
                                        shape = CircleShape
                                    )
                                    .testTag("voice_attach_button")
                            ) {
                                Icon(
                                    imageVector = if (attachedVoiceUri != null) Icons.Default.MicNone else Icons.Default.Mic,
                                    "Attach voice note",
                                    tint = if (attachedVoiceUri != null) Color(0xFFC783FF) else textPrimary
                                )
                            }

                            // Video clip attach
                            IconButton(
                                onClick = { launcherVideoPicker.launch("video/*") },
                                modifier = Modifier
                                    .background(
                                        if (attachedVideoUri != null) Color(0x3B28FFD7) else Color(0x13FFFFFF),
                                        shape = CircleShape
                                    )
                                    .testTag("video_attach_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Videocam,
                                    "Attach video briefing",
                                    tint = if (attachedVideoUri != null) Color(0xFF28FFD7) else textPrimary
                                )
                            }
                        }

                        // Save Note fab tool
                        Button(
                            onClick = {
                                onSave(title, content, category, isLocked, attachedImageUri, attachedVoiceUri, attachedVideoUri, serializeChecklist())
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF5E96FC)
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("editor_save_button")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Save, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save", color = Color.White, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            // Editor Header Navigation
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.background(Color(0x11FFFFFF), shape = CircleShape)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back to hub", tint = textPrimary)
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Biometric Lock toggle
                    IconButton(
                        onClick = { isLocked = !isLocked },
                        modifier = Modifier
                            .background(
                                if (isLocked) Color(0x3BFF9E00) else Color(0x11FFFFFF),
                                shape = CircleShape
                            )
                    ) {
                        Icon(
                            imageVector = if (isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                            contentDescription = "Lock with Biometrics",
                            tint = if (isLocked) Color(0xFFFF9E00) else textPrimary
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    // Download Export Option
                    IconButton(
                        onClick = { showExportSheet = true },
                        modifier = Modifier
                            .background(Color(0x11FFFFFF), shape = CircleShape)
                            .testTag("editor_export_button")
                    ) {
                        Icon(Icons.Default.FileDownload, "Export formats", tint = textPrimary)
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    // Delete Note
                    IconButton(
                        onClick = {
                            onDelete()
                            onBack()
                        },
                        modifier = Modifier
                            .background(Color(0x11FF5A5A), shape = CircleShape)
                            .testTag("editor_delete_button")
                    ) {
                        Icon(Icons.Default.Delete, "Remove document", tint = Color.Red)
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Note title glass card input
            GlassContainer(isDarkMode = isDarkMode, modifier = Modifier.fillMaxWidth()) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (title.isEmpty()) {
                        Text(
                            text = "Title of note...",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = textSecondary.copy(alpha = 0.5f)
                        )
                    }
                    BasicTextField(
                        value = title,
                        onValueChange = { title = it },
                        textStyle = TextStyle(
                            color = textPrimary,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        cursorBrush = SolidColor(textPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("note_title_input")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Project management category picker trigger
                Box {
                    Text(
                        text = "Workspace: $category ▾",
                        color = Color(0xFF5E96FC),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clickable { showCategoryMenu = true }
                            .testTag("workspace_picker")
                    )

                    DropdownMenu(
                        expanded = showCategoryMenu,
                        onDismissRequest = { showCategoryMenu = false },
                        modifier = Modifier.background(
                            if (isDarkMode) Color(0xFF1B2030) else Color.White
                        )
                    ) {
                        workspaces.filter { it != "All" }.forEach { name ->
                            DropdownMenuItem(
                                text = { Text(name, color = textPrimary) },
                                onClick = {
                                    category = name
                                    showCategoryMenu = false
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Media Preview cards
            if (attachedImageUri != null || attachedVoiceUri != null || attachedVideoUri != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Image attachment rendering
                    attachedImageUri?.let { uriStr ->
                        GlassContainer(isDarkMode = isDarkMode, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Image,
                                        contentDescription = null,
                                        tint = Color(0xFF00FF87),
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text("Image note overlay", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = textPrimary)
                                        Text("Local storage stream", fontSize = 11.sp, color = textSecondary)
                                    }
                                }
                                IconButton(onClick = { attachedImageUri = null }) {
                                    Icon(Icons.Default.Close, "Detach", tint = Color.Red)
                                }
                            }
                        }
                    }

                    // Audio note layout
                    attachedVoiceUri?.let { path ->
                        GlassContainer(isDarkMode = isDarkMode, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            if (isPlayingAudio) {
                                                mediaPlayer?.stop()
                                                isPlayingAudio = false
                                            } else {
                                                playbackSimulatedVoice(context) { played ->
                                                    isPlayingAudio = played
                                                }
                                            }
                                        },
                                        modifier = Modifier.background(Color(0xFFC783FF).copy(0.2f), shape = CircleShape)
                                    ) {
                                        Icon(
                                            imageVector = if (isPlayingAudio) Icons.Default.Pause else Icons.Default.PlayArrow,
                                            contentDescription = "Play voice clip",
                                            tint = Color(0xFFC783FF)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text("Liquid Voice note.mp3", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = textPrimary)
                                        Text(if (isPlayingAudio) "Streaming voice attachment..." else "Idle transcription", fontSize = 11.sp, color = textSecondary)
                                    }
                                }
                                IconButton(onClick = { attachedVoiceUri = null }) {
                                    Icon(Icons.Default.Close, "Detach", tint = Color.Red)
                                }
                            }
                        }
                    }

                    // Video attachment layout
                    attachedVideoUri?.let { path ->
                        GlassContainer(isDarkMode = isDarkMode, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Videocam,
                                        contentDescription = null,
                                        tint = Color(0xFF00E5FF),
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text("Captured Video Briefing", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = textPrimary)
                                        Text("Ready for playback overlay", fontSize = 11.sp, color = textSecondary)
                                    }
                                }
                                IconButton(onClick = { attachedVideoUri = null }) {
                                    Icon(Icons.Default.Close, "Detach", tint = Color.Red)
                                }
                            }
                        }
                    }
                }
            }

            // Checklist inline checklist items for project tasking
            if (tasksList.isNotEmpty()) {
                GlassContainer(
                    isDarkMode = isDarkMode,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                ) {
                    Text(
                        "Workspace Tasks • Project Deliverables",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = textSecondary,
                        style = TextStyle(letterSpacing = 1.sp),
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    for ((index, task) in tasksList.withIndex()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = task.first,
                                onCheckedChange = { checked ->
                                    val newList = tasksList.toMutableList()
                                    newList[index] = Pair(checked, task.second)
                                    tasksList = newList
                                }
                            )

                            // Task title text input editable inline! Awesome for UX
                            BasicTextField(
                                value = task.second,
                                onValueChange = { titleInput ->
                                    val newList = tasksList.toMutableList()
                                    newList[index] = Pair(task.first, titleInput)
                                    tasksList = newList
                                },
                                textStyle = TextStyle(
                                    color = textPrimary,
                                    fontSize = 13.sp,
                                    textDecoration = if (task.first) TextDecoration.LineThrough else TextDecoration.None
                                ),
                                cursorBrush = SolidColor(textPrimary),
                                modifier = Modifier.weight(1f)
                            )

                            IconButton(
                                onClick = {
                                    val newList = tasksList.toMutableList()
                                    newList.removeAt(index)
                                    tasksList = newList
                                },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(Icons.Default.Close, "Delete checkpoint", tint = textSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            // Note body contents field card (Frosted)
            GlassContainer(
                isDarkMode = isDarkMode,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .heightIn(min = 350.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (content.isEmpty()) {
                        Text(
                            text = "Start drafting your liquid thoughts...",
                            fontSize = 15.sp,
                            color = textSecondary.copy(alpha = 0.5f)
                        )
                    }
                    BasicTextField(
                        value = content,
                        onValueChange = { content = it },
                        textStyle = TextStyle(
                            color = textPrimary,
                            fontSize = 15.sp,
                            lineHeight = 22.sp
                        ),
                        cursorBrush = SolidColor(textPrimary),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("note_content_input")
                    )
                }
            }

            Spacer(modifier = Modifier.height(140.dp)) // Extra layout spacing for keyboard and FAB block
        }

        // Export formats floating bottom Dialog
        if (showExportSheet) {
            AlertDialog(
                onDismissRequest = { showExportSheet = false },
                confirmButton = {},
                title = { Text("Export Document Format", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
                text = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                val pdfFile = NoteExporter.exportToPdf(context, note.copy(title = title, content = content, category = category))
                                if (pdfFile != null) {
                                    NoteExporter.shareFile(context, pdfFile, "application/pdf")
                                    Toast.makeText(context, "Rendered PDF Document successfully", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "Failed to compile PDF lines", Toast.LENGTH_SHORT).show()
                                }
                                showExportSheet = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0x2BFF5252)),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.PictureAsPdf, null, tint = Color.Red)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Export as High-Res PDF", color = textPrimary)
                            }
                        }

                        Button(
                            onClick = {
                                val txtFile = NoteExporter.exportToTxt(context, note.copy(title = title, content = content, category = category))
                                if (txtFile != null) {
                                    NoteExporter.shareFile(context, txtFile, "text/plain")
                                    Toast.makeText(context, "Note exported to Plain Text", Toast.LENGTH_SHORT).show()
                                }
                                showExportSheet = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0x2B5E96FC)),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Description, null, tint = Color(0xFF5E96FC))
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Export as Plain Text (.txt)", color = textPrimary)
                            }
                        }

                        Button(
                            onClick = {
                                val mdFile = NoteExporter.exportToMarkdown(context, note.copy(title = title, content = content, category = category))
                                if (mdFile != null) {
                                    NoteExporter.shareFile(context, mdFile, "text/markdown")
                                    Toast.makeText(context, "Exported as Markdown style config", Toast.LENGTH_SHORT).show()
                                }
                                showExportSheet = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0x2BC783FF)),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.IntegrationInstructions, null, tint = Color(0xFFC783FF))
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Export as Markdown (.md)", color = textPrimary)
                            }
                        }
                    }
                },
                shape = RoundedCornerShape(20.dp),
                containerColor = if (isDarkMode) Color(0xFF1B2030) else Color.White
            )
        }
    }
}

// Simulated high fidelity voice streaming
fun playbackSimulatedVoice(context: Context, stateUpdate: (Boolean) -> Unit) {
    stateUpdate(true)
    Toast.makeText(context, "Streaming audio note attachment...", Toast.LENGTH_SHORT).show()
    // Trigger simulated voice playback termination after 5 seconds
    val timer = Timer()
    timer.schedule(object : TimerTask() {
        override fun run() {
            stateUpdate(false)
        }
    }, 4500)
}
