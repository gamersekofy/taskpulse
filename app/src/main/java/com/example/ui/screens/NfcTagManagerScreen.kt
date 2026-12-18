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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonChecked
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
import com.example.data.WorkItem
import com.example.data.WorkStatus
import com.example.nfc.NfcHardwareStatus
import com.example.nfc.NfcPayload
import com.example.nfc.NfcUriCodec
import com.example.nfc.openNfcSettings
import com.example.nfc.queryDisplayRotation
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
    var label by remember {
        mutableStateOf(
            when {
                editingTag != null -> editingTag.label
                initialItem != null -> initialItem.title.take(36)
                initialProject != null -> initialProject.name.take(36)
                else -> ""
            }
        )
    }
    var stage by remember { mutableStateOf<WriteTagStage>(WriteTagStage.Configure) }

    val selectedTargetTitle = remember(actionType, selectedTargetId, workItems, projects) {
        when (actionType) {
            NfcTagActionType.FOCUS_AND_START, NfcTagActionType.FOCUS_SELECT ->
                workItems.firstOrNull { it.id == selectedTargetId }?.title.orEmpty()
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
                .padding(horizontal = 20.dp, vertical = 24.dp)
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
                                    .heightIn(max = 420.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                OutlinedTextField(
                                    value = label,
                                    onValueChange = { if (it.length <= 48) label = it },
                                    label = { Text("Tag label") },
                                    placeholder = { Text("e.g. Desk sticker") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("nfc_label_input")
                                )

                                Text(
                                    text = "Action on tap",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    NfcTagActionType.entries.forEach { entry ->
                                        FilterChip(
                                            selected = actionType == entry,
                                            onClick = {
                                                if (actionType != entry) {
                                                    actionType = entry
                                                    selectedTargetId = ""
                                                    if (label.isBlank() && !entry.requiresTarget) {
                                                        label = entry.label
                                                    }
                                                }
                                            },
                                            label = { Text(entry.label) }
                                        )
                                    }
                                }

                                if (actionType == NfcTagActionType.FOCUS_AND_START ||
                                    actionType == NfcTagActionType.FOCUS_SELECT
                                ) {
                                    TargetPickerSection(
                                        title = "Choose a task",
                                        emptyText = "No open tasks available. Create one first.",
                                        options = workItems.map { it.id to it.title },
                                        selectedId = selectedTargetId,
                                        onSelect = { id, title ->
                                            selectedTargetId = id
                                            if (label.isBlank()) label = title.take(36)
                                        }
                                    )
                                } else if (actionType == NfcTagActionType.OPEN_PROJECT) {
                                    TargetPickerSection(
                                        title = "Choose a project",
                                        emptyText = "No active projects available.",
                                        options = projects.map { it.id to it.name },
                                        selectedId = selectedTargetId,
                                        onSelect = { id, name ->
                                            selectedTargetId = id
                                            if (label.isBlank()) label = name.take(36)
                                        }
                                    )
                                }
                            }
                        }

                        is WriteTagStage.WaitingForTag -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                NfcRadarIndicator(
                                    originUv = radarOrigin,
                                    reducedMotion = reducedMotion
                                )
                                Text(
                                    text = "Ready to write",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (rippleOriginPreference == NfcRippleOrigin.NFC_COIL &&
                                        hardwareStatus.rawCoilPortraitUv != null
                                    ) {
                                        "Hold a blank or rewritable NFC tag near the highlighted sensor spot on the back of your phone."
                                    } else {
                                        "Hold a blank or rewritable NFC tag against the back of your phone until it confirms."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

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
                        is WriteTagStage.WaitingForTag -> {
                            TextButton(onClick = { stage = WriteTagStage.Configure }) { Text("Back") }
                        }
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

@Composable
private fun TargetPickerSection(
    title: String,
    emptyText: String,
    options: List<Pair<String, String>>,
    selectedId: String,
    onSelect: (String, String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (options.isEmpty()) {
            Text(
                text = emptyText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    options.take(25).forEach { (id, name) ->
                        val isSelected = id == selectedId
                        Surface(
                            onClick = { onSelect(id, name) },
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                            } else {
                                Color.Transparent
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(selected = isSelected, onClick = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = name.ifBlank { "Untitled" },
                                    style = MaterialTheme.typography.bodyMedium,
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
}

@Composable
private fun NfcRadarIndicator(
    originUv: Offset,
    reducedMotion: Boolean
) {
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val infinite = rememberInfiniteTransition(label = "nfc_radar")
    val phase by if (reducedMotion) {
        remember { androidx.compose.runtime.mutableFloatStateOf(0.5f) }
    } else {
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "nfc_radar_phase"
        )
    }

    Box(
        modifier = Modifier
            .size(width = 164.dp, height = 164.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFF14121C))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(24.dp)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val phoneH = size.height * 0.74f
            val phoneW = phoneH * 0.56f
            val left = (size.width - phoneW) * 0.5f
            val top = (size.height - phoneH) * 0.5f
            val ox = left + originUv.x.coerceIn(0.08f, 0.92f) * phoneW
            val oy = top + originUv.y.coerceIn(0.04f, 0.94f) * phoneH

            drawRoundRect(
                color = Color(0xFF232032),
                topLeft = Offset(left, top),
                size = Size(phoneW, phoneH),
                cornerRadius = CornerRadius(14.dp.toPx())
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.34f),
                topLeft = Offset(left, top),
                size = Size(phoneW, phoneH),
                cornerRadius = CornerRadius(14.dp.toPx()),
                style = Stroke(width = 1.6.dp.toPx())
            )

            for (ring in 0 until 3) {
                val p = (phase + ring / 3f) % 1f
                val inv = 1f - p
                val r = 10.dp.toPx() + p * 54.dp.toPx()
                drawCircle(
                    color = primary.copy(alpha = inv * 0.75f),
                    radius = r,
                    center = Offset(ox, oy),
                    style = Stroke(width = 2.2.dp.toPx())
                )
            }
            drawCircle(
                brush = Brush.radialGradient(
                    0f to Color.White,
                    0.5f to tertiary.copy(alpha = 0.7f),
                    1f to Color.Transparent,
                    center = Offset(ox, oy),
                    radius = 18.dp.toPx()
                ),
                radius = 18.dp.toPx(),
                center = Offset(ox, oy)
            )
            drawCircle(
                color = Color.White,
                radius = 4.5.dp.toPx(),
                center = Offset(ox, oy)
            )
        }
    }
}
