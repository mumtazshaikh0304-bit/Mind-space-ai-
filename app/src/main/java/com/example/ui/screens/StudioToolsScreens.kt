package com.example.ui.screens

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.FileShareUtils
import com.example.data.GroundedSource
import com.example.data.ImageExportFormat
import com.example.data.PhotoFilterPreset
import com.example.data.SUPPORTED_LANGUAGES
import com.example.ui.ChartStudioState
import com.example.ui.QuizStudioState
import com.example.ui.StudioTextState
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.BrandTeal
import com.example.ui.theme.BrandTealBright
import com.example.ui.theme.MindSpaceTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

// --- 3. VIDEO STUDIO ---

@Composable
fun VideoStudioScreen(
    state: StudioTextState,
    onRun: (String, String, Bitmap?) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var taskType by remember { mutableStateOf("Script & Hooks") }
    var prompt by remember { mutableStateOf("") }
    var framePhoto by remember { mutableStateOf<Bitmap?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { framePhoto = FileShareUtils.decodeScaledBitmap(context, uri) }
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        StudioScaffoldHeader("Video Studio", "Scripts, storyboards, frame analysis & summaries", onBack)
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StudioChipRow(
                items = listOf("Script & Hooks", "Storyboard", "Summarize Video", "YouTube Metadata", "Analyze Frame"),
                selected = taskType,
                onSelect = { taskType = it }
            )
            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                label = { Text("Video topic, transcript, URL, or question") },
                minLines = 3,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (framePhoto == null) "Video Frame" else "Frame Added")
                }
                Button(
                    onClick = { onRun(taskType, prompt, framePhoto) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Generate")
                }
            }
            StudioTextOutputCard(state = state, title = "Video Studio • $taskType")
        }
    }
}

// --- 4. STUDY MODE (Tutor + Interactive Structured JSON Quiz) ---

