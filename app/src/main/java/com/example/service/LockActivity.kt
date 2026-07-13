package com.example.service

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VolumeUp
import com.example.util.SpeechManager
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.example.api.GeminiTutorManager
import com.example.api.LockQuestion
import com.example.data.AppRepository
import com.example.data.LessonHistory
import com.example.data.UserConfig
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class LockActivity : ComponentActivity() {

    private lateinit var repository: AppRepository
    private lateinit var tutorManager: GeminiTutorManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        repository = AppRepository.getInstance(this)
        tutorManager = GeminiTutorManager(this)

        // Window configuration to lock screen
        configureLockScreenFlags()

        setContent {
            LockScreenContent(
                repository = repository,
                tutorManager = tutorManager,
                onUnlocked = {
                    finish()
                }
            )
        }
    }

    private fun configureLockScreenFlags() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                android.view.WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                android.view.WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD or
                android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }

        // Dismiss secure keyguard if user enters our passcode or solves test
        val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            km?.requestDismissKeyguard(this, null)
        }
    }

    override fun onBackPressed() {
        // Absolutely disable default back press to prevent bypass on lock screen overlay!
        Toast.makeText(this, "Дайте відповідь для розблокування!", Toast.LENGTH_SHORT).show()
    }

    override fun onUserLeaveHint() {
        // Relaunch immediately if they press Home button on Hard/Absolute Mode
        super.onUserLeaveHint()
        
        lifecycleScope.launch {
            val config = repository.getUserConfig()
            if (config.isCurrentlyLocked && config.lockMode >= 2) {
                delay(100)
                val intent = Intent(this@LockActivity, LockActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                }
                startActivity(intent)
            }
        }
    }
}

fun splitOptionEmoji(option: String): Pair<String, String> {
    val emojiBuilder = StringBuilder()
    val textBuilder = StringBuilder()
    var i = 0
    while (i < option.length) {
        val codePoint = option.codePointAt(i)
        val charCount = Character.charCount(codePoint)
        val chars = option.substring(i, i + charCount)
        
        // Emojis are non-alphanumeric, non-whitespace, non-punctuation symbols above ASCII range
        val isEmoji = !Character.isLetterOrDigit(codePoint) && 
                      !Character.isWhitespace(codePoint) && 
                      codePoint > 127 &&
                      Character.getType(codePoint) != Character.START_PUNCTUATION.toInt() &&
                      Character.getType(codePoint) != Character.END_PUNCTUATION.toInt()
                      
        if (isEmoji) {
            emojiBuilder.append(chars)
        } else {
            textBuilder.append(chars)
        }
        i += charCount
    }
    val rawText = textBuilder.toString().trim()
    val emoji = emojiBuilder.toString().trim()
    
    // Filter out common punctuation from rawText
    val text = rawText.replace(Regex("^[^a-zA-Z0-9]+|[^a-zA-Z0-9]+$"), "").trim()
    val finalEmoji = if (emoji.isEmpty()) "🌟" else emoji
    return Pair(text, finalEmoji)
}

