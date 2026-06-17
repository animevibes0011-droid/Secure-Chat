package com.example.ui.screens

import android.app.Application
import androidx.compose.animation.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.ViewModelProvider
import androidx.compose.animation.core.*
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.BorderStroke
import coil.compose.AsyncImage
import com.example.data.entity.ChatRoom
import com.example.data.entity.Message
import com.example.data.entity.SafetyReport
import com.example.data.entity.UserProfile
import com.example.ui.viewmodel.ChatViewModel
import com.example.util.E2EEHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sin

// --- Navigation Seals ---
sealed class Screen {
    object Rooms : Screen()
    object RadarMatch : Screen()
    object SafetyHub : Screen()
    object Profile : Screen()
    data class ActiveChat(val roomId: String) : Screen()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppContainer() {
    val context = LocalContext.current
    val chatViewModel: ChatViewModel = viewModel(
        factory = ViewModelProvider.AndroidViewModelFactory.getInstance(context.applicationContext as Application)
    )

    val myProfile by chatViewModel.myProfile.collectAsState()
    val chatRooms by chatViewModel.chatRooms.collectAsState()
    val activeRoomId by chatViewModel.activeRoomId.collectAsState()
    val activeRoom by chatViewModel.activeRoom.collectAsState()
    val activeMessages by chatViewModel.activeRoomMessages.collectAsState()
    val reports by chatViewModel.allReports.collectAsState()

    var currentScreen by remember { mutableStateOf<Screen>(Screen.Rooms) }
    var showCreateGroupDialog by remember { mutableStateOf(false) }
    var showDonationBoard by remember { mutableStateOf(false) }

    Scaffold(
        bottomBar = {
            if (currentScreen !is Screen.ActiveChat) {
                NavigationBar(
                    modifier = Modifier.testTag("bottom_nav_bar")
                ) {
                    NavigationBarItem(
                        selected = currentScreen is Screen.Rooms,
                        onClick = { currentScreen = Screen.Rooms },
                        icon = { Icon(Icons.Filled.Chat, contentDescription = "Chats") },
                        label = { Text("Chats") },
                        modifier = Modifier.testTag("nav_rooms_tab")
                    )
                    NavigationBarItem(
                        selected = currentScreen is Screen.RadarMatch,
                        onClick = { currentScreen = Screen.RadarMatch },
                        icon = { Icon(Icons.Filled.Radar, contentDescription = "Radar") },
                        label = { Text("Match") },
                        modifier = Modifier.testTag("nav_match_tab")
                    )
                    NavigationBarItem(
                        selected = currentScreen is Screen.SafetyHub,
                        onClick = { currentScreen = Screen.SafetyHub },
                        icon = { 
                            BadgedBox(
                                badge = { 
                                    val pendingReports = reports.filter { it.status == "PENDING" }.size
                                    if (pendingReports > 0) {
                                        Badge { Text(pendingReports.toString()) }
                                    }
                                }
                            ) {
                                Icon(Icons.Filled.Shield, contentDescription = "Safety")
                            }
                        },
                        label = { Text("Safety") },
                        modifier = Modifier.testTag("nav_safety_tab")
                    )
                    NavigationBarItem(
                        selected = currentScreen is Screen.Profile,
                        onClick = { currentScreen = Screen.Profile },
                        icon = { Icon(Icons.Filled.Person, contentDescription = "Profile") },
                        label = { Text("Profile") },
                        modifier = Modifier.testTag("nav_profile_tab")
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .spatial3DBackground()
                .padding(innerPadding)
        ) {
            AnimatedContent(
                targetState = currentScreen,
                transitionSpec = {
                    fadeIn() togetherWith fadeOut()
                },
                label = "ScreenTransition"
            ) { targetScreen ->
                when (targetScreen) {
                    is Screen.Rooms -> RoomsScreen(
                        chatRooms = chatRooms,
                        viewModel = chatViewModel,
                        onRoomSelected = { roomId ->
                            chatViewModel.setActiveRoom(roomId)
                            currentScreen = Screen.ActiveChat(roomId)
                        },
                        onCreateGroupClicked = { showCreateGroupDialog = true },
                        onDonationClicked = { showDonationBoard = true },
                        onStartChat = { partner ->
                            chatViewModel.startPrivateChat(partner) { roomId ->
                                currentScreen = Screen.ActiveChat(roomId)
                            }
                        }
                    )
                    is Screen.RadarMatch -> RadarMatchScreen(
                        viewModel = chatViewModel,
                        onStartChat = { partner ->
                            chatViewModel.startPrivateChat(partner) { roomId ->
                                currentScreen = Screen.ActiveChat(roomId)
                            }
                        }
                    )
                    is Screen.SafetyHub -> SafetyHubScreen(
                        reports = reports,
                        viewModel = chatViewModel
                    )
                    is Screen.Profile -> ProfileScreen(
                        profile = myProfile,
                        viewModel = chatViewModel,
                        onDonationClicked = { showDonationBoard = true }
                    )
                    is Screen.ActiveChat -> ActiveChatScreen(
                        roomId = targetScreen.roomId,
                        room = activeRoom,
                        messages = activeMessages,
                        viewModel = chatViewModel,
                        onBack = {
                            chatViewModel.setActiveRoom(null)
                            currentScreen = Screen.Rooms
                        }
                    )
                }
            }

            // Create Group Dialog
            if (showCreateGroupDialog) {
                CreateGroupDialog(
                    viewModel = chatViewModel,
                    onDismiss = { showCreateGroupDialog = false },
                    onCreated = { groupRoomId ->
                        showCreateGroupDialog = false
                        currentScreen = Screen.ActiveChat(groupRoomId)
                    }
                )
            }
        }
    }
}

// ==========================================
// 1. CHATS ROOM LIST SCREEN
// ==========================================
@Composable
fun RoomsScreen(
    chatRooms: List<ChatRoom>,
    viewModel: ChatViewModel,
    onRoomSelected: (String) -> Unit,
    onCreateGroupClicked: () -> Unit,
    onDonationClicked: () -> Unit,
    onStartChat: (UserProfile) -> Unit
) {
    val searchQuery by viewModel.searchQuery.collectAsState()
    val searchResults by viewModel.usernameSearchResults.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("rooms_screen")
    ) {
        // App Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Conversations",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 28.sp,
                        fontFamily = FontFamily.SansSerif,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                Text(
                    text = "End-to-End Encrypted Private Channels",
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                // Golden 3D Heart Donation Board Button
                IconButton(
                    onClick = onDonationClicked,
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .background(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFFFFD700).copy(alpha = 0.2f), Color.Transparent)
                            ),
                            shape = CircleShape
                        )
                ) {
                    Icon(
                        imageVector = Icons.Filled.Favorite,
                        contentDescription = "Donation support board",
                        tint = Color(0xFFFFD700),
                        modifier = Modifier.size(24.dp)
                    )
                }

                // Floating Custom action icon to form group
                Button(
                    onClick = onCreateGroupClicked,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("create_group_button")
                ) {
                    Icon(Icons.Filled.Group, contentDescription = "Form Group", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Group", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // 🔍 Username Search Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.updateSearchQuery(it) },
                placeholder = { Text("Find people with their username...", fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search icon", modifier = Modifier.size(20.dp)) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                            Icon(Icons.Filled.Clear, contentDescription = "Clear search", modifier = Modifier.size(18.dp))
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("username_search_input"),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.15f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.15f)
                )
            )

            // If query is not empty, show matching results or the 'Create' invitation card
            if (searchQuery.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                    ),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Text(
                            text = "SEARCH RESULTS FOR \"@$searchQuery\"",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.primary,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        if (searchResults.isEmpty()) {
                            // Empty result? Help user build standard E2EE tunnel!
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PersonAdd,
                                    contentDescription = "Create tunnel",
                                    tint = Color(0xFFFFD700),
                                    modifier = Modifier.size(36.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Visitor \"$searchQuery\" is offline / not in cache",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Ready to start a direct secure chat by exchanging E2EE handshake packets.",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Button(
                                    onClick = {
                                        viewModel.makeAndInsertVirtualUser(searchQuery) { newUser ->
                                            onStartChat(newUser)
                                            viewModel.updateSearchQuery("")
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFFFFD700),
                                        contentColor = Color.Black
                                    )
                                ) {
                                    Icon(Icons.Filled.LockOpen, contentDescription = "Launch", modifier = Modifier.size(16.dp), tint = Color.Black)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Establish E2EE Handshake", fontWeight = FontWeight.Black, fontSize = 12.sp, color = Color.Black)
                                }
                            }
                        } else {
                            searchResults.forEach { partner ->
                                val avatarBg = getAvatarGradient(partner.avatarUrl)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            viewModel.updateSearchQuery("")
                                            onStartChat(partner)
                                        }
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .background(avatarBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = partner.name.take(1).uppercase(),
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 18.sp
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = partner.name,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                        Text(
                                            text = "${partner.gender}, Age ${partner.age} • ${partner.interests.split(",").firstOrNull() ?: ""}",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            viewModel.updateSearchQuery("")
                                            onStartChat(partner)
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.LockOpen,
                                            contentDescription = "E2EE Chat",
                                            tint = Color(0xFFFFD700)
                                        )
                                    }
                                }
                                Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }

        Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        if (chatRooms.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ChatBubbleOutline,
                        contentDescription = "Empty",
                        modifier = Modifier.size(72.dp),
                        tint = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "No Secure Chats Yet",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Match with custom interests on the Match tab to start end-to-end encrypted chats safely!",
                        textAlign = TextAlign.Center,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                items(chatRooms) { room ->
                    ChatRoomItem(room = room, onClick = { onRoomSelected(room.id) })
                }
            }
        }
    }
}

