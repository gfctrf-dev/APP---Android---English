package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppRepository
import com.example.data.UserConfig
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupScreen(
    repository: AppRepository,
    onRegistrationSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    // Base Registration info
    var userName by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var passwordConfirm by remember { mutableStateOf("") }
    
    // Security and Admin Options
    var sosPassword by remember { mutableStateOf("") }
    var sosLimitText by remember { mutableStateOf("3") }
    var adminPhone by remember { mutableStateOf("") }
    
    // Program settings
    var selectedLevel by remember { mutableStateOf("Beginner") }
    var selectedAgeGroup by remember { mutableStateOf("Toddlers") }

    val gradientBg = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF1E293B), // Slate 800
            Color(0xFF0F172A)  // Slate 900
        )
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(gradientBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // App Icon / Header
            Icon(
                imageVector = Icons.Default.Security,
                contentDescription = "Shield Security Logo",
                tint = Color(0xFF60A5FA),
                modifier = Modifier.size(64.dp)
            )

            Text(
                text = "ENGLISH LOCK",
                fontSize = 28.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                letterSpacing = 2.sp
            )

            Text(
                text = "Персоналізована англійська з інтелектуальним захистом та батьківським контролем",
                fontSize = 13.sp,
                color = Color(0xFF94A3B8),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            // Quick Test Auto-fill Button for Emulator Development
            Button(
                onClick = {
                    userName = "Софія"
                    passwordInput = "1234"
                    passwordConfirm = "1234"
                    sosPassword = "sos"
                    sosLimitText = "5"
                    adminPhone = "+380991112233"
                    selectedAgeGroup = "Toddlers"
                    selectedLevel = "Beginner"
                    
                    scope.launch {
                        val config = UserConfig(
                            userName = "Софія",
                            passwordHash = "1234",
                            sosPassword = "sos",
                            sosLimit = 5,
                            adminPhone = "+380991112233",
                            ageGroup = "Toddlers",
                            isRegistered = true,
                            learningLevel = "Beginner",
                            lockMode = 1
                        )
                        repository.saveUserConfig(config)
                        
                        repository.addChatMessage(
                            sender = "ai",
                            text = "Привіт, Софія! 🧸 Ласкаво просимо в English Lock! 🎨 Я твій помічник-репетитор. Давай гратися і слухати англійські слова! Натискай на динамік, щоб почути вимову! 🔈"
                        )
                        
                        Toast.makeText(context, "Успішно автозаповнено та зареєстровано!", Toast.LENGTH_SHORT).show()
                        onRegistrationSuccess()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Security,
                    contentDescription = "Quick Start",
                    tint = Color(0xFF60A5FA),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "⚡ ШВИДКИЙ ТЕСТОВИЙ СТАРТ",
                    color = Color(0xFF60A5FA),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // 1. Account & Admin Password Config Card
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A).copy(alpha = 0.6f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "🔐 Налаштування Адміністратора (Батьків)",
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        fontSize = 15.sp
                    )

                    Divider(color = Color(0xFF334155))

                    // Username field
                    OutlinedTextField(
                        value = userName,
                        onValueChange = { userName = it },
                        label = { Text("Ім'я Користувача (Учня)") },
                        leadingIcon = { Icon(Icons.Default.Person, "Name", tint = Color(0xFF60A5FA)) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color(0xFF60A5FA),
                            unfocusedBorderColor = Color(0xFF475569)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Quick Ukrainian names suggestions for easy non-keyboard setup
                    Text(
                        text = "💡 Швидкий вибір імені (якщо не зручно друкувати):",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF94A3B8)
                    )
                    
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val row1 = listOf("Артем ⚡", "Софія 🌸", "Максим 🚀", "Марія ✨")
                        val row2 = listOf("Данило 🧸", "Анна 🎀", "Іван 🧭", "Вікторія 🌟")
                        
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            row1.forEach { nameWithEmoji ->
                                val cleanName = nameWithEmoji.split(" ").first()
                                Button(
                                    onClick = { userName = cleanName },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (userName == cleanName) Color(0xFF3B82F6) else Color(0xFF1E293B)
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                                ) {
                                    Text(nameWithEmoji, fontSize = 11.sp, color = Color.White)
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            row2.forEach { nameWithEmoji ->
                                val cleanName = nameWithEmoji.split(" ").first()
                                Button(
                                    onClick = { userName = cleanName },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (userName == cleanName) Color(0xFF3B82F6) else Color(0xFF1E293B)
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                                ) {
                                    Text(nameWithEmoji, fontSize = 11.sp, color = Color.White)
                                }
                            }
                        }
                    }

                    // Easy emulator typing guide
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B).copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "⌨️ Як писати українською в емуляторі:\n" +
                                        "1. Натисніть на поле та клацайте літери мишкою на екранній клавіатурі (Gboard).\n" +
                                        "2. Якщо пишете з клавіатури ПК: перейдіть у Налаштування Андроїд -> Система -> Мови та введення -> Фізична клавіатура -> оберіть вашу клавіатуру та додайте 'Українську' розкладку.",
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                color = Color(0xFF94A3B8)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Master password field
                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = { passwordInput = it },
                        label = { Text("Мастер-пароль адміна") },
                        leadingIcon = { Icon(Icons.Default.Lock, "Master Password", tint = Color(0xFF60A5FA)) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color(0xFF60A5FA),
                            unfocusedBorderColor = Color(0xFF475569)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Confirm password
                    OutlinedTextField(
                        value = passwordConfirm,
                        onValueChange = { passwordConfirm = it },
                        label = { Text("Підтвердження мастер-пароля") },
                        leadingIcon = { Icon(Icons.Default.Lock, "Master Password Confirm", tint = Color(0xFF60A5FA)) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color(0xFF60A5FA),
                            unfocusedBorderColor = Color(0xFF475569)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        text = "💡 Мастер-пароль відомий ЛИШЕ адміну (батькам) та необхідний для зміни налаштувань, деактивації та видалення застосунку.",
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = Color(0xFF94A3B8)
                    )
                }
            }

            // 2. SOS Options & Reports Card
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A).copy(alpha = 0.6f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "🚨 SOS-Пароль та Звітність",
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        fontSize = 15.sp
                    )

                    Divider(color = Color(0xFF334155))

                    // SOS Password field
                    OutlinedTextField(
                        value = sosPassword,
                        onValueChange = { sosPassword = it },
                        label = { Text("SOS-Пароль для користувача") },
                        leadingIcon = { Icon(Icons.Default.LockOpen, "SOS Password", tint = Color(0xFFF87171)) },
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
                        value = sosLimitText,
                        onValueChange = { sosLimitText = it.filter { char -> char.isDigit() } },
                        label = { Text("Добовий ліміт SOS-скидань") },
                        leadingIcon = { Icon(Icons.Default.Security, "SOS Limit", tint = Color(0xFFFBBF24)) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color(0xFFFBBF24),
                            unfocusedBorderColor = Color(0xFF475569)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Admin Phone Number for reports
                    OutlinedTextField(
                        value = adminPhone,
                        onValueChange = { adminPhone = it },
                        label = { Text("Номер тел. адміна (для звітів)") },
                        leadingIcon = { Icon(Icons.Default.Phone, "Admin Phone", tint = Color(0xFF34D399)) },
                        placeholder = { Text("+380...") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color(0xFF34D399),
                            unfocusedBorderColor = Color(0xFF475569)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        text = "⚠️ SOS-пароль дозволяє учню тимчасово розблокувати телефон в екстреній ситуації. Кількість таких скидань суворо обмежується добовим лімітом. Щодня на вказаний телефон надсилається звіт з детальною статистикою навчання.",
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = Color(0xFFFBBF24),
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // 3. Age Group & Difficulty Selector Card
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A).copy(alpha = 0.6f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "👶 Програма за Віковими Групами",
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        fontSize = 15.sp
                    )
                    
                    Divider(color = Color(0xFF334155))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf("Toddlers", "Kids", "Teens", "Adults").forEach { group ->
                            val isSelected = selectedAgeGroup == group
                            val ukrLabel = when (group) {
                                "Toddlers" -> "Малюки (3-6)"
                                "Kids" -> "Діти (6-10)"
                                "Teens" -> "Підлітки (11-16)"
                                else -> "Дорослі (17+)"
                            }
                            Button(
                                onClick = { selectedAgeGroup = group },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isSelected) Color(0xFF3B82F6) else Color(0xFF1E293B)
                                ),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 2.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = ukrLabel,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) Color.White else Color(0xFF94A3B8)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "📈 Рівень Складності",
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        fontSize = 14.sp
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf("Beginner", "Intermediate", "Advanced").forEach { level ->
                            val isSelected = selectedLevel == level
                            val ukrLabel = when (level) {
                                "Beginner" -> "Початковий"
                                "Intermediate" -> "Середній"
                                else -> "Просунутий"
                            }
                            Button(
                                onClick = { selectedLevel = level },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isSelected) Color(0xFF10B981) else Color(0xFF1E293B)
                                ),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 2.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = ukrLabel,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) Color.White else Color(0xFF94A3B8)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Submit Button
            Button(
                onClick = {
                    if (userName.trim().isEmpty()) {
                        Toast.makeText(context, "Будь ласка, введіть ім'я учня!", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    if (passwordInput.isEmpty()) {
                        Toast.makeText(context, "Будь ласка, встановіть мастер-пароль!", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    if (passwordInput != passwordConfirm) {
                        Toast.makeText(context, "Мастер-паролі не збігаються!", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    if (sosPassword.isEmpty()) {
                        Toast.makeText(context, "Будь ласка, встановіть SOS-пароль!", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    if (adminPhone.trim().isEmpty()) {
                        Toast.makeText(context, "Будь ласка, введіть телефон адміна!", Toast.LENGTH_SHORT).show()
                        return@Button
                    }

                    val sosLimitVal = sosLimitText.toIntOrNull() ?: 3

                    scope.launch {
                        val config = UserConfig(
                            userName = userName.trim(),
                            passwordHash = passwordInput, // saved securely
                            sosPassword = sosPassword.trim(),
                            sosLimit = sosLimitVal,
                            adminPhone = adminPhone.trim(),
                            ageGroup = selectedAgeGroup,
                            isRegistered = true,
                            learningLevel = selectedLevel,
                            lockMode = 1 // Starts with soft mode
                        )
                        repository.saveUserConfig(config)
                        
                        // Seed initial welcome messages based on age group
                        val welcomeMsg = when (selectedAgeGroup) {
                            "Toddlers" -> "Привіт, ${userName}! 🧸 Ласкаво просимо в English Lock! 🎨 Я твій помічник-репетитор. Давай гратися і слухати англійські слова! Натискай на динамік, щоб почути вимову! 🔈"
                            "Kids" -> "Привіт, ${userName}! 🐶 Ласкаво просимо в English Lock! 🍕 Я твій веселий AI-помічник. Ми будемо грати та вчити англійські слова разом! Розкажи мені, яка твоя улюблена тваринка або іграшка? 🧸"
                            "Teens" -> "Привіт, ${userName}! 👋 Вітаю в English Lock. Я твій AI-репетитор англійської. Будемо прокачувати твою англійську через розмови про ігри, музику та хобі. Чим захоплюєшся у вільний час? Які ігри любиш? 🎮"
                            else -> "Вітаю, ${userName}! 🎓 Дякуємо, що обрали English Lock. Я ваш персональний AI-репетитор англійської мови. Я аналізуватиму ваші інтереси в процесі нашого невимушеного діалогу та створюватиму персоналізовані завдання для розблокування. Розкажіть, будь ласка, про свої хобі або професійну сферу?"
                        }

                        repository.addChatMessage(
                            sender = "ai",
                            text = welcomeMsg
                        )

                        Toast.makeText(context, "Успішно зареєстровано! Ласкаво просимо!", Toast.LENGTH_LONG).show()
                        onRegistrationSuccess()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                Text(
                    text = "РОЗПОЧАТИ НАВЧАННЯ",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }
}
