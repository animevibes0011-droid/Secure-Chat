package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.database.AppDatabase
import com.example.data.entity.ChatRoom
import com.example.data.entity.Message
import com.example.data.entity.SafetyReport
import com.example.data.entity.UserProfile
import com.example.data.repository.ChatRepository
import com.example.util.E2EEHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID

class ChatViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.getDatabase(application)
    private val repository = ChatRepository(database.chatDao())

    val gendersList = listOf("Female", "Male", "Non-binary", "Prefer not to say")
    val interestsList = listOf("Chess", "Gaming", "Cooking", "Coding", "Photography", "Travel", "Music", "Books", "Anime", "Movies")

    // --- My Profile ---
    val myProfile: StateFlow<UserProfile?> = repository.getUserProfileFlow("user_me")
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = null
        )

    // --- Search Filters ---
    private val _filterGenders = MutableStateFlow<Set<String>>(gendersList.toSet())
    val filterGenders = _filterGenders.asStateFlow()

    private val _filterAgeMin = MutableStateFlow(18)
    val filterAgeMin = _filterAgeMin.asStateFlow()

    private val _filterAgeMax = MutableStateFlow(50)
    val filterAgeMax = _filterAgeMax.asStateFlow()

    private val _filterInterests = MutableStateFlow<Set<String>>(emptySet())
    val filterInterests = _filterInterests.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching = _isSearching.asStateFlow()

    private val _isMatchmaking = MutableStateFlow(false)
    val isMatchmaking = _isMatchmaking.asStateFlow()

    private val _lastMatchedPartner = MutableStateFlow<UserProfile?>(null)
    val lastMatchedPartner = _lastMatchedPartner.asStateFlow()

    // --- Available Matched Partners ---
    val matchedPartners: StateFlow<List<UserProfile>> = combine(
        repository.getAllContactsFlow(),
        _filterGenders,
        _filterAgeMin,
        _filterAgeMax,
        _filterInterests
    ) { contacts, genders, ageMin, ageMax, selInterests ->
        contacts.filter { contact ->
            val genderMatches = genders.contains(contact.gender)
            val ageMatches = contact.age in ageMin..ageMax
            val interestMatches = if (selInterests.isEmpty()) {
                true
            } else {
                val contactSet = contact.interests.split(",").map { it.trim() }.toSet()
                selInterests.any { contactSet.contains(it) }
            }
            genderMatches && ageMatches && interestMatches && !contact.isBanned
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // --- Chat Channels ---
    val chatRooms: StateFlow<List<ChatRoom>> = repository.allChatRooms
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _activeRoomId = MutableStateFlow<String?>(null)
    val activeRoomId = _activeRoomId.asStateFlow()

    private val _activeRoom = MutableStateFlow<ChatRoom?>(null)
    val activeRoom = _activeRoom.asStateFlow()

    private val _activeRoomMessages = MutableStateFlow<List<Message>>(emptyList())
    val activeRoomMessages = _activeRoomMessages.asStateFlow()

    private val _partnerTyping = MutableStateFlow(false)
    val partnerTyping = _partnerTyping.asStateFlow()

    // --- Security Presentation Mode ---
    // True: Decrypted Plaintext | False: Transmitted Base64 Ciphertext
    private val _decryptionEnabled = MutableStateFlow(true)
    val decryptionEnabled = _decryptionEnabled.asStateFlow()

    // Local in-memory store so the sender can view their own outgoing message in Plaintext
    // because standard E2EE is encrypted using recipient public key and cannot be decrypted by sender's private key.
    val outgoingPlaintextCache = mutableMapOf<String, String>()

    // --- Safety Reports Queue Room ---
    val allReports: StateFlow<List<SafetyReport>> = repository.allReports
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private var activeMessagesJob: Job? = null

    init {
        viewModelScope.launch {
            repository.preseedProfilesIfNecessary()
            // Make sure the primary user profile exists
            val self = repository.getUserProfile("user_me")
            if (self == null) {
                val keys = E2EEHelper.generateRSAKeyPair()
                val profile = UserProfile(
                    id = "user_me",
                    name = "Alex Mercer",
                    gender = "Non-binary",
                    age = 24,
                    interests = "Coding, Chess, Music",
                    avatarUrl = "crimson",
                    publicKey = keys.first,
                    bio = "Newly joined secure chat explorer!"
                )
                repository.saveUserProfile(profile)
            }
        }
    }

    // --- Filter Updates ---
    fun toggleGenderFilter(gender: String) {
        val current = _filterGenders.value.toMutableSet()
        if (current.contains(gender)) {
            if (current.size > 1) current.remove(gender) // Ensure at least one checked
        } else {
            current.add(gender)
        }
        _filterGenders.value = current
    }

    fun setAgeRange(min: Int, max: Int) {
        _filterAgeMin.value = min
        _filterAgeMax.value = max
    }

    fun toggleInterestFilter(interest: String) {
        val current = _filterInterests.value.toMutableSet()
        if (current.contains(interest)) {
            current.remove(interest)
        } else {
            current.add(interest)
        }
        _filterInterests.value = current
    }

    fun clearInterestFilters() {
        _filterInterests.value = emptySet()
    }

    fun triggerRadarSearch() {
        viewModelScope.launch {
            _isSearching.value = true
            delay(1500) // Beautiful Radar Scan sweep
            _isSearching.value = false
        }
    }

    fun clearLastMatch() {
        _lastMatchedPartner.value = null
    }

    fun runInstantMatchmaker(
        genderMode: String, // "Any", "Opposite", "Male", "Female", "Non-binary"
        category: String, // "Any" or specific interest
        onMatchFound: (UserProfile) -> Unit
    ) {
        viewModelScope.launch {
            _isMatchmaking.value = true
            delay(1800) // Deep orbital sweep visual delay
            
            val mySelf = repository.getUserProfile("user_me")
            val myGender = mySelf?.gender ?: "Male"
            
            val targetGenders = when (genderMode) {
                "Opposite" -> {
                    if (myGender == "Male") listOf("Female")
                    else if (myGender == "Female") listOf("Male")
                    else listOf("Male", "Female", "Non-binary")
                }
                "Male" -> listOf("Male")
                "Female" -> listOf("Female")
                "Non-binary" -> listOf("Non-binary")
                else -> listOf("Male", "Female", "Non-binary", "Prefer not to say")
            }
            
            val contacts = repository.getAllContacts()
            val candidates = contacts.filter { contact ->
                val genderOk = targetGenders.contains(contact.gender)
                val catOk = if (category == "Any") {
                    true
                } else {
                    contact.interests.split(",").map { it.trim().lowercase() }.contains(category.lowercase())
                }
                genderOk && catOk && !contact.isBanned && contact.id != "user_me"
            }
            
            val selected = if (candidates.isNotEmpty()) {
                candidates.random()
            } else {
                val finalGender = when {
                    targetGenders.contains("Female") -> "Female"
                    targetGenders.contains("Male") -> "Male"
                    targetGenders.contains("Non-binary") -> "Non-binary"
                    else -> "Male"
                }
                val finalCategory = if (category == "Any") interestsList.random() else category
                
                val fNames = listOf("Zara Croft", "Chloe Bennett", "Sophia Lin", "Emma Watson", "Mia Tanaka", "Priya Nair", "Isabella Silva", "Yuki Sato", "Aisha Diop", "Elena Petrova", "Clara Dupont")
                val mNames = listOf("Ryan Gosling", "Leo Messi", "Hiroshi Tanaka", "Aarav Sharma", "Kojo Mensah", "Mateo Fernandez", "Marcus Aurelius", "Liam Gallagher", "Oliver Twist", "Dmitri Ivanov", "Kenji Sato")
                val nbNames = listOf("Alex Mercer", "Sam Taylor", "Jordan Lee", "Robin Hood", "Avery Stone", "Morgan Freeman", "Jamie Foxx", "Charlie Brown")
                
                val rawName = when (finalGender) {
                    "Female" -> fNames.random()
                    "Male" -> mNames.random()
                    else -> nbNames.random()
                }
                
                val randomizedAge = (19..38).random()
                val complementaryInterests = mutableSetOf(finalCategory)
                while (complementaryInterests.size < 3) {
                    complementaryInterests.add(interestsList.random())
                }
                val finalInterestsString = complementaryInterests.joinToString(", ")
                
                val bioStr = when (finalCategory) {
                    "Music" -> "Vinyl collector, bedroom ambient composer. Let's swap E2EE soundtracks! 🎧"
                    "Chess" -> "Tactical bullet chess speedster. Game on? ♟️"
                    "Travel" -> "Slow wanderer, always carrying a vintage film camera. Swap travel notes? ✈️"
                    "Coding" -> "TypeScript / Rust coder. Working on end-to-end telemetry protocols. 👩‍💻"
                    "Anime" -> "Massive Ghibli fan, cozy light novel enjoyer. Drop your favorite anime! 💮"
                    "Gaming" -> "Retro indie developer, roguelike fanatic. Let's co-op securely! 🎮"
                    "Cooking" -> "Sourdough enthusiast, hot sauce connoisseur. Let's talk recipes 🌾"
                    "Books" -> "Sci-fi nerd, reading tech speculative fiction. Swap reading lists! 📖"
                    "Photography" -> "Analog streets and monochrome aesthetic city snaps. 📸"
                    else -> "Cinema history nerd, horror movie marathon runner. Let's review classics! 🎬"
                }
                
                val avatarColors = listOf("pink", "blue", "teal", "purple", "orange", "green", "amber", "crimson")
                val keys = E2EEHelper.generateRSAKeyPair()
                
                val newUser = UserProfile(
                    id = "random_" + UUID.randomUUID().toString().take(6),
                    name = rawName,
                    gender = finalGender,
                    age = randomizedAge,
                    interests = finalInterestsString,
                    avatarUrl = avatarColors.random(),
                    publicKey = keys.first,
                    bio = bioStr
                )
                
                repository.saveUserProfile(newUser)
                newUser
            }
            
            _lastMatchedPartner.value = selected
            _isMatchmaking.value = false
            onMatchFound(selected)
        }
    }

    // --- Profile Save ---
    fun updateMyProfile(name: String, gender: String, age: Int, bio: String, interests: List<String>) {
        viewModelScope.launch {
            val oldProfile = repository.getUserProfile("user_me")
            val pubKey = oldProfile?.publicKey ?: E2EEHelper.generateRSAKeyPair().first
            val profile = UserProfile(
                id = "user_me",
                name = name,
                gender = gender,
                age = age,
                interests = interests.joinToString(", "),
                avatarUrl = oldProfile?.avatarUrl ?: "crimson",
                publicKey = pubKey,
                bio = bio
            )
            repository.saveUserProfile(profile)
        }
    }

    // --- Dialog/E2EE initiation ---
    fun startPrivateChat(partner: UserProfile, onComplete: (String) -> Unit) {
        viewModelScope.launch {
            // Generate standard RSA local keypair for E2EE room exchange if needed
            val keys = E2EEHelper.generateRSAKeyPair()
            val roomId = repository.createPrivateChat(partner, keys)
            setActiveRoom(roomId)
            onComplete(roomId)
        }
    }

    fun createGroupChat(name: String, members: List<UserProfile>, onComplete: (String) -> Unit) {
        viewModelScope.launch {
            val roomId = repository.createGroupChat(name, members)
            setActiveRoom(roomId)
            onComplete(roomId)
        }
    }

    // --- Active Room Lifecycle ---
    fun setActiveRoom(roomId: String?) {
        _activeRoomId.value = roomId
        activeMessagesJob?.cancel()
        
        if (roomId == null) {
            _activeRoom.value = null
            _activeRoomMessages.value = emptyList()
            return
        }

        viewModelScope.launch {
            val room = database.chatDao().getChatRoomById(roomId)
            _activeRoom.value = room
        }

        activeMessagesJob = viewModelScope.launch {
            repository.getMessagesForRoom(roomId).collect { list ->
                _activeRoomMessages.value = list
            }
        }
    }

    fun toggleDecryptionDisplay() {
        _decryptionEnabled.value = !_decryptionEnabled.value
    }

    // --- Message send flow & Automated Peer Replies ---
    fun sendChatMessage(text: String, isImage: Boolean = false, isVoice: Boolean = false, voiceDurationS: Int = 0) {
        val roomId = _activeRoomId.value ?: return
        val room = _activeRoom.value ?: return
        val myUser = myProfile.value ?: return

        viewModelScope.launch {
            var mUrl = ""
            var mType = ""
            if (isImage) {
                mUrl = "img_simulated_share"
                mType = "IMAGE"
            } else if (isVoice) {
                mUrl = "voice_recording_clip"
                mType = "VOICE"
            }

            // Standard encryption choice: Private E2EE is locked. Custom group standard encryption is unencrypted in DB (TLS handles it).
            val encryptThis = !room.isGroup && !isVoice && !isImage

            // Cache plaintext representation locally for outgoing text
            val messageIdPlaceholder = UUID.randomUUID().toString() // We will use normal system UUID
            val storedText = text.trim()
            
            val sentMessage = repository.sendMessage(
                roomId = roomId,
                senderId = myUser.id,
                senderName = myUser.name,
                senderAvatarUrl = myUser.avatarUrl,
                text = storedText,
                isEncrypted = encryptThis,
                mediaUrl = mUrl,
                mediaType = mType,
                voiceDurationS = voiceDurationS
            )

            if (encryptThis) {
                outgoingPlaintextCache[sentMessage.id] = storedText
            }

            // Trigger automated smart responses back to user for active simulation experience!
            if (!room.isGroup && senderIsPartner(roomId)) {
                triggerSimulatedReply(roomId, storedText, mType)
            }
        }
    }

    private fun senderIsPartner(roomId: String): Boolean {
        return roomId.startsWith("private_me_")
    }

    private fun triggerSimulatedReply(roomId: String, userText: String, mediaType: String) {
        viewModelScope.launch {
            delay(1000)
            _partnerTyping.value = true
            delay(2000) // Mimics active typing cadence
            _partnerTyping.value = false

            val partnerId = roomId.removePrefix("private_me_")
            val partnerProfile = repository.getUserProfile(partnerId)
            
            if (partnerProfile != null && !partnerProfile.isBanned) {
                val replyText = generateSimulationReply(partnerProfile.name, userText, mediaType)
                
                // Matched profile sends message back encrypted!
                // But since they encrypt it back using Our Public Key, we store their plain representation in sender cache so simulator shows it right,
                // and the Room E2EE RSA decryptor will decrypt it locally on screen using our privateKeyLocal!
                val newMsg = repository.sendMessage(
                    roomId = roomId,
                    senderId = partnerProfile.id,
                    senderName = partnerProfile.name,
                    senderAvatarUrl = partnerProfile.avatarUrl,
                    text = replyText,
                    isEncrypted = true
                )
                
                // Let's encrypt it using Our Public Key (so we can decrypt it during rendering using privateKeyLocal!)
                val ourProfile = repository.getUserProfile("user_me")
                if (ourProfile != null) {
                    val actualCipher = E2EEHelper.encrypt(replyText, ourProfile.publicKey)
                    // The repository already stored a value. To demonstrate perfect RSA decryption, we over-write the stored raw messageText 
                    // with actual ciphertext encrypted with our public key! This allows the UI to perform Decrypt standardly using privateKeyLocal!
                    val roomObj = database.chatDao().getChatRoomById(roomId)
                    if (roomObj != null) {
                        val encryptedMsg = newMsg.copy(messageText = actualCipher)
                        database.chatDao().insertMessage(encryptedMsg)
                    }
                }
            }
        }
    }

    private fun generateSimulationReply(partnerName: String, userText: String, userMediaType: String): String {
        val txt = userText.lowercase()
        return when {
            userMediaType == "IMAGE" -> {
                listOf(
                    "Wow, that's beautiful! 📸 Really nice lighting.",
                    "Incredible detail! Did you capture that today?",
                    "Love this! Thanks for sharing secure images."
                ).random()
            }
            userMediaType == "VOICE" -> {
                listOf(
                    "Aha! Thanks for the voice note. It's so clear! 🎧",
                    "Got the audio file safely! E2EE audio transcript feels so fast.",
                    "Lovely voice note! Nice to hear your voice."
                ).random()
            }
            txt.contains("hello") || txt.contains("hi") || txt.contains("hey") -> {
                "Hey! 👋 Really glad we matched. Your interests are super cool. How is your day going?"
            }
            txt.contains("coding") || txt.contains("program") || txt.contains("kotlin") || txt.contains("dev") -> {
                "That's awesome! 💻 I code as well. Android Compose is so fast. What are you building?"
            }
            txt.contains("chess") -> {
                "Chess is so fun! ♟️ Do you play bullet chess or slow classical games? Let me know your chess.com handle sometime!"
            }
            txt.contains("music") || txt.contains("synth") || txt.contains("song") -> {
                "Music really connects people! 🎵 I listen to retro lo-fi beat tapes and acoustic indie. What is on repeat for you?"
            }
            txt.contains("travel") || txt.contains("photography") || txt.contains("camera") -> {
                "Traveling is my absolute passion! 🗺️ Exploring streets and snapping photos has changed my life. Where was your last trip?"
            }
            txt.contains("secure") || txt.contains("crypt") || txt.contains("e2ee") || txt.contains("locked") || txt.contains("private") -> {
                "Privacy is everything these days! 🔒 Standard chat platforms sell metadata, so having RSA on-device encryption is a huge relief."
            }
            txt.contains("banned") || txt.contains("report") || txt.contains("toxic") -> {
                "Exactly! Clean community moderation keeps the environment safe for everyone."
            }
            else -> {
                listOf(
                    "I totally agree. It's great to talk about interests without noise! 😊",
                    "That is super interesting! E2EE chat gives a very secure comfort zone.",
                    "That's cool! What's your absolute favorite hobby?",
                    "Very impressive! Tell me more. 🌟"
                ).random()
            }
        }
    }

    // --- Safety Reporting Pipelines ---
    fun submitSafetyReport(reportedUserId: String, reportedUserName: String, reason: String, details: String, messageExcerpt: String) {
        viewModelScope.launch {
            repository.submitSafetyReport(
                reportedUserId = reportedUserId,
                reportedUserName = reportedUserName,
                reason = reason,
                details = details,
                messageExcerpt = messageExcerpt
            )
        }
    }

    // --- Search Username Pipelines ---
    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _usernameSearchResults = MutableStateFlow<List<UserProfile>>(emptyList())
    val usernameSearchResults = _usernameSearchResults.asStateFlow()

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        if (query.isBlank()) {
            _usernameSearchResults.value = emptyList()
            return
        }
        viewModelScope.launch {
            val contacts = repository.getAllContacts()
            val filtered = contacts.filter { contact ->
                contact.name.contains(query, ignoreCase = true) && !contact.isBanned && contact.id != "user_me"
            }
            _usernameSearchResults.value = filtered
        }
    }

    fun makeAndInsertVirtualUser(username: String, onCreated: (UserProfile) -> Unit) {
        viewModelScope.launch {
            val keys = E2EEHelper.generateRSAKeyPair()
            val bioStr = "Random visitor on secure E2EE chatroom. Connected instantly via search."
            val newUser = UserProfile(
                id = "search_" + UUID.randomUUID().toString().take(6),
                name = username,
                gender = gendersList.random(),
                age = (18..35).random(),
                interests = interestsList.shuffled().take(3).joinToString(", "),
                avatarUrl = listOf("pink", "blue", "teal", "purple", "orange", "green", "amber", "crimson").random(),
                publicKey = keys.first,
                bio = bioStr
            )
            repository.saveUserProfile(newUser)
            updateSearchQuery(_searchQuery.value)
            onCreated(newUser)
        }
    }
}
