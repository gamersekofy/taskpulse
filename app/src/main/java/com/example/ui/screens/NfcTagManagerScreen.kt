package com.example.ui.screens

import android.nfc.Tag
import android.text.format.DateUtils
import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.NfcTagActionType
import com.example.data.NfcTagRecord
import com.example.data.Project
import com.example.data.ProjectColor
import com.example.data.ProjectIcon
import com.example.data.WorkItem
import com.example.data.WorkStatus
import com.example.data.toShared
import com.example.nfc.NfcHardwareStatus
import com.example.nfc.NfcPayload
import com.example.nfc.NfcUriCodec
import com.example.nfc.openNfcSettings
import com.example.nfc.queryDisplayRotation
import com.example.shared.PublicAliasGenerator
import com.example.shared.SharedRecurrenceEngine
import com.example.shared.SharedTimeFormatting
import com.example.nfc.queryNfcHardwareStatus
import com.example.nfc.resolveNfcRippleOrigin
import com.example.settings.NfcRippleOrigin
import com.example.ui.components.RegisterWindowEscapeHandler
import com.example.ui.components.rememberExpressiveHaptics
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private sealed interface WriteTagStage {
    data object Configure : WriteTagStage
    data class WaitingForTag(val payload: NfcPayload) : WriteTagStage
    data object Writing : WriteTagStage
    data class Success(val label: String) : WriteTagStage
    data class Error(val message: String, val payload: NfcPayload) : WriteTagStage
}

/**
 * Full-screen NFC tag manager for writing, testing, rewriting, and removing NDEF focus tags.
 * Automatically dismisses itself if opened on a device without NFC hardware.
 */
