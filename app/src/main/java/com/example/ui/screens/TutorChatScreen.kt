package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.api.GeminiTutorManager
import com.example.data.AppRepository
import com.example.data.ChatMessage
import com.example.util.SpeechManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun TutorChatScreen(
    repository: AppRepository,
    tutorManager: GeminiTutorManager,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val listState = rememberLazyListState()

    // Observe chats & user config for TTS
    val chatMessages by repository.chatMessagesFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val userFacts by repository.allFactsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val userConfig by repository.userConfigFlow.collectAsStateWithLifecycle(initialValue = null)

    var textInput by remember { mutableStateOf("") }
    var isAiTyping by remember { mutableStateOf(false) }
    var showKeyboardForParents by remember { mutableStateOf(false) }

    // Stop TTS when leaving the chat screen
    DisposableEffect(Unit) {
        onDispose {
            SpeechManager.getInstance(context).stop()
        }
    }

    // Scroll to bottom on new message and speak out AI messages for Toddlers
    LaunchedEffect(chatMessages.size, isAiTyping) {
        if (chatMessages.isNotEmpty()) {
            listState.animateScrollToItem(chatMessages.size - 1)
            
            val lastMessage = chatMessages.last()
            if (lastMessage.sender == "ai" && !isAiTyping) {
                if (userConfig?.ageGroup == "Toddlers") {
                    SpeechManager.getInstance(context).speak(lastMessage.text)
                }
            }
        }
    }

    // Telegram Notification Simulation State
    var showTelegramAlert by remember { mutableStateOf(false) }
    var alertText by remember { mutableStateOf("") }

    // Helper to trigger simulated Telegram notification
    fun triggerTelegramAlert(msg: String) {
        alertText = msg
        showTelegramAlert = true
        scope.launch {
            delay(5000)
            showTelegramAlert = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0F172A))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Chat Header (Telegram themed/styled)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF1E293B))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) {
                Text("← Меню", color = Color(0xFF60A5FA), fontSize = 16.sp)
            }
            
            Spacer(modifier = Modifier.width(8.dp))

            // Tutor Avatar
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF3B82F6)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "AI",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "English Lock Tutor 🇬🇧",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Text(
                    text = if (isAiTyping) "друкує..." else "у мережі (Синхронізація Telegram)",
                    color = if (isAiTyping) Color(0xFF10B981) else Color(0xFF94A3B8),
                    fontSize = 12.sp
                )
            }
        }

        // Custom Simulated Telegram Notification Overlay
        AnimatedVisibility(
            visible = showTelegramAlert,
            enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut()
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF24A1DE)), // Telegram Blue
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
                    .border(1.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("TG", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Telegram Повідомлення від Репетитора",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                        Text(
                            text = alertText,
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Chat History Area
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 16.dp)
        ) {
            items(chatMessages) { message ->
                val isUser = message.sender == "user"
                val bubbleBg = if (isUser) Color(0xFF3B82F6) else Color(0xFF1E293B)
                val align = if (isUser) Alignment.End else Alignment.Start
                val shape = if (isUser) {
                    RoundedCornerShape(16.dp, 16.dp, 2.dp, 16.dp)
                } else {
                    RoundedCornerShape(16.dp, 16.dp, 16.dp, 2.dp)
                }

                val timeString = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(message.timestamp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = align
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (!isUser) {
                            // Speaker icon next to AI message
                            IconButton(
                                onClick = {
                                    SpeechManager.getInstance(context).speak(message.text)
                                },
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .size(44.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VolumeUp,
                                    contentDescription = "Speak pronunciation",
                                    tint = Color(0xFF60A5FA),
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }

                        Card(
                            colors = CardDefaults.cardColors(containerColor = bubbleBg),
                            shape = shape,
                            modifier = Modifier.widthIn(max = 280.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = message.text,
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    lineHeight = 19.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = timeString,
                                    color = Color.White.copy(alpha = 0.5f),
                                    fontSize = 10.sp,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }

            if (isAiTyping) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.Start
                    ) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.widthIn(max = 120.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    color = Color(0xFF60A5FA),
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Text(
                                    text = "Репетитор думає...",
                                    color = Color(0xFF94A3B8),
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // Extracted Facts Dashboard hint
        if (userFacts.isNotEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B).copy(alpha = 0.6f)),
                shape = RoundedCornerShape(0.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "Info",
                        tint = Color(0xFFFBBF24),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    val lastFact = userFacts.first()
                    Text(
                        text = "ШІ зафіксував інтерес: ${lastFact.description} 💡",
                        color = Color(0xFFFBBF24),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // Play Board for non-literate Toddlers or Standard Input Bar
        if (userConfig?.ageGroup == "Toddlers" && !showKeyboardForParents) {
            // Interactive 2x3 grid of giant illustrated play buttons
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF1E293B))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "🧸 Твоя Чарівна Ігрова Дошка:",
                        color = Color(0xFFF1F5F9),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = { showKeyboardForParents = true }) {
                        Text("⌨️ Для батьків", color = Color(0xFF60A5FA), fontSize = 12.sp)
                    }
                }

                val toddlerChoices = listOf(
                    Triple("Тваринки 🦁 🐶 🐱", "Давай гратися у тваринок! Хто це говорить?", "Давай вивчати тварин англійською! Назви мені тваринку, покажи її емодзі та розкажи, як вона розмовляє!"),
                    Triple("Смачні Фрукти 🍎 🍌", "Обери найсмачніший фрукт!", "Давай вивчати фрукти англійською! Назви якийсь солодкий фрукт з емодзі та навчи мене його назві!"),
                    Triple("Машинки 🚗 🚂 ✈️", "Поїхали на веселому потязі чи машинці!", "Давай вивчати транспорт і машинки англійською! Розкажи мені про транспорт з веселими емодзі!"),
                    Triple("Кольори 🎨 🔴 🔵", "Який твій улюблений колір?", "Давай вивчати кольори англійською! Розкажи про кольори весело з багатьма кольоровими серденьками!"),
                    Triple("Іграшки 🧸 🎈 ⚽", "Пограємо з іграшками!", "Давай вчити назви іграшок англійською! Назви іграшки, які полюбляють діти, та покажи їх емодзі!"),
                    Triple("Пісенька 🎵 🎶", "Давай послухаємо веселу пісеньку або віршик!", "Заспівай мені веселу дитячу пісеньку або розкажи веселий коротенький віршик англійською мовою! 🎶🧸")
                )

                toddlerChoices.chunked(2).forEach { rowChoices ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowChoices.forEach { (label, speakText, chatPrompt) ->
                            Button(
                                onClick = {
                                    if (!isAiTyping) {
                                        scope.launch {
                                            // Immediately speak user intent
                                            SpeechManager.getInstance(context).speak(speakText, isEnglish = false)
                                            repository.addChatMessage("user", "Граємо у: $label! 🎮")
                                            isAiTyping = true
                                            
                                            val response = tutorManager.getAiResponse(chatPrompt)
                                            isAiTyping = false
                                            
                                            repository.addChatMessage("ai", response)
                                            triggerTelegramAlert(response)
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF0F172A),
                                    disabledContainerColor = Color(0xFF0F172A).copy(alpha = 0.5f)
                                ),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(60.dp)
                                    .border(2.dp, Color(0xFF3B82F6), RoundedCornerShape(16.dp)),
                                enabled = !isAiTyping
                            ) {
                                Text(
                                    text = label,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // Standard Input Bar (or Toddler Parent Keyboard override)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF1E293B))
            ) {
                if (userConfig?.ageGroup == "Toddlers") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showKeyboardForParents = false }) {
                            Text("🧸 Показати Чарівні Кнопки", color = Color(0xFF10B981), fontSize = 12.sp)
                        }
                    }
                }
                
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = textInput,
                        onValueChange = { textInput = it },
                        placeholder = { Text("Напишіть репетитору...", color = Color(0xFF94A3B8), fontSize = 14.sp) },
                        singleLine = false,
                        maxLines = 4,
                        keyboardOptions = KeyboardOptions(
                            imeAction = ImeAction.Default
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color(0xFF3B82F6),
                            unfocusedBorderColor = Color(0xFF475569)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    )

                    FloatingActionButton(
                        onClick = {
                            val messageToSend = textInput.trim()
                            if (messageToSend.isEmpty() || isAiTyping) return@FloatingActionButton

                            scope.launch {
                                textInput = ""
                                focusManager.clearFocus()
                                
                                // Add User message
                                repository.addChatMessage("user", messageToSend)

                                isAiTyping = true
                                
                                // Get AI Response from Gemini
                                val response = tutorManager.getAiResponse(messageToSend)
                                
                                isAiTyping = false
                                
                                // Add AI message to Room
                                repository.addChatMessage("ai", response)
                                
                                // Simulate a Telegram notification alert
                                triggerTelegramAlert(response)
                            }
                        },
                        containerColor = Color(0xFF3B82F6),
                        contentColor = Color.White,
                        shape = CircleShape,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.Send, contentDescription = "Send Message")
                    }
                }
            }
        }
    }
}
