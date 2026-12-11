package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.AcademyRepository
import com.example.data.StudentChatMessage
import com.example.data.StudentPublicProfile
import com.example.data.StudentRecord
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun StudentChatSection(
    activeStudent: StudentRecord,
    myLiveDpBase64: String?,
    currentUserUid: String,
    isCeoMode: Boolean,
    allProfiles: List<StudentPublicProfile>,
    activePartner: StudentPublicProfile?,
    messages: List<StudentChatMessage>,
    chatError: String?,
    isSendingMessage: Boolean,
    onOpenChat: (myPeerId: String, partner: StudentPublicProfile) -> Unit,
    onSyncMyPeerId: (myPeerId: String) -> Unit,
    onRetryChat: () -> Unit,
    onRefreshProfiles: () -> Unit,
    onCloseChat: () -> Unit,
    onSendMessage: (partner: StudentPublicProfile, text: String?, imageBase64: String?, onSent: () -> Unit) -> Unit,
    onDeleteMessage: (roomId: String, messageId: String) -> Unit,
    onUpdateMyDp: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val myPeerId = remember(activeStudent.studentCode) {
        AcademyRepository.peerIdForStudentCode(activeStudent.studentCode)
    }

    // Keep ViewModel's active peer ID synced whenever the selected student switches (prevents room mismatch & self-chat)
    LaunchedEffect(myPeerId, activePartner?.peerId) {
        if (activePartner != null) {
            if (activePartner.peerId == myPeerId) {
                onCloseChat()
            } else {
                onSyncMyPeerId(myPeerId)
            }
        }
    }

    var searchQuery by remember { mutableStateOf("") }
    var messageDraft by remember { mutableStateOf("") }
    var pendingPhotoBase64 by remember { mutableStateOf<String?>(null) }
    var isProcessingPhoto by remember { mutableStateOf(false) }
    var fullScreenPhoto by remember { mutableStateOf<Pair<String, String>?>(null) } // title to base64

    // Photo picker for sharing images inside Student Chat (zero permissions — Android Photo Picker)
    val chatPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isProcessingPhoto = true
                val encoded = compressImageUriToBase64(
                    context = context,
                    uri = uri,
                    maxDimensionPx = 720,
                    jpegQuality = 76,
                    maxBase64Chars = 250_000,
                )
                isProcessingPhoto = false
                if (encoded != null) {
                    pendingPhotoBase64 = encoded
                } else {
                    onShowMessage("Could not prepare photo. Please choose a smaller image.")
                }
            }
        }
    }

    // Photo picker for quickly updating own DP directly from the chat panel
    val dpPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isProcessingPhoto = true
                val encoded = compressImageUriToBase64(
                    context = context,
                    uri = uri,
                    maxDimensionPx = 256,
                    jpegQuality = 78,
                    maxBase64Chars = 120_000,
                )
                isProcessingPhoto = false
                if (encoded != null) {
                    onUpdateMyDp(encoded)
                } else {
                    onShowMessage("Could not process DP image. Please try another photo.")
                }
            }
        }
    }

    val peers = remember(allProfiles, myPeerId) {
        allProfiles.filter { it.peerId != myPeerId }
    }

    val filteredPeers = remember(peers, searchQuery) {
        val q = searchQuery.trim()
        if (q.isBlank()) {
            peers
        } else {
            val hashedQuery = AcademyRepository.studentCodeHash(q)
            peers.filter { peer ->
                peer.displayName.contains(q, ignoreCase = true) ||
                    peer.batchName.contains(q, ignoreCase = true) ||
                    peer.classLevel.contains(q, ignoreCase = true) ||
                    peer.codeHash.equals(hashedQuery, ignoreCase = true)
            }
        }
    }

    // Live partner DP lookup in case classmate updates their DP while chatting
    val livePartner = remember(activePartner, allProfiles, myPeerId) {
        if (activePartner == null || activePartner.peerId == myPeerId) null
        else allProfiles.firstOrNull { it.peerId == activePartner.peerId } ?: activePartner
    }

    if (livePartner != null) {
        BackHandler { onCloseChat() }
    }

    if (livePartner == null) {
        // CLASSMATE DIRECTORY PANEL (NAME + DP ONLY — STUDENT IDS ARE NEVER SHOWN)
        val queryHash = remember(searchQuery) {
            if (searchQuery.isBlank()) "" else AcademyRepository.studentCodeHash(searchQuery)
        }
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = RoyalBlueDeep,
                    border = BorderStroke(1.5.dp, GoldenYellow.copy(alpha = 0.7f)),
                ) {
                    Row(
                        modifier = Modifier
                            .background(RoyalBlueCardGradient)
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        StudentAvatarView(
                            dpBase64 = myLiveDpBase64,
                            name = activeStudent.fullName,
                            size = 56.dp,
                            borderColor = GoldenYellow,
                            showEditBadge = true,
                            onClick = {
                                dpPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            testTagName = "chat_my_dp_btn",
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("STUDENT CONNECT CHAT", style = MaterialTheme.typography.labelSmall, color = GoldenYellow)
                            Text(activeStudent.fullName, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                            Text(
                                "Talk & share photos with classmates by Name. Student IDs stay 100% hidden for everyone.",
                                style = MaterialTheme.typography.bodySmall,
                                color = PureWhite.copy(alpha = 0.85f),
                            )
                        }
                    }
                }
            }

            // Search Classmate by Name or Student ID (ID matches privately via hash, never displayed)
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            SectionHeading("Find Classmates", "Search by Name or Student ID", RoyalBlue)
                        }
                        IconButton(
                            onClick = onRefreshProfiles,
                            modifier = Modifier.size(48.dp).testTag("chat_sync_profiles_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Refresh classmates",
                                tint = RoyalBlue,
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("Type classmate Name or ID (ID stays hidden)") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = RoyalBlue) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("student_chat_search_input"),
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Default.Shield, contentDescription = null, tint = EmeraldSuccess, modifier = Modifier.size(15.dp))
                        Text(
                            "Privacy Protected: Only Display Name & Profile Photo (DP) are visible — never Student IDs.",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkSecondary,
                        )
                    }
                }
            }

            item {
                SectionHeading("Classmates Online", "Start a Conversation (${filteredPeers.size})", SunriseOrange)
            }

            if (filteredPeers.isEmpty()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Default.Forum, contentDescription = null, tint = RoyalBlue, modifier = Modifier.size(34.dp))
                            Text(
                                text = if (searchQuery.isBlank()) "No classmates listed yet." else "No classmate matched \"$searchQuery\".",
                                style = MaterialTheme.typography.titleSmall,
                                color = RoyalBlueDeep,
                            )
                            Text(
                                text = "Tap Sync Classmates below, or ask your classmate to log in once so their Name & DP appear here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary,
                            )
                            OutlinedButton(
                                onClick = onRefreshProfiles,
                                modifier = Modifier.heightIn(min = 48.dp).testTag("chat_empty_sync_btn"),
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Sync Classmates")
                            }
                        }
                    }
                }
            } else {
                items(filteredPeers, key = { it.peerId }) { peer ->
                    val matchedByPrivateId = queryHash.isNotBlank() && peer.codeHash.equals(queryHash, ignoreCase = true)
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenChat(myPeerId, peer) }
                            .testTag("chat_peer_card_${peer.peerId}"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            StudentAvatarView(
                                dpBase64 = peer.dpBase64,
                                name = peer.displayName,
                                size = 50.dp,
                                borderColor = SunriseOrange,
                                onClick = if (!peer.dpBase64.isNullOrBlank()) {
                                    { fullScreenPhoto = peer.displayName to peer.dpBase64 }
                                } else null,
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = peer.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = RoyalBlueDeep,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${peer.classLevel} • ${peer.batchName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (matchedByPrivateId) {
                                    StatusPill("Matched privately • ID hidden", EmeraldSoft, EmeraldSuccess)
                                }
                            }
                            FilledTonalButton(
                                onClick = { onOpenChat(myPeerId, peer) },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("chat_open_${peer.peerId}"),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = SunriseOrangeLight,
                                    contentColor = SunriseOrangeDark,
                                ),
                            ) {
                                Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Chat")
                            }
                        }
                    }
                }
            }
        }
    } else {
        // ACTIVE 1-ON-1 CHAT ROOM (DEDICATED FULL-HEIGHT LAYOUT WITH PINNED COMPOSER ABOVE KEYBOARD)
        val listState = rememberLazyListState()
        val timeFormatter = remember { SimpleDateFormat("hh:mm a", Locale.US) }

        val triggerSend: () -> Unit = {
            val textToSend = messageDraft.trim().takeIf { it.isNotEmpty() }
            val photoToSend = pendingPhotoBase64
            if (!isProcessingPhoto && !isSendingMessage && (textToSend != null || photoToSend != null)) {
                onSendMessage(livePartner, textToSend, photoToSend) {
                    messageDraft = ""
                    pendingPhotoBase64 = null
                }
            }
        }

        LaunchedEffect(messages.size) {
            if (messages.isNotEmpty()) {
                listState.animateScrollToItem(messages.lastIndex)
            }
        }

        Column(
            modifier = modifier
                .fillMaxSize()
                .imePadding(),
        ) {
            // Pinned Chat Room Top Bar (Name & DP Only; Raw ID Completely Hidden)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(18.dp),
                color = RoyalBlueDeep,
                border = BorderStroke(1.5.dp, GoldenYellow.copy(alpha = 0.7f)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(RoyalBlueCardGradient)
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    IconButton(
                        onClick = onCloseChat,
                        modifier = Modifier.size(48.dp).testTag("chat_back_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to classmates",
                            tint = PureWhite,
                        )
                    }
                    StudentAvatarView(
                        dpBase64 = livePartner.dpBase64,
                        name = livePartner.displayName,
                        size = 44.dp,
                        borderColor = GoldenYellow,
                        onClick = if (!livePartner.dpBase64.isNullOrBlank()) {
                            { fullScreenPhoto = livePartner.displayName to livePartner.dpBase64 }
                        } else null,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = livePartner.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = PureWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${livePartner.classLevel} • Name Only (ID Private)",
                            style = MaterialTheme.typography.labelSmall,
                            color = GoldenYellow,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Inline Connection / Send Error Banner with Retry
            if (!chatError.isNullOrBlank()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = CrimsonSoft,
                    border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.4f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = CrimsonAlert, modifier = Modifier.size(18.dp))
                        Text(
                            text = chatError,
                            style = MaterialTheme.typography.labelMedium,
                            color = CrimsonAlert,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = onRetryChat,
                            modifier = Modifier.heightIn(min = 40.dp).testTag("chat_retry_btn"),
                        ) {
                            Text("Retry", color = CrimsonAlert, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Scrollable Messages Stream
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (messages.isEmpty()) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Default.MarkChatUnread, contentDescription = null, tint = SunriseOrange, modifier = Modifier.size(36.dp))
                                Text(
                                    "Say hello to ${livePartner.displayName}!",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = RoyalBlueDeep,
                                )
                                Text(
                                    "Type a message below or tap the gallery button to share study photos directly. Both sides see messages & photos live.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary,
                                )
                            }
                        }
                    }
                } else {
                    items(messages, key = { it.id.ifBlank { "${it.senderPeerId}_${it.createdAt?.seconds}_${it.text?.hashCode()}" } }) { msg ->
                        val isMine = msg.senderPeerId == myPeerId
                        val canDelete = isMine || msg.senderUid == currentUserUid || isCeoMode
                        val senderDp = if (isMine) {
                            myLiveDpBase64 ?: msg.senderDpBase64
                        } else {
                            livePartner.dpBase64 ?: msg.senderDpBase64
                        }
                        val timeLabel = msg.createdAt?.toDate()?.let { timeFormatter.format(it) } ?: "Sending..."
                        val photoBitmap = remember(msg.imageBase64) {
                            decodeBase64ToImageBitmap(msg.imageBase64)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            if (!isMine) {
                                StudentAvatarView(
                                    dpBase64 = senderDp,
                                    name = msg.senderName,
                                    size = 34.dp,
                                    borderColor = RoyalBlue,
                                )
                                Spacer(Modifier.width(8.dp))
                            }

                            Surface(
                                shape = RoundedCornerShape(
                                    topStart = 18.dp,
                                    topEnd = 18.dp,
                                    bottomStart = if (isMine) 18.dp else 4.dp,
                                    bottomEnd = if (isMine) 4.dp else 18.dp,
                                ),
                                color = if (isMine) RoyalBlue else PureWhite,
                                border = if (isMine) null else BorderStroke(1.dp, BorderSubtle),
                                shadowElevation = 1.dp,
                                modifier = Modifier.widthIn(max = 280.dp),
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = if (isMine) "${activeStudent.fullName} (You)" else msg.senderName,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isMine) GoldenYellow else RoyalBlue,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        if (canDelete) {
                                            IconButton(
                                                onClick = { onDeleteMessage(msg.roomId, msg.id) },
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .testTag("delete_chat_msg_${msg.id}"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.DeleteOutline,
                                                    contentDescription = "Delete message",
                                                    tint = if (isMine) PureWhite.copy(alpha = 0.85f) else CrimsonAlert,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        }
                                    }

                                    if (photoBitmap != null && !msg.imageBase64.isNullOrBlank()) {
                                        Image(
                                            bitmap = photoBitmap,
                                            contentDescription = "Shared photo from ${msg.senderName}",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 120.dp, max = 220.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable {
                                                    fullScreenPhoto = "Photo from ${msg.senderName}" to msg.imageBase64
                                                },
                                        )
                                        Text(
                                            text = "Tap photo to view or save",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isMine) PureWhite.copy(alpha = 0.78f) else InkSecondary,
                                        )
                                    }

                                    if (!msg.text.isNullOrBlank()) {
                                        Text(
                                            text = msg.text,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (isMine) PureWhite else InkPrimary,
                                        )
                                    }

                                    Text(
                                        text = timeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isMine) PureWhite.copy(alpha = 0.7f) else InkSecondary,
                                        modifier = Modifier.align(Alignment.End),
                                    )
                                }
                            }

                            if (isMine) {
                                Spacer(Modifier.width(8.dp))
                                StudentAvatarView(
                                    dpBase64 = senderDp,
                                    name = activeStudent.fullName,
                                    size = 34.dp,
                                    borderColor = GoldenYellow,
                                )
                            }
                        }
                    }
                }
            }

            // Pinned Bottom Composer Bar (Text + Zero-Permission Photo Picker)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = PureWhite,
                shadowElevation = 6.dp,
                border = BorderStroke(1.dp, BorderSubtle),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    if (isProcessingPhoto) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(bottom = 8.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("Preparing photo...", style = MaterialTheme.typography.labelMedium, color = RoyalBlue)
                        }
                    }

                    val stagedBitmap = remember(pendingPhotoBase64) { decodeBase64ToImageBitmap(pendingPhotoBase64) }
                    if (stagedBitmap != null) {
                        Box(
                            modifier = Modifier
                                .padding(bottom = 8.dp)
                                .size(86.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.5.dp, SunriseOrange, RoundedCornerShape(14.dp)),
                        ) {
                            Image(
                                bitmap = stagedBitmap,
                                contentDescription = "Attached photo preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            IconButton(
                                onClick = { pendingPhotoBase64 = null },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(CrimsonAlert),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Remove attached photo",
                                    tint = PureWhite,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilledTonalIconButton(
                            enabled = !isProcessingPhoto && !isSendingMessage,
                            onClick = {
                                chatPhotoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.size(48.dp).testTag("chat_attach_photo_btn"),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = RoyalBlueContainer,
                                contentColor = RoyalBlue,
                            ),
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = "Attach photo to chat")
                        }

                        OutlinedTextField(
                            value = messageDraft,
                            onValueChange = { messageDraft = it },
                            placeholder = {
                                Text(
                                    "Message ${livePartner.displayName}...",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            maxLines = 3,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { triggerSend() }),
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("chat_message_input"),
                        )

                        FilledIconButton(
                            enabled = !isProcessingPhoto && !isSendingMessage && (messageDraft.isNotBlank() || pendingPhotoBase64 != null),
                            onClick = triggerSend,
                            modifier = Modifier.size(48.dp).testTag("chat_send_btn"),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = SunriseOrange,
                                contentColor = PureWhite,
                            ),
                        ) {
                            if (isSendingMessage) {
                                CircularProgressIndicator(
                                    color = PureWhite,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(20.dp),
                                )
                            } else {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send message")
                            }
                        }
                    }
                }
            }
        }
    }

    // Full-Screen Photo / DP Viewer Dialog with Save to Gallery
    val preview = fullScreenPhoto
    if (preview != null) {
        val (title, base64) = preview
        val previewBitmap = remember(base64) { decodeBase64ToImageBitmap(base64) }
        Dialog(onDismissRequest = { fullScreenPhoto = null }) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = PureWhite,
                border = BorderStroke(1.5.dp, GoldenYellow),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(title, style = MaterialTheme.typography.titleMedium, color = RoyalBlueDeep, modifier = Modifier.weight(1f))
                        IconButton(onClick = { fullScreenPhoto = null }) {
                            Icon(Icons.Default.Close, contentDescription = "Close preview")
                        }
                    }
                    if (previewBitmap != null) {
                        Image(
                            bitmap = previewBitmap,
                            contentDescription = title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 180.dp, max = 380.dp)
                                .clip(RoundedCornerShape(14.dp)),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { fullScreenPhoto = null },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                            Text("Close")
                        }
                        SunriseGradientButton(
                            text = "Save Photo",
                            icon = Icons.Default.Download,
                            onClick = {
                                scope.launch {
                                    saveBase64ImageToGallery(context, base64, "sunsshine_chat")
                                        .onSuccess { msg -> onShowMessage(msg) }
                                        .onFailure { err -> onShowMessage(err.localizedMessage ?: "Failed to save photo.") }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            testTagName = "chat_save_photo_btn",
                        )
                    }
                }
            }
        }
    }
}