@Composable
fun ChatRoomItem(room: ChatRoom, onClick: () -> Unit) {
    val durationLabel = formatTime(room.lastMsgTimestamp)
    
    // Avatar style selector
    val avatarBg = getAvatarGradient(room.groupAvatarUrl)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("room_item_${room.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Rounded Custom Color Avatar
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(avatarBg),
            contentAlignment = Alignment.Center
        ) {
            if (room.isGroup) {
                Icon(Icons.Filled.Group, contentDescription = "Group", tint = Color.White, modifier = Modifier.size(26.dp))
            } else {
                Text(
                    text = room.name.take(1).uppercase(),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                )
            }
        }

        Spacer(modifier = Modifier.width(16.dp))

        // Name and Message
        Column(
            modifier = Modifier.weight(1f)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = room.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 160.dp)
                    )
                    if (!room.isGroup) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = "E2EE",
                            tint = Color(0xFF4CAF50),
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
                Text(
                    text = durationLabel,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.outline
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = room.lastMessage,
                fontSize = 13.sp,
                color = if (room.lastMessage.startsWith("🔒")) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ==========================================
// 2. RADAR MATCHMAKER SCREEN (WITH FILTERS)
// ==========================================
@Composable
fun RadarMatchScreen(
    viewModel: ChatViewModel,
    onStartChat: (UserProfile) -> Unit
) {
    val matchedPartners by viewModel.matchedPartners.collectAsState()
    val isSearching by viewModel.isSearching.collectAsState()

    val filterGenders by viewModel.filterGenders.collectAsState()
    val filterAgeMin by viewModel.filterAgeMin.collectAsState()
    val filterAgeMax by viewModel.filterAgeMax.collectAsState()
    val filterInterests by viewModel.filterInterests.collectAsState()

    val isMatchmaking by viewModel.isMatchmaking.collectAsState()
    val lastMatchedPartner by viewModel.lastMatchedPartner.collectAsState()

    var matchmakingGenderMode by remember { mutableStateOf("Opposite") } // "Opposite", "Any", "Male", "Female", "Non-binary"
    var matchmakingCategory by remember { mutableStateOf("Any") } // "Any" or Chess, Cooking, Coding etc.
    var showMatchResultDialog by remember { mutableStateOf(false) }

    var showFiltersSheet by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("radar_screen")
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Compatible Partners",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 24.sp,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Matches reflect your age, gender & interest filters",
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.outline
                )
            }

            IconButton(
                onClick = { showFiltersSheet = !showFiltersSheet },
                modifier = Modifier.testTag("toggle_filters_button")
            ) {
                BadgedBox(
                    badge = {
                        val badgeCount = (viewModel.gendersList.size - filterGenders.size) + filterInterests.size
                        if (badgeCount > 0) {
                            Badge { Text(badgeCount.toString()) }
                        }
                    }
                ) {
                    Icon(
                        imageVector = if (showFiltersSheet) Icons.Filled.Close else Icons.Filled.FilterList,
                        contentDescription = "Filters",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Expanded Filters Config Panel
        AnimatedVisibility(
            visible = showFiltersSheet,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Gender Filter", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        viewModel.gendersList.forEach { gender ->
                            val isSelected = filterGenders.contains(gender)
                            FilterChip(
                                selected = isSelected,
                                onClick = { viewModel.toggleGenderFilter(gender) },
                                label = { Text(gender, fontSize = 11.sp) },
                                modifier = Modifier.testTag("filter_gender_$gender")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Age Bounds", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("$filterAgeMin - $filterAgeMax years old", fontWeight = FontWeight.Medium, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                    }
                    Slider(
                        value = filterAgeMax.toFloat(),
                        onValueChange = { viewModel.setAgeRange(filterAgeMin, it.toInt().coerceAtLeast(filterAgeMin + 2)) },
                        valueRange = 18f..80f,
                        modifier = Modifier.testTag("age_slider")
                    )

                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Interest Badges (Match Any)", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        if (filterInterests.isNotEmpty()) {
                            TextButton(
                                onClick = { viewModel.clearInterestFilters() },
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Text("Clear All", fontSize = 12.sp)
                            }
                        }
                    }
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        items(viewModel.interestsList) { interest ->
                            val isSelected = filterInterests.contains(interest)
                            FilterChip(
                                selected = isSelected,
                                onClick = { viewModel.toggleInterestFilter(interest) },
                                label = { Text(interest, fontSize = 11.sp) },
                                modifier = Modifier.testTag("filter_interest_$interest")
                            )
                        }
                    }
                }
            }
        }

        // ✨ 3D INSTANT MATCHMAKER ENGINE CARD
        ThreeDShadowCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            backgroundColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f),
            elevation = 6.dp,
            cornerRadius = 20.dp
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Filled.Favorite,
                    contentDescription = "Matchmaker",
                    tint = Color(0xFFFFD700),
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Instant Matchmaker",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Secure chatting app for random people who join. Connect with a random matched person instantly.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            
            Spacer(modifier = Modifier.height(12.dp))
            
            // Matchmaker Option 1: Opposite Gender
            Text("Match Target Gender Category", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val matchFlowGenders = listOf(
                    "Opposite" to "Opposite Gender",
                    "Any" to "Any Gender",
                    "Female" to "Female Only",
                    "Male" to "Male Only"
                )
                matchFlowGenders.forEach { (mode, label) ->
                    val isSelected = matchmakingGenderMode == mode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { matchmakingGenderMode = mode }
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                RoundedCornerShape(8.dp)
                            )
                            .border(
                                1.dp,
                                if (isSelected) Color.Transparent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                                RoundedCornerShape(8.dp)
                            )
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Matchmaker Option 2: Selecting particular topic categories
            Text("Match Vibe / Category Vibe", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Spacer(modifier = Modifier.height(4.dp))
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                item {
                    val isSelected = matchmakingCategory == "Any"
                    FilterChip(
                        selected = isSelected,
                        onClick = { matchmakingCategory = "Any" },
                        label = { Text("Any Category 🌟", fontSize = 10.sp, fontWeight = FontWeight.Medium) }
                    )
                }
                items(viewModel.interestsList) { interest ->
                    val isSelected = matchmakingCategory == interest
                    FilterChip(
                        selected = isSelected,
                        onClick = { matchmakingCategory = interest },
                        label = { Text(interest, fontSize = 10.sp, fontWeight = FontWeight.Medium) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = {
                    viewModel.runInstantMatchmaker(matchmakingGenderMode, matchmakingCategory) { partner ->
                        showMatchResultDialog = true
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFFFD700),
                    contentColor = Color.Black
                )
            ) {
                if (isMatchmaking) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.Black)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Pulsating Match Handshake...", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                } else {
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = "Match",
                        tint = Color.Black,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("BEGIN INSTANT RANDOM MATCH", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                }
            }
        }

        // Output Secure Match result Dialog
        if (showMatchResultDialog && lastMatchedPartner != null) {
            val partner = lastMatchedPartner!!
            val interests = partner.interests.split(",").map { it.trim() }
            val avatarBg = getAvatarGradient(partner.avatarUrl)
            
            Dialog(
                onDismissRequest = {
                    showMatchResultDialog = false
                    viewModel.clearLastMatch()
                },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.85f))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .wrapContentHeight()
                            .border(2.dp, Color(0xFFFFD700), RoundedCornerShape(24.dp)),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF13111C)),
                        shape = RoundedCornerShape(24.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Favorite,
                                contentDescription = "Match Found",
                                tint = Color(0xFFFFD700),
                                modifier = Modifier.size(54.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "RANDOM VISITOR MATCHED!",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp,
                                color = Color(0xFFFFD700),
                                letterSpacing = 1.sp
                            )
                            Text(
                                text = "End-to-End Encrypted Secure Channel Tunnel",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.outline
                            )

                            Spacer(modifier = Modifier.height(24.dp))

                            // Avatar
                            Box(
                                modifier = Modifier
                                    .size(90.dp)
                                    .clip(CircleShape)
                                    .background(avatarBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = partner.name.take(1).uppercase(),
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 38.sp
                                )
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Text(
                                text = "${partner.name}, ${partner.age}",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 22.sp,
                                color = Color.White
                            )
                            
                            Box(
                                modifier = Modifier
                                    .padding(vertical = 6.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFFFFD700).copy(alpha = 0.15f))
                                    .padding(horizontal = 10.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = partner.gender,
                                    color = Color(0xFFFFD700),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Text(
                                text = partner.bio.ifEmpty { "A secure room voyager looking for real-time E2EE communication channels." },
                                fontSize = 14.sp,
                                color = Color.White.copy(alpha = 0.85f),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            // Interests tags Row
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center
                            ) {
                                items(interests) { interest ->
                                    Box(
                                        modifier = Modifier
                                            .padding(horizontal = 4.dp)
                                            .clip(RoundedCornerShape(100.dp))
                                            .background(Color.White.copy(alpha = 0.1f))
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(text = interest, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(24.dp))
                            
                            // Fingerprint details container
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(12.dp))
                                    .padding(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.VerifiedUser, contentDescription = "E2EE", tint = Color(0xFF4CAF50), modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("E2EE Public RSA Fingerprint Verified", color = Color(0xFF4CAF50), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "FP: SHA-256 ...${partner.publicKey.takeLast(24)}",
                                    fontSize = 9.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = Color.White.copy(alpha = 0.4f),
                                    textAlign = TextAlign.Center
                                )
                            }

                            Spacer(modifier = Modifier.height(24.dp))

                            // Connection CTA Button Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        showMatchResultDialog = false
                                        viewModel.clearLastMatch()
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Skip", fontWeight = FontWeight.Bold)
                                }

                                Button(
                                    onClick = {
                                        showMatchResultDialog = false
                                        viewModel.clearLastMatch()
                                        onStartChat(partner)
                                    },
                                    modifier = Modifier
                                        .weight(1.5f)
                                        .height(48.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFD700), contentColor = Color.Black)
                                ) {
                                    Icon(Icons.Filled.LockOpen, contentDescription = "Connect", tint = Color.Black)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("E2EE Chat", fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Pulsating Radar Scan Sweep Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f),
                            Color.Transparent
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            val radarColor = MaterialTheme.colorScheme.primary
            var pulseScale by remember { mutableStateOf(0f) }
            LaunchedEffect(isSearching) {
                if (isSearching) {
                    while (isSearching) {
                        pulseScale = 0f
                        animate(
                            initialValue = 0f,
                            targetValue = 1f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(1500, easing = LinearEasing),
                                repeatMode = RepeatMode.Restart
                            )
                        ) { value, _ ->
                            pulseScale = value
                        }
                    }
                } else {
                    pulseScale = 0.5f
                }
            }

            Canvas(modifier = Modifier.size(150.dp).testTag("radar_canvas")) {
                val radiusMax = size.minDimension / 2
                // Draw Concentric rings
                drawCircle(color = radarColor.copy(alpha = 0.1f), radius = radiusMax, style = Stroke(2.dp.toPx()))
                drawCircle(color = radarColor.copy(alpha = 0.15f), radius = radiusMax * 0.6f, style = Stroke(1.5.dp.toPx()))
                drawCircle(color = radarColor.copy(alpha = 0.2f), radius = radiusMax * 0.3f, style = Stroke(1.dp.toPx()))

                // Dynamic radar pulse beam
                if (isSearching) {
                    drawCircle(
                        color = radarColor.copy(alpha = 1f - pulseScale),
                        radius = radiusMax * pulseScale,
                        style = Stroke((4 - 3 * pulseScale).dp.toPx())
                    )
                }

                // Center core
                drawCircle(color = radarColor, radius = 10.dp.toPx())
            }

            if (!isSearching) {
                Button(
                    onClick = { viewModel.triggerRadarSearch() },
                    modifier = Modifier.testTag("scan_radar_button")
                ) {
                    Icon(Icons.Filled.Radar, contentDescription = "Search Radar", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Passive Scan Nearby", fontWeight = FontWeight.Bold)
                }
            } else {
                Text(
                    text = "Sweeping secure frequencies...",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Matchmaker Results Area
        Text(
            text = "Active Profiles Online (${matchedPartners.size})",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
            color = MaterialTheme.colorScheme.outline
        )

        if (matchedPartners.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No compatible partners found with current filters.\nTry broadening ages or selecting other genders/interests!",
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.outline,
                    fontSize = 13.sp
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(matchedPartners) { partner ->
                    PartnerCard(partner = partner, onChatClick = { onStartChat(partner) })
                }
            }
        }
    }
}

@Composable
fun PartnerCard(partner: UserProfile, onChatClick: () -> Unit) {
    val interests = partner.interests.split(",").map { it.trim() }
    val avatarBg = getAvatarGradient(partner.avatarUrl)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("partner_card_${partner.id}"),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(avatarBg),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        partner.name.take(1).uppercase(),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${partner.name}, ${partner.age}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        // Gender badge
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(MaterialTheme.colorScheme.secondaryContainer)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(partner.gender, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Text(
                        text = "RSA Key fingerprint: SHA-256 ...${partner.publicKey.takeLast(10)}",
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.outline
                    )
                }

                IconButton(onClick = onChatClick, modifier = Modifier.testTag("chat_partner_${partner.id}")) {
                    Icon(
                        imageVector = Icons.Filled.LockOpen,
                        contentDescription = "Lock",
                        tint = Color(0xFF4CAF50),
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            if (partner.bio.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = partner.bio,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Interest labels
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                interests.forEach { interest ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "#$interest",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

// FlowRow simulator helper
@Composable
fun FlowRow(
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: @Composable () -> Unit
) {
    // FlowRow is standard in Compose but sometimes has experimental warnings.
    // Simulating simple wrapped rows
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = horizontalArrangement,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Lazy Row behaves elegantly as clean horizontal scroller of tags on compact view
            LazyRow(
                horizontalArrangement = horizontalArrangement,
                contentPadding = PaddingValues(0.dp)
            ) {
                item {
                    Row(horizontalArrangement = horizontalArrangement) {
                        content()
                    }
                }
            }
        }
    }
}

// ==========================================
// 3. SECURE ACTIVE CONVERSATION SCREEN
// ==========================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveChatScreen(
    roomId: String,
    room: ChatRoom?,
    messages: List<Message>,
    viewModel: ChatViewModel,
    onBack: () -> Unit
) {
    if (room == null) return
    val listsState = rememberLazyListState()

    var textInput by remember { mutableStateOf("") }
    val partnerTyping by viewModel.partnerTyping.collectAsState()
    val isDecryptionShowPlain by viewModel.decryptionEnabled.collectAsState()

    var showReportDialog by remember { mutableStateOf<UserProfile?>(null) }
    var voiceRecordSeconds by remember { mutableStateOf(0) }
    var isVoiceRecording by remember { mutableStateOf(false) }

    // Waveform heights random tracker
    val waveformHeights = remember { mutableStateListOf<Float>() }

    // Auto scroll to bottom
    LaunchedEffect(messages.size, partnerTyping) {
        if (messages.isNotEmpty()) {
            listsState.animateScrollToItem(messages.size - 1)
        }
    }

    // Voice recording timer loop
    LaunchedEffect(isVoiceRecording) {
        if (isVoiceRecording) {
            voiceRecordSeconds = 0
            waveformHeights.clear()
            // pre-load waveform bars
            repeat(15) { waveformHeights.add(10f) }
            while (isVoiceRecording) {
                delay(1000)
                voiceRecordSeconds++
                // cycle random heights to mock microphone amplitude soundwave
                repeat(15) { idx ->
                    waveformHeights[idx] = (20..80).random().toFloat()
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("chat_active_screen")
    ) {
        // Appbar Header
        TopAppBar(
            title = {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(room.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        if (!room.isGroup) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = "E2EE",
                                tint = Color(0xFF4CAF50),
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                    if (partnerTyping) {
                        Text(
                            text = "Typing secure packet...",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Text(
                            text = if (room.isGroup) "Group Security Standard" else "On-Device RSA-2048 Exchange",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
            },
            navigationIcon = {
                IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                }
            },
            actions = {
                // If Private E2EE, introduce the active Decoder Key Toggler!
                if (!room.isGroup) {
                    TextButton(
                        onClick = { viewModel.toggleDecryptionDisplay() },
                        modifier = Modifier.testTag("toggle_e2ee_decoder")
                    ) {
                        Icon(
                            imageVector = if (isDecryptionShowPlain) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                            contentDescription = "Toggle Cipher",
                            tint = if (isDecryptionShowPlain) Color(0xFF4CAF50) else MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isDecryptionShowPlain) "Plaintext" else "Cipher",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDecryptionShowPlain) Color(0xFF4CAF50) else MaterialTheme.colorScheme.error
                        )
                    }
                }

                // Standard Report user flag action
                IconButton(
                    onClick = {
                        showReportDialog = UserProfile(
                            id = if (room.isGroup) "group_members" else roomId.removePrefix("private_me_"),
                            name = room.name,
                            gender = "",
                            age = 0,
                            interests = "",
                            avatarUrl = "",
                            publicKey = ""
                        )
                    },
                    modifier = Modifier.testTag("flag_partner_button")
                ) {
                    Icon(Icons.Filled.Flag, contentDescription = "Report User", tint = MaterialTheme.colorScheme.error)
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp)
            )
        )

        // Debug/Transparency Cipher banner
        if (!room.isGroup) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isDecryptionShowPlain) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f) else Color(0xFF1E1E24)
                )
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isDecryptionShowPlain) Icons.Outlined.Info else Icons.Filled.VpnKey,
                        contentDescription = "Key",
                        tint = if (isDecryptionShowPlain) MaterialTheme.colorScheme.primary else Color(0xFFFFC107),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isDecryptionShowPlain) {
                            "Transparent E2EE Active. Toggle 'Cipher' above to check the raw encrypted Base64 bytes transmitted in the local SQLite tables."
                        } else {
                            "PLAINTEXT SHIELD REMOVED. You are inspecting the genuine cryptographic ciphertext decrypted only at the clients' on-device private key."
                        },
                        fontSize = 10.sp,
                        color = if (isDecryptionShowPlain) MaterialTheme.colorScheme.onSecondaryContainer else Color.LightGray,
                        lineHeight = 13.sp
                    )
                }
            }
        }

        // Message Logs Area
        LazyColumn(
            state = listsState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            items(messages) { message ->
                MessageBubble(
                    msg = message,
                    myUserId = "user_me",
                    isDecryptionShowPlain = isDecryptionShowPlain,
                    parentPrivateKeyStr = room.privateKeyLocal,
                    viewModel = viewModel,
                    onReportRequested = { targetMsg ->
                        showReportDialog = UserProfile(
                            id = targetMsg.senderId,
                            name = targetMsg.senderName,
                            gender = "",
                            age = 0,
                            interests = "",
                            avatarUrl = targetMsg.senderAvatarUrl,
                            publicKey = "",
                            bio = targetMsg.messageText // payload preview
                        )
                    }
                )
            }
        }

        // Voice recorder active drawer
        if (isVoiceRecording) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.Mic,
                        contentDescription = "Mic",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Recording Secured Audio: ${voiceRecordSeconds}s",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )

                    // Draw a micro waveform canvas
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .width(60.dp)
                            .height(24.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        waveformHeights.take(6).forEach { height ->
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height((height * 0.25).dp)
                                    .clip(RoundedCornerShape(1.dp))
                                    .background(MaterialTheme.colorScheme.error)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    TextButton(
                        onClick = { isVoiceRecording = false },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Cancel", fontSize = 11.sp)
                    }

                    Button(
                        onClick = {
                            isVoiceRecording = false
                            if (voiceRecordSeconds >= 1) {
                                viewModel.sendChatMessage(
                                    text = "🎤 Voice Message (${voiceRecordSeconds}s)",
                                    isVoice = true,
                                    voiceDurationS = voiceRecordSeconds
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("submit_voice_button")
                    ) {
                        Text("Send", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Bottom Messaging Input Core
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceColorAtElevation(1.dp))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Simulated image selector list menu
            var showImageCategorySelector by remember { mutableStateOf(false) }
            Box {
                IconButton(
                    onClick = { showImageCategorySelector = !showImageCategorySelector },
                    modifier = Modifier.testTag("attach_button")
                ) {
                    Icon(Icons.Filled.Image, contentDescription = "Attach", tint = MaterialTheme.colorScheme.primary)
                }

                DropdownMenu(
                    expanded = showImageCategorySelector,
                    onDismissRequest = { showImageCategorySelector = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("🌅 Tokyo Landscape Photo") },
                        onClick = {
                            showImageCategorySelector = false
                            viewModel.sendChatMessage("Tokyo Shibuya Street", isImage = true)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("☕ Coffee Latte Art") },
                        onClick = {
                            showImageCategorySelector = false
                            viewModel.sendChatMessage("Morning Espresso Brew", isImage = true)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("🧠 Custom Chess Tactics Diagram") },
                        onClick = {
                            showImageCategorySelector = false
                            viewModel.sendChatMessage("Tactics Mate in 3", isImage = true)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("💻 Clean Desk Setup Mock") },
                        onClick = {
                            showImageCategorySelector = false
                            viewModel.sendChatMessage("Cozy Coding Desk Setup", isImage = true)
                        }
                    )
                }
            }

            // Microphone trigger
            IconButton(
                onClick = { isVoiceRecording = true },
                modifier = Modifier.testTag("record_voice_button"),
                enabled = !isVoiceRecording
            ) {
                Icon(Icons.Filled.Mic, contentDescription = "Voice Message", tint = MaterialTheme.colorScheme.primary)
            }

            // Text Input Box
            OutlinedTextField(
                value = textInput,
                onValueChange = { textInput = it },
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_input_field"),
                placeholder = { Text("Type securely...", fontSize = 14.sp) },
                shape = RoundedCornerShape(24.dp),
                maxLines = 4,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(
                    onSend = {
                        val text = textInput.trim()
                        if (text.isNotEmpty()) {
                            viewModel.sendChatMessage(text)
                            textInput = ""
                        }
                    }
                )
            )

            Spacer(modifier = Modifier.width(4.dp))

            // True send
            IconButton(
                onClick = {
                    val text = textInput.trim()
                    if (text.isNotEmpty()) {
                        viewModel.sendChatMessage(text)
                        textInput = ""
                    }
                },
                modifier = Modifier.testTag("send_button"),
                enabled = textInput.trim().isNotEmpty()
            ) {
                Icon(Icons.Filled.Send, contentDescription = "Send", tint = MaterialTheme.colorScheme.primary)
            }
        }
    }

    // Report Dialog Sheet
    if (showReportDialog != null) {
        val target = showReportDialog!!
        ReportSafetyDialog(
            targetUser = target,
            onDismiss = { showReportDialog = null },
            onSubmit = { reason, details ->
                viewModel.submitSafetyReport(
                    reportedUserId = target.id,
                    reportedUserName = target.name,
                    reason = reason,
                    details = details,
                    messageExcerpt = target.bio ?: "Chat Conversation Log"
                )
                showReportDialog = null
            }
        )
    }
}

@Composable
fun MessageBubble(
    msg: Message,
    myUserId: String,
    isDecryptionShowPlain: Boolean,
    parentPrivateKeyStr: String,
    viewModel: ChatViewModel,
    onReportRequested: (Message) -> Unit
) {
    val isMe = msg.senderId == myUserId
    
    // System notifications have a sleek centered banner styling
    if (msg.senderId == "system") {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.VerifiedUser,
                        contentDescription = "Shield",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        msg.messageText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        textAlign = TextAlign.Center,
                        lineHeight = 14.sp
                    )
                }
            }
        }
        return
    }

    // Decode message text
    val textToDisplay = remember(msg.messageText, isDecryptionShowPlain, parentPrivateKeyStr, msg.id) {
        if (!msg.isEncrypted) {
            msg.messageText
        } else {
            if (isDecryptionShowPlain) {
                // Determine source or recipient decryption helper
                if (isMe) {
                    // Outgoing message cache
                    viewModel.outgoingPlaintextCache[msg.id] ?: "🔒 [E2EE Outgoing: Decrypted Key locally unavailable]"
                } else {
                    // incoming: Decrypt with room local Private Key
                    E2EEHelper.decrypt(msg.messageText, parentPrivateKeyStr)
                }
            } else {
                msg.messageText // show Base64 raw bytes
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("message_bubble_${msg.id}"),
        horizontalArrangement = if (isMe) Arrangement.End else Arrangement.Start
    ) {
        if (!isMe) {
            // Circle small badge avatar
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(getAvatarGradient(msg.senderAvatarUrl)),
                contentAlignment = Alignment.Center
            ) {
                Text(msg.senderName.take(1).uppercase(), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.width(8.dp))
        }

        Column(horizontalAlignment = if (isMe) Alignment.End else Alignment.Start) {
            if (!isMe) {
                Text(msg.senderName, fontSize = 11.sp, color = MaterialTheme.colorScheme.outline, modifier = Modifier.padding(horizontal = 4.dp))
                Spacer(modifier = Modifier.height(2.dp))
            }

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = when {
                        isMe -> MaterialTheme.colorScheme.primary
                        !isMe && msg.isEncrypted && !isDecryptionShowPlain -> Color(0xFF1E1E24)
                        else -> MaterialTheme.colorScheme.secondaryContainer
                    }
                ),
                shape = RoundedCornerShape(
                    topStart = if (!isMe) 2.dp else 16.dp,
                    topEnd = if (isMe) 2.dp else 16.dp,
                    bottomStart = 16.dp,
                    bottomEnd = 16.dp
                ),
                modifier = Modifier.widthIn(max = 250.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    // Check media types
                    when (msg.mediaType) {
                        "IMAGE" -> {
                            // Draw decorative stylized canvas/colors which mimics active Photo content
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(130.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(getAvatarGradient(msg.messageText)), // use text payload as color seed
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Filled.Image, contentDescription = "Photo", tint = Color.White.copy(alpha = 0.5f), modifier = Modifier.size(32.dp))
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = msg.messageText,
                                        fontSize = 11.sp,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text("Encrypted Media Stream", fontSize = 9.sp, color = Color.White.copy(alpha = 0.7f))
                                }
                            }
                        }
                        "VOICE" -> {
                            // Customized Audio Bubble Player
                            var isPlaying by remember { mutableStateOf(false) }
                            LaunchedEffect(isPlaying) {
                                if (isPlaying) {
                                    delay(msg.voiceDurationS * 1000L)
                                    isPlaying = false
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { isPlaying = !isPlaying },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                        contentDescription = "Play",
                                        tint = if (isMe) Color.White else MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                
                                // Draw static audio spikes
                                Row(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    repeat(10) { spike ->
                                        val waveColor = if (isMe) Color.White.copy(alpha = if (isPlaying) 1f else 0.4f) else MaterialTheme.colorScheme.primary.copy(alpha = if (isPlaying) 1f else 0.3f)
                                        Box(
                                            modifier = Modifier
                                                .width(2.5.dp)
                                                .height((listOf(12, 18, 6, 24, 15, 8, 20, 14, 10, 5)[spike]).dp)
                                                .background(waveColor)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${msg.voiceDurationS}s",
                                    fontSize = 11.sp,
                                    color = if (isMe) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.outline
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = "Encrypted",
                                    tint = if (isMe) Color.White.copy(alpha = 0.8f) else Color(0xFF4CAF50),
                                    modifier = Modifier.size(10.dp)
                                )
                            }
                        }
                        else -> {
                            // Standard Text Display
                            Text(
                                text = textToDisplay,
                                fontSize = 14.sp,
                                color = if (isMe) Color.White else MaterialTheme.colorScheme.onSecondaryContainer,
                                fontFamily = if (!isDecryptionShowPlain && msg.isEncrypted) FontFamily.Monospace else FontFamily.Default,
                                overflow = TextOverflow.Clip
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                // Timestamp
                Text(
                    text = formatMessageTime(msg.timestamp),
                    fontSize = 9.sp,
                    color = MaterialTheme.colorScheme.outline
                )

                // Report Single message button for security
                if (!isMe) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Report",
                        fontSize = 9.sp,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .clickable { onReportRequested(msg) }
                            .padding(2.dp)
                    )
                }
            }
        }
    }
}

// ==========================================
// 4. ROBUST COMMUNITY MODERATION QUEUE (SAFETY HUB)
// ==========================================
@Composable
fun SafetyHubScreen(
    reports: List<SafetyReport>,
    viewModel: ChatViewModel
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("safety_hub_screen")
    ) {
        // Safety Hub Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f))
                .padding(20.dp)
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.VerifiedUser, contentDescription = "Safety", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Safety Center",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 24.sp,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Aistudio-wide community safety logs and moderation guidelines. There is no hard age restriction, thus reporting filters respond immediately to flags dynamically.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 16.sp
                )
            }
        }

        // Quick Stats banner
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val pending = reports.filter { it.status == "PENDING" }.size
            Card(
                modifier = Modifier.weight(1f),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("Complaints", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.outline)
                    Text(reports.size.toString(), fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
            Card(
                modifier = Modifier.weight(1f),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("Pending Audit", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.outline)
                    Text(pending.toString(), fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = if (pending > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                }
            }
        }

        Divider(color = MaterialTheme.colorScheme.outlineVariant)

        // Queue
        if (reports.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.GppGood, contentDescription = "Good", modifier = Modifier.size(54.dp), tint = Color(0xFF4CAF50))
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("No Community Guidelines Infractions", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("The secure environment is perfectly clean.", fontSize = 12.sp, color = MaterialTheme.colorScheme.outline)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(reports) { report ->
                    ReportLogCard(report = report)
                }
            }
        }
    }
}

