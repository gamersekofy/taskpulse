package com.example.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.DashboardData
import com.example.data.WorkPriority
import com.example.nlp.AiCoreSupportStatus
import com.example.nlp.AiCoreTaskEnhancer
import com.example.nlp.ChatRole
import com.example.nlp.LocalScheduleChatEngine
import com.example.nlp.ScheduleChatDraftTask
import com.example.nlp.ScheduleChatMessage
import com.example.shared.NlpParseSource
import com.example.shared.NlpParsedTask
import com.example.ui.components.PulseModalBottomSheet
import com.example.ui.components.rememberExpressiveHaptics
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/**
 * Experimental on-device scheduling chat sheet.
 * Runs conversational Gemini Nano via AICore when available, with a greeting-aware local fallback
 * for unsupported devices or timeouts. Never leaks protected project task titles outside unlocked projects.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleChatSheet(
    data: DashboardData,
    nowMillis: Long,
    unlockedProjectIds: Set<String>,
    aiCoreEnabled: Boolean,
    onDismiss: () -> Unit,
    onApproveDraft: (NlpParsedTask) -> Unit,
    onEditDraft: (WorkItemDraft) -> Unit
) {
    val haptics = rememberExpressiveHaptics()
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()

    var aiStatus by remember { mutableStateOf(AiCoreSupportStatus.UNAVAILABLE) }
    LaunchedEffect(aiCoreEnabled) {
        aiStatus = if (aiCoreEnabled) {
            runCatching { AiCoreTaskEnhancer.checkAiCoreSupport().status }
                .getOrDefault(AiCoreSupportStatus.UNAVAILABLE)
        } else {
            AiCoreSupportStatus.UNAVAILABLE
        }
    }
    val aiReady = aiCoreEnabled && aiStatus == AiCoreSupportStatus.AVAILABLE
    val engineBadgeText = when {
        !aiCoreEnabled -> "Local Planner"
        aiStatus == AiCoreSupportStatus.AVAILABLE -> "On-Device AI"
        aiStatus == AiCoreSupportStatus.DOWNLOADABLE -> "Model downloadable"
        aiStatus == AiCoreSupportStatus.DOWNLOADING -> "Downloading model"
        else -> "Local Planner"
    }

    val suggestionChips = remember(data.workItems, data.projects, unlockedProjectIds, nowMillis / 60_000L) {
        LocalScheduleChatEngine.buildSuggestionChips(data, nowMillis, unlockedProjectIds)
    }
    var savedMessagesJson by rememberSaveable { mutableStateOf("[]") }
    val messages = remember {
        mutableStateListOf<ScheduleChatMessage>().apply {
            addAll(decodeChatMessages(savedMessagesJson))
        }
    }
    LaunchedEffect(messages.size, messages.lastOrNull()?.id, messages.lastOrNull()?.drafts) {
        savedMessagesJson = encodeChatMessages(messages)
    }
    var promptText by rememberSaveable { mutableStateOf("") }
    var isThinking by remember { mutableStateOf(false) }

    fun sendMessage(raw: String) {
        val text = raw.trim()
        if (text.isEmpty() || isThinking) return
        haptics.select()
        promptText = ""
        val priorHistory = messages.toList()
        messages.add(ScheduleChatMessage(role = ChatRole.USER, text = text))
        savedMessagesJson = encodeChatMessages(messages)
        isThinking = true
        scope.launch {
            val reply = LocalScheduleChatEngine.respond(
                userPrompt = text,
                data = data,
                nowMillis = nowMillis,
                unlockedProjectIds = unlockedProjectIds,
                aiCoreAvailable = aiReady,
                history = priorHistory
            )
            messages.add(reply)
            savedMessagesJson = encodeChatMessages(messages)
            isThinking = false
            listState.animateScrollToItem((messages.size - 1).coerceAtLeast(0))
        }
    }

    PulseModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 320.dp, max = 560.dp)
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp)
                .imePadding()
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Planner chat",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = engineBadgeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("chat_engine_badge")
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("chat_close_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close planner chat")
                }
            }

            if (messages.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Ask about your schedule, chat, get a daily report, or draft tasks.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (aiCoreEnabled && aiStatus == AiCoreSupportStatus.DOWNLOADABLE) {
                            Text(
                                text = "Gemini Nano is supported here once downloaded by Android system services. Local Planner is active in the meantime.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else if (aiCoreEnabled && aiStatus == AiCoreSupportStatus.DOWNLOADING) {
                            Text(
                                text = "Gemini Nano is downloading in the background. Local Planner is active in the meantime.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(end = 4.dp)
                        ) {
                            items(suggestionChips) { chip ->
                                AssistChip(
                                    onClick = { sendMessage(chip) },
                                    label = { Text(chip, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    modifier = Modifier.testTag("chat_suggestion_chip")
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f, fill = true)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(messages, key = { it.id }) { msg ->
                        ChatBubble(
                            message = msg,
                            onApproveDraft = { draftId, parsed ->
                                haptics.confirm()
                                onApproveDraft(parsed)
                                val idx = messages.indexOfFirst { it.id == msg.id }
                                if (idx >= 0) {
                                    messages[idx] = messages[idx].copy(
                                        drafts = messages[idx].drafts.map {
                                            if (it.id == draftId) it.copy(approved = true) else it
                                        }
                                    )
                                    savedMessagesJson = encodeChatMessages(messages)
                                }
                            },
                            onEditDraft = { draft ->
                                onEditDraft(
                                    WorkItemDraft(
                                        projectId = draft.parsed.matchedProjectId,
                                        title = draft.parsed.title,
                                        notes = "",
                                        priority = WorkPriority.safeValueOf(draft.parsed.priority),
                                        scheduledStartMillis = draft.parsed.scheduledStartMillis,
                                        scheduleHasTime = draft.parsed.scheduleHasTime,
                                        deadlineMillis = draft.parsed.deadlineMillis,
                                        deadlineHasTime = draft.parsed.deadlineHasTime,
                                        workMinutes = draft.parsed.pomodoroWorkMinutes.toInt().coerceIn(5, 90),
                                        breakMinutes = draft.parsed.pomodoroBreakMinutes.toInt().coerceIn(1, 30),
                                        workPeriods = draft.parsed.pomodoroWorkPeriods.toInt().coerceIn(1, 12),
                                        breakCount = draft.parsed.pomodoroBreakCount.toInt().coerceIn(0, 12)
                                    )
                                )
                                onDismiss()
                            },
                            onDismissDraft = { draftId ->
                                val idx = messages.indexOfFirst { it.id == msg.id }
                                if (idx >= 0) {
                                    messages[idx] = messages[idx].copy(
                                        drafts = messages[idx].drafts.map {
                                            if (it.id == draftId) it.copy(dismissed = true) else it
                                        }
                                    )
                                    savedMessagesJson = encodeChatMessages(messages)
                                }
                            }
                        )
                    }
                }
            }

            if (isThinking) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = promptText,
                    onValueChange = { promptText = it },
                    placeholder = { Text("Daily report or add tasks…") },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { sendMessage(promptText) }),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_prompt_input")
                )
                FilledIconButton(
                    onClick = { sendMessage(promptText) },
                    enabled = promptText.isNotBlank() && !isThinking,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("chat_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send")
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(
    message: ScheduleChatMessage,
    onApproveDraft: (String, NlpParsedTask) -> Unit,
    onEditDraft: (ScheduleChatDraftTask) -> Unit,
    onDismissDraft: (String) -> Unit
) {
    val isUser = message.role == ChatRole.USER
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            color = if (isUser) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            modifier = Modifier.fillMaxWidth(if (isUser) 0.82f else 0.94f)
        ) {
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isUser) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            )
        }
        if (!isUser && (message.usedOnDeviceAi || !message.fallbackNote.isNullOrBlank())) {
            val caption = when {
                message.usedOnDeviceAi -> "Answered on-device with Gemini Nano"
                else -> "Local fallback · ${message.fallbackNote}"
            }
            Text(
                text = caption,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(horizontal = 6.dp)
                    .testTag("chat_reply_engine_note")
            )
        }

        message.drafts.filterNot { it.dismissed }.forEach { draft ->
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth(0.94f)
                    .testTag("chat_draft_card")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = draft.parsed.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        if (draft.approved) {
                            Badge(containerColor = MaterialTheme.colorScheme.primary) {
                                Text("Added")
                            }
                        }
                    }
                    if (!draft.approved) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = { onDismissDraft(draft.id) },
                                modifier = Modifier.testTag("chat_draft_dismiss")
                            ) {
                                Text("Dismiss")
                            }
                            TextButton(
                                onClick = { onEditDraft(draft) },
                                modifier = Modifier.testTag("chat_draft_edit")
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Edit")
                            }
                            Button(
                                onClick = { onApproveDraft(draft.id, draft.parsed) },
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("chat_draft_approve")
                            ) {
                                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Approve")
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun encodeChatMessages(messages: List<ScheduleChatMessage>): String = runCatching {
    JSONArray().apply {
        messages.takeLast(40).forEach { msg ->
            put(JSONObject().apply {
                put("id", msg.id)
                put("role", msg.role.name)
                put("text", msg.text)
                put("usedOnDeviceAi", msg.usedOnDeviceAi)
                put("fallbackNote", msg.fallbackNote ?: "")
                put("drafts", JSONArray().apply {
                    msg.drafts.forEach { d ->
                        put(JSONObject().apply {
                            put("id", d.id)
                            put("approved", d.approved)
                            put("dismissed", d.dismissed)
                            put("rawInput", d.parsed.rawInput)
                            put("title", d.parsed.title)
                            put("matchedProjectId", d.parsed.matchedProjectId ?: "")
                            put("suggestedProjectName", d.parsed.suggestedProjectName ?: "")
                            put("priority", d.parsed.priority)
                            put("scheduledStartMillis", d.parsed.scheduledStartMillis)
                            put("scheduleHasTime", d.parsed.scheduleHasTime)
                            put("deadlineMillis", d.parsed.deadlineMillis)
                            put("deadlineHasTime", d.parsed.deadlineHasTime)
                            put("pomodoroWorkMinutes", d.parsed.pomodoroWorkMinutes)
                            put("pomodoroBreakMinutes", d.parsed.pomodoroBreakMinutes)
                            put("pomodoroWorkPeriods", d.parsed.pomodoroWorkPeriods)
                            put("pomodoroBreakCount", d.parsed.pomodoroBreakCount)
                        })
                    }
                })
            })
        }
    }.toString()
}.getOrDefault("[]")

private fun decodeChatMessages(raw: String): List<ScheduleChatMessage> = runCatching {
    val arr = JSONArray(raw)
    buildList {
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val role = if (obj.optString("role") == ChatRole.USER.name) ChatRole.USER else ChatRole.ASSISTANT
            val draftsArr = obj.optJSONArray("drafts") ?: JSONArray()
            val drafts = buildList {
                for (j in 0 until draftsArr.length()) {
                    val d = draftsArr.optJSONObject(j) ?: continue
                    val title = d.optString("title", "").takeIf { it.isNotBlank() } ?: continue
                    add(
                        ScheduleChatDraftTask(
                            id = d.optString("id"),
                            approved = d.optBoolean("approved", false),
                            dismissed = d.optBoolean("dismissed", false),
                            parsed = NlpParsedTask(
                                rawInput = d.optString("rawInput", title),
                                title = title,
                                matchedProjectId = d.optString("matchedProjectId").takeIf { it.isNotBlank() },
                                suggestedProjectName = d.optString("suggestedProjectName").takeIf { it.isNotBlank() },
                                priority = d.optString("priority", "MEDIUM"),
                                scheduledStartMillis = d.optLong("scheduledStartMillis", 0L),
                                scheduleHasTime = d.optBoolean("scheduleHasTime", true),
                                deadlineMillis = d.optLong("deadlineMillis", 0L),
                                deadlineHasTime = d.optBoolean("deadlineHasTime", false),
                                pomodoroWorkMinutes = d.optLong("pomodoroWorkMinutes", 25L),
                                pomodoroBreakMinutes = d.optLong("pomodoroBreakMinutes", 5L),
                                pomodoroWorkPeriods = d.optLong("pomodoroWorkPeriods", 1L),
                                pomodoroBreakCount = d.optLong("pomodoroBreakCount", 0L),
                                source = NlpParseSource.OFFLINE
                            )
                        )
                    )
                }
            }
            add(
                ScheduleChatMessage(
                    id = obj.optString("id"),
                    role = role,
                    text = obj.optString("text"),
                    usedOnDeviceAi = obj.optBoolean("usedOnDeviceAi", false),
                    fallbackNote = obj.optString("fallbackNote").takeIf { it.isNotBlank() },
                    drafts = drafts
                )
            )
        }
    }
}.getOrDefault(emptyList())
