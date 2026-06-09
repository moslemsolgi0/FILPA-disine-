package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.*
import com.example.viewmodel.TrailerUiState
import com.example.viewmodel.TrailerViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrailerStoryApp(viewModel: TrailerViewModel) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val spec by viewModel.spec.collectAsState()
    val scenarios by viewModel.scenarios.collectAsState()
    val selectedScenario by viewModel.selectedScenario.collectAsState()
    val generatedStory by viewModel.generatedStory.collectAsState()
    val selectedTemplate by viewModel.selectedTemplate.collectAsState()

    // Slide-over Overlays
    var showSaveDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.LocalShipping,
                            contentDescription = "Trailer Story Icon",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text(
                            text = "Trailer Story Generator",
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                navigationIcon = {
                    if (uiState != TrailerUiState.Idle) {
                        IconButton(onClick = {
                            when (uiState) {
                                TrailerUiState.ChooseScenario -> viewModel.backToInputSpecs()
                                TrailerUiState.StoryEditor -> viewModel.backToChooseScenario()
                                else -> viewModel.backToInputSpecs()
                            }
                        }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(2.dp)
                )
            )
        },
        containerColor = Color(0xFF121418) // Sophisticated heavy industrial dark slate
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            AnimatedContent(
                targetState = uiState,
                transitionSpec = {
                    fadeIn() togetherWith fadeOut()
                },
                label = "MainUIStateTransition"
            ) { state ->
                when (state) {
                    TrailerUiState.Idle -> InputSpecsScreen(viewModel)
                    TrailerUiState.LoadingScenarios -> LoadingAnimationScreen("در حال تحلیل مشخصات تریلر و خلق ۵ سناریو تبلیغاتی...")
                    TrailerUiState.ChooseScenario -> ScenarioSelectionScreen(viewModel)
                    TrailerUiState.LoadingStory -> LoadingAnimationScreen("در حال طراحی لایه‌های گرافیکی و نوشتن متن فارسی...")
                    TrailerUiState.StoryEditor -> StoryEditorScreen(
                        viewModel = viewModel,
                        onTriggerSave = { showSaveDialog = true }
                    )
                }
            }

            // Save Confirmation Dialog
            if (showSaveDialog) {
                AlertDialog(
                    onDismissRequest = { showSaveDialog = false },
                    confirmButton = {
                        TextButton(onClick = { showSaveDialog = false }) {
                            Text("متوجهم (تایید)")
                        }
                    },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Success",
                            tint = Color(0xFF4CAF50),
                            modifier = Modifier.size(48.dp)
                        )
                    },
                    title = {
                        Text(
                            text = "ذخیره موفق استوری",
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    text = {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "تصویر نهایی رزولوشن بالا برای ابعاد استوری اینستاگرام و واتساپ (9:16) با موفقیت در گالری ذخیره شد.",
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(bottom = 12.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF1E222A))
                                    .padding(8.dp)
                            ) {
                                Text(
                                    text = "محل ذخیره:\nPictures/TrailerStory/Story-${spec.brand}-${spec.model}.jpg",
                                    fontSize = 11.sp,
                                    color = Color.LightGray,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                )
            }
        }
    }
}