@Composable
fun LockScreenContent(
    repository: AppRepository,
    tutorManager: GeminiTutorManager,
    onUnlocked: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var userConfig by remember { mutableStateOf<UserConfig?>(null) }
    var currentQuestion by remember { mutableStateOf<LockQuestion?>(null) }
    var isLoadingQuestion by remember { mutableStateOf(true) }

    var selectedAnswer by remember { mutableStateOf<String?>(null) }
    var isAnswered by remember { mutableStateOf(false) }
    var isCorrectAnswer by remember { mutableStateOf(false) }
    
    // Tracks if this is a retry attempt (to count "correct after explanation" stat)
    var isRetrySession by remember { mutableStateOf(false) }

    // Dual Emergency Bypass Passcode State
    var showBypassDialog by remember { mutableStateOf(false) }
    var bypassPasswordInput by remember { mutableStateOf("") }
    var bypassError by remember { mutableStateOf("") }

    // Hard/Medium modes countdown timers
    var timeLeftSeconds by remember { mutableIntStateOf(180) } // 3 minutes timeout for Mode 2
    var isTimeExpired by remember { mutableStateOf(false) }

    // Dark visual theme gradient
    val darkOverlayBrush = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF0F172A), // Deep Slate
            Color(0xFF020617)  // Near Black
        )
    )

    // Load setup configurations & fetch question from Gemini / Fallback Pool
    LaunchedEffect(Unit) {
        // Run daily report / reset check first
        repository.checkAndProcessDailyReset()
        
        val config = repository.getUserConfig()
        userConfig = config

        // Fetch AI Lesson question based on level AND age group
        try {
            currentQuestion = tutorManager.generateLockQuestion(config.learningLevel, config.ageGroup)
        } catch (e: Exception) {
            Log.e("LockActivity", "Failed generating AI question, applying safety fallback", e)
        } finally {
            isLoadingQuestion = false
        }

        // Active 3 minutes timer for Mode 2 (Hard)
        if (config.lockMode == 2) {
            while (timeLeftSeconds > 0 && !isAnswered) {
                delay(1000)
                timeLeftSeconds--
            }
            if (timeLeftSeconds == 0 && !isAnswered) {
                isTimeExpired = true
                delay(2000)
                // Mark unlocked in db
                val updated = config.copy(isCurrentlyLocked = false)
                repository.saveUserConfig(updated)
                onUnlocked()
            }
        }
    }

    // Clean up text-to-speech when leaving the lock screen
    DisposableEffect(Unit) {
        onDispose {
            SpeechManager.getInstance(context).stop()
        }
    }

    // Automatically speak the question aloud when it loads for Toddlers program
    LaunchedEffect(currentQuestion) {
        val questionText = currentQuestion?.question
        if (questionText != null && userConfig?.ageGroup == "Toddlers") {
            SpeechManager.getInstance(context).speak(questionText)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(darkOverlayBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Header: Lock status and Mode indicator
            Row(
                modifier = Modifier.padding(bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Lock Icon",
                    tint = Color(0xFFEF4444), // Red 500
                    modifier = Modifier.size(32.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "ЕКРАН БЛОКУВАННЯ",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    letterSpacing = 2.sp
                )
            }

            // Lock mode description card
            userConfig?.let { config ->
                val modeTitle = when (config.lockMode) {
                    2 -> "РЕЖИМ: ЖОРСТКИЙ (3 ХВ)"
                    3 -> "РЕЖИМ: АБСОЛЮТНЕ БЛОКУВАННЯ"
                    else -> "М'ЯКИЙ РЕЖИМ"
                }
                val modeDesc = when (config.lockMode) {
                    2 -> "Для розблокування дайте правильну відповідь або зачекайте завершення таймера (3 хв)."
                    3 -> "Вихід заблоковано! Дайте відповідь на запитання для продовження користування."
                    else -> "Дайте відповідь для розблокування пристрою."
                }
                
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)), // Slate 800
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 24.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = modeTitle,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFBBF24), // Amber 400
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = modeDesc,
                            color = Color(0xFF94A3B8), // Slate 400
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )
                        
                        // Timer countdown if Mode 2
                        if (config.lockMode == 2) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Timer,
                                    contentDescription = "Timer",
                                    tint = Color(0xFF60A5FA),
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                val minutes = timeLeftSeconds / 60
                                val seconds = timeLeftSeconds % 60
                                Text(
                                    text = String.format("%02d:%02d", minutes, seconds),
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF60A5FA)
                                )
                            }
                        }
                    }
                }
            }

            if (isLoadingQuestion) {
                CircularProgressIndicator(
                    color = Color(0xFF3B82F6),
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "AI генерує унікальне завдання...",
                    color = Color(0xFF94A3B8),
                    fontSize = 14.sp
                )
            } else if (isTimeExpired) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = "Unlocked",
                    tint = Color(0xFF10B981),
                    modifier = Modifier.size(64.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Час вийшов! Пристрій розблоковано.",
                    color = Color(0xFF10B981),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            } else {
                currentQuestion?.let { question ->
                    // Question box
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(8.dp, RoundedCornerShape(16.dp))
                            .border(1.dp, Color(0xFF334155), RoundedCornerShape(16.dp))
                            .padding(bottom = 16.dp)
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.School,
                                    contentDescription = "Tutor Icon",
                                    tint = Color(0xFF60A5FA),
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Завдання з Англійської (${userConfig?.ageGroup})",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = Color(0xFF94A3B8)
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = question.question,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    lineHeight = 24.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                IconButton(
                                    onClick = {
                                        SpeechManager.getInstance(context).speak(question.question)
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.VolumeUp,
                                        contentDescription = "Pronounce question",
                                        tint = Color(0xFF60A5FA),
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Answer Options selection block
                    if (userConfig?.ageGroup == "Toddlers") {
                        // Playful, illustrated, intuitive 2x2 grid for non-literate Toddlers
                        val chunkedOptions = question.options.chunked(2)
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            chunkedOptions.forEach { rowOptions ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    rowOptions.forEach { option ->
                                        val (wordText, emojiIllustration) = splitOptionEmoji(option)
                                        val isSelected = selectedAnswer == option
                                        
                                        val cardBgColor = when {
                                            isAnswered && option == question.correctAnswer -> Color(0xFF065F46) // Green 800
                                            isAnswered && isSelected && option != question.correctAnswer -> Color(0xFF991B1B) // Red 800
                                            isSelected -> Color(0xFF1E3A8A) // Selected Blue 900
                                            else -> Color(0xFF1E293B) // Unselected Slate 800
                                        }

                                        val cardBorderColor = when {
                                            isAnswered && option == question.correctAnswer -> Color(0xFF10B981) // Green 500
                                            isAnswered && isSelected && option != question.correctAnswer -> Color(0xFFEF4444) // Red 500
                                            isSelected -> Color(0xFF60A5FA) // Blue 400
                                            else -> Color(0xFF334155) // Slate 700
                                        }

                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = cardBgColor),
                                            shape = RoundedCornerShape(20.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1.1f) // Nice slightly wide card
                                                .border(
                                                    if (isSelected || isAnswered) 3.dp else 1.dp,
                                                    cardBorderColor,
                                                    RoundedCornerShape(20.dp)
                                                )
                                                .clickable(enabled = !isAnswered) {
                                                    selectedAnswer = option
                                                    // FORCED PRONUNCIATION: speak the English word immediately
                                                    SpeechManager.getInstance(context).speak(wordText, isEnglish = true)
                                                }
                                        ) {
                                            Box(
                                                modifier = Modifier.fillMaxSize()
                                            ) {
                                                // Speaker overlay icon in top-right
                                                IconButton(
                                                    onClick = {
                                                        SpeechManager.getInstance(context).speak(wordText, isEnglish = true)
                                                    },
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(4.dp)
                                                        .size(36.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.VolumeUp,
                                                        contentDescription = "Listen to pronunciation",
                                                        tint = Color(0xFF60A5FA),
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }

                                                // Giant visual emoji and simple word
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .padding(8.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.Center
                                                ) {
                                                    Text(
                                                        text = emojiIllustration,
                                                        fontSize = 48.sp,
                                                        modifier = Modifier.padding(bottom = 4.dp)
                                                    )
                                                    Text(
                                                        text = wordText,
                                                        color = Color.White,
                                                        fontSize = 16.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        textAlign = TextAlign.Center,
                                                        lineHeight = 20.sp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (rowOptions.size < 2) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    } else {
                        // Standard sleek list for Kids, Teens, and Adults
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            question.options.forEach { option ->
                                val isSelected = selectedAnswer == option
                                val optionBgColor = when {
                                    isAnswered && option == question.correctAnswer -> Color(0xFF065F46) // Green 800
                                    isAnswered && isSelected && option != question.correctAnswer -> Color(0xFF991B1B) // Red 800
                                    isSelected -> Color(0xFF1E3A8A) // Blue 900
                                    else -> Color(0xFF1E293B) // Slate 800
                                }

                                val optionBorderColor = when {
                                    isAnswered && option == question.correctAnswer -> Color(0xFF10B981)
                                    isAnswered && isSelected && option != question.correctAnswer -> Color(0xFFEF4444)
                                    isSelected -> Color(0xFF3B82F6)
                                    else -> Color(0xFF334155)
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(optionBgColor)
                                        .border(1.dp, optionBorderColor, RoundedCornerShape(12.dp))
                                        .clickable(enabled = !isAnswered) {
                                            selectedAnswer = option
                                        }
                                        .padding(16.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(CircleShape)
                                                .background(if (isSelected) Color(0xFF3B82F6) else Color(0xFF475569))
                                                .border(1.dp, Color.White.copy(alpha = 0.3f), CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isSelected) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(10.dp)
                                                        .clip(CircleShape)
                                                        .background(Color.White)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = option,
                                            color = Color(0xFFF1F5F9),
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // Action buttons
                    if (!isAnswered) {
                        val checkButtonColor = if (userConfig?.ageGroup == "Toddlers") Color(0xFF10B981) else Color(0xFF3B82F6)
                        val checkButtonText = if (userConfig?.ageGroup == "Toddlers") "ПЕРЕВІРИТИ 🌟" else "ПЕРЕВІРИТИ ВІДПОВІДЬ"
                        
                        Button(
                            onClick = {
                                val answer = selectedAnswer
                                if (answer == null) {
                                    Toast.makeText(context, "Оберіть варіант відповіді спочатку!", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }

                                scope.launch {
                                    isAnswered = true
                                    val correct = answer == question.correctAnswer
                                    isCorrectAnswer = correct

                                    // Save history, passing if it is correct after explanation retry
                                    val history = LessonHistory(
                                        question = question.question,
                                        optionsJson = question.options.joinToString(","),
                                        correctAnswer = question.correctAnswer,
                                        userAnswer = answer,
                                        isCorrect = correct
                                    )
                                    repository.saveLessonHistory(history, isCorrectAfterExplanation = (correct && isRetrySession))

                                    // Play sound/congratulations feedback for non-literate Toddlers
                                    if (userConfig?.ageGroup == "Toddlers") {
                                        if (correct) {
                                            SpeechManager.getInstance(context).speak("Чудово! Правильно! Ти великий молодець! 🌟")
                                        } else {
                                            SpeechManager.getInstance(context).speak("Ой, спробуй ще раз! У тебе обов'язково вийде! 🧸")
                                        }
                                    }

                                    if (correct) {
                                        // Update state to false and unlock
                                        val updated = repository.getUserConfig().copy(isCurrentlyLocked = false)
                                        repository.saveUserConfig(updated)
                                        delay(1500)
                                        onUnlocked()
                                    } else {
                                        // User answered incorrectly, flag retry session so their next successful try counts
                                        isRetrySession = true
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = checkButtonColor),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp),
                            enabled = selectedAnswer != null
                        ) {
                            Text(
                                text = checkButtonText,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    } else {
                        // Feedback block
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (isCorrectAnswer) Color(0xFF065F46).copy(alpha = 0.3f) else Color(0xFF7F1D1D).copy(alpha = 0.3f)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    if (isCorrectAnswer) Color(0xFF10B981) else Color(0xFFEF4444),
                                    RoundedCornerShape(12.dp)
                                )
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = if (isCorrectAnswer) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                                        contentDescription = "Feedback Status",
                                        tint = if (isCorrectAnswer) Color(0xFF10B981) else Color(0xFFEF4444),
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (isCorrectAnswer) "ПРАВИЛЬНО! 🎉" else "НЕПРАВИЛЬНО ❌",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = if (isCorrectAnswer) Color(0xFF10B981) else Color(0xFFEF4444)
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = question.explanation,
                                    color = Color(0xFFE2E8F0),
                                    fontSize = 14.sp,
                                    lineHeight = 20.sp
                                )
                                
                                if (!isCorrectAnswer) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Button(
                                        onClick = {
                                            // Reset question and retry
                                            scope.launch {
                                                isLoadingQuestion = true
                                                isAnswered = false
                                                selectedAnswer = null
                                                try {
                                                    val level = userConfig?.learningLevel ?: "Beginner"
                                                    val ageGroup = userConfig?.ageGroup ?: "Adults"
                                                    currentQuestion = tutorManager.generateLockQuestion(level, ageGroup)
                                                } catch (e: Exception) {
                                                    Log.e("LockActivity", "Error loading retry question", e)
                                                } finally {
                                                    isLoadingQuestion = false
                                                }
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF475569)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("СПРОБУВАТИ ІНШЕ ЗАВДАННЯ")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Emergency Password bypass trigger
            TextButton(
                onClick = { showBypassDialog = true }
            ) {
                Icon(
                    imageVector = Icons.Default.Password,
                    contentDescription = "Password Icon",
                    modifier = Modifier.size(16.dp),
                    tint = Color(0xFF94A3B8)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Екстрене розблокування паролем",
                    color = Color(0xFF94A3B8),
                    fontSize = 14.sp
                )
            }
        }
    }

    // Emergency Dual Bypass Dialog
    if (showBypassDialog) {
        AlertDialog(
            onDismissRequest = {
                showBypassDialog = false
                bypassPasswordInput = ""
                bypassError = ""
            },
            title = {
                Text(
                    text = "🔑 Екстрений Обхід",
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            },
            text = {
                Column {
                    Text(
                        text = "Введіть Майстер-пароль (адміна) або SOS-пароль (для учня):",
                        fontSize = 13.sp,
                        color = Color(0xFF94A3B8),
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                    OutlinedTextField(
                        value = bypassPasswordInput,
                        onValueChange = { bypassPasswordInput = it },
                        label = { Text("Пароль (Master / SOS)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color(0xFF3B82F6),
                            unfocusedBorderColor = Color(0xFF475569)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    
                    userConfig?.let { config ->
                        val remainingResets = maxOf(0, config.sosLimit - config.sosUsedToday)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Доступно SOS-скидань сьогодні: $remainingResets з ${config.sosLimit}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (remainingResets > 0) Color(0xFF10B981) else Color(0xFFEF4444)
                        )
                    }
                    
                    if (bypassError.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = bypassError,
                            color = Color(0xFFEF4444),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            val config = repository.getUserConfig()
                            when {
                                bypassPasswordInput == config.passwordHash -> {
                                    // 1. Master password match
                                    val updated = config.copy(isCurrentlyLocked = false)
                                    repository.saveUserConfig(updated)
                                    showBypassDialog = false
                                    bypassPasswordInput = ""
                                    bypassError = ""
                                    Toast.makeText(context, "Майстер-пароль прийнято! Пристрій розблоковано.", Toast.LENGTH_SHORT).show()
                                    onUnlocked()
                                }
                                bypassPasswordInput == config.sosPassword -> {
                                    // 2. SOS password match
                                    val remainingResets = config.sosLimit - config.sosUsedToday
                                    if (remainingResets > 0) {
                                        val updated = config.copy(
                                            isCurrentlyLocked = false,
                                            sosUsedToday = config.sosUsedToday + 1
                                        )
                                        repository.saveUserConfig(updated)
                                        showBypassDialog = false
                                        bypassPasswordInput = ""
                                        bypassError = ""
                                        Toast.makeText(
                                            context, 
                                            "SOS-пароль прийнято! Залишилося SOS-скидань сьогодні: ${remainingResets - 1}", 
                                            Toast.LENGTH_LONG
                                        ).show()
                                        onUnlocked()
                                    } else {
                                        bypassError = "Ліміт використання SOS-пароля на сьогодні вичерпано (${config.sosLimit} з ${config.sosLimit})!"
                                    }
                                }
                                else -> {
                                    bypassError = "Введено невірний пароль!"
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444))
                ) {
                    Text("РОЗБЛОКУВАТИ")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showBypassDialog = false
                        bypassPasswordInput = ""
                        bypassError = ""
                    }
                ) {
                    Text("СКАСУВАТИ", color = Color(0xFF94A3B8))
                }
            },
            containerColor = Color(0xFF1E293B)
        )
    }
}
