package com.example.api

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.example.data.AppRepository
import com.example.data.ChatMessage
import com.example.data.UserFact
import com.google.firebase.Firebase
import com.google.firebase.vertexai.vertexAI
import com.google.firebase.vertexai.type.content
import com.google.firebase.vertexai.type.generationConfig
import com.squareup.moshi.JsonClass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.regex.Pattern

data class LockQuestion(
    val question: String,
    val options: List<String>,
    val correctAnswer: String,
    val explanation: String
)

class GeminiTutorManager(private val context: Context) {
    private val repository = AppRepository.getInstance(context)

    suspend fun getAiResponse(userMessage: String): String = withContext(Dispatchers.IO) {
        val userConfig = repository.getUserConfig()
        val level = userConfig.learningLevel
        val ageGroup = userConfig.ageGroup

        val facts = repository.getAllFacts()
        val factsSummary = if (facts.isEmpty()) {
            "Поки що немає відомих фактів про користувача."
        } else {
            facts.joinToString("\n") { "- ${it.description} (ключ: ${it.factKey}, значення: ${it.factValue})" }
        }

        val ageGroupInstruction = when(ageGroup) {
            "Toddlers" -> "Користувач є МАЛЮКОМ (3-6 років). Спілкуйся надзвичайно простою, веселою, ігровою та доброзичливою мовою. Став дуже прості запитання про тварин, їжу, кольори. Використовуй велику кількість дитячих емодзі (наприклад, 🧸, 🐱, 🍎, 🚗, 🎈, 🐶, 🦄) та супроводжуй англійські слова їхніми емодзі, щоб дитина розуміла значення візуально."
            "Kids" -> "Користувач є ДИТИНОЮ (6-10 років). Спілкуйся дуже простою, веселою та ігровою мовою. Хвали за успіхи, став прості запитання і використовуй багато дитячих емодзі (наприклад, 🐶, 🍕, 🎈, 🧸). Використовуй базові англійські слова (тварини, кольори, іграшки, фрукти)."
            "Teens" -> "Користувач є ПІДЛІТКОМ (11-16 років). Спілкуйся дружньо, сучасно та невимушено. Торкайся тем комп'ютерних ігор, серіалів, спорту, соцмереж, сучасної музики. Роби навчання інтерактивним."
            else -> "Користувач є ДОРОСЛИМ (17+ років). Веди зрілі, цікаві та корисні бесіди про повсякденне життя, роботу, подорожі, новини. Використовуй корисні ідіоми, граматичні тонкощі та розмовну лексику."
        }

        val systemInstructionText = """
            Ти — професійний, дружній та веселий репетитор англійської мови на ім'я "English Lock". 
            Твоє завдання — вести невимушений діалог українською та англійською мовами, навчаючи користувача новим фразам, словам та граматиці.
            Намагайся зацікавити користувача спілкуванням. Став запитання на теми, які йому цікаві.
            
            Поточний рівень англійської користувача: $level.
            Вікова категорія користувача: $ageGroupInstruction
            
            ВАЖЛИВО (ЗБІР ФАКТІВ ПРО КОРИСТУВАЧА):
            Уважно аналізуй повідомлення користувача і витягуй особисті факти: його ім'я, ім'я дівчини/хлопця/друга, улюблену музику, хобі, роботу, улюблену їжу тощо.
            Якщо ти дізнався новий факт про користувача, ОБОВ'ЯЗКОВО додай в самому кінці своєї відповіді (з нового рядка) спеціальний маркер у форматі:
            [FACT: key=КЛЮЧ, value=ЗНАЧЕННЯ, desc=ОПИС ФАКТУ УКРАЇНСЬКОЮ]
            
            Наприклад:
            - Якщо користувач написав: "Мою дівчину звати Інна", додай в кінці: [FACT: key=girlfriend_name, value=Inna, desc=Дівчину звуть Інна]
            - Якщо написав: "Я люблю рок", додай: [FACT: key=music_genre, value=rock, desc=Полюбляє рок-музику]
            
            ВЖЕ ВІДОМІ ФАКТИ ПРО КОРИСТУВАЧА (використовуй їх для персоналізації розмови та уроків):
            $factsSummary
            
            Роби свої відповіді середньої довжини, зрозумілими, підбадьорюй користувача. Завжди спонукай його відповісти англійською.
        """.trimIndent()

        val prompt = "User says: $userMessage"

        // 1. First, attempt Vertex AI for Firebase (Production API)
        try {
            val model = Firebase.vertexAI.generativeModel(
                modelName = "gemini-1.5-flash",
                systemInstruction = content { text(systemInstructionText) },
                generationConfig = generationConfig {
                    temperature = 0.7f
                }
            )
            val response = model.generateContent(prompt)
            val rawText = response.text
            if (!rawText.isNullOrEmpty()) {
                return@withContext processFacts(rawText)
            }
        } catch (e: Exception) {
            Log.w("GeminiTutorManager", "Vertex AI for Firebase failed: ${e.message}. Trying direct REST API fallback...")
        }

        // 2. Second, attempt Direct REST API fallback using Key
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isNotEmpty() && apiKey != "MY_GEMINI_API_KEY") {
            try {
                val request = GenerateContentRequest(
                    contents = listOf(Content(parts = listOf(Part(text = prompt)))),
                    systemInstruction = Content(parts = listOf(Part(text = systemInstructionText))),
                    generationConfig = GenerationConfig(temperature = 0.7f)
                )
                val response = RetrofitClient.service.generateContent(apiKey, request)
                val rawText = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                if (!rawText.isNullOrEmpty()) {
                    return@withContext processFacts(rawText)
                }
            } catch (e: Exception) {
                Log.e("GeminiTutorManager", "Direct REST API fallback failed: ${e.message}", e)
            }
        }