@Composable
fun NfcTagManagerScreen(
    tags: List<NfcTagRecord>,
    workItems: List<WorkItem>,
    projects: List<Project>,
    rippleOriginPreference: NfcRippleOrigin,
    reducedMotion: Boolean,
    initialWriteTargetItem: WorkItem? = null,
    initialWriteTargetProject: Project? = null,
    onClose: () -> Unit,
    onRegisterTagWriter: (((Tag) -> Unit)?) -> Unit,
    onSaveWrittenTag: suspend (
        existingTagId: String?,
        tagId: String,
        label: String,
        actionType: NfcTagActionType,
        targetId: String,
        targetTitleSnapshot: String
    ) -> Result<Unit>,
    onDeleteTag: suspend (String) -> Result<Unit>,
    onPreviewRipple: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = rememberExpressiveHaptics()
    val scope = rememberCoroutineScope()

    var hardwareStatus by remember { mutableStateOf(queryNfcHardwareStatus(context)) }
    LaunchedEffect(hardwareStatus.hasHardware) {
        if (!hardwareStatus.hasHardware) {
            onClose()
        }
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hardwareStatus = queryNfcHardwareStatus(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    if (!hardwareStatus.hasHardware) return

    var showWriteDialog by remember {
        mutableStateOf(initialWriteTargetItem != null || initialWriteTargetProject != null)
    }
    var editingTag by remember { mutableStateOf<NfcTagRecord?>(null) }
    var pendingDeleteTag by remember { mutableStateOf<NfcTagRecord?>(null) }

    val backProgress = remember { Animatable(0f) }
    var backSwipeEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    PredictiveBackHandler(enabled = !showWriteDialog && pendingDeleteTag == null) { progressFlow ->
        try {
            progressFlow.collect { event ->
                backSwipeEdge = event.swipeEdge
                backProgress.snapTo(event.progress.coerceIn(0f, 1f))
            }
            haptics.select()
            backProgress.snapTo(0f)
            onClose()
        } catch (_: CancellationException) {
            try {
                backProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(dampingRatio = 0.85f, stiffness = 420f)
                )
            } finally {
                backProgress.snapTo(0f)
            }
        }
    }
    RegisterWindowEscapeHandler(
        enabled = !showWriteDialog && pendingDeleteTag == null,
        onDismiss = onClose
    )

    val backP = backProgress.value
    val edgeDir = if (backSwipeEdge == BackEventCompat.EDGE_RIGHT) -1f else 1f

    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                val scale = 1f - 0.08f * backP
                scaleX = scale
                scaleY = scale
                translationX = size.width * 0.07f * backP * edgeDir
                shape = RoundedCornerShape((28f * backP).dp)
                clip = backP > 0.001f
            }
            .testTag("nfc_tag_manager_screen")
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            haptics.select()
                            onClose()
                        },
                        modifier = Modifier.testTag("nfc_manager_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.nfc_tags_title),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.nfc_tags_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (tags.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                haptics.select()
                                onPreviewRipple()
                            },
                            modifier = Modifier.testTag("nfc_manager_preview_ripple_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.TouchApp,
                                contentDescription = "Preview NFC ripple"
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (hardwareStatus.isEnabled && tags.isNotEmpty()) {
                    ExtendedFloatingActionButton(
                        onClick = {
                            haptics.select()
                            editingTag = null
                            showWriteDialog = true
                        },
                        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                        text = { Text("Write tag") },
                        modifier = Modifier.testTag("nfc_manager_write_fab")
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding()),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 640.dp),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = innerPadding.calculateBottomPadding() + 96.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (!hardwareStatus.isEnabled) {
                        item(key = "nfc_disabled_banner") {
                            NfcDisabledBanner(
                                onOpenSettings = {
                                    haptics.select()
                                    openNfcSettings(context)
                                }
                            )
                        }
                    }

                    if (tags.isEmpty()) {
                        item(key = "nfc_empty_state") {
                            NfcEmptyStateCard(
                                nfcEnabled = hardwareStatus.isEnabled,
                                onWriteFirst = {
                                    haptics.select()
                                    editingTag = null
                                    showWriteDialog = true
                                },
                                onOpenSettings = {
                                    haptics.select()
                                    openNfcSettings(context)
                                }
                            )
                        }
                    } else {
                        items(tags, key = { it.id }) { tag ->
                            NfcTagRowCard(
                                tag = tag,
                                nfcEnabled = hardwareStatus.isEnabled,
                                onPreview = {
                                    haptics.select()
                                    onPreviewRipple()
                                },
                                onRewrite = {
                                    haptics.select()
                                    editingTag = tag
                                    showWriteDialog = true
                                },
                                onDelete = {
                                    haptics.select()
                                    pendingDeleteTag = tag
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showWriteDialog) {
        WriteNfcTagDialog(
            editingTag = editingTag,
            initialItem = if (editingTag == null) initialWriteTargetItem else null,
            initialProject = if (editingTag == null) initialWriteTargetProject else null,
            workItems = workItems.filter { it.statusEnum != WorkStatus.DONE },
            projects = projects.filter { !it.archived },
            hardwareStatus = hardwareStatus,
            rippleOriginPreference = rippleOriginPreference,
            reducedMotion = reducedMotion,
            onDismiss = {
                onRegisterTagWriter(null)
                showWriteDialog = false
                editingTag = null
            },
            onRegisterTagWriter = onRegisterTagWriter,
            onSaveWrittenTag = onSaveWrittenTag,
            onWriteSucceeded = {
                haptics.nfcWriteSuccess()
                onPreviewRipple()
            }
        )
    }

    pendingDeleteTag?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteTag = null },
            title = { Text("Remove NFC tag?") },
            text = {
                Text(
                    "\"${target.label}\" will be removed from your saved list. The physical sticker itself can still be rewritten anytime."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val id = target.id
                        pendingDeleteTag = null
                        haptics.deleteSparks()
                        scope.launch { onDeleteTag(id) }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("nfc_confirm_delete_button")
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteTag = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun NfcDisabledBanner(onOpenSettings: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("nfc_disabled_banner")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Nfc,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "NFC is turned off",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Text(
                        text = "Turn on NFC in system settings to scan or write TaskPulse tags.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.88f)
                    )
                }
            }
            OutlinedButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("nfc_open_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Open NFC settings")
            }
        }
    }
}

