package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.EmployeeProfile
import com.example.data.model.PickupCategory
import com.example.data.model.PickupMessage
import com.example.data.model.RosterMember
import com.example.ui.theme.BreakAmber
import com.example.ui.theme.BreakAmberContainer
import com.example.ui.theme.CremaContainer
import com.example.ui.theme.CremaGold
import com.example.ui.theme.EspressoDark
import com.example.ui.theme.SageContainer
import com.example.ui.theme.SageGreen
import com.example.ui.theme.TerracottaContainer
import com.example.ui.theme.TerracottaRed
import com.example.ui.viewmodel.UiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PickupChatScreen(
    currentUserId: String,
    isManuelAdmin: Boolean,
    isOnline: Boolean,
    profile: EmployeeProfile?,
    rosterState: UiState<List<RosterMember>>,
    messagesState: UiState<List<PickupMessage>>,
    isMutating: Boolean,
    onSendMessage: (
        threadUserId: String,
        employeeName: String,
        senderName: String,
        senderPhone: String,
        category: PickupCategory,
        locationNote: String,
        body: String
    ) -> Unit,
    onBroadcastTeamMessage: (
        roster: List<RosterMember>,
        adminName: String,
        adminPhone: String,
        category: PickupCategory,
        locationNote: String,
        body: String
    ) -> Unit
) {
    val context = LocalContext.current
    val roster = (rosterState as? UiState.Success)?.data.orEmpty()
    val allMessages = (messagesState as? UiState.Success)?.data.orEmpty()

    // Admin can select "ALL" (broadcast) or an individual employee's thread
    var selectedThreadFilter by remember { mutableStateOf("ALL") }
    var selectedCategory by remember { mutableStateOf(PickupCategory.PICK_UP) }
    var locationNote by remember { mutableStateOf("") }
    var messageDraft by remember { mutableStateOf("") }

    val selectedRosterMember = remember(roster, selectedThreadFilter) {
        roster.firstOrNull { member ->
            val threadId = member.linkedUid.ifBlank { "roster_${member.slotKey}" }
            threadId == selectedThreadFilter
        }
    }

    val visibleMessages = remember(allMessages, isManuelAdmin, selectedThreadFilter) {
        if (!isManuelAdmin || selectedThreadFilter == "ALL") {
            allMessages
        } else {
            allMessages.filter { it.threadUserId == selectedThreadFilter }
        }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(visibleMessages.size) {
        if (visibleMessages.isNotEmpty()) {
            listState.animateScrollToItem(visibleMessages.lastIndex)
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Pick-Up & Drop-Off Chat",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = if (isManuelAdmin) {
                            "Manuel Cappuccino Admin Dispatch • Direct & Team Ride Coordination"
                        } else {
                            "Direct line with Manuel Cappuccino for pick-ups & drop-offs"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Online / Offline Cache Status Pill
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isOnline) SageContainer else BreakAmberContainer
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = if (isOnline) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = if (isOnline) SageGreen else BreakAmber,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isOnline) "Live" else "Queued",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isOnline) SageGreen else BreakAmber,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Admin Employee Thread Selector + Quick Call Bar
            if (isManuelAdmin && roster.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedThreadFilter == "ALL",
                        onClick = { selectedThreadFilter = "ALL" },
                        label = { Text("All Team (Broadcast)") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Campaign,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("chat_filter_all")
                    )
                    roster.filter { it.slotKey != "manuel_cappuccino" }.forEach { member ->
                        val threadId = member.linkedUid.ifBlank { "roster_${member.slotKey}" }
                        FilterChip(
                            selected = selectedThreadFilter == threadId,
                            onClick = { selectedThreadFilter = threadId },
                            label = { Text(member.employeeName) },
                            modifier = Modifier.testTag("chat_filter_${member.slotKey}")
                        )
                    }
                }

                // Selected Employee Contact Phone Strip
                selectedRosterMember?.let { member ->
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = member.employeeName,
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Text(
                                    text = member.phoneNumber.ifBlank { "No phone saved yet — add in Admin tab" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (member.phoneNumber.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = SageGreen,
                                    modifier = Modifier
                                        .clickable {
                                            val dialIntent = Intent(
                                                Intent.ACTION_DIAL,
                                                Uri.parse("tel:${member.phoneNumber}")
                                            )
                                            context.startActivity(dialIntent)
                                        }
                                        .testTag("chat_call_employee_button")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Phone,
                                            contentDescription = "Call ${member.employeeName}",
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Call",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Messages Stream
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (messagesState is UiState.Error) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = messagesState.message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else if (visibleMessages.isEmpty()) {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.Center)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DirectionsCar,
                                contentDescription = null,
                                tint = CremaGold,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "No pick-up or drop-off messages yet",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (isManuelAdmin) {
                                    "Send a pick-up or drop-off dispatch to any employee or broadcast to the whole Cappuccino Family LLC team."
                                } else {
                                    "Let Manuel Cappuccino know when you need a pick-up, are ready for drop-off, or have arrived. Works offline too!"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(visibleMessages, key = { it.id.ifBlank { "${it.senderUid}_${it.sentAtMillis}" } }) { msg ->
                            PickupChatBubble(
                                message = msg,
                                isMine = msg.senderUid == currentUserId,
                                showThreadOwnerLabel = isManuelAdmin && selectedThreadFilter == "ALL",
                                onCallPhone = { phone ->
                                    val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
                                    context.startActivity(dialIntent)
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Composer Card
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Quick Pick-Up / Drop-Off Tag Selector
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PickupCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat.label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }

                    // Optional Location Note
                    OutlinedTextField(
                        value = locationNote,
                        onValueChange = { locationNote = it.take(160) },
                        placeholder = { Text("Pick-up / drop-off spot (optional)") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = CremaGold
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pickup_location_input")
                    )

                    // Message Input + Send Button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = messageDraft,
                            onValueChange = { messageDraft = it.take(600) },
                            placeholder = {
                                Text(
                                    if (isManuelAdmin && selectedThreadFilter == "ALL") {
                                        "Broadcast pick-up/drop-off update to team…"
                                    } else {
                                        "Type pick-up or drop-off message…"
                                    }
                                )
                            },
                            maxLines = 3,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pickup_message_input")
                        )

                        FilledIconButton(
                            onClick = {
                                val text = messageDraft.trim()
                                if (text.isBlank()) return@FilledIconButton
                                val senderName = profile?.fullName?.ifBlank {
                                    if (isManuelAdmin) "Manuel Cappuccino" else "Team Member"
                                } ?: if (isManuelAdmin) "Manuel Cappuccino" else "Team Member"
                                val senderPhone = profile?.phoneNumber.orEmpty()

                                if (isManuelAdmin && selectedThreadFilter == "ALL") {
                                    onBroadcastTeamMessage(
                                        roster.filter { it.slotKey != "manuel_cappuccino" }.ifEmpty { roster },
                                        senderName,
                                        senderPhone,
                                        selectedCategory,
                                        locationNote,
                                        text
                                    )
                                } else {
                                    val targetThreadId = if (isManuelAdmin) {
                                        selectedThreadFilter
                                    } else {
                                        currentUserId
                                    }
                                    val targetEmpName = if (isManuelAdmin) {
                                        selectedRosterMember?.employeeName ?: "Team Member"
                                    } else {
                                        senderName
                                    }
                                    onSendMessage(
                                        targetThreadId,
                                        targetEmpName,
                                        senderName,
                                        senderPhone,
                                        selectedCategory,
                                        locationNote,
                                        text
                                    )
                                }
                                messageDraft = ""
                                locationNote = ""
                            },
                            enabled = !isMutating && messageDraft.isNotBlank(),
                            modifier = Modifier
                                .size(50.dp)
                                .testTag("send_pickup_message_button"),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = EspressoDark,
                                contentColor = Color.White
                            )
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send pick-up message"
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PickupChatBubble(
    message: PickupMessage,
    isMine: Boolean,
    showThreadOwnerLabel: Boolean,
    onCallPhone: (String) -> Unit
) {
    val (tagBg, tagFg) = when (message.categoryEnum) {
        PickupCategory.PICK_UP -> BreakAmberContainer to BreakAmber
        PickupCategory.DROP_OFF -> CremaContainer to CremaGold
        PickupCategory.ON_THE_WAY -> SageContainer to SageGreen
        PickupCategory.ARRIVED -> SageContainer to SageGreen
        PickupCategory.GENERAL -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }

    val timeText = remember(message.sentAtMillis) {
        if (message.sentAtMillis > 0L) {
            SimpleDateFormat("MMM d • h:mm a", Locale.US).format(Date(message.sentAtMillis))
        } else ""
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isMine) 18.dp else 4.dp,
                bottomEnd = if (isMine) 4.dp else 18.dp
            ),
            color = if (isMine) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.surface
            },
            tonalElevation = if (isMine) 0.dp else 2.dp,
            modifier = Modifier.widthIn(max = 320.dp)
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Sender Header + Category Pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val senderLabel = buildString {
                        append(message.senderName)
                        if (message.senderRole == "admin") append(" • Admin")
                        if (showThreadOwnerLabel && message.senderRole == "admin") {
                            append(" → ${message.employeeName}")
                        }
                    }
                    Text(
                        text = senderLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isMine) Color(0xFFF6DEC8) else MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(shape = RoundedCornerShape(8.dp), color = tagBg) {
                        Text(
                            text = message.categoryEnum.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = tagFg,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                if (message.locationNote.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = if (isMine) Color(0xFFE6A972) else CremaGold,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = message.locationNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isMine) Color(0xFFF6DEC8) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Text(
                    text = message.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isMine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = if (isMine) Color(0xFFD9C0AC) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!isMine && message.senderPhone.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onCallPhone(message.senderPhone) }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Phone,
                                contentDescription = "Call sender",
                                tint = SageGreen,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = message.senderPhone,
                                style = MaterialTheme.typography.labelSmall,
                                color = SageGreen,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}
