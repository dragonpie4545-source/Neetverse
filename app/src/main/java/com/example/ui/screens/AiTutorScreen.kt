package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.os.Build
import android.provider.MediaStore
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.AsyncState
import com.example.data.model.NeetSubject
import com.example.data.model.QuestionItem
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.GlassCard
import com.example.ui.components.PillBadge
import com.example.ui.theme.NeetverseTheme
import com.example.viewmodel.AiStreamState
import com.example.viewmodel.AiTutorViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiTutorScreen(
    viewModel: AiTutorViewModel,
    messagesState: AsyncState<List<com.example.data.model.AiMessage>>,
    language: String,
    mode: String,
    draft: String,
    attachedImage: Bitmap?,
    streamState: AiStreamState,
    generatedMcqs: List<QuestionItem>,
    mcqLoading: Boolean,
    mcqError: String?,
    onSaveMcqsToBank: (List<QuestionItem>) -> Unit,
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    var showMcqSheet by remember { mutableStateOf(false) }

    val messages = (messagesState as? AsyncState.Success)?.data.orEmpty()
    val isBusy = streamState is AiStreamState.Loading || streamState is AiStreamState.Streaming

    // Zero-permission Android Photo Picker
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            try {
                val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val source = ImageDecoder.createSource(context.contentResolver, uri)
                    ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                        decoder.isMutableRequired = true
                    }
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
                viewModel.setAttachedImage(bmp)
            } catch (_: Exception) {
                viewModel.setAttachedImage(null)
            }
        }
    }

    // Optional Camera capture (runtime permission)
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview(),
    ) { bmp ->
        if (bmp != null) viewModel.setAttachedImage(bmp)
    }
    val cameraPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) cameraLauncher.launch(null)
    }

    // Voice dictation via system SpeechRecognizer
    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val matches = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val text = matches?.firstOrNull()
            if (!text.isNullOrBlank()) viewModel.appendVoiceTranscript(text)
        }
    }
    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Ask your NEET doubt by voice...")
            }
            try {
                speechLauncher.launch(intent)
            } catch (_: Exception) {}
        }
    }

    LaunchedEffect(messages.size, streamState) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem((messages.size).coerceAtLeast(0))
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header + Language Toggle + MCQ Generator Trigger
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("AI NEET Mentor", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            "Powered by Gemini • Hinglish, Numericals & Vision",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Row {
                        IconButton(onClick = { showMcqSheet = true }, modifier = Modifier.testTag("ai_open_mcq_gen_button")) {
                            Icon(Icons.Filled.Quiz, contentDescription = "Generate practice MCQs", tint = MaterialTheme.colorScheme.secondary)
                        }
                        if (messages.isNotEmpty()) {
                            IconButton(onClick = { viewModel.clearChatHistory() }) {
                                Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear chat history")
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = language == "hinglish",
                        onClick = { viewModel.setLanguage("hinglish") },
                        label = { Text("Hinglish") },
                    )
                    FilterChip(
                        selected = language == "english",
                        onClick = { viewModel.setLanguage("english") },
                        label = { Text("English") },
                    )
                    FilterChip(
                        selected = false,
                        onClick = { showMcqSheet = true },
                        label = { Text("Generate MCQs") },
                        leadingIcon = { Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    )
                }
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(viewModel.tutorModes) { m ->
                        FilterChip(
                            selected = mode == m,
                            onClick = { viewModel.setMode(m) },
                            label = { Text(m) },
                        )
                    }
                }
            }
        }

        // Messages List
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (messages.isEmpty() && streamState is AiStreamState.Idle) {
                item {
                    EmptyStateCard(
                        title = "Ask Any NEET Doubt",
                        message = "Get simple Hinglish concepts, step-by-step Physics numericals, Chemistry mechanisms, Biology diagrams, or upload a question photo.",
                        icon = Icons.Filled.AutoAwesome,
                    )
                }
                item {
                    val starterPrompts = listOf(
                        "Physics Numerical" to "A ball is projected at 30° with speed 20 m/s. Find max height and range step by step.",
                        "Chemistry Mechanism" to "Explain SN1 vs SN2 mechanism with reactivity order and stereochemistry in simple Hinglish.",
                        "Biology Diagram" to "Give a quick flow diagram of Lac Operon ON vs OFF and high-yield NCERT lines.",
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        starterPrompts.forEach { (chipMode, prompt) ->
                            GlassCard(onClick = { viewModel.prefillAndSend(prompt, chipMode) }) {
                                PillBadge(text = chipMode, color = MaterialTheme.colorScheme.secondary)
                                Spacer(Modifier.height(4.dp))
                                Text(prompt, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            items(messages, key = { it.id }) { msg ->
                val isUser = msg.role == "user"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
                ) {
                    Surface(
                        modifier = Modifier.widthIn(max = 320.dp),
                        shape = RoundedCornerShape(
                            topStart = 18.dp,
                            topEnd = 18.dp,
                            bottomStart = if (isUser) 18.dp else 4.dp,
                            bottomEnd = if (isUser) 4.dp else 18.dp,
                        ),
                        color = if (isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(
                            1.dp,
                            if (isUser) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                            else MaterialTheme.colorScheme.outlineVariant,
                        ),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                PillBadge(
                                    text = if (isUser) msg.mode else "AI Mentor • ${msg.language.replaceFirstChar { it.uppercase() }}",
                                    color = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                )
                                if (msg.hasImage) {
                                    PillBadge(text = "Image", color = NeetverseTheme.colors.cyanGlow)
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = msg.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            if (streamState is AiStreamState.Loading) {
                item {
                    GlassCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text("Thinking with NCERT concepts...", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            } else if (streamState is AiStreamState.Streaming) {
                item {
                    GlassCard(borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)) {
                        PillBadge(text = "Streaming...", color = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.height(6.dp))
                        Text(streamState.partialText, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            } else if (streamState is AiStreamState.Error) {
                item {
                    ErrorBanner(message = streamState.message, onDismiss = { viewModel.clearError() })
                }
            }
        }

        // Composer Bar
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
        ) {
            Column(modifier = Modifier.padding(10.dp)) {
                attachedImage?.let { bmp ->
                    Box(modifier = Modifier.padding(bottom = 8.dp)) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Attached question photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(76.dp)
                                .clip(RoundedCornerShape(12.dp)),
                        )
                        IconButton(
                            onClick = { viewModel.setAttachedImage(null) },
                            modifier = Modifier.align(Alignment.TopEnd),
                        ) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Remove image",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.testTag("ai_pick_image_button"),
                    ) {
                        Icon(Icons.Filled.AddPhotoAlternate, contentDescription = "Upload question image")
                    }
                    IconButton(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                            if (granted) cameraLauncher.launch(null)
                            else cameraPermLauncher.launch(Manifest.permission.CAMERA)
                        },
                    ) {
                        Icon(Icons.Filled.CameraAlt, contentDescription = "Capture question photo")
                    }
                    IconButton(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                }
                                try {
                                    speechLauncher.launch(intent)
                                } catch (_: Exception) {}
                            } else {
                                micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                    ) {
                        Icon(Icons.Filled.Mic, contentDescription = "Voice doubt input")
                    }
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { viewModel.updateDraft(it) },
                        placeholder = {
                            Text(if (language == "hinglish") "Apna doubt poochho..." else "Ask your NEET doubt...")
                        },
                        maxLines = 3,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ai_doubt_input"),
                    )
                    IconButton(
                        onClick = { viewModel.sendDoubt() },
                        enabled = !isBusy && (draft.isNotBlank() || attachedImage != null),
                        modifier = Modifier.testTag("ai_send_button"),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send doubt",
                            tint = if (!isBusy && (draft.isNotBlank() || attachedImage != null)) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    if (showMcqSheet) {
        ModalBottomSheet(onDismissRequest = { showMcqSheet = false }) {
            AiMcqGeneratorSheet(
                loading = mcqLoading,
                error = mcqError,
                generatedMcqs = generatedMcqs,
                onGenerate = { topic, subj, diff, count ->
                    viewModel.generatePracticeMcqs(topic, subj, diff, count)
                },
                onSaveToBank = {
                    onSaveMcqsToBank(generatedMcqs)
                    showMcqSheet = false
                },
            )
        }
    }
}

@Composable
private fun AiMcqGeneratorSheet(
    loading: Boolean,
    error: String?,
    generatedMcqs: List<QuestionItem>,
    onGenerate: (String, NeetSubject, String, Int) -> Unit,
    onSaveToBank: () -> Unit,
) {
    var topic by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf(NeetSubject.PHYSICS) }
    var difficulty by remember { mutableStateOf("Medium") }
    var count by remember { mutableIntStateOf(3) }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text("Generate AI Practice MCQs", style = MaterialTheme.typography.headlineMedium)
            Text(
                "All generated questions are clearly labeled as AI-Generated Practice (never PYQs).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            OutlinedTextField(
                value = topic,
                onValueChange = { topic = it },
                label = { Text("Chapter or topic (e.g. Projectile Motion)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(NeetSubject.entries) { s ->
                    FilterChip(selected = subject == s, onClick = { subject = s }, label = { Text(s.displayName) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Easy", "Medium", "Hard").forEach { d ->
                    FilterChip(selected = difficulty == d, onClick = { difficulty = d }, label = { Text(d) })
                }
            }
        }
        item {
            Button(
                onClick = { onGenerate(topic, subject, difficulty, count) },
                enabled = !loading && topic.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (loading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(Modifier.width(8.dp))
                    Text("Generating...")
                } else {
                    Text("Generate $count MCQs")
                }
            }
        }
        error?.let { err -> item { ErrorBanner(message = err) } }
        if (generatedMcqs.isNotEmpty()) {
            item {
                OutlinedButton(onClick = onSaveToBank, modifier = Modifier.fillMaxWidth()) {
                    Text("Save All ${generatedMcqs.size} to Question Bank")
                }
            }
            items(generatedMcqs, key = { it.id }) { q ->
                GlassCard {
                    PillBadge(text = q.sourceBadge, color = NeetverseTheme.colors.cyanGlow)
                    Spacer(Modifier.height(4.dp))
                    Text(q.stem, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(4.dp))
                    Text("Ans: ${'A' + q.correctIndex}. ${q.options[q.correctIndex]}", style = MaterialTheme.typography.bodySmall, color = NeetverseTheme.colors.success)
                    Text(q.solution, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