@Composable
private fun NfcEmptyStateCard(
    nfcEnabled: Boolean,
    onWriteFirst: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("nfc_empty_state_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Nfc,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(32.dp)
                )
            }
            Text(
                text = "Tap a sticker, start focusing",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Write any blank NFC tag to launch a task timer, jump into a project, or open Quick Add with a single tap.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = if (nfcEnabled) onWriteFirst else onOpenSettings,
                modifier = Modifier.testTag("nfc_write_first_button")
            ) {
                Icon(
                    imageVector = if (nfcEnabled) Icons.Rounded.Add else Icons.Rounded.Settings,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (nfcEnabled) "Write first tag" else "Turn on NFC")
            }
        }
    }
}

@Composable
private fun NfcTagRowCard(
    tag: NfcTagRecord,
    nfcEnabled: Boolean,
    onPreview: () -> Unit,
    onRewrite: () -> Unit,
    onDelete: () -> Unit
) {
    val actionIcon = when (tag.actionEnum) {
        NfcTagActionType.FOCUS_AND_START -> Icons.Rounded.PlayArrow
        NfcTagActionType.FOCUS_SELECT -> Icons.Rounded.RadioButtonChecked
        NfcTagActionType.OPEN_PROJECT -> Icons.Rounded.FolderOpen
        NfcTagActionType.TOGGLE_FOCUS -> Icons.Rounded.Timer
        NfcTagActionType.QUICK_ADD -> Icons.Rounded.Bolt
    }
    val lastTappedLabel = remember(tag.lastTappedAtMillis) {
        if (tag.lastTappedAtMillis <= 0L) {
            "Never tapped"
        } else {
            "Tapped " + DateUtils.getRelativeTimeSpanString(
                tag.lastTappedAtMillis,
                System.currentTimeMillis(),
                DateUtils.MINUTE_IN_MILLIS,
                DateUtils.FORMAT_ABBREV_RELATIVE
            )
        }
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("nfc_tag_row_${tag.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = actionIcon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tag.label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (tag.actionEnum.requiresTarget && tag.targetTitleSnapshot.isNotBlank()) {
                        Text(
                            text = tag.targetTitleSnapshot,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        ) {
                            Text(
                                text = tag.actionEnum.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Text(
                            text = lastTappedLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onPreview) {
                    Icon(
                        imageVector = Icons.Rounded.TouchApp,
                        contentDescription = "Preview ripple"
                    )
                }
                IconButton(onClick = onRewrite, enabled = nfcEnabled) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Rewrite tag"
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete tag",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WriteNfcTagDialog(
    editingTag: NfcTagRecord?,
    initialItem: WorkItem?,
    initialProject: Project?,
    workItems: List<WorkItem>,
    projects: List<Project>,
    hardwareStatus: NfcHardwareStatus,
    rippleOriginPreference: NfcRippleOrigin,
    reducedMotion: Boolean,
    onDismiss: () -> Unit,
    onRegisterTagWriter: (((Tag) -> Unit)?) -> Unit,
    onSaveWrittenTag: suspend (
        existingTagId: String?,
        tagId: String,
        label: String,
        actionType: NfcTagActionType,
        targetId: String,
        targetTitleSnapshot: String
    ) -> Result<Unit>,
    onWriteSucceeded: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var actionType by remember {
        mutableStateOf(
            when {
                editingTag != null -> editingTag.actionEnum
                initialItem != null -> NfcTagActionType.FOCUS_AND_START
                initialProject != null -> NfcTagActionType.OPEN_PROJECT
                else -> NfcTagActionType.FOCUS_AND_START
            }
        )
    }
    var selectedTargetId by remember {
        mutableStateOf(
            when {
                editingTag != null -> editingTag.targetId
                initialItem != null -> initialItem.id
                initialProject != null -> initialProject.id
                else -> ""
            }
        )
    }
    val projectById = remember(projects) { projects.associateBy { it.id } }
    fun safeTaskTitle(item: WorkItem): String = PublicAliasGenerator.displayTitle(
        item = item.toShared(),
        project = projectById[item.projectId]?.toShared(),
        unlockedProjectIds = emptySet()
    )

    var label by remember {
        mutableStateOf(
            when {
                editingTag != null -> editingTag.label
                initialItem != null -> safeTaskTitle(initialItem).take(36)
                initialProject != null -> initialProject.name.take(36)
                else -> ""
            }
        )
    }
    var stage by remember { mutableStateOf<WriteTagStage>(WriteTagStage.Configure) }
    var targetSearchQuery by remember { mutableStateOf("") }

    val selectedTargetTitle = remember(actionType, selectedTargetId, workItems, projects, projectById) {
        when (actionType) {
            NfcTagActionType.FOCUS_AND_START, NfcTagActionType.FOCUS_SELECT ->
                workItems.firstOrNull { it.id == selectedTargetId }?.let { safeTaskTitle(it) }.orEmpty()
            NfcTagActionType.OPEN_PROJECT ->
                projects.firstOrNull { it.id == selectedTargetId }?.name.orEmpty()
            else -> ""
        }
    }

    val canProceed = label.trim().isNotEmpty() &&
        (!actionType.requiresTarget || (selectedTargetId.isNotBlank() && selectedTargetTitle.isNotBlank()))

    val rotation = remember(context) { queryDisplayRotation(context) }
    val radarOrigin = remember(rippleOriginPreference, hardwareStatus, rotation) {
        resolveNfcRippleOrigin(rippleOriginPreference, hardwareStatus, rotation)
    }

    fun beginWrite(payload: NfcPayload, tag: Tag) {
        onRegisterTagWriter(null)
        stage = WriteTagStage.Writing
        scope.launch {
            val ndefMessage = NfcUriCodec.buildNdefMessage(context, payload)
            val writeResult = withContext(Dispatchers.IO) {
                NfcUriCodec.writePayloadToTag(tag, ndefMessage)
            }
            if (writeResult.isFailure) {
                stage = WriteTagStage.Error(
                    message = writeResult.exceptionOrNull()?.message
                        ?: "Couldn't write tag. Try holding it steady.",
                    payload = payload
                )
                return@launch
            }
            val saveResult = onSaveWrittenTag(
                editingTag?.id,
                payload.tagId,
                label.trim().take(48),
                payload.action,
                payload.targetId,
                selectedTargetTitle.take(100)
            )
            if (saveResult.isSuccess) {
                stage = WriteTagStage.Success(label.trim().take(48))
                onWriteSucceeded()
            } else {
                stage = WriteTagStage.Error(
                    message = "Tag was written, but saving to your list failed. Please try again.",
                    payload = payload
                )
            }
        }
    }

    DisposableEffect(stage) {
        val waiting = stage as? WriteTagStage.WaitingForTag
        if (waiting != null) {
            onRegisterTagWriter { tag -> beginWrite(waiting.payload, tag) }
        } else {
            onRegisterTagWriter(null)
        }
        onDispose { onRegisterTagWriter(null) }
    }

    val waitingStage = stage as? WriteTagStage.WaitingForTag
    if (waitingStage != null) {
        FullScreenNfcWriteWaveDialog(
            tagLabel = label.trim().ifBlank { actionType.label },
            actionLabel = actionType.label,
            targetSummary = selectedTargetTitle.takeIf { actionType.requiresTarget && it.isNotBlank() },
            originUv = radarOrigin,
            usesCoilOrigin = rippleOriginPreference == NfcRippleOrigin.NFC_COIL &&
                hardwareStatus.rawCoilPortraitUv != null,
            reducedMotion = reducedMotion,
            onBack = { stage = WriteTagStage.Configure },
            onCancel = onDismiss
        )
        return
    }

    Dialog(
        onDismissRequest = {
            if (stage !is WriteTagStage.Writing) onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .testTag("nfc_write_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (editingTag == null) "Write NFC tag" else "Rewrite NFC tag",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    IconButton(
                        onClick = onDismiss,
                        enabled = stage !is WriteTagStage.Writing
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }

                AnimatedContent(targetState = stage, label = "nfc_write_stage") { current ->
                    when (current) {
                        WriteTagStage.Configure -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 460.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                OutlinedTextField(
                                    value = label,
                                    onValueChange = { if (it.length <= 48) label = it },
                                    label = { Text("Tag label") },
                                    placeholder = { Text("e.g. Desk sticker") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("nfc_label_input")
                                )

                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "Action on tap",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    ConnectedNfcActionSegments(
                                        selectedAction = actionType,
                                        onSelectAction = { entry ->
                                            if (actionType != entry) {
                                                actionType = entry
                                                selectedTargetId = ""
                                                targetSearchQuery = ""
                                                if (label.isBlank() && !entry.requiresTarget) {
                                                    label = entry.label
                                                }
                                            }
                                        }
                                    )
                                }

                                if (actionType == NfcTagActionType.FOCUS_AND_START ||
                                    actionType == NfcTagActionType.FOCUS_SELECT
                                ) {
                                    val nowMillis = remember { System.currentTimeMillis() }
                                    val groupedTasks = remember(workItems, projectById, targetSearchQuery, nowMillis) {
                                        buildGroupedNfcTaskOptions(
                                            workItems = workItems,
                                            projectById = projectById,
                                            query = targetSearchQuery,
                                            nowMillis = nowMillis
                                        )
                                    }
                                    GroupedTargetPickerSection(
                                        title = "Choose a task",
                                        searchPlaceholder = "Search tasks or projects…",
                                        emptyText = "No matching open tasks.",
                                        query = targetSearchQuery,
                                        onQueryChange = { targetSearchQuery = it },
                                        groups = groupedTasks,
                                        selectedId = selectedTargetId,
                                        onSelect = { id, displayName ->
                                            selectedTargetId = id
                                            if (label.isBlank()) label = displayName.take(36)
                                        }
                                    )
                                } else if (actionType == NfcTagActionType.OPEN_PROJECT) {
                                    val groupedProjects = remember(projects, targetSearchQuery) {
                                        buildGroupedNfcProjectOptions(
                                            projects = projects,
                                            query = targetSearchQuery
                                        )
                                    }
                                    GroupedTargetPickerSection(
                                        title = "Choose a project",
                                        searchPlaceholder = "Search projects…",
                                        emptyText = "No matching active projects.",
                                        query = targetSearchQuery,
                                        onQueryChange = { targetSearchQuery = it },
                                        groups = groupedProjects,
                                        selectedId = selectedTargetId,
                                        onSelect = { id, name ->
                                            selectedTargetId = id
                                            if (label.isBlank()) label = name.take(36)
                                        }
                                    )
                                }
                            }
                        }

                        is WriteTagStage.WaitingForTag -> Unit

                        WriteTagStage.Writing -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator()
                                Text(
                                    text = "Writing tag… hold steady",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        }

                        is WriteTagStage.Success -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(56.dp)
                                )
                                Text(
                                    text = "Tag written!",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "\"${current.label}\" is ready to tap anytime.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        is WriteTagStage.Error -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(48.dp)
                                )
                                Text(
                                    text = "Couldn't write tag",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = current.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    when (val current = stage) {
                        WriteTagStage.Configure -> {
                            TextButton(onClick = onDismiss) { Text("Cancel") }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                enabled = canProceed,
                                onClick = {
                                    val tagId = editingTag?.id?.takeIf { it.isNotBlank() }
                                        ?: NfcUriCodec.generateTagId()
                                    val payload = NfcPayload(
                                        action = actionType,
                                        targetId = if (actionType.requiresTarget) selectedTargetId else "",
                                        tagId = tagId
                                    )
                                    stage = WriteTagStage.WaitingForTag(payload)
                                },
                                modifier = Modifier.testTag("nfc_ready_to_write_button")
                            ) {
                                Text("Continue")
                            }
                        }
                        is WriteTagStage.WaitingForTag -> Unit
                        WriteTagStage.Writing -> Unit
                        is WriteTagStage.Success -> {
                            Button(onClick = onDismiss) { Text("Done") }
                        }
                        is WriteTagStage.Error -> {
                            TextButton(onClick = { stage = WriteTagStage.Configure }) { Text("Edit") }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(onClick = { stage = WriteTagStage.WaitingForTag(current.payload) }) {
                                Text("Try again")
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class NfcTargetOption(
    val id: String,
    val title: String,
    val subtitle: String,
    val accentColor: Color,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val isLocked: Boolean = false
)

private data class NfcTargetGroup(
    val header: String,
    val items: List<NfcTargetOption>
)

@Composable
private fun ConnectedNfcActionSegments(
    selectedAction: NfcTagActionType,
    onSelectAction: (NfcTagActionType) -> Unit
) {
    val rows = remember {
        val all = NfcTagActionType.entries
        val split = (all.size + 1) / 2
        listOf(all.take(split), all.drop(split)).filter { it.isNotEmpty() }
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        rows.forEachIndexed { rowIdx, rowItems ->
            val topOuter = if (rowIdx == 0) 20.dp else 6.dp
            val bottomOuter = if (rowIdx == rows.lastIndex) 20.dp else 6.dp
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                rowItems.forEachIndexed { colIdx, entry ->
                    val isSelected = selectedAction == entry
                    val shape = if (isSelected) {
                        RoundedCornerShape(20.dp)
                    } else {
                        RoundedCornerShape(
                            topStart = if (colIdx == 0) topOuter else 6.dp,
                            topEnd = if (colIdx == rowItems.lastIndex) topOuter else 6.dp,
                            bottomStart = if (colIdx == 0) bottomOuter else 6.dp,
                            bottomEnd = if (colIdx == rowItems.lastIndex) bottomOuter else 6.dp
                        )
                    }
                    Surface(
                        onClick = { onSelectAction(entry) },
                        shape = shape,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        contentColor = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .semantics { selected = isSelected }
                            .testTag("nfc_action_${entry.name}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text(
                                text = entry.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun buildGroupedNfcTaskOptions(
    workItems: List<WorkItem>,
    projectById: Map<String, Project>,
    query: String,
    nowMillis: Long
): List<NfcTargetGroup> {
    val cleanQuery = query.trim().lowercase()
    val todayBucket = mutableListOf<NfcTargetOption>()
    val upcomingBucket = mutableListOf<NfcTargetOption>()
    val otherBucket = mutableListOf<NfcTargetOption>()

    workItems
        .filter { it.statusEnum != WorkStatus.DONE }
        .forEach { item ->
            val project = projectById[item.projectId]
            val displayTitle = PublicAliasGenerator.displayTitle(
                item = item.toShared(),
                project = project?.toShared(),
                unlockedProjectIds = emptySet()
            )
            val projectLabel = project?.name ?: SharedRecurrenceEngine.INBOX_DISPLAY_NAME
            val matches = cleanQuery.isEmpty() ||
                displayTitle.lowercase().contains(cleanQuery) ||
                projectLabel.lowercase().contains(cleanQuery)
            if (!matches) return@forEach

            val isRunning = item.statusEnum == WorkStatus.IN_PROGRESS || item.statusEnum == WorkStatus.PAUSED
            val scheduleLabel = if (item.scheduledStartMillis > 0L) {
                SharedTimeFormatting.formatRelativeDay(item.scheduledStartMillis, nowMillis)
            } else {
                "${item.effectiveWorkPeriods}×${item.effectiveWorkMinutes}m"
            }
            val colorEnum = project?.let { ProjectColor.safeValueOf(it.colorKey) } ?: ProjectColor.SKY
            val iconVec = project?.let { ProjectIcon.safeValueOf(it.iconKey).vector } ?: Icons.Rounded.Timer
            val option = NfcTargetOption(
                id = item.id,
                title = displayTitle.ifBlank { "Untitled" },
                subtitle = "$projectLabel • $scheduleLabel",
                accentColor = colorEnum.solid,
                icon = iconVec,
                isLocked = project?.protectedProject == true
            )
            when {
                isRunning || (item.scheduledStartMillis > 0L && SharedTimeFormatting.isSameDay(item.scheduledStartMillis, nowMillis)) ->
                    todayBucket += option
                item.scheduledStartMillis > nowMillis ->
                    upcomingBucket += option
                else ->
                    otherBucket += option
            }
        }

    return buildList {
        if (todayBucket.isNotEmpty()) add(NfcTargetGroup("Today & In Progress", todayBucket))
        if (upcomingBucket.isNotEmpty()) add(NfcTargetGroup("Upcoming", upcomingBucket))
        if (otherBucket.isNotEmpty()) add(NfcTargetGroup("Other open tasks", otherBucket))
    }
}

private fun buildGroupedNfcProjectOptions(
    projects: List<Project>,
    query: String
): List<NfcTargetGroup> {
    val cleanQuery = query.trim().lowercase()
    val items = projects
        .filter { !it.archived }
        .filter { cleanQuery.isEmpty() || it.name.lowercase().contains(cleanQuery) }
        .map { project ->
            NfcTargetOption(
                id = project.id,
                title = project.name.ifBlank { "Untitled project" },
                subtitle = if (project.protectedProject) "Locked project" else "Active project",
                accentColor = ProjectColor.safeValueOf(project.colorKey).solid,
                icon = ProjectIcon.safeValueOf(project.iconKey).vector,
                isLocked = project.protectedProject
            )
        }
    return if (items.isEmpty()) emptyList() else listOf(NfcTargetGroup("Active projects", items))
}

@Composable
private fun GroupedTargetPickerSection(
    title: String,
    searchPlaceholder: String,
    emptyText: String,
    query: String,
    onQueryChange: (String) -> Unit,
    groups: List<NfcTargetGroup>,
    selectedId: String,
    onSelect: (String, String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text(searchPlaceholder) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = if (query.isNotEmpty()) {
                {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                    }
                }
            } else {
                null
            },
            singleLine = true,
            shape = CircleShape,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("nfc_target_search_input")
        )
        if (groups.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = emptyText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            groups.forEach { group ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = group.header,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 6.dp, top = 4.dp, bottom = 2.dp)
                    )
                    group.items.forEachIndexed { idx, option ->
                        val isSelected = option.id == selectedId
                        val isFirst = idx == 0
                        val isLast = idx == group.items.lastIndex
                        val shape = if (isSelected) {
                            RoundedCornerShape(18.dp)
                        } else {
                            RoundedCornerShape(
                                topStart = if (isFirst) 18.dp else 6.dp,
                                topEnd = if (isFirst) 18.dp else 6.dp,
                                bottomStart = if (isLast) 18.dp else 6.dp,
                                bottomEnd = if (isLast) 18.dp else 6.dp
                            )
                        }
                        Surface(
                            onClick = { onSelect(option.id, option.title) },
                            shape = shape,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { selected = isSelected }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(option.accentColor.copy(alpha = 0.18f))
                                ) {
                                    Icon(
                                        imageVector = option.icon,
                                        contentDescription = null,
                                        tint = option.accentColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = option.title,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (option.isLocked) {
                                            Icon(
                                                imageVector = Icons.Rounded.Lock,
                                                contentDescription = "Protected",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = option.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isSelected) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Selected",
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FullScreenNfcWriteWaveDialog(
    tagLabel: String,
    actionLabel: String,
    targetSummary: String?,
    originUv: Offset,
    usesCoilOrigin: Boolean,
    reducedMotion: Boolean,
    onBack: () -> Unit,
    onCancel: () -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "nfc_blue_wave")
    val wavePhase by if (reducedMotion) {
        remember { androidx.compose.runtime.mutableFloatStateOf(0.45f) }
    } else {
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "nfc_blue_wave_phase"
        )
    }

    Dialog(
        onDismissRequest = onBack,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF040A1A))
                .testTag("nfc_write_fullscreen_wave")
        ) {
            // Full-screen sea of blue dots pulsing calmly outward from the NFC antenna coil.
            Canvas(modifier = Modifier.fillMaxSize()) {
                val origin = Offset(
                    x = originUv.x.coerceIn(0.08f, 0.92f) * size.width,
                    y = originUv.y.coerceIn(0.06f, 0.88f) * size.height
                )
                val maxDist = kotlin.math.hypot(
                    maxOf(origin.x, size.width - origin.x).toDouble(),
                    maxOf(origin.y, size.height - origin.y).toDouble()
                ).toFloat().coerceAtLeast(1f)

                drawRect(
                    brush = Brush.radialGradient(
                        0f to Color(0xFF143C8A).copy(alpha = 0.62f),
                        0.45f to Color(0xFF091B45).copy(alpha = 0.45f),
                        1f to Color(0xFF040A1A),
                        center = origin,
                        radius = maxDist * 0.85f
                    )
                )

                val spacing = 19.dp.toPx()
                val baseDotR = 1.65.dp.toPx()
                val peakBoostR = 2.65.dp.toPx()
                val cols = (size.width / spacing).toInt() + 1
                val rows = (size.height / spacing).toInt() + 1
                val offsetX = (size.width - (cols - 1) * spacing) * 0.5f
                val offsetY = (size.height - (rows - 1) * spacing) * 0.5f

                for (r in 0 until rows) {
                    val y = offsetY + r * spacing
                    for (c in 0 until cols) {
                        val x = offsetX + c * spacing
                        val dist = kotlin.math.hypot((x - origin.x).toDouble(), (y - origin.y).toDouble()).toFloat()
                        val normDist = dist / maxDist
                        val edgeFade = (1f - normDist * 0.72f).coerceIn(0.18f, 1f)

                        val wave = if (reducedMotion) {
                            (kotlin.math.cos(normDist * 10f).toFloat() * 0.5f + 0.5f) * 0.55f
                        } else {
                            // Two soft outward-moving crests per cycle.
                            val raw = kotlin.math.sin((normDist * 2.8f - wavePhase * 2f) * Math.PI * 2.0).toFloat()
                            val crest = ((raw + 1f) * 0.5f)
                            crest * crest * crest
                        }

                        val radius = baseDotR + wave * peakBoostR * edgeFade
                        val dotColor = androidx.compose.ui.graphics.lerp(
                            Color(0xFF1F4F99),
                            Color(0xFF8CD0FF),
                            wave
                        ).copy(alpha = (0.20f + wave * 0.72f) * edgeFade)

                        drawCircle(
                            color = dotColor,
                            radius = radius,
                            center = Offset(x, y)
                        )
                    }
                }

                // Minimal phone silhouette guide around the glowing coil beacon.
                val guideH = size.height * 0.24f
                val guideW = guideH * 0.54f
                val guideLeft = (origin.x - guideW * 0.5f).coerceIn(20.dp.toPx(), (size.width - guideW - 20.dp.toPx()).coerceAtLeast(20.dp.toPx()))
                val guideTop = (origin.y - guideH * 0.28f).coerceIn(24.dp.toPx(), (size.height - guideH - 24.dp.toPx()).coerceAtLeast(24.dp.toPx()))
                drawRoundRect(
                    color = Color(0xFF7BC4FF).copy(alpha = 0.26f),
                    topLeft = Offset(guideLeft, guideTop),
                    size = Size(guideW, guideH),
                    cornerRadius = CornerRadius(18.dp.toPx()),
                    style = Stroke(width = 1.5.dp.toPx())
                )

                // Luminous coil beacon halo.
                drawCircle(
                    brush = Brush.radialGradient(
                        0f to Color(0xFFE3F5FF),
                        0.32f to Color(0xFF5FB8FF).copy(alpha = 0.78f),
                        1f to Color.Transparent,
                        center = origin,
                        radius = 36.dp.toPx()
                    ),
                    radius = 36.dp.toPx(),
                    center = origin
                )
                drawCircle(
                    color = Color.White,
                    radius = 6.dp.toPx(),
                    center = origin
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF0E2554).copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, Color(0xFF6CB8FF).copy(alpha = 0.35f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Nfc,
                                contentDescription = null,
                                tint = Color(0xFF9AD5FF),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = actionLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFFE8F4FF)
                            )
                        }
                    }
                    IconButton(
                        onClick = onCancel,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cancel",
                            tint = Color.White
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = Color(0xFF071636).copy(alpha = 0.84f),
                    border = BorderStroke(1.dp, Color(0xFF6CB8FF).copy(alpha = 0.28f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 420.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 20.dp)
                    ) {
                        Text(
                            text = "Ready to write",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = if (targetSummary != null) {
                                "$tagLabel • $targetSummary"
                            } else {
                                tagLabel
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(0xFF8CD0FF),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = if (usesCoilOrigin) {
                                "Hold a blank or rewritable tag near the glowing dot on the back of your phone."
                            } else {
                                "Hold a blank or rewritable tag against the back of your phone until it confirms."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFC8DFF5),
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = onBack,
                                border = BorderStroke(1.dp, Color(0xFF6CB8FF).copy(alpha = 0.45f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFE8F4FF)),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Back")
                            }
                            TextButton(
                                onClick = onCancel,
                                colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFB5D6F7)),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Cancel")
                            }
                        }
                    }
                }
            }
        }
    }
}

