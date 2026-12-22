package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ChatMessage
import com.example.data.model.ConversationSession
import com.example.data.model.MemoryCategory
import com.example.data.model.MemoryItem
import com.example.data.model.MessageRole
import com.example.data.model.UiState
import com.example.ui.components.ChamferedHudPanel
import com.example.ui.theme.HudAlertRed
import com.example.ui.theme.HudBlueDeep
import com.example.ui.theme.HudCyanBright
import com.example.ui.theme.HudCyanCore
import com.example.ui.theme.HudPanelBgElevated
import com.example.ui.theme.HudTextMuted
import com.example.ui.theme.HudTextPrimary
import com.example.ui.theme.HudTextSecondary
import com.example.ui.theme.HudVoidBlack
import com.example.ui.theme.ShareTechMonoFontFamily

@Composable
fun MemoryScreen(
    sessionsState: UiState<List<ConversationSession>>,
    activeSessionId: String?,
    messagesState: UiState<List<ChatMessage>>,
    memoriesState: UiState<List<MemoryItem>>,
    onSelectSession: (String) -> Unit,
    onNewSession: () -> Unit,
    onDeleteSession: (String) -> Unit,
    onClearAllHistory: () -> Unit,
    onAddMemory: (String, MemoryCategory) -> Unit,
    onDeleteMemory: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSection by remember { mutableIntStateOf(0) }
    var newMemoryText by remember { mutableStateOf("") }
    var newMemoryCategory by remember { mutableStateOf(MemoryCategory.FACT) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedSection == 0,
                onClick = { selectedSection = 0 },
                label = { Text("CONVERSATIONS", fontFamily = ShareTechMonoFontFamily, fontSize = 11.sp) },
                leadingIcon = { Icon(Icons.Filled.Forum, null, Modifier.size(16.dp)) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = HudCyanBright.copy(alpha = 0.2f),
                    selectedLabelColor = HudCyanBright,
                    selectedLeadingIconColor = HudCyanBright
                ),
                modifier = Modifier.testTag("tab_conversations")
            )
            FilterChip(
                selected = selectedSection == 1,
                onClick = { selectedSection = 1 },
                label = { Text("MEMORY FACTS", fontFamily = ShareTechMonoFontFamily, fontSize = 11.sp) },
                leadingIcon = { Icon(Icons.Filled.Psychology, null, Modifier.size(16.dp)) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = HudCyanBright.copy(alpha = 0.2f),
                    selectedLabelColor = HudCyanBright,
                    selectedLeadingIconColor = HudCyanBright
                ),
                modifier = Modifier.testTag("tab_memories")
            )
        }

        if (selectedSection == 0) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onNewSession,
                    colors = ButtonDefaults.buttonColors(containerColor = HudCyanBright, contentColor = HudVoidBlack),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.weight(1f).testTag("new_session_button")
                ) {
                    Icon(Icons.Filled.Add, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("NEW SESSION", fontFamily = ShareTechMonoFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = onClearAllHistory,
                    colors = ButtonDefaults.buttonColors(containerColor = HudAlertRed.copy(alpha = 0.18f), contentColor = HudAlertRed),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.testTag("clear_all_history_button")
                ) {
                    Icon(Icons.Filled.DeleteSweep, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("CLEAR", fontFamily = ShareTechMonoFontFamily, fontSize = 11.sp)
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (sessionsState) {
                    UiState.Loading -> item {
                        Text("Loading cloud sessions...", color = HudTextSecondary, style = MaterialTheme.typography.bodyMedium)
                    }
                    is UiState.Error -> item {
                        Text(sessionsState.message, color = HudAlertRed, style = MaterialTheme.typography.bodyMedium)
                    }
                    is UiState.Success -> {
                        if (sessionsState.data.isEmpty()) {
                            item {
                                ChamferedHudPanel(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        "No saved conversations yet. Speak or type to JARVIS to start an encrypted session.",
                                        color = HudTextSecondary,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        } else {
                            items(sessionsState.data, key = { it.id }) { session ->
                                val isActive = session.id == activeSessionId
                                ChamferedHudPanel(
                                    borderColor = if (isActive) HudCyanBright else HudBlueDeep,
                                    fillColor = if (isActive) HudPanelBgElevated else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onSelectSession(session.id) }
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = session.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = if (isActive) HudCyanBright else HudTextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = session.lastMessagePreview.ifEmpty { "${session.messageCount} messages" },
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = HudTextSecondary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(onClick = { onDeleteSession(session.id) }) {
                                            Icon(Icons.Filled.DeleteOutline, "Delete session", tint = HudAlertRed.copy(alpha = 0.85f), modifier = Modifier.size(20.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                val messages = (messagesState as? UiState.Success)?.data.orEmpty()
                if (messages.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(6.dp))
                        Text("ACTIVE TRANSCRIPT", style = MaterialTheme.typography.titleSmall, color = HudCyanBright)
                    }
                    items(messages, key = { it.id }) { msg ->
                        ChamferedHudPanel(
                            borderColor = if (msg.parsedRole == MessageRole.USER) HudBlueDeep else HudCyanCore,
                            contentPadding = 10.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = if (msg.parsedRole == MessageRole.USER) "USER" else "JARVIS",
                                    fontFamily = ShareTechMonoFontFamily,
                                    fontSize = 10.sp,
                                    color = if (msg.parsedRole == MessageRole.USER) HudTextMuted else HudCyanBright
                                )
                                Text(
                                    text = msg.content,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = HudTextPrimary
                                )
                            }
                        }
                    }
                }
            }
        } else {
            ChamferedHudPanel(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("ADD LONG-TERM MEMORY", style = MaterialTheme.typography.titleSmall, color = HudCyanBright)
                    OutlinedTextField(
                        value = newMemoryText,
                        onValueChange = { newMemoryText = it },
                        placeholder = { Text("e.g., I prefer concise Urdu answers", color = HudTextMuted) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = HudCyanBright,
                            unfocusedBorderColor = HudBlueDeep,
                            focusedTextColor = HudTextPrimary,
                            unfocusedTextColor = HudTextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("memory_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MemoryCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = newMemoryCategory == cat,
                                onClick = { newMemoryCategory = cat },
                                label = { Text(cat.label, fontSize = 10.sp) }
                            )
                        }
                    }
                    Button(
                        onClick = {
                            if (newMemoryText.isNotBlank()) {
                                onAddMemory(newMemoryText.trim(), newMemoryCategory)
                                newMemoryText = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = HudCyanBright, contentColor = HudVoidBlack),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.fillMaxWidth().testTag("save_memory_button")
                    ) {
                        Text("COMMIT TO MEMORY", fontFamily = ShareTechMonoFontFamily, fontWeight = FontWeight.Bold)
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (memoriesState) {
                    UiState.Loading -> item { Text("Loading memories...", color = HudTextSecondary) }
                    is UiState.Error -> item { Text(memoriesState.message, color = HudAlertRed) }
                    is UiState.Success -> {
                        if (memoriesState.data.isEmpty()) {
                            item {
                                ChamferedHudPanel(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        "No saved facts yet. Say \"Remember that my favorite language is Urdu\" or add one above.",
                                        color = HudTextSecondary,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        } else {
                            items(memoriesState.data, key = { it.id }) { mem ->
                                ChamferedHudPanel(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                mem.parsedCategory.label.uppercase(),
                                                fontFamily = ShareTechMonoFontFamily,
                                                fontSize = 10.sp,
                                                color = HudCyanBright
                                            )
                                            Text(mem.fact, style = MaterialTheme.typography.bodyMedium, color = HudTextPrimary)
                                        }
                                        IconButton(onClick = { onDeleteMemory(mem.id) }) {
                                            Icon(Icons.Filled.DeleteOutline, "Delete memory", tint = HudAlertRed.copy(alpha = 0.85f), modifier = Modifier.size(20.dp))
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
}
