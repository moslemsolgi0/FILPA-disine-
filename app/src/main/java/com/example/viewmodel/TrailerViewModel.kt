package com.example.viewmodel

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GeneratedStory
import com.example.data.GeminiService
import com.example.data.SampleTrailer
import com.example.data.SampleTrailersList
import com.example.data.ScenarioIdea
import com.example.data.StoryTemplate
import com.example.data.TrailerSpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface TrailerUiState {
    object Idle : TrailerUiState
    object LoadingScenarios : TrailerUiState
    object ChooseScenario : TrailerUiState
    object LoadingStory : TrailerUiState
    object StoryEditor : TrailerUiState
}

class TrailerViewModel : ViewModel() {
    private val tag = "TrailerViewModel"
    private val geminiService = GeminiService()

    // --- State Backing ---
    private val _uiState = MutableStateFlow<TrailerUiState>(TrailerUiState.Idle)
    val uiState: StateFlow<TrailerUiState> = _uiState.asStateFlow()

    private val _spec = MutableStateFlow(TrailerSpec())
    val spec: StateFlow<TrailerSpec> = _spec.asStateFlow()

    private val _scenarios = MutableStateFlow<List<ScenarioIdea>>(emptyList())
    val scenarios: StateFlow<List<ScenarioIdea>> = _scenarios.asStateFlow()

    private val _selectedScenario = MutableStateFlow<ScenarioIdea?>(null)
    val selectedScenario: StateFlow<ScenarioIdea?> = _selectedScenario.asStateFlow()

    private val _generatedStory = MutableStateFlow<GeneratedStory?>(null)
    val generatedStory: StateFlow<GeneratedStory?> = _generatedStory.asStateFlow()

    private val _selectedTemplate = MutableStateFlow(StoryTemplate.MODERN_MINIMAL)
    val selectedTemplate: StateFlow<StoryTemplate> = _selectedTemplate.asStateFlow()

    // --- Visual and Text Override States for Live Editing ---
    private val _customHeadline = MutableStateFlow("")
    val customHeadline: StateFlow<String> = _customHeadline.asStateFlow()

    private val _customSubTitle = MutableStateFlow("")
    val customSubTitle: StateFlow<String> = _customSubTitle.asStateFlow()

    private val _customPrice = MutableStateFlow("")
    val customPrice: StateFlow<String> = _customPrice.asStateFlow()

    private val _customContact = MutableStateFlow("")
    val customContact: StateFlow<String> = _customContact.asStateFlow()

    private val _customTaglines = MutableStateFlow<List<String>>(emptyList())
    val customTaglines: StateFlow<List<String>> = _customTaglines.asStateFlow()

    private val _borderThickness = MutableStateFlow(2f) // dp
    val borderThickness: StateFlow<Float> = _borderThickness.asStateFlow()

    private val _lightingIntensity = MutableStateFlow(0.4f) // alpha scale
    val lightingIntensity: StateFlow<Float> = _lightingIntensity.asStateFlow()

    private val _overlayGradientIndex = MutableStateFlow(0) // dynamic palette selection
    val overlayGradientIndex: StateFlow<Int> = _overlayGradientIndex.asStateFlow()

    private val _brandLogoText = MutableStateFlow("")
    val brandLogoText: StateFlow<String> = _brandLogoText.asStateFlow()

    // --- Initialization ---
    init {
        // Pre-fill brand logo from default sample
        setSampleTrailer(0)
    }

    // --- Inputs Handling ---
    fun updateBrand(brand: String) {
        _spec.value = _spec.value.copy(brand = brand)
        _brandLogoText.value = brand.uppercase()
    }

    fun updateModel(model: String) {
        _spec.value = _spec.value.copy(model = model)
    }

    fun updateYear(year: String) {
        _spec.value = _spec.value.copy(year = year)
    }

    fun updateCondition(condition: String) {
        _spec.value = _spec.value.copy(condition = condition)
    }

    fun updatePrice(price: String) {
        _spec.value = _spec.value.copy(price = price)
        _customPrice.value = price
    }

    fun updateContact(contact: String) {
        _spec.value = _spec.value.copy(contact = contact)
        _customContact.value = contact
    }

    fun updateImageUri(uri: Uri?) {
        _spec.value = _spec.value.copy(imageUri = uri)
    }

    fun setSampleTrailer(index: Int) {
        val sample = SampleTrailersList.getOrNull(index) ?: return
        _spec.value = TrailerSpec(
            brand = sample.brand,
            model = sample.model,
            year = sample.year,
            condition = sample.condition,
            price = "تماس بگیرید",
            contact = "۰۹۱۲۳۴۵۶۷۸۹",
            imageUri = null,
            sampleImageIndex = index
        )
        _brandLogoText.value = sample.brand.uppercase()
        _customPrice.value = "تماس بگیرید"
        _customContact.value = "۰۹۱۲۳۴۵۶۷۸۹"
    }

    // --- Live Editing Story Modifiers ---
    fun setHeadline(headline: String) {
        _customHeadline.value = headline
    }

    fun setSubTitle(subtitle: String) {
        _customSubTitle.value = subtitle
    }

    fun setTagline(index: Int, tag: String) {
        val current = _customTaglines.value.toMutableList()
        if (index in current.indices) {
            current[index] = tag
            _customTaglines.value = current
        }
    }

    fun setTemplate(template: StoryTemplate) {
        _selectedTemplate.value = template
    }

    fun setBorderThickness(thickness: Float) {
        _borderThickness.value = thickness
    }

    fun setLightingIntensity(intensity: Float) {
        _lightingIntensity.value = intensity
    }

    fun setOverlayGradientIndex(index: Int) {
        _overlayGradientIndex.value = index
    }

    fun setBrandLogoText(logoText: String) {
        _brandLogoText.value = logoText
    }

    // --- Async Flows ---
    fun generateScenarios() {
        viewModelScope.launch {
            _uiState.value = TrailerUiState.LoadingScenarios
            Log.d(tag, "Generating scenarios started...")
            val result = geminiService.generateScenarios(_spec.value)
            _scenarios.value = result
            _uiState.value = TrailerUiState.ChooseScenario
        }
    }

    fun selectScenario(scenario: ScenarioIdea) {
        _selectedScenario.value = scenario
        viewModelScope.launch {
            _uiState.value = TrailerUiState.LoadingStory
            Log.d(tag, "Generating story for selected scenario: ${scenario.title}")
            val storyResult = geminiService.generateFinalStory(_spec.value, scenario)
            _generatedStory.value = storyResult

            // Apply generated texts as baseline editable custom states
            _customHeadline.value = storyResult.persianHeadline
            _customSubTitle.value = storyResult.persianSubTitle
            _customTaglines.value = storyResult.taglines

            // Set visual templates based on selected scenario mood recommendation
            val matchedTemplate = when (scenario.mood.uppercase()) {
                "LUXURY" -> StoryTemplate.PREMIUM_LUXURY
                "POWERFUL" -> StoryTemplate.INDUSTRIAL_POWER
                else -> StoryTemplate.MODERN_MINIMAL
            }
            _selectedTemplate.value = matchedTemplate

            _uiState.value = TrailerUiState.StoryEditor
        }
    }

    fun backToInputSpecs() {
        _uiState.value = TrailerUiState.Idle
    }

    fun backToChooseScenario() {
        _uiState.value = TrailerUiState.ChooseScenario
    }
}
