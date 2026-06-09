package com.example.data

import android.util.Log
import com.example.BuildConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

// --- API Data Structures ---
data class Part(val text: String? = null)
data class Content(val parts: List<Part> = emptyList())
data class ResponseFormatText(val mimeType: String = "application/json")
data class ResponseFormat(val text: ResponseFormatText = ResponseFormatText())

data class GenerationConfig(
    val responseFormat: ResponseFormat = ResponseFormat(),
    val temperature: Float = 0.7f
)

data class GenerateContentRequest(
    val contents: List<Content> = emptyList(),
    val generationConfig: GenerationConfig = GenerationConfig()
)

data class Candidate(val content: Content)
data class GenerateContentResponse(val candidates: List<Candidate> = emptyList())

// --- Retrofit Interface ---
interface GeminiApiService {
    @POST("v1beta/models/gemini-3.5-flash:generateContent")
    suspend fun generateContent(
        @Query("key") apiKey: String,
        @Body request: GenerateContentRequest
    ): GenerateContentResponse
}

object RetrofitClient {
    private const val BASE_URL = "https://generativelanguage.googleapis.com/"

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    val service: GeminiApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(GeminiApiService::class.java)
    }
}

class GeminiService {
    private val tag = "GeminiService"

    // Sanitize JSON output returned by LLM (strip markdown tags)
    private fun sanitizeJson(raw: String): String {
        var clean = raw.trim()
        if (clean.startsWith("```json")) {
            clean = clean.substringAfter("```json")
        } else if (clean.startsWith("```")) {
            clean = clean.substringAfter("```")
        }
        if (clean.endsWith("```")) {
            clean = clean.substringBeforeLast("```")
        }
        return clean.trim()
    }