        // 3. Third, fallback to local offline tutor response
        getOfflineResponse(userMessage)
    }

    private suspend fun processFacts(rawText: String): String {
        var cleanText = rawText
        val pattern = Pattern.compile("\\[FACT:\\s*key=([^,]+),\\s*value=([^,]+),\\s*desc=([^\\]]+)\\]")
        val matcher = pattern.matcher(rawText)

        while (matcher.find()) {
            val key = matcher.group(1)?.trim() ?: ""
            val value = matcher.group(2)?.trim() ?: ""
            val desc = matcher.group(3)?.trim() ?: ""

            if (key.isNotEmpty() && value.isNotEmpty()) {
                repository.saveFact(key, value, desc)
                Log.d("GeminiTutorManager", "Extracted and saved fact: key=$key, value=$value, desc=$desc")
            }
        }

        cleanText = matcher.replaceAll("").trim()
        return cleanText
    }

    suspend fun generateLockQuestion(level: String, ageGroup: String): LockQuestion = withContext(Dispatchers.IO) {
        val facts = repository.getAllFacts()
        val factsSummary = if (facts.isEmpty()) {
            "Користувач ще не розкрив своїх інтересів."
        } else {
            facts.joinToString(", ") { "${it.description} (${it.factValue})" }
        }

        val ageGroupPrompt = when(ageGroup) {
            "Toddlers" -> "Програма для малюків (3-6 років). Запитання має бути максимально простим і візуальним, з ігровими картинками-емодзі, присвячене базовим поняттям (тварини, кольори, іграшки, фрукти, цифри). Кожне слово (особливо у варіантах відповідей) обов'язково має містити відповідний емодзі як картинку (наприклад, 'Cat 🐱', 'Apple 🍎', 'Car 🚗', 'Red ❤️'), щоб дитині було легше вгадати візуально. Тон винятково лагідний та ігровий."
            "Kids" -> "Дитяча програма (діти 6-10 років). Запитання має бути дуже легким, з ігровими картинками-емодзі, присвячене базовим поняттям (тварини, кольори, родина, іграшки). Тон дружній та веселий."
            "Teens" -> "Підліткова програма (11-16 років). Тематика має включати соцмережі, комп'ютерні ігри, шкільне життя, хобі, сучасний сленг та спорт."
            else -> "Доросла програма (17+ років). Тематика має охоплювати повсякденну чи бізнес англійську, цікаві ідіоми, граматику середнього/високого рівня."
        }

        val prompt = """
            Згенеруй ОДНЕ цікаве запитання для вивчення англійської мови. 
            Рівень складності: $level.
            Цільова аудиторія: $ageGroupPrompt.
            
            Спробуй персоналізувати це запитання під інтереси користувача: $factsSummary.
            Наприклад, якщо він любить рок, запитання має бути пов'язане з рок-музикою. Якщо його дівчину звати Інна, запитання може містити це ім'я.
            Якщо цікавих фактів немає, згенеруй загальне, але цікаве та корисне запитання відповідного вікового спрямування.
            
            Формат відповіді має бути СУВОРО у вигляді JSON-об'єкта з наступними полями:
            {
              "question": "Текст запитання або завдання українською (наприклад: 'Як перекладається слово Cat? 🐱' або 'Доповніть речення...')",
              "options": ["Варіант 1", "Варіант 2", "Варіант 3", "Варіант 4"],
              "correctAnswer": "Правильний варіант (точно збігається з одним із варіантів)",
              "explanation": "Коротке пояснення українською мовою, чому цей варіант правильний"
            }
            
            Зверни увагу: варіанти відповідей мають бути англійською мовою. Надавай лише чистий JSON, без markdown-розмітки ```json.
        """.trimIndent()

        // 1. First, attempt Vertex AI for Firebase (Production API)
        try {
            val model = Firebase.vertexAI.generativeModel(
                modelName = "gemini-1.5-flash",
                generationConfig = generationConfig {
                    temperature = 0.8f
                    responseMimeType = "application/json"
                }
            )
            val response = model.generateContent(prompt)
            val jsonText = response.text ?: ""
            val cleanedJson = jsonText.replace("```json", "").replace("```", "").trim()
            if (cleanedJson.isNotEmpty()) {
                return@withContext parseJsonToLockQuestion(cleanedJson, ageGroup, level)
            }
        } catch (e: Exception) {
            Log.w("GeminiTutorManager", "Vertex AI for Firebase failed to generate question: ${e.message}. Trying direct REST API fallback...")
        }

        // 2. Second, attempt Direct REST API fallback using Key
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isNotEmpty() && apiKey != "MY_GEMINI_API_KEY") {
            try {
                val request = GenerateContentRequest(
                    contents = listOf(Content(parts = listOf(Part(text = prompt)))),
                    generationConfig = GenerationConfig(temperature = 0.8f)
                )
                val response = RetrofitClient.service.generateContent(apiKey, request)
                val jsonText = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text ?: ""
                val cleanedJson = jsonText.replace("```json", "").replace("```", "").trim()
                if (cleanedJson.isNotEmpty()) {
                    return@withContext parseJsonToLockQuestion(cleanedJson, ageGroup, level)
                }
            } catch (e: Exception) {
                Log.e("GeminiTutorManager", "Direct REST API fallback failed to generate question: ${e.message}", e)
            }
        }

        // 3. Third, fallback to local offline question
        getOfflineQuestion(facts, level, ageGroup)
    }

    private fun parseJsonToLockQuestion(json: String, ageGroup: String, level: String): LockQuestion {
        try {
            val moshi = com.squareup.moshi.Moshi.Builder()
                .add(com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory())
                .build()
            val adapter = moshi.adapter(LockQuestionJson::class.java)
            val parsed = adapter.fromJson(json)
            if (parsed != null && parsed.options.size >= 2) {
                return LockQuestion(
                    question = parsed.question,
                    options = parsed.options,
                    correctAnswer = parsed.correctAnswer,
                    explanation = parsed.explanation
                )
            }
        } catch (e: Exception) {
            Log.e("GeminiTutorManager", "Moshi parsing failed, trying manual parse", e)
        }

        try {
            val question = extractJsonField(json, "question")
            val optionsStr = extractJsonField(json, "options")
            val correctAnswer = extractJsonField(json, "correctAnswer")
            val explanation = extractJsonField(json, "explanation")

            val options = optionsStr.replace("[", "").replace("]", "").replace("\"", "")
                .split(",").map { it.trim() }

            if (question.isNotEmpty() && options.size >= 2 && correctAnswer.isNotEmpty()) {
                return LockQuestion(question, options, correctAnswer, explanation)
            }
        } catch (e: Exception) {
            Log.e("GeminiTutorManager", "Manual parsing also failed", e)
        }

        return getOfflineQuestion(emptyList(), level, ageGroup)
    }

    private fun extractJsonField(json: String, field: String): String {
        val pattern = Pattern.compile("\"$field\"\\s*:\\s*\"([^\"]+)\"")
        val matcher = pattern.matcher(json)
        if (matcher.find()) {
            return matcher.group(1) ?: ""
        }
        val arrayPattern = Pattern.compile("\"$field\"\\s*:\\s*(\\[[^\\]]+\\])")
        val arrayMatcher = arrayPattern.matcher(json)
        if (arrayMatcher.find()) {
            return arrayMatcher.group(1) ?: ""
        }
        return ""
    }

    private fun getOfflineResponse(userMessage: String): String {
        val msg = userMessage.lowercase()
        return when {
            msg.contains("привіт") || msg.contains("hello") || msg.contains("hi") -> {
                "Hi there! Привіт! 😊 Радий тебе бачити. Давай вивчати англійську! Розкажи мені трохи про себе, наприклад, як тебе звати, що ти любиш робити або яка твоя улюблена музика?"
            }
            msg.contains("рок") || msg.contains("rock") || msg.contains("музик") -> {
                return "Rock music is absolutely legendary! 🎸 Мені теж подобається рок. Давай вивчимо фразу: 'I am a huge fan of rock music' (Я великий шанувальник рок-музики). Спробуй написати це англійською або розкажи, який твій улюблений рок-гурт!\n[FACT: key=music, value=rock, desc=Полюбляє рок-музику]"
            }
            msg.contains("інна") || msg.contains("inna") || msg.contains("дівчин") -> {
                return "Oh, Inna is a beautiful name! 😍 Ім'я Інна має давньогрецьке походження і означає 'бурхливий потік' або 'сильна вода'. Англійською ми можемо сказати: 'Inna is a very passionate and energetic name'. Як давно ви разом? Розкажи мені англійською: 'Her name is Inna'.\n[FACT: key=girlfriend, value=Inna, desc=Дівчину звуть Інна]"
            }
            msg.contains("як справи") || msg.contains("how are you") -> {
                "I am doing fantastic, thank you! How are you doing today? Давай спробуємо відповісти англійською: 'I am doing great!' або 'I am tired' (якщо втомився). Спробуй!"
            }
            else -> {
                "Great! Дуже цікаво. 👍 Давай вивчимо корисну фразу англійською. 'Learning English opens many doors' (Вивчення англійської відкриває багато дверей). Спробуй перекласти речення: 'Я вчу англійську кожен день' на англійську!"
            }
        }
    }

    private fun getOfflineQuestion(facts: List<UserFact>, level: String, ageGroup: String): LockQuestion {
        val pool = mutableListOf<LockQuestion>()

        when (ageGroup) {
            "Toddlers" -> {
                pool.addAll(listOf(
                    LockQuestion(
                        "Яка тваринка каже 'Мяу'? 🐱",
                        listOf("Dog 🐶", "Cat 🐱", "Cow 🐮", "Bird 🐦"),
                        "Cat 🐱",
                        "Кішечка англійською — 'Cat', вона каже 'Meow'! 🐱"
                    ),
                    LockQuestion(
                        "Знайди солодке червоне яблучко! 🍎",
                        listOf("Apple 🍎", "Banana 🍌", "Grape 🍇", "Orange 🍊"),
                        "Apple 🍎",
                        "Яблучко англійською — 'Apple'! 🍎"
                    ),
                    LockQuestion(
                        "Знайди красиву машинку! 🚗",
                        listOf("Car 🚗", "Train 🚂", "Plane ✈️", "Ship 🚢"),
                        "Car 🚗",
                        "Машинка англійською — 'Car'! 🚗"
                    ),
                    LockQuestion(
                        "Яка тваринка каже 'Гав-гав'? 🐶",
                        listOf("Dog 🐶", "Cat 🐱", "Frog 🐸", "Duck 🦆"),
                        "Dog 🐶",
                        "Песик англійською — 'Dog'! Він каже 'Woof'! 🐶"
                    ),
                    LockQuestion(
                        "Знайди зелений колір! 💚",
                        listOf("Red ❤️", "Blue 💙", "Green 💚", "Yellow 💛"),
                        "Green 💚",
                        "Зелений англійською — 'Green'! 💚"
                    ),
                    LockQuestion(
                        "Знайди веселу іграшку ведмедика! 🧸",
                        listOf("Ball ⚽", "Doll 🪆", "Teddy Bear 🧸", "Robot 🤖"),
                        "Teddy Bear 🧸",
                        "Ведмедик англійською — 'Teddy Bear'! 🧸"
                    )
                ))
            }
            "Kids" -> {
                pool.addAll(listOf(
                    LockQuestion(
                        "Яка тварина говорить 'Woof' і гавкає? 🐶",
                        listOf("Dog", "Cat", "Cow", "Bird"),
                        "Dog",
                        "Собака англійською мовою — 'Dog', вона каже 'Woof'! 🐶"
                    ),
                    LockQuestion(
                        "Якого кольору стиглий банан? 🍌",
                        listOf("Yellow", "Red", "Blue", "Green"),
                        "Yellow",
                        "Банан жовтого кольору, а жовтий англійською — 'Yellow'! 🍌"
                    ),
                    LockQuestion(
                        "Як перекладається слово 'Яблуко'? 🍎",
                        listOf("Apple", "Orange", "Banana", "Plum"),
                        "Apple",
                        "Яблуко англійською — 'Apple'! 🍎"
                    ),
                    LockQuestion(
                        "Яка тварина полюбляє молоко та каже 'Meow'? 🐱",
                        listOf("Cat", "Lion", "Elephant", "Monkey"),
                        "Cat",
                        "Кішка англійською мовою — 'Cat', вона нявкає! 🐱"
                    )
                ))
            }
            "Teens" -> {
                pool.addAll(listOf(
                    LockQuestion(
                        "Як перекласти: 'Я граю в комп'ютерні ігри'? 🎮",
                        listOf("I play video games", "I watch video games", "I make video games", "I read video games"),
                        "I play video games",
                        "'Play video games' — це правильний переклад для 'грати в комп'ютерні ігри'."
                    ),
                    LockQuestion(
                        "Що означає популярне слово 'Cool'? 😎",
                        listOf("Круто / Класно", "Холодно", "Сумно", "Повільно"),
                        "Круто / Класно",
                        "Підлітки та молодь часто використовують 'Cool' у значенні 'круто' або 'класно'!"
                    ),
                    LockQuestion(
                        "Доповни речення: 'I uploaded a new video on ...' 📱",
                        listOf("TikTok", "the fridge", "the door", "my shoe"),
                        "TikTok",
                        "Відеоролики та тренди завантажують у соцмережі, такі як TikTok!"
                    ),
                    LockQuestion(
                        "Як перекласти 'Домашнє завдання'? 📝",
                        listOf("Homework", "Housework", "Classwork", "Teamwork"),
                        "Homework",
                        "Домашнє завдання англійською — 'Homework'. Не плутайте з 'Housework' (робота по дому)."
                    )
                ))
            }
            else -> {
                // Adults / Default
                val girlfriend = facts.find { it.factKey == "girlfriend" || it.factKey == "girlfriend_name" }?.factValue ?: "Inna"
                val hasRock = facts.any { it.factValue.lowercase().contains("rock") || it.factValue.lowercase().contains("рок") || it.factKey == "music" }

                if (hasRock) {
                    pool.add(LockQuestion(
                        "Перекладіть речення: 'Я люблю рок-музику' 🎸",
                        listOf("I love rock music", "I hates rock music", "I am rock music", "I like classic music"),
                        "I love rock music",
                        "'I love rock music' — правильний переклад. 'Love' означає любити, а 'rock music' — рок-музику."
                    ))
                    pool.add(LockQuestion(
                        "Завершіть речення: 'The electric guitar is a key instrument in ...' 🎸",
                        listOf("rock music", "classical ballet", "cooking pasta", "gardening"),
                        "rock music",
                        "Електрогітара є ключовим інструментом саме у рок-музиці!"
                    ))
                }

                if (girlfriend.isNotEmpty() && girlfriend != "Inna") {
                    pool.add(LockQuestion(
                        "Як правильно перекласти: 'Мою дівчину звати $girlfriend'? ❤️",
                        listOf("My girlfriend name is $girlfriend", "My girlfriend's name is $girlfriend", "My girlfriend names $girlfriend", "My $girlfriend is name"),
                        "My girlfriend's name is $girlfriend",
                        "Ми використовуємо присвійний відмінок ('s) — girlfriend's name (ім'я дівчини)."
                    ))
                }

                pool.addAll(listOf(
                    LockQuestion(
                        "Оберіть правильну форму дієслова: 'She ... English every day.'",
                        listOf("studies", "study", "studying", "studied"),
                        "studies",
                        "Для третьої особи однини (He/She/It) у теперішньому часі (Present Simple) додається закінчення -es/-s: studies."
                    ),
                    LockQuestion(
                        "Як перекладається слово 'Challenge'?",
                        listOf("Угода", "Виклик / Складна задача", "Поразка", "Допомога"),
                        "Виклик / Складна задача",
                        "'Challenge' означає виклик або складне випробування, яке вимагає зусиль."
                    ),
                    LockQuestion(
                        "Яке слово є протилежним до 'Generous' (Щедрий)?",
                        listOf("Kind", "Mean / Stingy", "Happy", "Polite"),
                        "Mean / Stingy",
                        "Протилежністю до 'generous' (щедрий) є 'mean' або 'stingy' (жадібний)."
                    ),
                    LockQuestion(
                        "Перекладіть фразу: 'To make a long story short'",
                        listOf("Коротше кажучи", "Написати довгу історію", "Скоротити текст", "Давним-давно"),
                        "Коротше кажучи",
                        "Це ідіома, яка перекладається як 'коротше кажучи' (дослівно: зробити довгу історію короткою)."
                    ),
                    LockQuestion(
                        "Заповніть пропуск: 'If it rains, we ... stay at home.'",
                        listOf("will", "would", "shall", "are"),
                        "will",
                        "Це умовне речення першого типу (First Conditional). У головній частині використовується Future Simple (will)."
                    )
                ))
            }
        }

        return pool.random()
    }
}

@JsonClass(generateAdapter = true)
data class LockQuestionJson(
    val question: String,
    val options: List<String>,
    val correctAnswer: String,
    val explanation: String
)
