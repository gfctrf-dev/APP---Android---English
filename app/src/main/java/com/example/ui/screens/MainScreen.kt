package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppRepository
import com.example.data.UserConfig
import com.example.service.LockActivity
import com.example.service.LockService
import kotlinx.coroutines.launch

@Composable
fun MainScreen(
    repository: AppRepository,
    onNavigateToChat: () -> Unit,
    onNavigateToUninstall: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    // Observe data from repository
    val userConfigState by repository.userConfigFlow.collectAsStateWithLifecycle(initialValue = null)
    val userFacts by repository.allFactsFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    // Password verification dialog for changing modes
    var showPasswordDialogForMode by remember { mutableStateOf<Int?>(null) }
    var passwordInput by remember { mutableStateOf("") }
    var passwordError by remember { mutableStateOf("") }

    // Admin Settings Editing Dialog State
    var showAdminAuthDialog by remember { mutableStateOf(false) }
    var showAdminSettingsDialog by remember { mutableStateOf(false) }
    var adminPasswordInput by remember { mutableStateOf("") }
    var adminAuthError by remember { mutableStateOf("") }

    // Admin Edit Fields State (loaded from config)
    var editAgeGroup by remember { mutableStateOf("Adults") }
    var editLevel by remember { mutableStateOf("Beginner") }
    var editSosPassword by remember { mutableStateOf("") }
    var editSosLimitText by remember { mutableStateOf("3") }
    var editAdminPhone by remember { mutableStateOf("") }

    // System Alert Window overlay permission request dialog
    var showPermissionExplanation by remember { mutableStateOf(false) }

    val gradientBg = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF0F172A), // Slate 900
            Color(0xFF020617)  // Slate 950
        )
    )

    // Trigger daily boundaries check when entering the main dashboard
    LaunchedEffect(Unit) {
        repository.checkAndProcessDailyReset()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(gradientBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp)
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // App Header
        userConfigState?.let { config ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Привіт, ${config.userName}! 👋",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    Text(
                        text = "Програма: ${when(config.ageGroup) {
                            "Toddlers" -> "Малюки (3-6 років) 🧸"
                            "Kids" -> "Дитяча (6-10 років) 👶"
                            "Teens" -> "Підліткова (11-16 років) 👦"
                            else -> "Доросла (17+ років) 🎓"
                        }} • Рівень: ${when(config.learningLevel) {
                            "Beginner" -> "Початківець"
                            "Intermediate" -> "Середній"
                            else -> "Просунутий"
                        }}",
                        fontSize = 12.sp,
                        color = Color(0xFF94A3B8)
                    )
                }

                // Sentry Security Shield status
                val isGuardActive = config.lockMode >= 2
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isGuardActive) Color(0xFF065F46).copy(alpha = 0.3f) else Color(0xFF7F1D1D).copy(alpha = 0.3f))
                        .border(1.dp, if (isGuardActive) Color(0xFF10B981) else Color(0xFFEF4444), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (isGuardActive) Icons.Filled.Shield else Icons.Filled.Lock,
                            contentDescription = "Shield Status",
                            tint = if (isGuardActive) Color(0xFF10B981) else Color(0xFFEF4444),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isGuardActive) "ОХОРОНА" else "БЕЗПЕЧНО",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isGuardActive) Color(0xFF10B981) else Color(0xFFEF4444)
                        )
                    }
                }
            }
        }

        // Stats Dashboard Card
        userConfigState?.let { config ->
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "ЗАГАЛЬНИЙ ПРОГРЕС НАВЧАННЯ",
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = Color(0xFF60A5FA),
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "${config.lessonsCompleted}",
                                fontSize = 32.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White
                              )
                            Text(
                                text = "Вирішено завдань",
                                fontSize = 12.sp,
                                color = Color(0xFF94A3B8)
                            )
                        }

                        // Success Rate Circle
                        val rate = if (config.totalAnswersCount > 0) {
                            (config.correctAnswersCount.toFloat() / config.totalAnswersCount * 100).toInt()
                        } else 0
                        
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(64.dp)
                            ) {
                                CircularProgressIndicator(
                                    progress = { rate / 100f },
                                    color = Color(0xFF10B981),
                                    trackColor = Color(0xFF334155),
                                    strokeWidth = 6.dp,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Text(
                                    text = "$rate%",
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    fontSize = 14.sp
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Успішність",
                                fontSize = 11.sp,
                                color = Color(0xFF94A3B8)
                            )
                        }
                    }
                }
            }
        }

        // Parental Control Dashboard: Daily statistics tracking
        userConfigState?.let { config ->
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A).copy(alpha = 0.5f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color(0xFF334155), RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "📊 ДОБОВА СТАТИСТИКА (ДЛЯ БАТЬКІВ)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = Color(0xFF34D399),
                            letterSpacing = 1.sp
                        )
                        
                        // Edit settings icon (protected by master password)
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Edit admin options",
                            tint = Color(0xFF34D399),
                            modifier = Modifier
                                .size(20.dp)
                                .clickable {
                                    adminPasswordInput = ""
                                    adminAuthError = ""
                                    // Prepopulate edit states
                                    editAgeGroup = config.ageGroup
                                    editLevel = config.learningLevel
                                    editSosPassword = config.sosPassword
                                    editSosLimitText = config.sosLimit.toString()
                                    editAdminPhone = config.adminPhone
                                    
                                    showAdminAuthDialog = true
                                }
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(12.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("📞 Телефон адміна для звітів:", color = Color(0xFF94A3B8), fontSize = 12.sp)
                            Text(config.adminPhone.ifEmpty { "Не вказано" }, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("⏳ SOS-скидань використано сьогодні:", color = Color(0xFF94A3B8), fontSize = 12.sp)
                            Text("${config.sosUsedToday} з ${config.sosLimit}", color = if (config.sosUsedToday >= config.sosLimit) Color(0xFFEF4444) else Color(0xFFFBBF24), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }

                        Divider(color = Color(0xFF334155), modifier = Modifier.padding(vertical = 4.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("🔄 Кількість взаємодій (спроб відповідей):", color = Color(0xFFE2E8F0), fontSize = 13.sp)
                            Text("${config.interactionsToday}", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("✅ Кількість правильних відповідей (з першої спроби):", color = Color(0xFF10B981), fontSize = 13.sp)
                            Text("${config.correctToday}", color = Color(0xFF10B981), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("❌ Кількість неправильних відповідей:", color = Color(0xFFEF4444), fontSize = 13.sp)
                            Text("${config.incorrectToday}", color = Color(0xFFEF4444), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("💡 Правильних відповідей після пояснень:", color = Color(0xFF60A5FA), fontSize = 13.sp)
                            Text("${config.correctAfterExplanationToday}", color = Color(0xFF60A5FA), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "📅 Щоденний звіт за цими показниками надсилається автоматично адміністратору. Поточна дата звіту: ${config.lastReportDate.ifEmpty { "Сьогодні" }}",
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        color = Color(0xFF94A3B8),
                        fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                    )
                }
            }
        }

        // Lock Strictness Configurator (Modes of Strictness)
        Text(
            text = "РЕЖИМИ ЖОРСТКОСТІ ТА ДИСЦИПЛІНИ",
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = Color.White,
            letterSpacing = 1.sp
        )

        userConfigState?.let { config ->
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                listOf(
                    Triple(1, "М'який режим 💬", "Ненав'язливі діалоги з AI-репетитором, регулярні чати, без блокування пристрою."),
                    Triple(2, "Жорсткий режим (3 хв) ⏳", "Блокує екран при розблокуванні телефону. Зніметься після правильної відповіді або автоматично за 3 хв."),
                    Triple(3, "Абсолютне блокування 🔒", "Блокує екран при розблокуванні. Користування пристроєм неможливе, поки не відповісте правильно!")
                ).forEach { (mode, title, desc) ->
                    val isSelected = config.lockMode == mode
                    val modeColor = when(mode) {
                        1 -> Color(0xFF10B981) // Green
                        2 -> Color(0xFFFBBF24) // Amber
                        else -> Color(0xFFEF4444) // Red
                    }

                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) modeColor.copy(alpha = 0.15f) else Color(0xFF1E293B)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) modeColor else Color(0xFF334155),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable {
                                if (isSelected) return@clickable
                                
                                // Checking SYSTEM_ALERT_WINDOW permission for Mode 2 & 3
                                if (mode >= 2 && !checkOverlayPermission(context)) {
                                    showPermissionExplanation = true
                                    return@clickable
                                }

                                if (config.lockMode >= 2 && mode == 1) {
                                    // Downgrading to Soft mode requires Password confirmation! (Uninstall / Deactivation Protection)
                                    showPasswordDialogForMode = mode
                                } else {
                                    // Upgrading mode or changing between 2/3 does not require password
                                    scope.launch {
                                        val updated = config.copy(lockMode = mode)
                                        repository.saveUserConfig(updated)
                                        
                                        // Handle background service startup/stop
                                        if (mode >= 2) {
                                            LockService.startService(context)
                                        } else {
                                            LockService.stopService(context)
                                        }
                                        
                                        Toast.makeText(context, "Режим успішно змінено на: $title", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = null, // Handled by Card click
                                colors = RadioButtonDefaults.colors(selectedColor = modeColor)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    fontSize = 15.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = desc,
                                    color = Color(0xFF94A3B8),
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // Extracted Facts Board (AI Personalization indicator)
        Text(
            text = "ЩО ШІ ЗНАЄ ПРО ВАС (ДЛЯ ПЕРСОНАЛІЗАЦІЇ)",
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = Color.White,
            letterSpacing = 1.sp
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                if (userFacts.isEmpty()) {
                    Text(
                        text = "Поки що фактів не виявлено. 💬 AI-репетитор вивчає ваші зацікавленості під час дружньої бесіди в чаті.\n\nСпробуйте згадати у переписці своє хобі, улюблену рок-групу або ім'я вашої дівчини (наприклад, Інна), і ШІ миттєво підлаштує завдання під вас!",
                        color = Color(0xFF94A3B8),
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                } else {
                    Text(
                        text = "ШІ автоматично зібрав ваші уподобання з розмови. Наступні завдання будуть підлаштовані під ці теми!",
                        color = Color(0xFFE2E8F0),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                    
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        userFacts.forEach { fact ->
                            val icon = when (fact.factKey.lowercase()) {
                                "girlfriend", "girlfriend_name" -> "❤️"
                                "music", "music_genre" -> "🎸"
                                "hobby", "sport" -> "⚽"
                                else -> "💡"
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF0F172A))
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(icon, fontSize = 18.sp)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = fact.description,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        text = "Збережене значення: ${fact.factValue}",
                                        color = Color(0xFF60A5FA),
                                        fontSize = 11.sp
                                    )
                                }
                                Spacer(modifier = Modifier.weight(1f))
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Delete fact",
                                    tint = Color(0xFFEF4444).copy(alpha = 0.6f),
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clickable {
                                            scope.launch {
                                                repository.deleteFact(fact.factKey)
                                                Toast.makeText(context, "Факт видалено", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Action Buttons Grid
        Text(
            text = "ШВИДКІ ДІЇ",
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = Color.White,
            letterSpacing = 1.sp
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Conversational Tutor Button
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF2563EB)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(96.dp)
                    .clickable { onNavigateToChat() }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.Chat,
                        contentDescription = "Chat",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Чат з Репетитором",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Test Lock Overlay Button
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF4F46E5)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(96.dp)
                    .clickable {
                        scope.launch {
                            // Set locked state in db to true and trigger overlay activity
                            val config = repository.getUserConfig()
                            repository.saveUserConfig(config.copy(isCurrentlyLocked = true))
                            
                            val lockIntent = Intent(context, LockActivity::class.java).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(lockIntent)
                        }
                    }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.ScreenLockPortrait,
                        contentDescription = "Lock",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Тест Блокування",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // Safe Uninstall & Password Deactivation Button
        Button(
            onClick = onNavigateToUninstall,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .border(1.dp, Color(0xFFEF4444).copy(alpha = 0.4f), RoundedCornerShape(12.dp))
        ) {
            Icon(Icons.Default.Security, contentDescription = "Deactivate Protection", tint = Color(0xFFEF4444))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Деактивація охорони та видалення", color = Color(0xFFEF4444), fontWeight = FontWeight.Bold)
        }
    }

    // Dialog 1: Password verification for strictness changes (downgrades)
    if (showPasswordDialogForMode != null) {
        AlertDialog(
            onDismissRequest = {
                showPasswordDialogForMode = null
                passwordInput = ""
                passwordError = ""
            },
            title = {
                Text(
                    text = "🔐 Підтвердження Адміна",
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            },
            text = {
                Column {
                    Text(
                        text = "Зниження рівня жорсткості вимагає введення Майстер-пароля адміна:",
                        fontSize = 14.sp,
                        color = Color(0xFF94A3B8),
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = { passwordInput = it },
                        label = { Text("Майстер-пароль") },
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
                    if (passwordError.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = passwordError,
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
                            if (passwordInput == config.passwordHash) {
                                val targetMode = showPasswordDialogForMode ?: 1
                                val updated = config.copy(lockMode = targetMode)
                                repository.saveUserConfig(updated)
                                LockService.stopService(context)
                                showPasswordDialogForMode = null
                                passwordInput = ""
                                passwordError = ""
                                Toast.makeText(context, "Вимкнено жорсткі блокування!", Toast.LENGTH_SHORT).show()
                            } else {
                                passwordError = "Невірний майстер-пароль!"
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))
                ) {
                    Text("ПІДТВЕРДИТИ")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showPasswordDialogForMode = null
                        passwordInput = ""
                        passwordError = ""
                    }
                ) {
                    Text("СКАСУВАТИ", color = Color(0xFF94A3B8))
                }
            },
            containerColor = Color(0xFF1E293B)
        )
    }

    // Dialog 2: Administrator authentication for editing settings
    if (showAdminAuthDialog) {
        AlertDialog(
            onDismissRequest = {
                showAdminAuthDialog = false
                adminPasswordInput = ""
                adminAuthError = ""
            },
            title = {
                Text(
                    text = "🔐 Доступ до Налаштувань",
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            },
            text = {
                Column {
                    Text(
                        text = "Введіть Майстер-пароль для редагування параметрів батьківського контролю та лімітів:",
                        fontSize = 14.sp,
                        color = Color(0xFF94A3B8),
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                    OutlinedTextField(
                        value = adminPasswordInput,
                        onValueChange = { adminPasswordInput = it },
                        label = { Text("Майстер-пароль адміна") },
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
                    if (adminAuthError.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = adminAuthError,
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
                            if (adminPasswordInput == config.passwordHash) {
                                showAdminAuthDialog = false
                                adminPasswordInput = ""
                                adminAuthError = ""
                                showAdminSettingsDialog = true
                            } else {
                                adminAuthError = "Невірний майстер-пароль!"
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3B82F6))
                ) {
                    Text("УВІЙТИ")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showAdminAuthDialog = false
                        adminPasswordInput = ""
                        adminAuthError = ""
                    }
                ) {
                    Text("СКАСУВАТИ", color = Color(0xFF94A3B8))
                }
            },
            containerColor = Color(0xFF1E293B)
        )
    }

    // Dialog 3: Edit Administrator / Parental Settings
    if (showAdminSettingsDialog) {
        AlertDialog(
            onDismissRequest = { showAdminSettingsDialog = false },
            title = {
                Text(
                    text = "⚙️ Налаштування Батьківського Контролю",
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    // Age Group Select
                    Text("👶 Вікова Програма Навчання:", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf("Toddlers", "Kids", "Teens", "Adults").forEach { group ->
                            val isSelected = editAgeGroup == group
                            val label = when (group) {
                                "Toddlers" -> "Малюки"
                                "Kids" -> "Діти"
                                "Teens" -> "Підлітки"
                                else -> "Дорослі"
                            }
                            Button(
                                onClick = { editAgeGroup = group },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isSelected) Color(0xFF3B82F6) else Color(0xFF1E293B)
                                ),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 2.dp, vertical = 6.dp)
                            ) {
                                Text(label, fontSize = 11.sp, color = if (isSelected) Color.White else Color(0xFF94A3B8))
                            }
                        }
                    }

                    // Level Select
                    Text("📈 Рівень Англійської:", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf("Beginner", "Intermediate", "Advanced").forEach { level ->
                            val isSelected = editLevel == level
                            val label = when (level) {
                                "Beginner" -> "Початковий"
                                "Intermediate" -> "Середній"
                                else -> "Просунутий"
                            }
                            Button(
                                onClick = { editLevel = level },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isSelected) Color(0xFF10B981) else Color(0xFF1E293B)
                                ),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 2.dp, vertical = 6.dp)
                            ) {
                                Text(label, fontSize = 11.sp, color = if (isSelected) Color.White else Color(0xFF94A3B8))
                            }
                        }
                    }

                    // SOS Password field
                    OutlinedTextField(
                        value = editSosPassword,
                        onValueChange = { editSosPassword = it },
                        label = { Text("SOS-Пароль для користувача") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color(0xFFF87171),
                            unfocusedBorderColor = Color(0xFF475569)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    // SOS Reset Daily Limit
                    OutlinedTextField(
                        value = editSosLimitText,
                        onValueChange = { editSosLimitText = it.filter { char -> char.isDigit() } },
                        label = { Text("Ліміт SOS-скидань на добу") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color(0xFFFBBF24),
                            unfocusedBorderColor = Color(0xFF475569)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Admin Phone Number
                    OutlinedTextField(
                        value = editAdminPhone,
                        onValueChange = { editAdminPhone = it },
                        label = { Text("Номер тел. адміна (для звітів)") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color(0xFF34D399),
                            unfocusedBorderColor = Color(0xFF475569)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (editSosPassword.isEmpty()) {
                            Toast.makeText(context, "Введіть SOS-пароль!", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        if (editAdminPhone.isEmpty()) {
                            Toast.makeText(context, "Введіть номер телефону!", Toast.LENGTH_SHORT).show()
                            return@Button
                        }

                        scope.launch {
                            val config = repository.getUserConfig()
                            val limit = editSosLimitText.toIntOrNull() ?: 3
                            val updated = config.copy(
                                ageGroup = editAgeGroup,
                                learningLevel = editLevel,
                                sosPassword = editSosPassword.trim(),
                                sosLimit = limit,
                                adminPhone = editAdminPhone.trim()
                            )
                            repository.saveUserConfig(updated)
                            showAdminSettingsDialog = false
                            Toast.makeText(context, "Налаштування адміна успішно збережено!", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))
                ) {
                    Text("ЗБЕРЕГТИ")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAdminSettingsDialog = false }) {
                    Text("СКАСУВАТИ", color = Color(0xFF94A3B8))
                }
            },
            containerColor = Color(0xFF1E293B)
        )
    }

    // Explanation dialog for draw over other apps permission
    if (showPermissionExplanation) {
        AlertDialog(
            onDismissRequest = { showPermissionExplanation = false },
            title = {
                Text(
                    text = "Дозвіл на Накладання",
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            },
            text = {
                Text(
                    text = "Для роботи Жорсткого та Абсолютного режимів блокування застосунку потрібен дозвіл 'Накладання поверх інших вікон'.\n\n" +
                            "Це дозволить репетитору відображати завдання одразу при увімкненні екрану та блокувати доступ до інших програм.",
                    fontSize = 14.sp,
                    color = Color(0xFFE2E8F0)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPermissionExplanation = false
                        requestOverlayPermission(context)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3B82F6))
                ) {
                    Text("НАДАТИ ДОЗВІЛ")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPermissionExplanation = false }) {
                    Text("СКАСУВАТИ", color = Color(0xFF94A3B8))
                }
            },
            containerColor = Color(0xFF1E293B)
        )
    }
}

// Permission helpers
private fun checkOverlayPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        Settings.canDrawOverlays(context)
    } else {
        true
    }
}

private fun requestOverlayPermission(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            android.net.Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
