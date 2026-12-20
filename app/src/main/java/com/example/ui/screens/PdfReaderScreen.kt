package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.speech.tts.TextToSpeech
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.NavigateBefore
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.PdfBookOpener
import com.example.core.PdfBookSession
import com.example.data.model.BookAnnotation
import com.example.data.model.BookLibraryItem
import com.example.data.model.BookPassCatalog
import com.example.data.model.HighlightColor
import com.example.data.model.InkStroke
import com.example.data.model.InkStrokeCodec
import com.example.data.model.NeetSubject
import com.example.data.model.QuestionItem
import com.example.data.model.ReadingTheme
import com.example.ui.components.GlassCard
import com.example.ui.components.PillBadge
import com.example.ui.theme.NeetverseTheme
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.hypot

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfReaderScreen(
    book: BookLibraryItem,
    annotationsForBook: List<BookAnnotation>,
    aiLoading: Boolean,
    aiAnswer: String?,
    aiError: String?,
    aiMcqs: List<QuestionItem>,
    onBack: () -> Unit,
    onRelinkPdf: (String) -> Unit,
    onSaveProgress: (page: Int, totalPages: Int, addSeconds: Int) -> Unit,
    onSaveAnnotation: (chapter: String, page: Int, kind: String, color: String, excerpt: String, note: String, strokeJson: String, existingId: String?) -> Unit,
    onDeleteAnnotation: (String) -> Unit,
    onAskAi: (excerpt: String, prompt: String, lang: String) -> Unit,
    onGenerateMcqs: (subject: NeetSubject, topic: String) -> Unit,
    onSaveMcqsToBank: (List<QuestionItem>) -> Unit,
    onSaveFlashcard: (front: String, back: String) -> Unit,
    onClearAi: () -> Unit,
) {
    val context = LocalContext.current
    BackHandler {
        onBack()
    }

    var session by remember { mutableStateOf<PdfBookSession?>(null) }
    var openError by remember { mutableStateOf<String?>(null) }
    var pageIndex by remember(book.id) { mutableIntStateOf(book.lastPage.coerceAtLeast(0)) }
    var totalPages by remember(book.id) { mutableIntStateOf(book.totalPages) }
    var pageBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var rendering by remember { mutableStateOf(false) }

    var readingTheme by remember { mutableStateOf(ReadingTheme.LIGHT) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var focusMode by remember { mutableStateOf(false) }
    var drawMode by remember { mutableStateOf(false) }
    var eraserMode by remember { mutableStateOf(false) }
    var activeColor by remember { mutableStateOf(HighlightColor.YELLOW) }
    var showNoteDialog by remember { mutableStateOf(false) }
    var showAiSheet by remember { mutableStateOf(false) }

    // Ink strokes with undo/redo stacks for current page
    val pageDrawingRecord = remember(annotationsForBook, pageIndex) {
        annotationsForBook.firstOrNull { it.pageNumber == pageIndex && it.kind == "drawing" }
    }
    val strokes = remember(pageIndex, pageDrawingRecord?.id) {
        mutableStateListOf<InkStroke>().apply {
            addAll(InkStrokeCodec.decode(pageDrawingRecord?.strokeDataJson.orEmpty()))
        }
    }
    val redoStack = remember(pageIndex) { mutableStateListOf<InkStroke>() }
    val currentDragPoints = remember { mutableStateListOf<Pair<Float, Float>>() }

    val pageBookmark = remember(annotationsForBook, pageIndex) {
        annotationsForBook.firstOrNull { it.pageNumber == pageIndex && it.kind == "bookmark" }
    }

    // TTS instance for Read Aloud
    var ttsReady by remember { mutableStateOf(false) }
    var speaking by remember { mutableStateOf(false) }
    val tts = remember {
        TextToSpeech(context) { status ->
            ttsReady = (status == TextToSpeech.SUCCESS)
        }.apply {
            language = Locale("en", "IN")
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            tts.stop()
            tts.shutdown()
            session?.close()
        }
    }

    // Reading time tracker (persists every 30s)
    var sessionElapsedSec by remember { mutableIntStateOf(0) }
    LaunchedEffect(book.id) {
        while (true) {
            delay(1000L)
            sessionElapsedSec++
            if (sessionElapsedSec % 30 == 0) {
                onSaveProgress(pageIndex, totalPages, 30)
            }
        }
    }

    // Open PDF safely via native PdfRenderer
    LaunchedEffect(book.localUri) {
        session?.close()
        session = null
        openError = null
        if (book.localUri.isBlank()) {
            openError = "No PDF file is linked yet. Tap 'Link PDF' to open your study PDF."
            return@LaunchedEffect
        }
        PdfBookOpener.openFromUri(context, book.localUri)
            .onSuccess { s ->
                session = s
                totalPages = s.pageCount
                pageIndex = pageIndex.coerceIn(0, (s.pageCount - 1).coerceAtLeast(0))
            }
            .onFailure { err ->
                openError = err.message ?: "Unable to open PDF."
            }
    }

    // Render current page bitmap
    LaunchedEffect(session, pageIndex) {
        val activeSession = session ?: return@LaunchedEffect
        rendering = true
        activeSession.renderPage(pageIndex, 1280)
            .onSuccess { bmp -> pageBitmap = bmp }
            .onFailure { openError = it.message ?: "Could not render page." }
        rendering = false
        onSaveProgress(pageIndex, totalPages, 0)
    }

    val pdfRelinkLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            onRelinkPdf(uri.toString())
        }
    }

    // Theme color filter for real Dark / Light / Sepia PDF reading
    val pageColorFilter = remember(readingTheme) {
        when (readingTheme) {
            ReadingTheme.LIGHT -> null
            ReadingTheme.DARK -> ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        -0.9f, 0f, 0f, 0f, 235f,
                        0f, -0.9f, 0f, 0f, 238f,
                        0f, 0f, -0.85f, 0f, 245f,
                        0f, 0f, 0f, 1f, 0f,
                    )
                )
            )
            ReadingTheme.SEPIA -> ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        0.96f, 0f, 0f, 0f, 10f,
                        0f, 0.90f, 0f, 0f, 4f,
                        0f, 0f, 0.74f, 0f, 0f,
                        0f, 0f, 0f, 1f, 0f,
                    )
                )
            )
        }
    }

    val readerBg = when (readingTheme) {
        ReadingTheme.DARK -> Color(0xFF0A0E17)
        ReadingTheme.SEPIA -> Color(0xFFF3E5C8)
        ReadingTheme.LIGHT -> Color(0xFFE2E8F0)
    }

    Column(modifier = Modifier.fillMaxSize().background(readerBg)) {
        // Top Toolbar (hidden in Focus Mode)
        if (!focusMode) {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("reader_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(book.title, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                        Text(
                            "Page ${pageIndex + 1}/${totalPages.coerceAtLeast(1)} • ${readingTheme.label} • ${sessionElapsedSec / 60}m",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = {
                        readingTheme = when (readingTheme) {
                            ReadingTheme.LIGHT -> ReadingTheme.SEPIA
                            ReadingTheme.SEPIA -> ReadingTheme.DARK
                            ReadingTheme.DARK -> ReadingTheme.LIGHT
                        }
                    }) {
                        Icon(Icons.Filled.DarkMode, contentDescription = "Switch reading theme")
                    }
                    IconButton(onClick = {
                        if (pageBookmark != null) onDeleteAnnotation(pageBookmark.id)
                        else onSaveAnnotation(book.title, pageIndex, "bookmark", "yellow", "Bookmarked page ${pageIndex + 1}", "", "", null)
                    }) {
                        Icon(
                            if (pageBookmark != null) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                            contentDescription = "Bookmark page",
                            tint = if (pageBookmark != null) NeetverseTheme.colors.warning else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    IconButton(onClick = { showAiSheet = true }, modifier = Modifier.testTag("reader_ask_ai_button")) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = "Ask AI about page", tint = MaterialTheme.colorScheme.secondary)
                    }
                    IconButton(onClick = { focusMode = true }) {
                        Icon(Icons.Filled.Fullscreen, contentDescription = "Focus reading mode")
                    }
                }
            }
        }

        // Main PDF Viewing + Ink Canvas Area
        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            when {
                openError != null -> {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
                        Spacer(Modifier.height(10.dp))
                        Text(openError ?: "", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { pdfRelinkLauncher.launch(arrayOf("application/pdf")) }) {
                            Text(if (book.localUri.isBlank()) "Link PDF" else "Re-link PDF")
                        }
                    }
                }
                rendering && pageBitmap == null -> {
                    CircularProgressIndicator()
                }
                pageBitmap != null -> {
                    val bmp = pageBitmap!!
                    val ratio = (bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()).coerceIn(0.55f, 1.4f)
                    val vScroll = rememberScrollState()
                    val hScroll = rememberScrollState()

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(vScroll, enabled = !drawMode)
                            .horizontalScroll(hScroll, enabled = !drawMode && zoom > 1.01f),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(zoom.coerceIn(1f, 2.8f))
                                .aspectRatio(ratio)
                                .padding(8.dp)
                                .clip(RoundedCornerShape(8.dp)),
                        ) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "PDF page ${pageIndex + 1}",
                                contentScale = ContentScale.Fit,
                                colorFilter = pageColorFilter,
                                modifier = Modifier.fillMaxSize(),
                            )

                            // Persistent Ink Annotation Layer
                            Canvas(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(drawMode, eraserMode, activeColor, pageIndex) {
                                        if (!drawMode) return@pointerInput
                                        detectDragGestures(
                                            onDragStart = { start ->
                                                val nx = (start.x / size.width).coerceIn(0f, 1f)
                                                val ny = (start.y / size.height).coerceIn(0f, 1f)
                                                if (eraserMode) {
                                                    val idx = strokes.indexOfFirst { s ->
                                                        s.points.any { (px, py) -> hypot(px - nx, py - ny) < 0.05f }
                                                    }
                                                    if (idx >= 0) strokes.removeAt(idx)
                                                } else {
                                                    currentDragPoints.clear()
                                                    currentDragPoints.add(nx to ny)
                                                }
                                            },
                                            onDrag = { change, _ ->
                                                change.consume()
                                                val nx = (change.position.x / size.width).coerceIn(0f, 1f)
                                                val ny = (change.position.y / size.height).coerceIn(0f, 1f)
                                                if (eraserMode) {
                                                    val idx = strokes.indexOfFirst { s ->
                                                        s.points.any { (px, py) -> hypot(px - nx, py - ny) < 0.05f }
                                                    }
                                                    if (idx >= 0) strokes.removeAt(idx)
                                                } else {
                                                    currentDragPoints.add(nx to ny)
                                                }
                                            },
                                            onDragEnd = {
                                                if (!eraserMode && currentDragPoints.size >= 2) {
                                                    strokes.add(InkStroke(activeColor.wireName, 0.01f, currentDragPoints.toList()))
                                                    redoStack.clear()
                                                }
                                                currentDragPoints.clear()
                                            },
                                        )
                                    },
                            ) {
                                fun drawStrokeList(points: List<Pair<Float, Float>>, color: Color, widthPx: Float) {
                                    if (points.size < 2) return
                                    val path = Path().apply {
                                        moveTo(points.first().first * size.width, points.first().second * size.height)
                                        for (i in 1 until points.size) {
                                            lineTo(points[i].first * size.width, points[i].second * size.height)
                                        }
                                    }
                                    drawPath(
                                        path = path,
                                        color = color.copy(alpha = 0.58f),
                                        style = Stroke(width = widthPx, cap = StrokeCap.Round, join = StrokeJoin.Round),
                                    )
                                }
                                strokes.forEach { st ->
                                    drawStrokeList(st.points, HighlightColor.fromWire(st.colorName).color, st.widthNorm * size.width)
                                }
                                if (currentDragPoints.size >= 2) {
                                    drawStrokeList(currentDragPoints, activeColor.color, 0.01f * size.width)
                                }
                            }
                        }
                    }
                }
            }

            if (focusMode) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.65f),
                    modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                ) {
                    IconButton(onClick = { focusMode = false }) {
                        Icon(Icons.Filled.FullscreenExit, contentDescription = "Exit focus mode", tint = Color.White)
                    }
                }
            }
        }

        // Bottom Controls: Annotation / Drawing Toolbar + Page Navigation
        if (!focusMode) {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)) {
                    if (drawMode) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                HighlightColor.entries.forEach { hc ->
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(hc.color)
                                            .border(if (activeColor == hc && !eraserMode) 2.dp else 0.dp, Color.White, CircleShape)
                                            .clickable {
                                                activeColor = hc
                                                eraserMode = false
                                            },
                                    )
                                }
                            }
                            Row {
                                IconButton(onClick = { eraserMode = !eraserMode }) {
                                    Icon(
                                        Icons.Filled.CleaningServices,
                                        contentDescription = "Eraser",
                                        tint = if (eraserMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = {
                                    if (strokes.isNotEmpty()) redoStack.add(strokes.removeAt(strokes.lastIndex))
                                }) {
                                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
                                }
                                IconButton(onClick = {
                                    if (redoStack.isNotEmpty()) strokes.add(redoStack.removeAt(redoStack.lastIndex))
                                }) {
                                    Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo")
                                }
                                IconButton(onClick = {
                                    val encoded = InkStrokeCodec.encode(strokes)
                                    onSaveAnnotation(book.title, pageIndex, "drawing", activeColor.wireName, "Ink markup p.${pageIndex + 1}", "", encoded, pageDrawingRecord?.id)
                                    drawMode = false
                                }) {
                                    Icon(Icons.Filled.Save, contentDescription = "Save drawing", tint = NeetverseTheme.colors.success)
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(enabled = pageIndex > 0, onClick = { pageIndex-- }) {
                                Icon(Icons.AutoMirrored.Filled.NavigateBefore, contentDescription = "Previous page")
                            }
                            Text("${pageIndex + 1}/${totalPages.coerceAtLeast(1)}", style = MaterialTheme.typography.labelLarge)
                            IconButton(enabled = pageIndex < totalPages - 1, onClick = { pageIndex++ }) {
                                Icon(Icons.AutoMirrored.Filled.NavigateNext, contentDescription = "Next page")
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { zoom = (zoom - 0.3f).coerceAtLeast(1f) }) {
                                Icon(Icons.Filled.ZoomOut, contentDescription = "Zoom out")
                            }
                            IconButton(onClick = { zoom = (zoom + 0.3f).coerceAtMost(2.8f) }) {
                                Icon(Icons.Filled.ZoomIn, contentDescription = "Zoom in")
                            }
                            IconButton(onClick = { drawMode = !drawMode }) {
                                Icon(
                                    Icons.Filled.Draw,
                                    contentDescription = "Draw on page",
                                    tint = if (drawMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            IconButton(onClick = { showNoteDialog = true }, modifier = Modifier.testTag("reader_add_note_button")) {
                                Icon(Icons.Filled.NoteAdd, contentDescription = "Add highlight or note")
                            }
                        }
                    }
                }
            }
        }
    }

    // Add Highlight / Underline / Strikethrough / Note / Sticky Note Dialog
    if (showNoteDialog) {
        var kind by remember { mutableStateOf("highlight") }
        var color by remember { mutableStateOf(HighlightColor.YELLOW) }
        var excerpt by remember { mutableStateOf("") }
        var noteText by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showNoteDialog = false },
            title = { Text("Add Annotation (Page ${pageIndex + 1})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("highlight" to "Highlight", "underline" to "Underline", "strikethrough" to "Strike", "note" to "Note", "sticky" to "Sticky")) { (k, lbl) ->
                            FilterChip(selected = kind == k, onClick = { kind = k }, label = { Text(lbl) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HighlightColor.entries.forEach { hc ->
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(hc.color)
                                    .border(if (color == hc) 2.dp else 0.dp, Color.White, CircleShape)
                                    .clickable { color = hc },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = excerpt,
                        onValueChange = { excerpt = it },
                        label = { Text("Selected text / NCERT line") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        label = { Text("Personal note (optional)") },
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveAnnotation(book.title, pageIndex, kind, color.wireName, excerpt, noteText, "", null)
                        showNoteDialog = false
                    },
                    enabled = excerpt.isNotBlank() || noteText.isNotBlank(),
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showNoteDialog = false }) { Text("Cancel") } },
        )
    }

    // Real AI Study Assistant Sheet (Firebase AI Logic + TTS)
    if (showAiSheet) {
        var excerptInput by remember { mutableStateOf("") }
        var aiLang by remember { mutableStateOf("hinglish") }
        val subjEnum = NeetSubject.fromString(book.subject)

        ModalBottomSheet(onDismissRequest = { showAiSheet = false }) {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("Ask AI • Page ${pageIndex + 1}", style = MaterialTheme.typography.titleLarge)
                            Text(book.title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(selected = aiLang == "hinglish", onClick = { aiLang = "hinglish" }, label = { Text("Hinglish") })
                            FilterChip(selected = aiLang == "english", onClick = { aiLang = "english" }, label = { Text("English") })
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = excerptInput,
                        onValueChange = { excerptInput = it },
                        label = { Text("Paste text, line, or ask about this page") },
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(BookPassCatalog.aiReadingActions) { (label, prompt) ->
                            FilterChip(
                                selected = false,
                                onClick = { onAskAi(excerptInput, prompt, aiLang) },
                                label = { Text(label) },
                            )
                        }
                        item {
                            FilterChip(
                                selected = false,
                                onClick = { onGenerateMcqs(subjEnum, excerptInput.ifBlank { "Page ${pageIndex + 1}" }) },
                                label = { Text("Generate 3 MCQs") },
                            )
                        }
                    }
                }
                if (aiLoading) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("Thinking via Firebase AI Logic...", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                if (!aiError.isNullOrBlank()) {
                    item {
                        GlassCard(borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.4f)) {
                            Text(aiError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                if (!aiAnswer.isNullOrBlank()) {
                    item {
                        GlassCard {
                            Text(aiAnswer, style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = {
                                    if (speaking) {
                                        tts.stop()
                                        speaking = false
                                    } else if (ttsReady) {
                                        tts.speak(aiAnswer.take(3500), TextToSpeech.QUEUE_FLUSH, null, "ai_read")
                                        speaking = true
                                    }
                                }) {
                                    Icon(if (speaking) Icons.Filled.Stop else Icons.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (speaking) "Stop" else "Read Aloud")
                                }
                                OutlinedButton(onClick = {
                                    onSaveFlashcard(excerptInput.ifBlank { "${book.subject} p.${pageIndex + 1}" }, aiAnswer.take(800))
                                }) {
                                    Text("Save Flashcard")
                                }
                                TextButton(onClick = onClearAi) { Text("Clear") }
                            }
                        }
                    }
                }
                if (aiMcqs.isNotEmpty()) {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            PillBadge(text = "AI-Generated Practice (${aiMcqs.size})", color = MaterialTheme.colorScheme.secondary)
                            TextButton(onClick = { onSaveMcqsToBank(aiMcqs) }) { Text("Save to Bank") }
                        }
                    }
                    items(aiMcqs, key = { it.id }) { q ->
                        GlassCard {
                            Text(q.stem, style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(4.dp))
                            Text("Answer: ${'A' + q.correctIndex}. ${q.options.getOrNull(q.correctIndex)}", style = MaterialTheme.typography.labelMedium, color = NeetverseTheme.colors.success)
                            Text(q.solution, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}
