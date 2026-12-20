package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AnnotationKind
import com.example.data.model.AsyncState
import com.example.data.model.BookAnnotation
import com.example.data.model.BookLibraryItem
import com.example.data.model.BookPassCatalog
import com.example.data.model.HighlightColor
import com.example.data.model.MembershipTier
import com.example.data.model.SubscriptionEntitlements
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientAccentCard
import com.example.ui.components.PillBadge
import com.example.ui.components.StatMiniTile
import com.example.ui.components.subjectColorByName
import com.example.ui.theme.NeetverseTheme

@Composable
fun SmartBookPassScreen(
    booksAsync: AsyncState<List<BookLibraryItem>>,
    annotationsAsync: AsyncState<List<BookAnnotation>>,
    entitlements: SubscriptionEntitlements,
    onBack: () -> Unit,
    onOpenReader: (String) -> Unit,
    onOpenSubscription: () -> Unit,
    onOpenRevisionCentre: () -> Unit,
    onAddPdfBook: (title: String, desc: String, subject: String, subCat: String, classLvl: String, uri: String) -> Unit,
    onToggleFavorite: (BookLibraryItem) -> Unit,
    onDeleteBook: (String) -> Unit,
    onDeleteAnnotation: (String) -> Unit,
    onSaveFlashcard: (subject: String, front: String, back: String) -> Unit,
    onExportAnnotations: (List<BookAnnotation>) -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    var activeTab by remember { mutableStateOf("Library") } // Library | Highlights | Notes | Stats
    var searchQuery by remember { mutableStateOf("") }
    var subjectFilter by remember { mutableStateOf("All") }
    var classFilter by remember { mutableStateOf("All") }
    var showAddDialog by remember { mutableStateOf(false) }

    // Add PDF dialog state
    var newTitle by remember { mutableStateOf("") }
    var newDesc by remember { mutableStateOf("") }
    var newSubject by remember { mutableStateOf("Botany") }
    var newSubCat by remember { mutableStateOf("Botany") }
    var newClassLvl by remember { mutableStateOf("11") }
    var pickedUri by remember { mutableStateOf("") }

    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            pickedUri = uri.toString()
            if (newTitle.isBlank()) {
                newTitle = uri.lastPathSegment?.substringAfterLast("/")?.removeSuffix(".pdf") ?: "Study PDF"
            }
        }
    }

    val books = (booksAsync as? AsyncState.Success)?.data.orEmpty()
    val annotations = (annotationsAsync as? AsyncState.Success)?.data.orEmpty()

    val filteredBooks = remember(books, searchQuery, subjectFilter, classFilter) {
        books.filter { b ->
            val qOk = searchQuery.isBlank() ||
                b.title.contains(searchQuery, true) ||
                b.subject.contains(searchQuery, true) ||
                b.subCategory.contains(searchQuery, true)
            val sOk = subjectFilter == "All" ||
                (subjectFilter == "Biology" && b.subject in listOf("Botany", "Zoology", "Biology")) ||
                b.subject.equals(subjectFilter, true)
            val cOk = classFilter == "All" || b.classLevel == classFilter
            qOk && sOk && cOk
        }
    }

    val highlightsList = remember(annotations, searchQuery, subjectFilter) {
        annotations.filter { a ->
            a.kind in listOf("highlight", "underline", "strikethrough", "sticky") &&
                (searchQuery.isBlank() || a.excerpt.contains(searchQuery, true) || a.noteText.contains(searchQuery, true) || a.chapterTitle.contains(searchQuery, true)) &&
                (subjectFilter == "All" || a.subject.equals(subjectFilter, true))
        }
    }

    val notesList = remember(annotations, searchQuery, subjectFilter) {
        annotations.filter { a ->
            a.kind in listOf("note", "sticky", "bookmark") &&
                (searchQuery.isBlank() || a.noteText.contains(searchQuery, true) || a.excerpt.contains(searchQuery, true) || a.chapterTitle.contains(searchQuery, true)) &&
                (subjectFilter == "All" || a.subject.equals(subjectFilter, true))
        }
    }

    val totalReadingMinutes = remember(books) { books.sumOf { it.readingSeconds } / 60 }
    val totalBookmarks = remember(annotations) { annotations.count { it.kind == "bookmark" } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("bookpass_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Column {
                        Text("Smart Book Pass", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "Interactive PDF reader, highlights & AI tutor",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Button(
                    onClick = { showAddDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("bookpass_add_pdf_button"),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add PDF")
                }
            }
        }

        // Book Pass Membership Access Banner
        item {
            GradientAccentCard(onClick = onOpenSubscription, modifier = Modifier.testTag("bookpass_membership_banner")) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        PillBadge(
                            text = if (entitlements.verifiedActive) "BOOK PASS ACTIVE • ${entitlements.effectiveTier.displayName.uppercase()}"
                            else "BOOK PASS FREE TIER",
                            color = if (entitlements.verifiedActive) NeetverseTheme.colors.success else NeetverseTheme.colors.cyanGlow,
                            icon = Icons.Filled.WorkspacePremium,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (entitlements.verifiedActive) "Expires in ${entitlements.daysRemaining} day(s) • Full PDF & AI access"
                            else "Open your personal PDFs free • Paid packs require verified Plus/Pro",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text("Manage", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // Tabs
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("Library", "Highlights", "Notes", "Stats")) { tab ->
                    FilterChip(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        label = {
                            val badge = when (tab) {
                                "Library" -> " (${books.size})"
                                "Highlights" -> " (${highlightsList.size})"
                                "Notes" -> " (${notesList.size})"
                                else -> ""
                            }
                            Text("$tab$badge")
                        },
                        modifier = Modifier.testTag("bookpass_tab_${tab.lowercase()}"),
                    )
                }
            }
        }

        if (activeTab in listOf("Library", "Highlights", "Notes")) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    label = { Text("Search books, subjects, highlights or notes") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("All", "Biology", "Botany", "Zoology", "Physics", "Chemistry")) { subj ->
                        FilterChip(selected = subjectFilter == subj, onClick = { subjectFilter = subj }, label = { Text(subj) })
                    }
                    if (activeTab == "Library") {
                        items(listOf("11", "12")) { cl ->
                            FilterChip(
                                selected = classFilter == cl,
                                onClick = { classFilter = if (classFilter == cl) "All" else cl },
                                label = { Text("Class $cl") },
                            )
                        }
                    }
                }
            }
        }

        when (activeTab) {
            "Library" -> {
                if (filteredBooks.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "Your Smart Book Pass Library is ready",
                            message = "Add any legitimate Class 11/12 PDF you own (no dummy or copyrighted PDFs are bundled). Read offline, highlight in 5 colors, draw ink notes, bookmark pages, and ask AI with page context.",
                            icon = Icons.Filled.PictureAsPdf,
                            actionLabel = "Add Personal PDF",
                            onAction = { showAddDialog = true },
                        )
                    }
                } else {
                    // Continue Reading section
                    val continueBook = filteredBooks.firstOrNull { it.lastPage > 0 } ?: filteredBooks.first()
                    item {
                        Text("Continue Reading", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        BookLibraryCard(
                            book = continueBook,
                            entitlements = entitlements,
                            onOpen = { onOpenReader(continueBook.id) },
                            onFavorite = { onToggleFavorite(continueBook) },
                            onDelete = { onDeleteBook(continueBook.id) },
                            onLockedClick = onOpenSubscription,
                        )
                    }
                    item {
                        Text("All Books & Study PDFs", style = MaterialTheme.typography.titleMedium)
                    }
                    items(filteredBooks, key = { it.id }) { book ->
                        BookLibraryCard(
                            book = book,
                            entitlements = entitlements,
                            onOpen = { onOpenReader(book.id) },
                            onFavorite = { onToggleFavorite(book) },
                            onDelete = { onDeleteBook(book.id) },
                            onLockedClick = onOpenSubscription,
                        )
                    }
                }
            }

            "Highlights" -> {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("My Highlights", style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(onClick = { onExportAnnotations(highlightsList) }) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export")
                        }
                    }
                }
                if (highlightsList.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "No highlights yet",
                            message = "Open a book in the PDF Reader to add yellow, green, pink, blue, or orange highlights, underlines, and sticky notes.",
                        )
                    }
                } else {
                    items(highlightsList, key = { it.id }) { ann ->
                        AnnotationItemCard(
                            annotation = ann,
                            onOpenBook = { onOpenReader(ann.bookId) },
                            onSaveFlashcard = {
                                onSaveFlashcard(ann.subject, ann.excerpt.ifBlank { ann.chapterTitle }, ann.noteText.ifBlank { ann.excerpt })
                            },
                            onDelete = { onDeleteAnnotation(ann.id) },
                        )
                    }
                }
            }

            "Notes" -> {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("My Notes & Bookmarks", style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(onClick = { onExportAnnotations(notesList) }) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export")
                        }
                    }
                }
                if (notesList.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "No notes or bookmarks saved",
                            message = "Use the Reader toolbar to bookmark important pages and attach notes to paragraphs.",
                        )
                    }
                } else {
                    items(notesList, key = { it.id }) { ann ->
                        AnnotationItemCard(
                            annotation = ann,
                            onOpenBook = { onOpenReader(ann.bookId) },
                            onSaveFlashcard = {
                                onSaveFlashcard(ann.subject, ann.chapterTitle.ifBlank { "Page ${ann.pageNumber + 1}" }, ann.noteText.ifBlank { ann.excerpt })
                            },
                            onDelete = { onDeleteAnnotation(ann.id) },
                        )
                    }
                }
            }

            "Stats" -> {
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatMiniTile("Reading", "${totalReadingMinutes}m", MaterialTheme.colorScheme.primary, Icons.Filled.Timer, Modifier.weight(1f))
                        StatMiniTile("Books", "${books.size}", MaterialTheme.colorScheme.secondary, Icons.Filled.MenuBook, Modifier.weight(1f))
                        StatMiniTile("Bookmarks", "$totalBookmarks", NeetverseTheme.colors.warning, Icons.Filled.Bookmark, Modifier.weight(1f))
                    }
                }
                item {
                    GlassCard {
                        Text("Revision System Shortcuts", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Convert any highlight or note directly into SM-2 spaced-repetition flashcards and review weak topics daily.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(onClick = onOpenRevisionCentre, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Filled.Style, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Open Revision Centre & Flashcards")
                        }
                    }
                }
                item {
                    GlassCard {
                        Text("Reading History", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        if (books.isEmpty()) {
                            Text("No books opened yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            books.sortedByDescending { it.lastOpenedEpochMs }.take(8).forEach { b ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(b.title, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "p.${b.lastPage + 1}/${b.totalPages.coerceAtLeast(1)} • ${b.readingSeconds / 60}m",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Permitted PDF to Library") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        label = { Text("Book / Notes title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = newDesc,
                        onValueChange = { newDesc = it },
                        label = { Text("Short description (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("Botany", "Zoology", "Physics", "Chemistry")) { s ->
                            FilterChip(
                                selected = newSubject == s,
                                onClick = {
                                    newSubject = s
                                    newSubCat = BookPassCatalog.subCategoriesBySubject[s]?.firstOrNull() ?: s
                                },
                                label = { Text(s) },
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("11", "12").forEach { cl ->
                            FilterChip(selected = newClassLvl == cl, onClick = { newClassLvl = cl }, label = { Text("Class $cl") })
                        }
                    }
                    OutlinedButton(
                        onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (pickedUri.isBlank()) "Pick PDF from Device" else "PDF Selected ✓")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newTitle.isNotBlank()) {
                            onAddPdfBook(newTitle, newDesc, newSubject, newSubCat, newClassLvl, pickedUri)
                            newTitle = ""
                            newDesc = ""
                            pickedUri = ""
                            showAddDialog = false
                        }
                    },
                    enabled = newTitle.isNotBlank(),
                ) { Text("Save Book") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun BookLibraryCard(
    book: BookLibraryItem,
    entitlements: SubscriptionEntitlements,
    onOpen: () -> Unit,
    onFavorite: () -> Unit,
    onDelete: () -> Unit,
    onLockedClick: () -> Unit,
) {
    val reqTier = MembershipTier.fromWire(book.accessTier)
    val locked = reqTier.rank > entitlements.effectiveTier.rank
    val color = subjectColorByName(book.subject)
    val pct = if (book.totalPages <= 0) 0f else ((book.lastPage + 1).toFloat() / book.totalPages.toFloat()).coerceIn(0f, 1f)

    GlassCard(
        borderColor = color.copy(alpha = 0.30f),
        onClick = { if (locked) onLockedClick() else onOpen() },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(color.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (locked) Icons.Filled.Lock else Icons.Filled.PictureAsPdf,
                        contentDescription = null,
                        tint = color,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(book.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${book.subject} • Class ${book.classLevel} • ${if (book.totalPages > 0) "${book.totalPages} pages" else "PDF not linked"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row {
                IconButton(onClick = onFavorite) {
                    Icon(
                        if (book.favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = "Toggle favorite",
                        tint = if (book.favorite) NeetverseTheme.colors.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "Remove book", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { pct },
            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(999.dp)),
            color = color,
            trackColor = MaterialTheme.colorScheme.outlineVariant,
        )
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                if (locked) "Requires ${reqTier.displayName} (Verified)" else "Page ${book.lastPage + 1} • ${(pct * 100).toInt()}% read",
                style = MaterialTheme.typography.labelSmall,
                color = if (locked) NeetverseTheme.colors.warning else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text("${book.readingSeconds / 60}m", style = MaterialTheme.typography.labelSmall, color = color)
        }
    }
}

@Composable
private fun AnnotationItemCard(
    annotation: BookAnnotation,
    onOpenBook: () -> Unit,
    onSaveFlashcard: () -> Unit,
    onDelete: () -> Unit,
) {
    val hlColor = HighlightColor.fromWire(annotation.colorName).color
    val kindLabel = AnnotationKind.fromWire(annotation.kind).label

    GlassCard(borderColor = hlColor.copy(alpha = 0.4f), onClick = onOpenBook) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PillBadge(text = kindLabel, color = hlColor)
                PillBadge(text = "p.${annotation.pageNumber + 1}", color = MaterialTheme.colorScheme.primary)
            }
            Row {
                IconButton(onClick = onSaveFlashcard) {
                    Icon(Icons.Filled.Style, contentDescription = "Save as flashcard", tint = MaterialTheme.colorScheme.secondary)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete annotation", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (annotation.excerpt.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text("“${annotation.excerpt}”", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
        if (annotation.noteText.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(annotation.noteText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "${annotation.subject} • ${annotation.chapterTitle.ifBlank { "Saved annotation" }}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