@Composable
fun StudyStudioScreen(
    studyState: StudioTextState,
    quizState: QuizStudioState,
    onSolve: (String, String, Bitmap?) -> Unit,
    onGenerateQuiz: (String, String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf("Homework Solver") }
    var subject by remember { mutableStateOf("Mathematics") }
    var input by remember { mutableStateOf("") }
    var difficulty by remember { mutableStateOf("Intermediate") }
    var photo by remember { mutableStateOf<Bitmap?>(null) }

    val selectedAnswers = remember(quizState) { mutableStateMapOf<Int, Int>() }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { photo = FileShareUtils.decodeScaledBitmap(context, uri) }
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        StudioScaffoldHeader("Study Mode", "Math, Science, Homework & AI Quiz Generator", onBack)
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StudioChipRow(
                items = listOf("Homework Solver", "AI Quiz"),
                selected = mode,
                onSelect = { mode = it }
            )
            if (mode == "Homework Solver") {
                StudioChipRow(
                    items = listOf("Mathematics", "Physics", "Chemistry", "Biology", "Computer Science"),
                    selected = subject,
                    onSelect = { subject = it }
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("Paste question or equation") },
                    minLines = 3,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (photo == null) "Snap/Pick" else "Photo Ready")
                    }
                    Button(onClick = { onSolve(subject, input, photo) }, modifier = Modifier.weight(1f)) {
                        Text("Solve Step-by-Step")
                    }
                }
                StudioTextOutputCard(state = studyState, title = "$subject Solution")
            } else {
                StudioChipRow(
                    items = listOf("Beginner", "Intermediate", "Exam Pro"),
                    selected = difficulty,
                    onSelect = { difficulty = it }
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("Quiz topic (e.g. Newton's Laws, Photosynthesis)") },
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { onGenerateQuiz(input, difficulty) },
                    modifier = Modifier.fillMaxWidth().testTag("generate_quiz_button")
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Generate 5-Question Quiz")
                }

                when (quizState) {
                    QuizStudioState.Idle -> {}
                    QuizStudioState.Loading -> {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Building quiz...")
                        }
                    }
                    is QuizStudioState.Error -> {
                        Text(quizState.message, color = MaterialTheme.colorScheme.error)
                    }
                    is QuizStudioState.Success -> {
                        val score = quizState.questions.indices.count { selectedAnswers[it] == quizState.questions[it].correctIndex }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Score: $score / ${quizState.questions.size} • ${quizState.topic}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                        quizState.questions.forEachIndexed { qIdx, q ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MindSpaceTokens.colors.subtleBorder, RoundedCornerShape(18.dp))
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("${qIdx + 1}. ${q.question}", style = MaterialTheme.typography.titleMedium)
                                    q.options.forEachIndexed { oIdx, option ->
                                        val picked = selectedAnswers[qIdx]
                                        val isChosen = picked == oIdx
                                        val isCorrect = oIdx == q.correctIndex
                                        val bg = when {
                                            picked == null -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                            isCorrect -> AccentEmerald.copy(alpha = 0.22f)
                                            isChosen -> MaterialTheme.colorScheme.errorContainer
                                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = bg,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { selectedAnswers[qIdx] = oIdx }
                                        ) {
                                            Text(
                                                text = option,
                                                style = MaterialTheme.typography.bodyMedium,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                            )
                                        }
                                    }
                                    if (selectedAnswers.containsKey(qIdx) && q.explanation.isNotBlank()) {
                                        Text(
                                            text = "Explanation: ${q.explanation}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// --- 5. WRITING STUDIO ---

@Composable
fun WritingStudioScreen(
    state: StudioTextState,
    defaultLanguage: String,
    onRun: (String, String, String, String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var format by remember { mutableStateOf("Professional Email") }
    var tone by remember { mutableStateOf("Professional") }
    var language by remember { mutableStateOf(if (defaultLanguage == "Auto") "English" else defaultLanguage) }
    var prompt by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        StudioScaffoldHeader("Writing Studio", "Emails, Essays, Ads, Translator & Grammar", onBack)
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StudioChipRow(
                items = listOf("Professional Email", "Essay", "YouTube Description", "Social Caption", "Business Ad", "Translate", "Grammar Fix"),
                selected = format,
                onSelect = { format = it }
            )
            StudioChipRow(
                items = listOf("Professional", "Friendly", "Persuasive", "Creative", "Concise"),
                selected = tone,
                onSelect = { tone = it }
            )
            StudioChipRow(
                items = SUPPORTED_LANGUAGES.filter { it != "Auto" },
                selected = language,
                onSelect = { language = it }
            )
            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                label = { Text("Enter topic or text to rewrite/translate") },
                minLines = 3,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = { onRun(format, tone, language, prompt) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Write with AI")
            }
            StudioTextOutputCard(state = state, title = "$format ($language)")
        }
    }
}

// --- 6. RESEARCH & SEARCH ASSISTANT (With Live Web Search Grounding) ---

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ResearchStudioScreen(
    state: StudioTextState,
    sources: List<GroundedSource> = emptyList(),
    searchQueries: List<String> = emptyList(),
    onRun: (String, String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var mode by remember { mutableStateOf("Deep Research") }
    var query by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        StudioScaffoldHeader("Research & Search", "Live web search, briefings & clickable sources", onBack)
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StudioChipRow(
                items = listOf("Deep Research", "Live News Search", "Summarize Article", "Compare Topics", "Fact Breakdown"),
                selected = mode,
                onSelect = { mode = it }
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Research question, latest topic, or article text") },
                minLines = 3,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("research_query_input")
            )
            Button(
                onClick = { onRun(mode, query) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("research_run_button")
            ) {
                Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Search & Build Briefing")
            }

            if (sources.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = AccentEmerald.copy(alpha = 0.14f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, AccentEmerald.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Public,
                                contentDescription = null,
                                tint = AccentEmerald,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Live Web Search • ${sources.size} Source${if (sources.size == 1) "" else "s"}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (searchQueries.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                searchQueries.distinct().take(4).forEach { sq ->
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.surface
                                    ) {
                                        Text(
                                            text = sq,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            sources.forEach { src ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier
                                        .border(1.dp, MindSpaceTokens.colors.subtleBorder, RoundedCornerShape(12.dp))
                                        .clickable { FileShareUtils.openUrl(context, src.url) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = src.title.ifBlank { src.url }.take(28),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Icon(
                                            Icons.AutoMirrored.Rounded.OpenInNew,
                                            contentDescription = "Open source link",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            StudioTextOutputCard(state = state, title = mode)
        }
    }
}

// --- 7. DOCUMENT & PHOTO ASSISTANT (PDF, DOCX, XLSX, PPTX & Images) ---

@Composable
fun DocsStudioScreen(
    state: StudioTextState,
    onRun: (String, String, String, Bitmap?, List<Bitmap>) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var fileName by remember { mutableStateOf("No file attached yet") }
    var docText by remember { mutableStateOf("") }
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var pdfPages by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var pageCount by remember { mutableIntStateOf(0) }
    var question by remember { mutableStateOf("") }
    var isParsing by remember { mutableStateOf(false) }

    val docFormatBadge = remember(fileName, photo) {
        val lower = fileName.lowercase()
        when {
            photo != null -> "IMAGE"
            lower.endsWith(".pdf") -> "PDF"
            lower.endsWith(".docx") -> "DOCX"
            lower.endsWith(".xlsx") -> "XLSX"
            lower.endsWith(".pptx") -> "PPTX"
            lower.endsWith(".csv") -> "CSV"
            lower.endsWith(".json") -> "JSON"
            lower.endsWith(".txt") || lower.endsWith(".md") -> "TXT"
            fileName == "No file attached yet" -> ""
            else -> "FILE"
        }
    }

    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                isParsing = true
                val parsed = FileShareUtils.parseDocument(context, uri)
                fileName = parsed.fileName
                docText = parsed.extractedText
                pdfPages = parsed.previewPages
                pageCount = parsed.pageCount
                photo = null
                isParsing = false
            }
        }
    }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                photo = FileShareUtils.decodeScaledBitmap(context, uri)
                fileName = "Selected photo"
                docText = ""
                pdfPages = emptyList()
                pageCount = 0
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        StudioScaffoldHeader("Document & Photo AI", "PDF, Word, Excel, PowerPoint & Photos", onBack)
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { docPicker.launch(arrayOf("*/*")) },
                    modifier = Modifier.weight(1f).testTag("docs_pick_file_button")
                ) {
                    Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pick File")
                }
                OutlinedButton(
                    onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.weight(1f).testTag("docs_pick_photo_button")
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pick Photo")
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isParsing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        }
                        if (docFormatBadge.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primary
                            ) {
                                Text(
                                    text = docFormatBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = if (isParsing) "Reading document..." else fileName,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (pdfPages.isNotEmpty()) {
                        Text(
                            text = "Rendered ${pdfPages.size} of $pageCount PDF page(s) for AI Vision reading",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pdfPages.forEachIndexed { idx, bmp ->
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "PDF page ${idx + 1}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(width = 64.dp, height = 84.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .border(1.dp, MindSpaceTokens.colors.subtleBorder, RoundedCornerShape(8.dp))
                                )
                            }
                        }
                    } else if (docText.isNotBlank() && docFormatBadge != "IMAGE") {
                        Text(
                            text = "Extracted ${docText.length} characters ready for analysis",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            OutlinedTextField(
                value = question,
                onValueChange = { question = it },
                label = { Text("Ask a question (or leave blank to summarize)") },
                minLines = 2,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = { onRun(fileName, docText, question, photo, pdfPages) },
                enabled = !isParsing,
                modifier = Modifier.fillMaxWidth().testTag("docs_analyze_button")
            ) {
                Text("Analyze with AI")
            }

            StudioTextOutputCard(state = state, title = "Document Analysis")
        }
    }
}

// --- 8. SMART TOOLS (AI Charts + Calculator + Free Photo/Image & Text Converter) ---

@Composable
fun ToolsStudioScreen(
    chartState: ChartStudioState,
    onGenerateChart: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var tab by remember { mutableStateOf("AI Charts") }
    var expr by remember { mutableStateOf("") }
    var calcResult by remember { mutableStateOf("0") }
    var chartPrompt by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        StudioScaffoldHeader("Smart Tools", "Charts, Converter, Photo Editor & Calculator", onBack)
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StudioChipRow(
                items = listOf("AI Charts", "Converter", "Calculator"),
                selected = tab,
                onSelect = { tab = it }
            )

            when (tab) {
                "Converter" -> ConverterToolSection()
                "Calculator" -> {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MindSpaceTokens.colors.subtleBorder, RoundedCornerShape(22.dp))
                    ) {
                        Column(modifier = Modifier.padding(18.dp), horizontalAlignment = Alignment.End) {
                            Text(
                                text = expr.ifBlank { "0" },
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.End
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = calcResult,
                                style = MaterialTheme.typography.displayMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    val rows = listOf(
                        listOf("C", "(", ")", "÷"),
                        listOf("7", "8", "9", "×"),
                        listOf("4", "5", "6", "-"),
                        listOf("1", "2", "3", "+"),
                        listOf("0", ".", "⌫", "=")
                    )
                    rows.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            row.forEach { key ->
                                val isOp = key in listOf("÷", "×", "-", "+", "=")
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (key == "=") MaterialTheme.colorScheme.primary
                                    else if (isOp) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surface,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(58.dp)
                                        .border(1.dp, MindSpaceTokens.colors.subtleBorder, RoundedCornerShape(16.dp))
                                        .clickable {
                                            when (key) {
                                                "C" -> {
                                                    expr = ""
                                                    calcResult = "0"
                                                }
                                                "⌫" -> expr = expr.dropLast(1)
                                                "=" -> calcResult = evalSimpleExpression(expr)
                                                else -> expr += key
                                            }
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = key,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = if (key == "=") MaterialTheme.colorScheme.onPrimary
                                            else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    OutlinedTextField(
                        value = chartPrompt,
                        onValueChange = { chartPrompt = it },
                        label = { Text("Describe data to visualize") },
                        placeholder = { Text("Monthly revenue Q1: Jan 12k, Feb 18k, Mar 24k, Apr 21k") },
                        minLines = 3,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(onClick = { onGenerateChart(chartPrompt) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Generate Chart")
                    }

                    when (chartState) {
                        ChartStudioState.Idle -> {}
                        ChartStudioState.Loading -> {
                            Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                        is ChartStudioState.Error -> Text(chartState.message, color = MaterialTheme.colorScheme.error)
                        is ChartStudioState.Success -> {
                            val chart = chartState.chart
                            val maxVal = chart.values.maxOfOrNull { abs(it) }?.coerceAtLeast(1.0) ?: 1.0
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MindSpaceTokens.colors.subtleBorder, RoundedCornerShape(22.dp))
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(chart.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    if (chart.summary.isNotBlank()) {
                                        Text(
                                            chart.summary,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Canvas(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(190.dp)
                                            .padding(top = 8.dp)
                                    ) {
                                        val count = chart.values.size.coerceAtLeast(1)
                                        val slot = size.width / count
                                        val barW = slot * 0.56f
                                        chart.values.forEachIndexed { idx, v ->
                                            val h = ((abs(v) / maxVal) * (size.height * 0.85f)).toFloat()
                                            val left = idx * slot + (slot - barW) / 2f
                                            drawRoundRect(
                                                brush = Brush.verticalGradient(listOf(BrandTealBright, BrandTeal)),
                                                topLeft = Offset(left, size.height - h),
                                                size = Size(barW, h),
                                                cornerRadius = CornerRadius(12f, 12f)
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceEvenly
                                    ) {
                                        chart.labels.forEachIndexed { i, lbl ->
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(
                                                    text = lbl.take(8),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = chart.values.getOrNull(i)?.let { if (it % 1.0 == 0.0) it.toInt().toString() else String.format("%.1f", it) }.orEmpty(),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConverterToolSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // --- Free On-Device Image Converter & Quick Photo Editor ---
    var sourcePhoto by remember { mutableStateOf<Bitmap?>(null) }
    var exportFormat by remember { mutableStateOf(ImageExportFormat.JPEG) }
    var filterPreset by remember { mutableStateOf(PhotoFilterPreset.NONE) }
    var resizeChoice by remember { mutableStateOf("Original") }
    var rotationDegrees by remember { mutableIntStateOf(0) }
    var quality by remember { mutableFloatStateOf(90f) }

    val maxDim = when (resizeChoice) {
        "1024px" -> 1024
        "512px" -> 512
        else -> null
    }

    val previewBitmap = remember(sourcePhoto, filterPreset, rotationDegrees, maxDim) {
        sourcePhoto?.let { FileShareUtils.applyPhotoTransform(it, filterPreset, rotationDegrees, maxDim) }
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                sourcePhoto = FileShareUtils.decodeScaledBitmap(context, uri, maxDim = 1600)
                rotationDegrees = 0
                filterPreset = PhotoFilterPreset.NONE
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MindSpaceTokens.colors.subtleBorder, RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Image Converter & Photo Studio (Free Offline)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.weight(1f).testTag("converter_pick_photo_button")
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (sourcePhoto == null) "Pick Photo" else "Change")
                }
                OutlinedButton(
                    onClick = { rotationDegrees = (rotationDegrees + 90) % 360 },
                    enabled = sourcePhoto != null
                ) {
                    Icon(Icons.AutoMirrored.Rounded.RotateRight, contentDescription = "Rotate 90 degrees", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("90°")
                }
            }

            if (previewBitmap != null) {
                Image(
                    bitmap = previewBitmap.asImageBitmap(),
                    contentDescription = "Edited photo preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                )
                Text(
                    text = "Size: ${previewBitmap.width}×${previewBitmap.height}px • Angle: ${rotationDegrees}°",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text("Format", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            StudioChipRow(
                items = ImageExportFormat.entries.map { it.label },
                selected = exportFormat.label,
                onSelect = { lbl -> exportFormat = ImageExportFormat.entries.first { it.label == lbl } }
            )

            Text("Filter", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            StudioChipRow(
                items = PhotoFilterPreset.entries.map { it.label },
                selected = filterPreset.label,
                onSelect = { lbl -> filterPreset = PhotoFilterPreset.entries.first { it.label == lbl } }
            )

            Text("Resize", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            StudioChipRow(
                items = listOf("Original", "1024px", "512px"),
                selected = resizeChoice,
                onSelect = { resizeChoice = it }
            )

            if (exportFormat != ImageExportFormat.PNG) {
                Column {
                    Text(
                        text = "Quality: ${quality.toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = quality,
                        onValueChange = { quality = it },
                        valueRange = 20f..100f
                    )
                }
            }

            Button(
                onClick = {
                    val bmp = previewBitmap ?: return@Button
                    scope.launch {
                        val res = FileShareUtils.saveBitmapToGallery(
                            context = context,
                            bitmap = bmp,
                            displayName = "mindspace_edit",
                            format = exportFormat,
                            quality = quality.toInt()
                        )
                        Toast.makeText(
                            context,
                            if (res.isSuccess) "Saved ${exportFormat.label} to Pictures/MindSpaceAi" else "Save failed",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                },
                enabled = previewBitmap != null,
                modifier = Modifier.fillMaxWidth().testTag("converter_save_image_button")
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Save ${exportFormat.label} to Gallery")
            }
        }
    }

    // --- Free Text / Data Format Converter ---
    var textMode by remember { mutableStateOf("CSV → JSON") }
    var textInput by remember { mutableStateOf("") }
    var textOutput by remember { mutableStateOf("") }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MindSpaceTokens.colors.subtleBorder, RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Text & Data Format Converter",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            StudioChipRow(
                items = listOf("CSV → JSON", "Markdown → HTML", "JSON Pretty", "UPPERCASE", "lowercase", "Title Case"),
                selected = textMode,
                onSelect = { textMode = it }
            )
            OutlinedTextField(
                value = textInput,
                onValueChange = { textInput = it },
                label = { Text("Paste text, CSV, JSON, or Markdown") },
                minLines = 3,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = { textOutput = FileShareUtils.convertTextFormat(textInput, textMode) },
                enabled = textInput.isNotBlank(),
                modifier = Modifier.fillMaxWidth().testTag("converter_run_text_button")
            ) {
                Text("Convert Now")
            }

            if (textOutput.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(text = textOutput, style = MaterialTheme.typography.bodySmall)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { FileShareUtils.copyToClipboard(context, textMode, textOutput) }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy converted text", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { FileShareUtils.shareText(context, textMode, textOutput) }) {
                                Icon(Icons.Rounded.Share, contentDescription = "Share converted text", modifier = Modifier.size(18.dp))
                            }
                            OutlinedButton(
                                onClick = {
                                    val (ext, mime) = when (textMode) {
                                        "CSV → JSON", "JSON Pretty" -> "json" to "application/json"
                                        "Markdown → HTML" -> "html" to "text/html"
                                        else -> "txt" to "text/plain"
                                    }
                                    scope.launch {
                                        val res = withContext(Dispatchers.IO) {
                                            FileShareUtils.saveTextToDownloads(
                                                context = context,
                                                fileName = "converted_${System.currentTimeMillis()}.$ext",
                                                mimeType = mime,
                                                content = textOutput
                                            )
                                        }
                                        Toast.makeText(
                                            context,
                                            res.getOrElse { "Save failed" },
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save to Downloads")
                            }
                        }
                    }
                }
            }
        }
    }
}

private class SimpleExprParser(private val clean: String) {
    private var idx = 0

    fun parse(): Double = parseExpr()

    private fun parseExpr(): Double {
        var x = parseTerm()
        while (idx < clean.length) {
            when (clean[idx]) {
                '+' -> { idx++; x += parseTerm() }
                '-' -> { idx++; x -= parseTerm() }
                else -> return x
            }
        }
        return x
    }

    private fun parseTerm(): Double {
        var x = parseFactor()
        while (idx < clean.length) {
            when (clean[idx]) {
                '*' -> { idx++; x *= parseFactor() }
                '/' -> { idx++; val d = parseFactor(); x = if (d != 0.0) x / d else Double.NaN }
                else -> return x
            }
        }
        return x
    }

    private fun parseFactor(): Double {
        if (idx < clean.length && clean[idx] == '+') { idx++; return parseFactor() }
        if (idx < clean.length && clean[idx] == '-') { idx++; return -parseFactor() }
        val start = idx
        return if (idx < clean.length && clean[idx] == '(') {
            idx++
            val x = parseExpr()
            if (idx < clean.length && clean[idx] == ')') idx++
            x
        } else {
            while (idx < clean.length && (clean[idx].isDigit() || clean[idx] == '.')) idx++
            clean.substring(start, idx).toDouble()
        }
    }
}

private fun evalSimpleExpression(raw: String): String {
    val clean = raw.replace("×", "*").replace("÷", "/").replace(" ", "")
    if (clean.isBlank()) return "0"
    return try {
        val res = SimpleExprParser(clean).parse()
        if (res.isNaN() || res.isInfinite()) "Error"
        else if (res % 1.0 == 0.0) res.toLong().toString()
        else String.format("%.4f", res).trimEnd('0').trimEnd('.')
    } catch (_: Exception) {
        "Error"
    }
}