// --- SCREEN 1: Brand & Model Selection Screen ---
@Composable
fun InputSpecsScreen(viewModel: TrailerViewModel) {
    val spec by viewModel.spec.collectAsState()
    val scrollState = rememberScrollState()
    val context = LocalContext.current

    // Launcher for user to upload trailer photo
    val imageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.updateImageUri(uri)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Welcome Premium Brand Card
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1D24)),
            border = BorderStroke(1.dp, Color(0xFF2E3440)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "سرویس تولید هوشمند استوری تریلر",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFECEFF4),
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                Text(
                    text = "با بارگذاری تصویر تریلر، سناریوهای خلاقانه‌ی بازاریابی بسازید و گرافیک آن را متناسب با برند (شمیتز، کرون و...) به صورت حرفه‌ای سفارشی‌سازی کنید.",
                    fontSize = 13.sp,
                    color = Color(0xFFD8DEE9),
                    lineHeight = 20.sp
                )
            }
        }

        // Section 1: Choose Trailer Image
        Text(
            text = "۱. بارگذاری یا انتخاب تصویر تریلر",
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            fontSize = 15.sp,
            modifier = Modifier.padding(vertical = 4.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Upload Button Card
            Card(
                modifier = Modifier
                    .weight(1f)
                    .height(130.dp)
                    .clickable { imageLauncher.launch("image/*") }
                    .testTag("upload_image_card"),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF252A34)),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (spec.imageUri != null) MaterialTheme.colorScheme.primary else Color(0xFF3B4252)
                )
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    if (spec.imageUri != null) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(spec.imageUri)
                                .crossfade(true)
                                .build(),
                            contentDescription = "Uploaded preview",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.5f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.CloudDone, "Done", tint = Color.Green)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("عکس شما بارگذاری شد", fontSize = 11.sp, color = Color.White)
                                Text("جهت تغییر کلیک کنید", fontSize = 9.sp, color = Color.Gray)
                            }
                        }
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddPhotoAlternate,
                                contentDescription = "Upload Photo",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("بارگذاری تصویر دلخواه", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White)
                            Text("از گالری گوشی شما", fontSize = 10.sp, color = Color.LightGray)
                        }
                    }
                }
            }

            // Sample Selector Info Card
            Card(
                modifier = Modifier
                    .weight(1f)
                    .height(130.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E222A)),
                border = BorderStroke(1.dp, Color(0xFF2E3440))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.Collections,
                        contentDescription = "Presets",
                        tint = Color(0xFFA3BE8C),
                        modifier = Modifier.size(30.dp)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "طرح‌های آماده",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "تصاویر از پیش‌طراحی شده تریلرهای آلمانی",
                        fontSize = 9.sp,
                        color = Color.LightGray,
                        textAlign = TextAlign.Center,
                        lineHeight = 12.sp
                    )
                }
            }
        }

        // Horizontal Lazy Row for Sample Trailers List
        Text(
            text = "انتخاب سریع از سمپل‌های برندهای معتبر:",
            fontSize = 11.sp,
            color = Color.Gray
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            itemsIndexed(SampleTrailersList) { index, sample ->
                val isSelected = spec.imageUri == null && spec.sampleImageIndex == index
                Card(
                    modifier = Modifier
                        .width(150.dp)
                        .height(100.dp)
                        .clickable { viewModel.setSampleTrailer(index) },
                    border = BorderStroke(
                        width = 2.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent
                    ),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AsyncImage(
                            model = sample.imageUrl,
                            contentDescription = sample.name,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f))
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(6.dp)
                        ) {
                            Text(sample.brand, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Text(sample.model, fontSize = 9.sp, color = Color.LightGray, maxLines = 1)
                        }
                    }
                }
            }
        }

        Divider(color = Color(0xFF2E3440), thickness = 1.dp)

        // Section 2: Specifications
        Text(
            text = "۲. مشخصات فنی محصول (تریلر)",
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            fontSize = 15.sp
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = spec.brand,
                    onValueChange = { viewModel.updateBrand(it) },
                    label = { Text("برند (Brand)") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("brand_input"),
                    shape = RoundedCornerShape(8.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFF1E222A),
                        unfocusedContainerColor = Color(0xFF171A21)
                    )
                )

                OutlinedTextField(
                    value = spec.model,
                    onValueChange = { viewModel.updateModel(it) },
                    label = { Text("مدل (Model)") },
                    modifier = Modifier
                        .weight(1.2f)
                        .testTag("model_input"),
                    shape = RoundedCornerShape(8.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFF1E222A),
                        unfocusedContainerColor = Color(0xFF171A21)
                    )
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = spec.year,
                    onValueChange = { viewModel.updateYear(it) },
                    label = { Text("سال ساخت (Year)") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("year_input"),
                    shape = RoundedCornerShape(8.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFF1E222A),
                        unfocusedContainerColor = Color(0xFF171A21)
                    )
                )

                OutlinedTextField(
                    value = spec.condition,
                    onValueChange = { viewModel.updateCondition(it) },
                    label = { Text("وضعیت بدنه و اکسل") },
                    placeholder = { Text("مثل: در حد نو، عالی") },
                    modifier = Modifier
                        .weight(1.2f)
                        .testTag("condition_input"),
                    shape = RoundedCornerShape(8.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFF1E222A),
                        unfocusedContainerColor = Color(0xFF171A21)
                    )
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = spec.price,
                    onValueChange = { viewModel.updatePrice(it) },
                    label = { Text("قیمت پیشنهادی (Price)") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("price_input"),
                    shape = RoundedCornerShape(8.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFF1E222A),
                        unfocusedContainerColor = Color(0xFF171A21)
                    )
                )

                OutlinedTextField(
                    value = spec.contact,
                    onValueChange = { viewModel.updateContact(it) },
                    label = { Text("تلفن تماس (Contact)") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("contact_input"),
                    shape = RoundedCornerShape(8.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFF1E222A),
                        unfocusedContainerColor = Color(0xFF171A21)
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Create AI Scenarios Action
        Button(
            onClick = {
                if (spec.brand.isEmpty() || spec.model.isEmpty()) {
                    Toast.makeText(context, "لطفاً ابتدا برند و مدل تریلر را وارد کنید.", Toast.LENGTH_SHORT).show()
                } else {
                    viewModel.generateScenarios()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .testTag("btn_generate_scenarios"),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = "AI Scenarios",
                    modifier = Modifier.padding(end = 8.dp)
                )
                Text(
                    text = "خلق ۵ سناریوی تبلیغاتی هوشمند با AI",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

// --- SCREEN 2: Loading State Overlay  ---
@Composable
fun LoadingAnimationScreen(text: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0F1115)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(24.dp)
        ) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = "Idea Generator",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(64.dp)
                    .animateContentSize()
            )
            Spacer(modifier = Modifier.height(16.dp))
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 4.dp
            )
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = text,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White,
                textAlign = TextAlign.Center,
                lineHeight = 22.sp
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "پشتیبانی شده توسط هوش مصنوعی مدرن Gemini 3.5",
                fontSize = 10.sp,
                color = Color.Gray,
                textAlign = TextAlign.Center
            )
        }
    }
}