    suspend fun generateScenarios(spec: TrailerSpec): List<ScenarioIdea> = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            Log.w(tag, "Gemini API key is empty or placeholder! Running offline fallbacks...")
            return@withContext getFallbackScenarios(spec)
        }

        val prompt = """
            You are a professional heavy vehicle and commercial trailer marketing assistant.
            Generate 5 creative marketing scenario/storytelling ideas specifically tailored for this trailer:
            Brand: ${spec.brand}
            Model: ${spec.model}
            Year: ${spec.year}
            Condition: ${spec.condition}

            The scenarios must focus on trailer storytelling:
            - Focus on heavy transport, reliable cargo delivery, power on the road, chassis strength, refrigeration consistency, legacy performance of a trusted fleet trailer.
            - Write each scenario in Persian and English.
            - Provide a suggested visual mood design token for each. Choose from: "LUXURY", "MINIMALIST", "POWERFUL", "MODERN", "CLASSIC".

            Return a valid JSON array at the root level (or wrapped in an object with a field named "scenarios").
            Each element must have the following fields:
            - "id": unique integer (1-5)
            - "title": a high-impact Persian title (e.g., "میراث قدرت در جاده")
            - "englishTitle": short English translation of the title (e.g., "Legacy of Power on Roads")
            - "concept": a short marketing storytelling concept in Persian explaining how this trailer is the perfect choice for heavy duty transport.
            - "mood": one of "LUXURY", "MINIMALIST", "POWERFUL", "MODERN", "CLASSIC"

            Do NOT return any text outside of the JSON. Do not include markdown code block characters.
        """.trimIndent()

        val request = GenerateContentRequest(
            contents = listOf(Content(parts = listOf(Part(text = prompt)))),
            generationConfig = GenerationConfig()
        )

        try {
            val response = RetrofitClient.service.generateContent(apiKey, request)
            val rawJson = response.candidates.firstOrNull()?.content?.parts?.firstOrNull()?.text
                ?: throw Exception("Empty response text")
            val cleanJson = sanitizeJson(rawJson)
            Log.d(tag, "Scenarios JSON: $cleanJson")

            // Parse using moshi or manual fast regex to ensure robustness
            parseScenariosJson(cleanJson)
        } catch (e: Exception) {
            Log.e(tag, "Error calling/parsing Gemini scenarios API: ${e.message}", e)
            getFallbackScenarios(spec)
        }
    }

    suspend fun generateFinalStory(spec: TrailerSpec, selectedScenario: ScenarioIdea): GeneratedStory = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            Log.w(tag, "Gemini API key is missing! Running offline final story fallbacks...")
            return@withContext getFallbackStory(spec, selectedScenario)
        }

        val prompt = """
            You are a heavy vehicle and trailer branding and marketing specialist.
            The user has selected this marketing concept for their trailer:
            Concept Title: ${selectedScenario.title} (${selectedScenario.englishTitle})
            Concept Core: ${selectedScenario.concept}

            Trailer Details:
            Brand: ${spec.brand}
            Model: ${spec.model}
            Year: ${spec.year}
            Condition: ${spec.condition}
            Price: ${spec.price}
            Contact: ${spec.contact}

            Now generate the final Persian copy and layout taglines.
            Return a JSON object with these fields:
            - "persianHeadline": a short, incredibly striking and professional headline in Persian (maximum 5 words) suitable for overlaying on a story graphic (e.g., "مظهر کمال و استقامت در جاده")
            - "persianSubTitle": secondary short phrase in Persian (maximum 4 words)
            - "persianCaption": a long, highly professional, compelling Persian sales caption/body text (includes emojis, specs, call-to-action with the contact ${spec.contact}, and hashtags) suitable for the WhatsApp story description or Instagram post.
            - "taglines": a list of 3 short technical selling highlights in Persian (maximum 4 words each) that represents this trailer's best selling points (e.g., "شاسی مهندسی‌شده", "اتصال پایدار و روان", "کارکرد بسیار کم") که روی تصویر کشیده می‌شوند.

            Ensure the headline is spectacular, inspiring confidence and heavy-duty reliability.
            Do NOT return any text outside of the JSON. Do not include markdown code block characters.
        """.trimIndent()

        val request = GenerateContentRequest(
            contents = listOf(Content(parts = listOf(Part(text = prompt)))),
            generationConfig = GenerationConfig()
        )

        try {
            val response = RetrofitClient.service.generateContent(apiKey, request)
            val rawJson = response.candidates.firstOrNull()?.content?.parts?.firstOrNull()?.text
                ?: throw Exception("Empty response text")
            val cleanJson = sanitizeJson(rawJson)
            Log.d(tag, "Story JSON: $cleanJson")

            parseStoryJson(cleanJson)
        } catch (e: Exception) {
            Log.e(tag, "Error calling/parsing Gemini story API: ${e.message}", e)
            getFallbackStory(spec, selectedScenario)
        }
    }

    // Bulletproof manual JSON parsing as fallback or primary to avoid reflection crashes!
    private fun parseScenariosJson(json: String): List<ScenarioIdea> {
        return try {
            // Leverage Moshi
            val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
            val listType = com.squareup.moshi.Types.newParameterizedType(List::class.java, ScenarioIdea::class.java)
            val adapter = moshi.adapter<List<ScenarioIdea>>(listType)
            adapter.fromJson(json) ?: throw Exception("Moshi returned null")
        } catch (e: Exception) {
            // Regex parsing in case Moshi fails on minor formatting issues
            Log.w(tag, "Moshi scenario parse failed, running regex fallback: ${e.message}")
            try {
                val list = mutableListOf<ScenarioIdea>()
                val matches = "\"id\"\\s*:\\s*(\\d+)[\\s\\S]*?\"title\"\\s*:\\s*\"([^\"]+)\"[\\s\\S]*?\"englishTitle\"\\s*:\\s*\"([^\"]+)\"[\\s\\S]*?\"concept\"\\s*:\\s*\"([^\"]+)\"[\\s\\S]*?\"mood\"\\s*:\\s*\"([^\"]+)\"".toRegex().findAll(json)
                for (match in matches) {
                    val id = match.groupValues[1].toInt()
                    val title = match.groupValues[2]
                    val eng = match.groupValues[3]
                    val concept = match.groupValues[4]
                    val mood = match.groupValues[5]
                    list.add(ScenarioIdea(id, title, eng, concept, mood))
                }
                if (list.isNotEmpty()) list else throw Exception("Regex extracted nothing")
            } catch (inner: Exception) {
                // If everything fails, crash back to predefined fallbacks
                throw inner
            }
        }
    }

    private fun parseStoryJson(json: String): GeneratedStory {
        return try {
            val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
            val adapter = moshi.adapter(GeneratedStory::class.java)
            adapter.fromJson(json) ?: throw Exception("Moshi returned null story")
        } catch (e: Exception) {
            Log.w(tag, "Moshi story parse failed, running regex fallback: ${e.message}")
            try {
                val headline = "\"persianHeadline\"\\s*:\\s*\"([^\"]+)\"".toRegex().find(json)?.groupValues?.get(1) ?: "پادشاه تریلرها در جاده"
                val subtitle = "\"persianSubTitle\"\\s*:\\s*\"([^\"]+)\"".toRegex().find(json)?.groupValues?.get(1) ?: "کارایی فوق العاده و قدرت بالا"
                val caption = "\"persianCaption\"\\s*:\\s*\"([^\"]+)\"".toRegex().find(json)?.groupValues?.get(1) ?: ""
                
                // Extract list of taglines
                val taglinesMatch = "\"taglines\"\\s*:\\s*\\[([^\\]]+)\\]".toRegex().find(json)?.groupValues?.get(1) ?: ""
                val tagList = "\"([^\"]+)\"".toRegex().findAll(taglinesMatch).map { it.groupValues[1] }.toList()
                val tags = if (tagList.size >= 3) tagList.take(3) else listOf("شاسی مقاوم آلمانی", "لاستیک نو آماده سفر", "سیستم ترمز هوشمند")

                GeneratedStory(
                    persianHeadline = headline,
                    persianCaption = caption.replace("\\n", "\n"),
                    persianSubTitle = subtitle,
                    taglines = tags
                )
            } catch (inner: Exception) {
                throw inner
            }
        }
    }

    // --- Dynamic fallbacks to maintain premium runtime feeling if API/Network issues occur ---
    private fun getFallbackScenarios(spec: TrailerSpec): List<ScenarioIdea> {
        val brand = spec.brand.ifEmpty { "تریلر" }
        val model = spec.model.ifEmpty { "کاربری سنگین" }
        return listOf(
            ScenarioIdea(
                id = 1,
                title = "قدرت جاده‌ها با $brand",
                englishTitle = "Power on the Road",
                concept = "این تریلر $model با مهندسی پیشرفته و مقاومت بی‌نظیر شاسی، پاسخگوی سخت‌ترین بارهای ترانزیتی و طولانی‌ترین مسیرهاست.",
                mood = "POWERFUL"
            ),
            ScenarioIdea(
                id = 2,
                title = "میراث ارزشمند در هر ترانزیت",
                englishTitle = "Legacy in Every Load",
                concept = "با خرید تریلر $brand مدل ${spec.year}، دوام و راندمان کاری ناوگان خود را تضمین کنید. انتخابی که نسل‌ها همراه شماست.",
                mood = "LUXURY"
            ),
            ScenarioIdea(
                id = 3,
                title = "ساخته شده برای پروژه‌های بزرگ",
                englishTitle = "Built for Toughest Terrains",
                concept = "طراحی مستحکم قطعات و کاربری سنگین این $model، آن را به پادشاه بارهای ناهموار و مسیرهای کوهستانی تبدیل کرده است.",
                mood = "CLASSIC"
            ),
            ScenarioIdea(
                id = 4,
                title = "کارایی مدرن، مصرف بهینه",
                englishTitle = "Modern Efficiency",
                concept = "سیستم‌های نوین هیدرولیک و آیرودینامیک بی‌نظیر، این تریلر را به اقتصادی‌ترین انتخاب برتر جاده تبدیل می‌کند.",
                mood = "MINIMALIST"
            ),
            ScenarioIdea(
                id = 5,
                title = "کیفیت بدون مرز، ایمنی جاده",
                englishTitle = "Uncompromised Safety",
                concept = "با ترمزهای هوشمند EBS و اکسل‌های قدرتمند هماهنگ برای بالاترین پایداری بار در پیچ‌ها و شرایط بارانی.",
                mood = "MODERN"
            )
        )
    }

    private fun getFallbackStory(spec: TrailerSpec, scenario: ScenarioIdea): GeneratedStory {
        val brand = spec.brand.ifEmpty { "تریلر سنگین" }
        val model = spec.model.ifEmpty { "ترانزیت" }
        val year = spec.year.ifEmpty { "۱۳۹۹" }
        val condition = spec.condition.ifEmpty { "بسیار عالی" }
        val contactInfo = spec.contact.ifEmpty { "۰۹۱۲۳۴۵۶۷۸۹" }

        val headline = when (scenario.mood) {
            "LUXURY" -> "شکوه و دوام در جاده‌ها"
            "POWERFUL" -> "پادشاه بارهای سنگین جاده"
            "MINIMALIST" -> "مهندسی مدرن، طراحی اصیل"
            "CLASSIC" -> "اعتماد دیرینه در هر مسیر"
            else -> "مظهر دوام و اطمینان بار"
        }

        val tags = listOf(
            "شاسی مقاوم فولادی",
            "لاستیک‌های نو و مطمئن",
            "سیستم ترمز مطمئن"
        )

        val caption = """
            🚚 فروش ویژه تریلر کارکرده با شرایط استثنایی! 🚚

            ✨ برند: $brand
            ⚜️ مدل: $model
            📅 سال ساخت: $year
            🛠 وضعیت بدنه: $condition
            💵 قیمت: ${spec.price}

            💬 توضیحات سناریو: ${scenario.concept}

            📞 برای اطلاعات بیشتر و بازدید حضوری همین حالا تماس بگیرید:
            تلفن: $contactInfo

            #تریلر #کامیون #کشنده #ترانزیت #اسکانیا #ولوو #تریلر_چادری #خرید_کامیون #تریلر_شامیتز #تریلر_کرون
        """.trimIndent()

        return GeneratedStory(
            persianHeadline = headline,
            persianSubTitle = "مقاومت تضمین شده در سخت‌ترین بارها",
            persianCaption = caption,
            taglines = tags
        )
    }
}
