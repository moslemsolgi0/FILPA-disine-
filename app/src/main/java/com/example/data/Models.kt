package com.example.data

import android.net.Uri

data class TrailerSpec(
    val brand: String = "",
    val model: String = "",
    val year: String = "",
    val condition: String = "",
    val price: String = "تماس بگیرید",
    val contact: String = "۰۹۱۲۳۴۵۶۷۸۹",
    val imageUri: Uri? = null,
    val sampleImageIndex: Int = 0
) {
    fun toPersianSummary(): String {
        return """
            برند: $brand
            مدل: $model
            سال ساخت: $year
            وضعیت: $condition
            قیمت: $price
            تماس: $contact
        """.trimIndent()
    }
}

data class SampleTrailer(
    val name: String,
    val brand: String,
    val model: String,
    val year: String,
    val condition: String,
    val imageUrl: String
)

data class ScenarioIdea(
    val id: Int,
    val title: String,    // Persian short title (e.g. "قدرت بی‌پایان در جاده‌ها")
    val englishTitle: String, // English translation (e.g. "Power on the Road")
    val concept: String,  // Detailed storytelling idea in Persian
    val mood: String      // suggested design theme: "LUXURY", "MINIMALIST", "POWERFUL", "MODERN", "CLASSIC"
)

data class GeneratedStory(
    val persianHeadline: String,  // High-impact Persian title to draw on the image
    val persianCaption: String,   // Caption to copy for WhatsApp/Instagram story text description
    val persianSubTitle: String,  // Persian short secondary caption
    val taglines: List<String>    // Key tech selling points in Persian (to put in visual bullet points)
)

enum class StoryTemplate(val displayName: String) {
    MODERN_MINIMAL("مینیمال آوانگارد"),
    PREMIUM_LUXURY("لوکس تیره"),
    INDUSTRIAL_POWER("قدرت صنعتی (کنتراست بالا)")
}

val SampleTrailersList = listOf(
    SampleTrailer(
        name = "Schmitz Cool S.KO",
        brand = "Schmitz Cargobull",
        model = "S.KO COOL Refrigerated",
        year = "۲۰۲۲",
        condition = "در حد نو (Excellent)",
        imageUrl = "https://images.unsplash.com/photo-1601584115197-04ecc0da31d7?auto=format&fit=crop&q=80&w=600"
    ),
    SampleTrailer(
        name = "Krone Profi Liner",
        brand = "Krone",
        model = "Profi Liner Curtainsider",
        year = "۲۰۱۹",
        condition = "بسیار تمیز (Very Good)",
        imageUrl = "https://images.unsplash.com/photo-1586528116311-ad8dd3c8310d?auto=format&fit=crop&q=80&w=600"
    ),
    SampleTrailer(
        name = "Kögel Tipper",
        brand = "Kögel",
        model = "Heavy Tipper Trailer",
        year = "۲۰۲۰",
        condition = "آماده به کار (Good)",
        imageUrl = "https://images.unsplash.com/photo-1501526029524-a8ea952b15be?auto=format&fit=crop&q=80&w=600"
    ),
    SampleTrailer(
        name = "Schwarzmüller Flatbed",
        brand = "Schwarzmüller",
        model = "3-Axle Platforms",
        year = "۲۰۲۳",
        condition = "کاملاً نو (Like New)",
        imageUrl = "https://images.unsplash.com/photo-1590134707566-ae34e448375e?auto=format&fit=crop&q=80&w=600"
    )
)