// --- SCREEN 3: Choose Scenario (from 5 Options) ---
@Composable
fun ScenarioSelectionScreen(viewModel: TrailerViewModel) {
    val scenarios by viewModel.scenarios.collectAsState()
    val spec by viewModel.spec.collectAsState()
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Step Banner
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Text("۲", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "انتخاب سناریوی بازاریابی هوشمند",
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = Color.White
            )
        }

        Text(
            text = "هوش مصنوعی با توجه به مشخصات ${spec.brand} مدل ${spec.model}، این ۵ ایده داستان‌سرایی تبلیغاتی منحصر به فرد را طراحی کرده است. مناسب‌ترین گزینه را برای طراحی استوری انتخاب کنید:",
            fontSize = 13.sp,
            color = Color.LightGray,
            lineHeight = 20.sp
        )

        // Rendering 5 Scenario Options
        scenarios.forEachIndexed { idx, scenario ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { viewModel.selectScenario(scenario) }
                    .testTag("scenario_card_${idx + 1}"),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color(0xFF353D4A)),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E232F))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Header with index and mood token badge
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF2E3440)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text((idx + 1).toString(), color = Color.LightGray, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = scenario.title,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                fontSize = 15.sp,
                                textAlign = TextAlign.Right
                            )
                        }

                        // Mood badge
                        val badgeColor = when (scenario.mood.uppercase()) {
                            "LUXURY" -> Color(0xFFEBCB8B)
                            "POWERFUL" -> Color(0xFFD08770)
                            "MINIMALIST" -> Color(0xFF88C0D0)
                            "MODERN" -> Color(0xFFB48EAD)
                            else -> Color(0xFF81A1C1)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(badgeColor.copy(alpha = 0.2f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = scenario.mood,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = badgeColor
                            )
                        }
                    }

                    Text(
                        text = scenario.englishTitle,
                        fontSize = 11.sp,
                        color = Color.Yellow.copy(alpha = 0.8f),
                        fontWeight = FontWeight.Medium
                    )

                    Text(
                        text = scenario.concept,
                        fontSize = 12.sp,
                        color = Color(0xFFECEFF4),
                        lineHeight = 18.sp,
                        textAlign = TextAlign.Right
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "انتخاب این سناریو و ادامه طرح گرافیکی",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(
                            imageVector = Icons.Default.NavigateNext,
                            contentDescription = "Select Option",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

// --- SCREEN 4: Professional Story Editor Canvas (9:16 layout) + Customization bar ---
@Composable
fun StoryEditorScreen(
    viewModel: TrailerViewModel,
    onTriggerSave: () -> Unit
) {
    val context = LocalContext.current
    val spec by viewModel.spec.collectAsState()
    val generatedStory by viewModel.generatedStory.collectAsState()
    val selectedTemplate by viewModel.selectedTemplate.collectAsState()

    // Slide/Live controls binding
    val customHeadline by viewModel.customHeadline.collectAsState()
    val customSubTitle by viewModel.customSubTitle.collectAsState()
    val customPrice by viewModel.customPrice.collectAsState()
    val customContact by viewModel.customContact.collectAsState()
    val customTaglines by viewModel.customTaglines.collectAsState()

    val borderThickness by viewModel.borderThickness.collectAsState()
    val lightingIntensity by viewModel.lightingIntensity.collectAsState()
    val overlayGradientIdx by viewModel.overlayGradientIndex.collectAsState()
    val brandLogoText by viewModel.brandLogoText.collectAsState()

    var activeTab by remember { mutableStateOf(0) } // 0 = Canvas controls, 1 = Text content edits, 2 = Persian Description text

    // Color definitions
    val accentColors = listOf(
        Color(0xFFFFB300), // Cargo Gold
        Color(0xFFFF5722), // Steel Industrial Orange
        Color(0xFF29B6F6), // Modern Cyan Fleet
        Color(0xFF66BB6A), // Eco Transport Green
        Color(0xFFE91E63)  // Heavy Haul Ruby
    )
    val selectedAccentColor = accentColors.getOrElse(overlayGradientIdx) { Color(0xFFFFB300) }

    // Outer responsive wrapper
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0F1115))
    ) {
        val isTablet = maxWidth > 650.dp

        if (isTablet) {
            // Landscape split-screen grid
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // 9:16 Story Canvas Preview (LEFT SIDE)
                Box(
                    modifier = Modifier
                        .weight(1.1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    StoryCanvas916(
                        spec = spec,
                        headline = customHeadline,
                        subtitle = customSubTitle,
                        taglines = customTaglines,
                        price = customPrice,
                        contact = customContact,
                        template = selectedTemplate,
                        accentColor = selectedAccentColor,
                        borderThickness = borderThickness,
                        lightingIntensity = lightingIntensity,
                        logoText = brandLogoText
                    )
                }

                // Controls and Caption (RIGHT SIDE)
                Column(
                    modifier = Modifier
                        .weight(1.3f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    EditorSideTabs(
                        activeTab = activeTab,
                        onTabSelected = { activeTab = it }
                    )

                    EditorTabContent(
                        activeTab = activeTab,
                        viewModel = viewModel,
                        spec = spec,
                        customHeadline = customHeadline,
                        customSubTitle = customSubTitle,
                        customPrice = customPrice,
                        customContact = customContact,
                        customTaglines = customTaglines,
                        borderThickness = borderThickness,
                        lightingIntensity = lightingIntensity,
                        brandLogoText = brandLogoText,
                        accentColors = accentColors,
                        overlayGradientIdx = overlayGradientIdx,
                        onTriggerSave = onTriggerSave
                    )
                }
            }
        } else {
            // Standard portrait layout: Graphic Preview top, Customizer bottom
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Story Card viewport
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.85f)
                        .aspectRatio(9f / 16f)
                        .testTag("story_canvas_parent"),
                    contentAlignment = Alignment.Center
                ) {
                    StoryCanvas916(
                        spec = spec,
                        headline = customHeadline,
                        subtitle = customSubTitle,
                        taglines = customTaglines,
                        price = customPrice,
                        contact = customContact,
                        template = selectedTemplate,
                        accentColor = selectedAccentColor,
                        borderThickness = borderThickness,
                        lightingIntensity = lightingIntensity,
                        logoText = brandLogoText
                    )
                }

                Divider(color = Color(0xFF2E3440))

                // Customization panel
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    EditorSideTabs(
                        activeTab = activeTab,
                        onTabSelected = { activeTab = it }
                    )

                    EditorTabContent(
                        activeTab = activeTab,
                        viewModel = viewModel,
                        spec = spec,
                        customHeadline = customHeadline,
                        customSubTitle = customSubTitle,
                        customPrice = customPrice,
                        customContact = customContact,
                        customTaglines = customTaglines,
                        borderThickness = borderThickness,
                        lightingIntensity = lightingIntensity,
                        brandLogoText = brandLogoText,
                        accentColors = accentColors,
                        overlayGradientIdx = overlayGradientIdx,
                        onTriggerSave = onTriggerSave
                    )
                }
            }
        }
    }
}

