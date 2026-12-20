package com.example.data.model

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import org.json.JSONArray
import org.json.JSONObject

enum class ReadingTheme(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SEPIA("Sepia"),
}

enum class HighlightColor(val wireName: String, val label: String, val color: Color) {
    YELLOW("yellow", "Yellow", Color(0xFFFACC15)),
    GREEN("green", "Green", Color(0xFF34D399)),
    PINK("pink", "Pink", Color(0xFFF472B6)),
    BLUE("blue", "Blue", Color(0xFF38BDF8)),
    ORANGE("orange", "Orange", Color(0xFFFB923C));

    companion object {
        fun fromWire(raw: String): HighlightColor =
            entries.firstOrNull { it.wireName.equals(raw, ignoreCase = true) } ?: YELLOW
    }
}

enum class AnnotationKind(val wireName: String, val label: String) {
    HIGHLIGHT("highlight", "Highlight"),
    UNDERLINE("underline", "Underline"),
    STRIKETHROUGH("strikethrough", "Strikethrough"),
    NOTE("note", "Note"),
    STICKY("sticky", "Sticky Note"),
    BOOKMARK("bookmark", "Bookmark"),
    DRAWING("drawing", "Ink Drawing");

    companion object {
        fun fromWire(raw: String): AnnotationKind =
            entries.firstOrNull { it.wireName.equals(raw, ignoreCase = true) } ?: HIGHLIGHT
    }
}

/**
 * Normalized freehand drawing stroke stored persistently on a PDF page.
 * Points are normalized (0f..1f) relative to page width/height so zoom & rotation stay exact.
 */
data class InkStroke(
    val colorName: String,
    val widthNorm: Float,
    val points: List<Pair<Float, Float>>,
)

object InkStrokeCodec {
    fun encode(strokes: List<InkStroke>): String {
        val arr = JSONArray()
        strokes.forEach { stroke ->
            val obj = JSONObject()
            obj.put("c", stroke.colorName)
            obj.put("w", stroke.widthNorm.toDouble())
            val pts = JSONArray()
            stroke.points.forEach { (x, y) ->
                val p = JSONArray()
                p.put(((x * 1000f).toInt() / 1000.0))
                p.put(((y * 1000f).toInt() / 1000.0))
                pts.put(p)
            }
            obj.put("p", pts)
            arr.put(obj)
        }
        return arr.toString().take(59_000)
    }

    fun decode(json: String): List<InkStroke> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val color = obj.optString("c", "yellow")
                    val width = obj.optDouble("w", 0.008).toFloat()
                    val ptsArr = obj.optJSONArray("p") ?: continue
                    val pts = buildList {
                        for (j in 0 until ptsArr.length()) {
                            val p = ptsArr.optJSONArray(j) ?: continue
                            if (p.length() >= 2) {
                                add(p.getDouble(0).toFloat() to p.getDouble(1).toFloat())
                            }
                        }
                    }
                    if (pts.isNotEmpty()) add(InkStroke(color, width, pts))
                }
            }
        }.getOrDefault(emptyList())
    }
}

@Keep
@IgnoreExtraProperties
data class BookLibraryItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val subject: String = "Botany",
    val subCategory: String = "Botany",
    val classLevel: String = "11",
    val localUri: String = "",
    val totalPages: Int = 0,
    val lastPage: Int = 0,
    val favorite: Boolean = false,
    val readingSeconds: Int = 0,
    val lastOpenedEpochMs: Long = 0L,
    val accessTier: String = "free", // free | plus | pro
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class BookAnnotation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val bookId: String = "",
    val subject: String = "Botany",
    val chapterTitle: String = "",
    val pageNumber: Int = 0,
    val kind: String = "highlight",
    val colorName: String = "yellow",
    val excerpt: String = "",
    val noteText: String = "",
    val strokeDataJson: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

object BookPassCatalog {
    val subCategoriesBySubject: Map<String, List<String>> = mapOf(
        "Biology" to listOf("Botany", "Zoology"),
        "Physics" to listOf("Mechanics", "Thermodynamics", "Waves", "Electricity & Magnetism", "Modern Physics"),
        "Chemistry" to listOf("Physical Chemistry", "Organic Chemistry", "Inorganic Chemistry"),
        "Botany" to listOf("Botany", "Cell Biology", "Plant Physiology", "Genetics", "Ecology"),
        "Zoology" to listOf("Zoology", "Human Physiology", "Biomolecules", "Biotechnology"),
    )

    val aiReadingActions: List<Pair<String, String>> = listOf(
        "Explain Hinglish" to "Explain this selected text in simple Hinglish with an easy analogy.",
        "Explain English" to "Explain this selected text clearly in English for NEET UG.",
        "ELI5" to "Explain this concept like I'm 5 using simple everyday examples.",
        "NCERT Line Scan" to "Break down this NCERT line: key facts, traps students miss, and 1 concept-check question.",
        "Step-by-Step" to "Give a step-by-step explanation (or derivation/mechanism) for this topic.",
        "Give Example" to "Give 2 high-yield NEET examples for this concept.",
        "Summarise" to "Summarise this paragraph into crisp revision bullet points.",
        "Concept Link" to "Show how this concept connects to other Class 11 & 12 NCERT chapters.",
        "Diagram Explainer" to "Explain the key structures, labels, process flow, and exam importance of the diagram/topic here.",
        "Concept Map" to "Create a clean text-based hierarchical concept map connecting all key terms here.",
        "NEET Examiner" to "Act as a NEET examiner and create 1 challenging conceptual question with options, answer, and explanation.",
    )
}