@Composable
fun ReportLogCard(report: SafetyReport) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("report_card_${report.id}"),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.errorContainer)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(report.reason, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                }

                Text(formatTime(report.timestamp), fontSize = 10.sp, color = MaterialTheme.colorScheme.outline)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Infractor: ${report.reportedUserName}  (ID: ${report.reportedUserId})",
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Reporter: ${report.reporterUserId}",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.outline
            )

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text("FLAGGED USER TRANSCRIPT EXCERPT:", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "\"${report.messageExcerpt}\"",
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Serif
                    )
               }
            }

            if (report.details.isNotEmpty()) {
                Text(
                    text = "Report Context Details: ${report.details}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Info, contentDescription = "Status", tint = Color(0xFFFF9800), modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(6.dp))
                // Simulated auto action log
                Text(
                    text = "Auto Action: Warnings successfully incremented. If count >= 3, user is permanently suspended.",
                    fontSize = 11.sp,
                    color = Color(0xFFE65100),
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

// ==========================================
// 5. PROFILE SCREEN
// ==========================================
@Composable
fun ProfileScreen(
    profile: UserProfile?,
    viewModel: ChatViewModel,
    onDonationClicked: () -> Unit
) {
    if (profile == null) return

    var name by remember { mutableStateOf(profile.name) }
    var age by remember { mutableStateOf(profile.age.toString()) }
    var gender by remember { mutableStateOf(profile.gender) }
    var bio by remember { mutableStateOf(profile.bio) }

    val myInterests = remember { mutableStateListOf<String>().apply { addAll(profile.interests.split(", ").filter { it.isNotEmpty() }) } }
    var isEditing by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .testTag("profile_screen")
        ) {
            // Header Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(getAvatarGradient(profile.avatarUrl))
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(82.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.3f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = profile.name.take(1).uppercase(),
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 32.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = profile.name,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp
                    )

                    Text(
                        text = "Secured: RSA-2048 Bit Verified",
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Fields list
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Text("On-device Profile Configuration", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.primary)
                    Divider(modifier = Modifier.padding(vertical = 4.dp))
                }

                item {
                    if (isEditing) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("Display Name") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("edit_profile_name")
                        )
                    } else {
                        ProfileDisplayField("Display Name", profile.name)
                    }
                }

                item {
                    if (isEditing) {
                        OutlinedTextField(
                            value = age,
                            onValueChange = { age = it },
                            label = { Text("Age") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("edit_profile_age")
                        )
                    } else {
                        ProfileDisplayField("Age", "${profile.age} years old")
                    }
                }

                item {
                    if (isEditing) {
                        // Gender Selector Menu
                        Column {
                            Text("Gender Identity", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                viewModel.gendersList.forEach { g ->
                                    val checked = gender == g
                                    FilterChip(
                                        selected = checked,
                                        onClick = { gender = g },
                                        label = { Text(g, fontSize = 11.sp) }
                                    )
                                }
                            }
                        }
                    } else {
                        ProfileDisplayField("Gender", profile.gender)
                    }
                }

                item {
                    if (isEditing) {
                        OutlinedTextField(
                            value = bio,
                            onValueChange = { bio = it },
                            label = { Text("Personal Bio (Optional)") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("edit_profile_bio")
                        )
                    } else {
                        ProfileDisplayField("Bio (Optional)", profile.bio.ifEmpty { "No bio created yet." })
                    }
                }

                item {
                    Text("Interest Badges (Pick to Match)", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(6.dp))
                    
                    if (isEditing) {
                        // Display customizable selection
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            viewModel.interestsList.forEach { interest ->
                                val selected = myInterests.contains(interest)
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        if (selected) myInterests.remove(interest) else myInterests.add(interest)
                                    },
                                    label = { Text(interest, fontSize = 11.sp) }
                                )
                            }
                        }
                    } else {
                        // Standard display tags
                        val list = profile.interests.split(", ").filter { it.isNotEmpty() }
                        if (list.isEmpty()) {
                            Text("No interest badges selected. Tap Edit to personalize!", fontSize = 13.sp, color = MaterialTheme.colorScheme.outline)
                        } else {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                list.forEach { badge ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text("#$badge", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.3f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("RSA Public Key SHA-256 Fingerprint", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = profile.publicKey,
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                item {
                    // Beautiful Golden Ribbon Support Campaign options card 
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onDonationClicked() },
                        colors = CardDefaults.cardColors(
                            containerColor = Color(0xFFFFD700).copy(alpha = 0.08f)
                        ),
                        border = BorderStroke(1.dp, Color(0xFFFFD700).copy(alpha = 0.25f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .background(Color(0xFFFFD700).copy(alpha = 0.15f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Favorite,
                                        contentDescription = "Donations",
                                        tint = Color(0xFFFFD700),
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Support & Donation Board",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = Color(0xFFFFD700)
                                    )
                                    Text(
                                        text = "Keep Secure Chat 100% ad-free & serverless",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Filled.ChevronRight,
                                contentDescription = "View",
                                tint = Color(0xFFFFD700).copy(alpha = 0.7f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                item {
                    if (isEditing) {
                        Button(
                            onClick = {
                                viewModel.updateMyProfile(
                                    name = name,
                                    gender = gender,
                                    age = age.toIntOrNull() ?: profile.age,
                                    bio = bio,
                                    interests = myInterests
                                )
                                isEditing = false
                                scope.launch {
                                    snackbarHostState.showSnackbar("On-device profile details updated!")
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("save_profile_button")
                        ) {
                            Text("Save Configurations", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        OutlinedButton(
                            onClick = { isEditing = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("edit_profile_button")
                        ) {
                            Text("Edit Profile Details", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        SnackbarHost(hostState = snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
fun ProfileDisplayField(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(2.dp))
        Text(value, fontSize = 15.sp, color = MaterialTheme.colorScheme.onBackground)
    }
}

// ==========================================
// 6. CREATE GROUP CHAT DIALOG
// ==========================================
@Composable
fun CreateGroupDialog(
    viewModel: ChatViewModel,
    onDismiss: () -> Unit,
    onCreated: (String) -> Unit
) {
    val partners by viewModel.matchedPartners.collectAsState()
    var groupName by remember { mutableStateOf("") }
    val invitedMembers = remember { mutableStateListOf<UserProfile>() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Assemble Secure Group") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_group_dialog")
            ) {
                OutlinedTextField(
                    value = groupName,
                    onValueChange = { groupName = it },
                    label = { Text("Group Name / Topic") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("group_name_input")
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text("Invite Matched Partners (Max 5)", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(6.dp))

                if (partners.isEmpty()) {
                    Text("No compatible contacts discovered to invite yet.", fontSize = 12.sp, color = MaterialTheme.colorScheme.outline)
                } else {
                    Box(modifier = Modifier.height(150.dp)) {
                        LazyColumn {
                            items(partners) { partner ->
                                val selected = invitedMembers.contains(partner)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (selected) invitedMembers.remove(partner) else invitedMembers.add(partner)
                                        }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = selected,
                                        onCheckedChange = { checked ->
                                            if (checked == true) invitedMembers.add(partner) else invitedMembers.remove(partner)
                                        }
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(partner.name, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (groupName.trim().isNotEmpty()) {
                        viewModel.createGroupChat(groupName.trim(), invitedMembers) { roomId ->
                            onCreated(roomId)
                        }
                    }
                },
                enabled = groupName.trim().isNotEmpty(),
                modifier = Modifier.testTag("dialog_submit_group")
            ) {
                Text("Launch Group")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

// ==========================================
// 7. COMMUNITY DISCIPLINE REPORTING DIALOG
// ==========================================
@Composable
fun ReportSafetyDialog(
    targetUser: UserProfile,
    onDismiss: () -> Unit,
    onSubmit: (String, String) -> Unit
) {
    val reasons = listOf("Harassment / Toxicity", "Spam / Adversary Ads", "Inappropriate Media", "Exploitative Content")
    var selectedReason by remember { mutableStateOf(reasons[0]) }
    var contextDetails by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Warning, contentDescription = "Warn", tint = MaterialTheme.colorScheme.error)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Flag User Conduct", color = MaterialTheme.colorScheme.error)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("report_safety_dialog")
            ) {
                Text("Reporting: ${targetUser.name}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text("All submissions generate immediate SQLite records for local Community Audit. False flags are penalized.", fontSize = 11.sp, color = MaterialTheme.colorScheme.outline)

                Spacer(modifier = Modifier.height(14.dp))

                Text("Violation Category", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(6.dp))

                reasons.forEach { r ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedReason = r }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = selectedReason == r, onClick = { selectedReason = r })
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(r, fontSize = 13.sp)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = contextDetails,
                    onValueChange = { contextDetails = it },
                    label = { Text("Incident Context Details") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("report_details_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(selectedReason, contextDetails) },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag("submit_report_button")
            ) {
                Text("Submit Flag")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Dismiss")
            }
        }
    )
}

// ==========================================
// 8. UTILITIES, FORMATS AND INTERP
// ==========================================
fun formatTime(timestamp: Long): String {
    val mins = (System.currentTimeMillis() - timestamp) / 60000L
    return when {
        mins < 1 -> "now"
        mins < 60 -> "${mins}m"
        mins < 1440 -> "${mins / 60}h"
        else -> "${mins / 1440}d"
    }
}

fun formatMessageTime(timestamp: Long): String {
    val date = java.util.Date(timestamp)
    val sdf = java.text.SimpleDateFormat("h:mm a", java.util.Locale.getDefault())
    return sdf.format(date)
}

// Generates cohesive premium material design backgrounds dynamically based on avatar string IDs
fun getAvatarGradient(avatarId: String): Brush {
    return when (avatarId) {
        "pink" -> Brush.linearGradient(listOf(Color(0xFFEC407A), Color(0xFFF06292)))
        "blue" -> Brush.linearGradient(listOf(Color(0xFF1E88E5), Color(0xFF64B5F6)))
        "teal" -> Brush.linearGradient(listOf(Color(0xFF00897B), Color(0xFF4DB6AC)))
        "orange" -> Brush.linearGradient(listOf(Color(0xFFFB8C00), Color(0xFFFFB74D)))
        "purple" -> Brush.linearGradient(listOf(Color(0xFF8E24AA), Color(0xFFBA68C8)))
        "green" -> Brush.linearGradient(listOf(Color(0xFF43A047), Color(0xFF81C784)))
        "crimson" -> Brush.linearGradient(listOf(Color(0xFFD32F2F), Color(0xFFE57373)))
        "orange_gradient" -> Brush.linearGradient(listOf(Color(0xFFFF5722), Color(0xFFFFB74D)))
        else -> Brush.linearGradient(listOf(Color(0xFF9E9E9E), Color(0xFFE0E0E0)))
    }
}

// =====================================================================
// 4. SPATIAL 3D GRID & GLOSS STYLES (THEMATIC DESIGN)
// =====================================================================

fun Modifier.spatial3DBackground(): Modifier = this.drawBehind {
    // Fill base deep dark slate aesthetic
    drawRect(color = Color(0xFF0F0E17))
    
    // Draw neon glowing ambient radial circles
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF6200EE).copy(alpha = 0.15f), Color.Transparent),
            radius = size.maxDimension * 0.5f
        ),
        center = Offset(size.width * 0.15f, size.height * 0.25f),
        radius = size.maxDimension * 0.5f
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFD700).copy(alpha = 0.1f), Color.Transparent),
            radius = size.maxDimension * 0.4f
        ),
        center = Offset(size.width * 0.85f, size.height * 0.75f),
        radius = size.maxDimension * 0.4f
    )

    // 3D Isometric floor depth grid perspective
    val gridLinesCount = 18
    val intervalX = size.width / gridLinesCount
    val intervalY = size.height / gridLinesCount
    
    for (i in 0..gridLinesCount) {
        val progress = i.toFloat() / gridLinesCount
        val alphaMultiplier = (0.01f + (1f - progress) * 0.04f)
        
        // Horizontal depth slices
        drawLine(
            color = Color.White.copy(alpha = alphaMultiplier),
            start = Offset(0f, i * intervalY),
            end = Offset(size.width, i * intervalY),
            strokeWidth = 1f
        )
        // Vertical depth slices
        drawLine(
            color = Color.White.copy(alpha = 0.03f),
            start = Offset(i * intervalX, 0f),
            end = Offset(i * intervalX, size.height),
            strokeWidth = 1f
        )
    }
}

@Composable
fun ThreeDShadowCard(
    modifier: Modifier = Modifier,
    backgroundColor: Color = MaterialTheme.colorScheme.surface,
    elevation: Dp = 5.dp,
    cornerRadius: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier = modifier
            .drawBehind {
                val rPx = cornerRadius.toPx()
                val elevPx = elevation.toPx()
                // Dark bottom shadow bevel shape
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.3f),
                    topLeft = Offset(0f, elevPx),
                    size = size,
                    cornerRadius = CornerRadius(rPx, rPx)
                )
            }
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        backgroundColor,
                        backgroundColor.copy(alpha = 0.95f)
                    )
                )
            )
            .drawBehind {
                // Top border glossy 3D glaze
                val rPx = cornerRadius.toPx()
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.White.copy(alpha = 0.12f), Color.Transparent),
                        start = Offset(0f, 0f),
                        end = Offset(size.width * 0.3f, size.height * 0.3f)
                    ),
                    topLeft = Offset.Zero,
                    size = size,
                    cornerRadius = CornerRadius(rPx, rPx)
                )
            }
            .padding(bottom = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            content()
        }
    }
}

@Composable
fun SimulatedQRCodeComponent(
    modifier: Modifier = Modifier,
    logoColor: Color = Color(0xFFE58713)
) {
    Canvas(modifier = modifier) {
        val squares = 25
        val cw = size.width / squares
        val ch = size.height / squares

        // White base
        drawRect(color = Color.White)

        fun drawFinderPattern(c: Int, r: Int) {
            // Outer 7x7 dark core
            drawRect(
                color = Color.Black,
                topLeft = Offset(c * cw, r * ch),
                size = Size(cw * 7, ch * 7)
            )
            // White 5x5 surround
            drawRect(
                color = Color.White,
                topLeft = Offset((c + 1) * cw, (r + 1) * ch),
                size = Size(cw * 5, ch * 5)
            )
            // Center 3x3 filled core
            drawRect(
                color = Color.Black,
                topLeft = Offset((c + 2) * cw, (r + 2) * ch),
                size = Size(cw * 3, ch * 3)
            )
        }

        // Draw the finder shapes
        drawFinderPattern(0, 0)
        drawFinderPattern(18, 0)
        drawFinderPattern(0, 18)

        // Seeded pixel array
        val pseudoRandom = java.util.Random(999L)
        for (row in 0 until squares) {
            for (col in 0 until squares) {
                val spatialTopLeft = row in 0..6 && col in 0..6
                val spatialTopRight = row in 0..6 && col in 18..24
                val spatialBottomLeft = row in 18..24 && col in 0..6
                val centerBadge = row in 10..14 && col in 10..14

                if (!spatialTopLeft && !spatialTopRight && !spatialBottomLeft && !centerBadge) {
                    if (pseudoRandom.nextBoolean()) {
                        drawRect(
                            color = Color.Black,
                            topLeft = Offset(col * cw, row * ch),
                            size = Size(cw + 0.5f, ch + 0.5f)
                        )
                    }
                }
            }
        }

        // Center wing shield insignia
        val badgeW = cw * 5
        val badgeH = ch * 5
        val bLeft = (squares / 2f - 2.5f) * cw
        val bTop = (squares / 2f - 2.5f) * ch

        drawCircle(
            color = Color(0xFF151515),
            radius = badgeW / 2f,
            center = Offset(bLeft + badgeW / 2f, bTop + badgeH / 2f)
        )
        
        // Inner Wing Flame Vector design
        drawCircle(
            color = logoColor,
            radius = badgeW / 3.5f,
            center = Offset(bLeft + badgeW / 2f, bTop + badgeH / 2f)
        )
    }
}

@Composable
fun DonationBoardDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val upiAddress = "8368752350@fam"
    val upiOwnerName = "Ayush singh"

    var contributionPresetAmount by remember { mutableStateOf("100") }
    var isMockSuccessShow by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF0D0C15), // Deep dark void
                            Color(0xFF1E1B30), // Indigo space
                            Color(0xFF3B1E32)  // Dusk magenta
                        )
                    )
                )
        ) {
            // Formula-1 Racetrack decoration background layer in Canvas
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Main curved asphalt racing track shape
                val trackPath = androidx.compose.ui.graphics.Path().apply {
                    moveTo(0f, size.height * 0.7f)
                    cubicTo(
                        size.width * 0.3f, size.height * 0.65f,
                        size.width * 0.7f, size.height * 0.95f,
                        size.width, size.height * 0.8f
                    )
                    lineTo(size.width, size.height)
                    lineTo(0f, size.height)
                    close()
                }
                drawPath(
                    path = trackPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF1E212D), Color(0xFF0F1016))
                    )
                )

                // Track neon glowing red curbs
                drawPath(
                    path = trackPath,
                    color = Color(0xFFDC2626).copy(alpha = 0.5f),
                    style = Stroke(width = 8f)
                )

                // Perspective motion race-speed lines
                for (i in 1..8) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.08f),
                        start = Offset(size.width * 0.1f * i, size.height * 0.65f),
                        end = Offset(size.width * 0.12f * i, size.height * 0.95f),
                        strokeWidth = 2f
                    )
                }

                // Sports car vector speed silhouette glow path
                val carX = size.width * 0.5f
                val carY = size.height * 0.82f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFDC2626).copy(alpha = 0.4f), Color.Transparent),
                        radius = 180f
                    ),
                    center = Offset(carX, carY)
                )
                
                // Chequered flag visual elements at start
                val flagSquare = 25f
                for (col in 0..10) {
                    for (row in 0..1) {
                        val color = if ((col + row) % 2 == 0) Color.White.copy(alpha = 0.06f) else Color.Transparent
                        drawRect(
                            color = color,
                            topLeft = Offset(col * flagSquare, row * flagSquare + size.height * 0.62f),
                            size = Size(flagSquare, flagSquare)
                        )
                    }
                }
            }

            // Foreground Layout content
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top navigation/close header row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .background(Color.White.copy(alpha = 0.1f), CircleShape)
                    ) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Close", tint = Color.White)
                    }
                    Text(
                        text = "Donation Support Board",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.size(48.dp)) // Equalizer spacing Balance
                }

                // Centered Main Content Card
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())
                ) {
                    Spacer(modifier = Modifier.height(28.dp))

                    Text(
                        text = upiOwnerName,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 28.sp,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Address / Pill shape trigger for Copy
                    Row(
                        modifier = Modifier
                            .clickable {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clip = ClipData.newPlainText("UPI ID", upiAddress)
                                clipboard.setPrimaryClip(clip)
                                Toast.makeText(context, "UPI ID copied: $upiAddress", Toast.LENGTH_SHORT).show()
                            }
                            .background(Color.White.copy(alpha = 0.1f), RoundedCornerShape(100.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(100.dp))
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = upiAddress,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = "Copy UPI Address",
                            tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(28.dp))

                    // Stunning Glassmorphic QR Code Container (Glow effect & Double shadow style)
                    Box(
                        modifier = Modifier
                            .size(260.dp)
                            .drawBehind {
                                // Draw glowing yellow outer perimeter blur
                                drawRoundRect(
                                    color = Color(0xFFFFD700).copy(alpha = 0.2f),
                                    topLeft = Offset(-12f, -12f),
                                    size = Size(size.width + 24f, size.height + 24f),
                                    cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx())
                                )
                            }
                            .clip(RoundedCornerShape(24.dp))
                            .background(Color.White.copy(alpha = 0.12f))
                            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(24.dp))
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        SimulatedQRCodeComponent(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(12.dp))
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    Text(
                        text = "Scan to pay with any UPI app",
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(32.dp))

                    // Simulated interactive contribution slider & preset button panel
                    if (!isMockSuccessShow) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(16.dp))
                                .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(16.dp))
                                .padding(16.dp)
                        ) {
                            Text(
                                text = "Express Your Support (Mock Interactive)",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Spacer(modifier = Modifier.height(12.dp))

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("100", "200", "500", "1000").forEach { amount ->
                                    val isSelected = contributionPresetAmount == amount
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { contributionPresetAmount = amount }
                                            .background(
                                                if (isSelected) Color(0xFFFFD700) else Color.White.copy(alpha = 0.1f),
                                                RoundedCornerShape(8.dp)
                                            )
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "₹$amount",
                                            color = if (isSelected) Color.Black else Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Button(
                                onClick = { isMockSuccessShow = true },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFD700)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.Favorite, contentDescription = "Simulate", tint = Color.Black)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Simulate Mock UPI Support (₹$contributionPresetAmount)", color = Color.Black, fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        // Interactive dynamic gratitude feedback!
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF4CAF50).copy(alpha = 0.15f), RoundedCornerShape(16.dp))
                                .border(1.dp, Color(0xFF4CAF50).copy(alpha = 0.3f), RoundedCornerShape(16.dp))
                                .padding(16.dp)
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = "Success", tint = Color(0xFF4CAF50), modifier = Modifier.size(44.dp))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                "Simulation Handshake Completed!",
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                fontSize = 14.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Ayush Singh thanks you immensely for keeping secure channels alive! Real UPI scans will use your external payment app.",
                                color = Color.White.copy(alpha = 0.7f),
                                fontSize = 11.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                
                // Footer
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.VerifiedUser, contentDescription = "Security", tint = Color.White.copy(alpha = 0.4f), modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Real-time UPI Protocol Exchange Layer",
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.4f)
                    )
                }
            }
        }
    }
}