// --- SUBVIEWS: 9:16 Story Canvas Renderer ---
@Composable
fun StoryCanvas916(
    spec: TrailerSpec,
    headline: String,
    subtitle: String,
    taglines: List<String>,
    price: String,
    contact: String,
    template: StoryTemplate,
    accentColor: Color,
    borderThickness: Float,
    lightingIntensity: Float,
    logoText: String
) {
    val context = LocalContext.current

    // Background Image Resolution
    val bgImageSource: Any = if (spec.imageUri != null) {
        spec.imageUri
    } else {
        val sample = SampleTrailersList.getOrNull(spec.sampleImageIndex)
        sample?.imageUrl ?: "https://images.unsplash.com/photo-1601584115197-04ecc0da31d7?auto=format&fit=crop&q=80&w=600"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.Black)
            .border(BorderStroke(1.dp, Color.LightGray.copy(alpha = 0.15f)), RoundedCornerShape(16.dp))
    ) {
        // --- LAYER 1: Core Content Image (The Trailer) ---
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(bgImageSource)
                .crossfade(true)
                .build(),
            contentDescription = "Trailer Backdrop",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )

        // --- LAYER 2: Advanced Style Lighting filters and Gradient backdrops ---
        when (template) {
            StoryTemplate.PREMIUM_LUXURY -> {
                // Elite subtle gold and charcoal atmospheric gradient
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.5f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.95f)
                                )
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    accentColor.copy(alpha = lightingIntensity * 0.35f),
                                    Color.Transparent
                                )
                            )
                        )
                )
            }
            StoryTemplate.INDUSTRIAL_POWER -> {
                // Heavy metallic contrast gradient with rich shadow frames
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.7f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.98f)
                                )
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    accentColor.copy(alpha = lightingIntensity * 0.25f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.3f)
                                )
                            )
                        )
                )
            }
            StoryTemplate.MODERN_MINIMAL -> {
                // High-fidelity dark vignette bottom, clean transparent top
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.3f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.85f)
                                )
                            )
                        )
                )
            }
        }

        // --- LAYER 3: Decorative template graphic frame overlay ---
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
        ) {
            when (template) {
                StoryTemplate.PREMIUM_LUXURY -> {
                    // Double gold borders with clean chamfered style looks
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .border(BorderStroke(borderThickness.dp, accentColor), RoundedCornerShape(8.dp))
                    )
                }
                StoryTemplate.INDUSTRIAL_POWER -> {
                    // Sturdy steel grid frame elements
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokePx = borderThickness * density
                        // Draw yellow hazard line corners
                        val pathEffect = PathEffect.dashPathEffect(floatArrayOf(20f, 15f), 0f)
                        drawRoundRect(
                            color = accentColor,
                            style = Stroke(width = strokePx, pathEffect = pathEffect)
                        )
                    }
                }
                StoryTemplate.MODERN_MINIMAL -> {
                    // Thin delicate borders
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .border(BorderStroke(borderThickness.dp, Color.White.copy(alpha = 0.6f)), RoundedCornerShape(4.dp))
                    )
                }
            }
        }

        // --- LAYER 4: Content Overlay (Persian layout markup) ---
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // --- TOP CANVAS SECTION: Logo & Professional Header Badges ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Heavy Used badge
                Box(
                    modifier = Modifier
                        .background(accentColor, RoundedCornerShape(4.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "تریلر کارکرده",
                        color = if (template == StoryTemplate.INDUSTRIAL_POWER) Color.Black else Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Brand text-styled corporate logo
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = logoText.ifEmpty { spec.brand.uppercase() },
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = "GERMAN ENGINEERING",
                        color = Color.LightGray,
                        fontSize = 7.sp,
                        fontWeight = FontWeight.Light,
                        letterSpacing = 0.5.sp
                    )
                }
            }

            // --- BOTTOM CANVAS SECTION: Story Details, Persian captions, and Tags ---
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Secondary Headline / Subtitle (Persian)
                if (subtitle.isNotEmpty()) {
                    Text(
                        text = subtitle,
                        color = accentColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Title Headline (Persian display title)
                Text(
                    text = headline.ifEmpty { "تجلی قدرت و دوام ترانزیت" },
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            // Add soft underlying drop shadow glow
                        },
                    lineHeight = 28.sp
                )

                Spacer(modifier = Modifier.height(4.dp))

                // Product Specs badges (Row of icons representing specification highlights)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SpecVisualBadge(spec.year, Icons.Default.CalendarToday)
                    Spacer(modifier = Modifier.width(6.dp))
                    SpecVisualBadge(spec.condition, Icons.Default.Build)
                    Spacer(modifier = Modifier.width(6.dp))
                    SpecVisualBadge(spec.model.take(15), Icons.Default.Layers)
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Bullets list of custom marketing highlights
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    taglines.forEach { item ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = item,
                                color = Color.White.copy(alpha = 0.9f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(accentColor)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Call To Action & Pricing Footer Grid
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.75f))
                        .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.15f)), RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Contact
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Phone,
                            contentDescription = "Call",
                            tint = accentColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = contact,
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Price
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "قیمت:",
                            color = Color.Gray,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(end = 4.dp)
                        )
                        Text(
                            text = price,
                            color = accentColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}

// Visual small badge drawn on the canvas
@Composable
fun SpecVisualBadge(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color.Black.copy(alpha = 0.6f))
            .border(BorderStroke(1.dp, Color.LightGray.copy(alpha = 0.2f)), RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 3.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = text,
                color = Color.White,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold
            )
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.LightGray,
                modifier = Modifier.size(10.dp)
            )
        }
    }
}

// Tab headers
@Composable
fun EditorSideTabs(
    activeTab: Int,
    onTabSelected: (Int) -> Unit
) {
    TabRow(
        selectedTabIndex = activeTab,
        containerColor = Color(0xFF1E222A),
        contentColor = MaterialTheme.colorScheme.primary,
        modifier = Modifier.clip(RoundedCornerShape(8.dp))
    ) {
        Tab(
            selected = activeTab == 0,
            onClick = { onTabSelected(0) },
            text = { Text("قالب و گرافیک", fontSize = 12.sp, fontWeight = FontWeight.Bold) },
            icon = { Icon(Icons.Default.Palette, contentDescription = null, modifier = Modifier.size(18.dp)) },
            modifier = Modifier.testTag("tab_graphics")
        )
        Tab(
            selected = activeTab == 1,
            onClick = { onTabSelected(1) },
            text = { Text("ویرایش متن", fontSize = 12.sp, fontWeight = FontWeight.Bold) },
            icon = { Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp)) },
            modifier = Modifier.testTag("tab_edit_text")
        )
        Tab(
            selected = activeTab == 2,
            onClick = { onTabSelected(2) },
            text = { Text("کپشن آماده", fontSize = 12.sp, fontWeight = FontWeight.Bold) },
            icon = { Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp)) },
            modifier = Modifier.testTag("tab_caption")
        )
    }
}

// Expanded contents corresponding to tabs
@Composable
fun EditorTabContent(
    activeTab: Int,
    viewModel: TrailerViewModel,
    spec: TrailerSpec,
    customHeadline: String,
    customSubTitle: String,
    customPrice: String,
    customContact: String,
    customTaglines: List<String>,
    borderThickness: Float,
    lightingIntensity: Float,
    brandLogoText: String,
    accentColors: List<Color>,
    overlayGradientIdx: Int,
    onTriggerSave: () -> Unit
) {
    val context = LocalContext.current
    val generatedStory by viewModel.generatedStory.collectAsState()
    val selectedTemplate by viewModel.selectedTemplate.collectAsState()

    when (activeTab) {
        0 -> {
            // GRAPHIC CONTROLS
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1D24)),
                border = BorderStroke(1.dp, Color(0xFF2E3440)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text("سفارشی‌سازی سبک قالب", fontWeight = FontWeight.Bold, color = Color.White)

                    // Template swapper buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StoryTemplate.values().forEach { t ->
                            val isSelected = selectedTemplate == t
                            OutlinedButton(
                                onClick = { viewModel.setTemplate(t) },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f) else Color.Transparent,
                                    contentColor = if (isSelected) MaterialTheme.colorScheme.primary else Color.LightGray
                                ),
                                border = BorderStroke(
                                    width = 1.5.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color(0xFF3B4252)
                                )
                            ) {
                                Text(t.displayName, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                            }
                        }
                    }

                    Divider(color = Color(0xFF2E3440))

                    // Brand accent palettes chooser
                    Text("تم رنگی برجسته جاده:", fontSize = 12.sp, color = Color.Gray)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        accentColors.forEachIndexed { index, color ->
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .border(
                                        width = if (overlayGradientIdx == index) 3.dp else 1.dp,
                                        color = if (overlayGradientIdx == index) Color.White else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .clickable { viewModel.setOverlayGradientIndex(index) }
                            )
                        }
                    }

                    Divider(color = Color(0xFF2E3440))

                    // Slider 1: border thickness
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("ضخامت کادر بندی:", fontSize = 12.sp, color = Color.LightGray)
                        Text("${borderThickness.toInt()} dp", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                    Slider(
                        value = borderThickness,
                        onValueChange = { viewModel.setBorderThickness(it) },
                        valueRange = 1f..6f,
                        steps = 5,
                        modifier = Modifier.testTag("slider_border")
                    )

                    // Slider 2: lighting filter overlay opacity
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("شدت نورپردازی لایه‌ جاده:", fontSize = 12.sp, color = Color.LightGray)
                        Text("${(lightingIntensity * 100).toInt()}%", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                    Slider(
                        value = lightingIntensity,
                        onValueChange = { viewModel.setLightingIntensity(it) },
                        valueRange = 0.1f..0.9f,
                        modifier = Modifier.testTag("slider_lighting")
                    )

                    // Brand Text Logo Customizer
                    OutlinedTextField(
                        value = brandLogoText,
                        onValueChange = { viewModel.setBrandLogoText(it) },
                        label = { Text("متن مارک تجاری بالا (برند)") },
                        modifier = Modifier.fillMaxWidth().testTag("brand_logo_input"),
                        shape = RoundedCornerShape(8.dp)
                    )
                }
            }
        }

        1 -> {
            // TEXT CONTENT CONTROLS
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1D24)),
                border = BorderStroke(1.dp, Color(0xFF2E3440)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("ویرایش مستقیم متون روی تصویر استوری", fontWeight = FontWeight.Bold, color = Color.White)

                    OutlinedTextField(
                        value = customHeadline,
                        onValueChange = { viewModel.setHeadline(it) },
                        label = { Text("تیتر اصلی استوری (فارسی)") },
                        modifier = Modifier.fillMaxWidth().testTag("headline_input"),
                        shape = RoundedCornerShape(8.dp)
                    )

                    OutlinedTextField(
                        value = customSubTitle,
                        onValueChange = { viewModel.setSubTitle(it) },
                        label = { Text("توضیحات فرعی استوری (فارسی)") },
                        modifier = Modifier.fillMaxWidth().testTag("subtitle_input"),
                        shape = RoundedCornerShape(8.dp)
                    )

                    // Edit the 3 layout bullets
                    Text("نکات برجسته فنی تریلر (۳ فیلد تصویر):", fontSize = 12.sp, color = Color.Gray)
                    customTaglines.forEachIndexed { idx, tagline ->
                        OutlinedTextField(
                            value = tagline,
                            onValueChange = { viewModel.setTagline(idx, it) },
                            label = { Text("ویژگی فنی ${idx + 1}") },
                            modifier = Modifier.fillMaxWidth().testTag("tagline_input_$idx"),
                            shape = RoundedCornerShape(8.dp)
                        )
                    }
                }
            }
        }

        2 -> {
            // LONG CAPTION / COPYWRITING
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1D24)),
                border = BorderStroke(1.dp, Color(0xFF2E3440)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("متن کپشن ترغیب‌کننده فارسی", fontWeight = FontWeight.Bold, color = Color.White)

                        // Copy Button
                        IconButton(onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val clip = ClipData.newPlainText("Trailer Story Caption", generatedStory?.persianCaption ?: "")
                            clipboard.setPrimaryClip(clip)
                            Toast.makeText(context, "کپشن با موفقیت کپی شد! 📋", Toast.LENGTH_SHORT).show()
                        }) {
                            Icon(Icons.Default.ContentCopy, "Copy caption", tint = MaterialTheme.colorScheme.primary)
                        }
                    }

                    Text(
                        text = "این متن بر اساس سناریوی انتخاب شده شما نوشته شده است. با زدن دکمه کپی می‌توانید آن را به آسانی در کپشن اینستاگرام یا توضیحات واتساپ الصاق کنید:",
                        fontSize = 11.sp,
                        color = Color.LightGray,
                        lineHeight = 16.sp
                    )

                    val displayCaption = generatedStory?.persianCaption ?: ""
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF0F1115))
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp)
                    ) {
                        Text(
                            text = displayCaption,
                            fontSize = 12.sp,
                            color = Color(0xFFECEFF4),
                            lineHeight = 20.sp,
                            textAlign = TextAlign.Right,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    // Story Output Save and Share Buttons Row
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Save Image Action
        Button(
            onClick = onTriggerSave,
            modifier = Modifier
                .weight(1f)
                .height(52.dp)
                .testTag("btn_save_canvas"),
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF2E7D32),
                contentColor = Color.White
            )
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Default.Download, contentDescription = "Download")
                Spacer(modifier = Modifier.width(6.dp))
                Text("ذخیره تصویر طراحی", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }

        // Share Action
        OutlinedButton(
            onClick = {
                val sendIntent = Intent().apply {
                    action = Intent.ACTION_SEND
                    putExtra(Intent.EXTRA_TEXT, generatedStory?.persianCaption ?: "")
                    type = "text/plain"
                }
                val shareIntent = Intent.createChooser(sendIntent, "ارسال به شبکه‌های اجتماعی...")
                context.startActivity(shareIntent)
            },
            modifier = Modifier
                .weight(1f)
                .height(52.dp)
                .testTag("btn_share_story"),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Default.Share, contentDescription = "Share")
                Spacer(modifier = Modifier.width(6.dp))
                Text("ارسال کپشن و تصویر", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
    }

    Spacer(modifier = Modifier.height(30.dp))
}
