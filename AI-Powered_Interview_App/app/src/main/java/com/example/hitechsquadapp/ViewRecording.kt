package com.example.hitechsquadapp

import android.media.MediaPlayer
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.hitechsquadapp.model.Question
import com.example.hitechsquadapp.model.Recording
import com.example.hitechsquadapp.network.RetrofitClient
import com.example.hitechsquadapp.ui.components.RmitFooter
import com.example.hitechsquadapp.ui.components.RmitHeader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.google.gson.JsonElement
import com.google.gson.JsonArray
import com.google.gson.JsonPrimitive
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.net.URLDecoder

@Composable
fun ViewRecordingScreen(navController: NavController, fileName: String?) {
    val scrollState = rememberScrollState()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()

    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    var recording by remember { mutableStateOf<Recording?>(null) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var isPlaying by remember { mutableStateOf(false) }

    // Backend-provided set name
    var questionSetName by remember { mutableStateOf("—") }
    var questions by remember { mutableStateOf<List<String>>(emptyList()) }

    // Decode route param safely (handles encoded names with spaces/symbols)
    val decodedFileName = remember(fileName) {
        try { URLDecoder.decode(fileName ?: "", "UTF-8") } catch (_: Exception) { fileName ?: "" }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { mediaPlayer?.release() }
            mediaPlayer = null
        }
    }

    fun numericComparator(): Comparator<Question> = Comparator { a, b ->
        fun parseParts(id: String?): Pair<Int, Int> {
            val parts = (id ?: "").split(".")
            val p0 = parts.getOrNull(0)?.toIntOrNull() ?: Int.MAX_VALUE
            val p1 = parts.getOrNull(1)?.toIntOrNull() ?: Int.MAX_VALUE
            return p0 to p1
        }
        val (a0, a1) = parseParts(a.questionId)
        val (b0, b1) = parseParts(b.questionId)
        if (a0 != b0) a0 - b0 else a1 - b1
    }

    fun parseIsoToDate(src: String?): Date? {
        if (src.isNullOrBlank()) return null
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'"
        )
        for (p in patterns) {
            try { return SimpleDateFormat(p, Locale.US).parse(src) } catch (_: ParseException) {}
        }
        return null
    }

    fun formatDateTime(src: String?): Pair<String, String> {
        val d: Date = parseIsoToDate(src) ?: return "-" to "-"
        val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        val dateFmt = SimpleDateFormat("dd MMMM yyyy", Locale.getDefault())
        return timeFmt.format(d) to dateFmt.format(d)
    }

    fun normalizeSuggestions(el: JsonElement?): List<String> {
        if (el == null) return emptyList()
        return when {
            el.isJsonArray -> {
                val arr: JsonArray = el.asJsonArray
                arr.mapNotNull { it.takeIf { it.isJsonPrimitive }?.asJsonPrimitive?.asString?.trim() }
                    .filter { it.isNotEmpty() }
            }
            el.isJsonPrimitive -> {
                val prim: JsonPrimitive = el.asJsonPrimitive
                val s = if (prim.isString) prim.asString else prim.toString()
                val delims = listOf("||", "\n", ";")
                delims.fold(listOf(s)) { acc, d -> acc.flatMap { it.split(d) } }
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
            }
            else -> emptyList()
        }
    }

    // -------- Fetch & bind (refactored into a suspending function) --------
    suspend fun fetchAndBind() {
        loading = true
        error = null
        try {
            val email = withContext(Dispatchers.IO) { UserPreferences(context).getEmail() }
            if (email.isNullOrBlank()) {
                error = "No email found. Please log in again."
                loading = false
                return
            }

            val (recs: List<Recording>, allQs: List<Question>) = withContext(Dispatchers.IO) {
                val r = RetrofitClient.apiService.getRecordings(email)   // your existing call
                val q = RetrofitClient.apiService.getAllQuestions()
                r to q
            }

            val keyOnly = decodedFileName.substringAfterLast('/').trim().lowercase()
            val fullInput = decodedFileName.trim().lowercase()

            val sortedRecs = recs.sortedByDescending { rec ->
                parseIsoToDate(rec.uploaded_at) ?: Date(0L)
            }

            val matched: Recording? = if (fullInput.isNotBlank()) {
                sortedRecs.firstOrNull { it.file_name.trim().equals(fullInput, ignoreCase = true) } ?:
                sortedRecs.firstOrNull { it.file_name.trim().equals(keyOnly, ignoreCase = true) } ?:
                sortedRecs.firstOrNull { rec ->
                    val s3 = rec.s3_url?.trim()?.lowercase().orEmpty()
                    keyOnly.isNotBlank() && s3.endsWith(keyOnly)
                }
            } else null

            val rec: Recording? = matched ?: sortedRecs.firstOrNull()

            if (rec == null) {
                error = "Recording not found for: ${decodedFileName.ifBlank { "(no name)" }}"
                loading = false
                return
            }

            recording = rec

            // Backend-provided set name on the recording
            val backendSet = rec.questionSetName?.takeIf { it.isNotBlank() }
                ?: rec.question_set?.takeIf { it.isNotBlank() }
            if (backendSet != null) {
                questionSetName = backendSet
                val setQs = allQs.filter { it.setName == backendSet }.sortedWith(numericComparator())
                questions = setQs.map { it.question }
            } else {
                // Derive set via questionId like your previous logic
                val matchedQ: Question? = rec.questionId?.let { qid ->
                    allQs.firstOrNull { it.questionId == qid }
                }
                if (matchedQ != null) {
                    questionSetName = matchedQ.setName
                    val setQs = allQs.filter { it.setName == matchedQ.setName }.sortedWith(numericComparator())
                    questions = setQs.map { it.question }
                } else {
                    questionSetName = "—"
                    questions = emptyList()
                }
            }
        } catch (e: Exception) {
            error = e.message ?: "Unknown error"
        } finally {
            loading = false
        }
    }

    LaunchedEffect(decodedFileName) {
        fetchAndBind()
    }

    // Refresh on screen resume
    DisposableEffect(lifecycleOwner, decodedFileName) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                coroutineScope.launch { fetchAndBind() }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Image(
        painter = painterResource(id = R.drawable.viewrecording),
        contentDescription = null,
        modifier = Modifier.fillMaxSize(),
        contentScale = ContentScale.Crop
    )

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // header + scrollable content
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState)
        ) {
            RmitHeader()
            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                when {
                    loading -> {
                        Spacer(Modifier.height(24.dp))
                        Text("Loading…", modifier = Modifier.align(Alignment.CenterHorizontally))
                    }
                    error != null -> {
                        Spacer(Modifier.height(24.dp))
                        Text(
                            "Error: $error",
                            color = Color.Red,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        )
                    }
                    recording == null -> {
                        Spacer(Modifier.height(24.dp))
                        Text("Recording not found.", modifier = Modifier.align(Alignment.CenterHorizontally))
                    }
                    else -> {
                        val item = recording!!
                        val (timeStr, dateStr) = formatDateTime(item.uploaded_at)
                        val intervieweeName = recording?.interviewee_name
                            ?.trim()
                            ?.replace(Regex("""^["“”'’]+|["“”'’]+$"""), "")
                            ?.takeIf { it.isNotBlank() }
                            ?: "Unknown"


                        Text(
                            text = "$intervieweeName Recording",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                            color = Color(0xFF000000)
                        )
                        if (timeStr != "-" || dateStr != "-") {
                            Text("Time: $timeStr", modifier = Modifier.align(Alignment.CenterHorizontally))
                            Text("Date: $dateStr", modifier = Modifier.align(Alignment.CenterHorizontally))
                        }

                        Spacer(Modifier.height(16.dp))

                        // Question set name
                        Text(
                            text = "$questionSetName",
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFFDEEAF8), RoundedCornerShape(20.dp))
                                .padding(16.dp)
                        )

                        Spacer(Modifier.height(16.dp))

                        if (questions.isNotEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFFFCD7DA), RoundedCornerShape(20.dp))
                                    .padding(16.dp)
                            ) {
                                questions.forEachIndexed { idx, q ->
                                    Text(text = "${idx + 1}. $q")
                                    Spacer(Modifier.height(8.dp))
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                        }

                        // Simple audio player (Play/Pause)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color.Gray, RoundedCornerShape(20.dp))
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Button(
                                onClick = {
                                    try {
                                        val url = item.s3_url
                                        if (!url.isNullOrBlank()) {
                                            if (isPlaying) {
                                                mediaPlayer?.pause()
                                                isPlaying = false
                                            } else {
                                                mediaPlayer?.release()
                                                mediaPlayer = MediaPlayer().apply {
                                                    setDataSource(url)
                                                    setOnPreparedListener {
                                                        it.start()
                                                        isPlaying = true
                                                    }
                                                    setOnCompletionListener {
                                                        isPlaying = false
                                                    }
                                                    setOnErrorListener { mp, _, _ ->
                                                        isPlaying = false
                                                        runCatching { mp.reset() }
                                                        true
                                                    }
                                                    prepareAsync()
                                                }
                                            }
                                        }
                                    } catch (e: Exception) {
                                        e.printStackTrace()
                                        isPlaying = false
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0061A8))
                            ) {
                                Text(if (isPlaying) "Pause" else "Play", color = Color.White)
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        // Transcript
                        Text(
                            text = "Speech to text using AI:\n${item.transcript?.takeIf { it.isNotBlank() } ?: "No transcript available."}",
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFFFFDCE0), RoundedCornerShape(20.dp))
                                .padding(16.dp)
                        )

                        Spacer(Modifier.height(12.dp))

                        // Summary
                        Text(
                            text = "Summaries of findings, key insights:\n${item.summary?.takeIf { it.isNotBlank() } ?: "No summary available."}",
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFFFFDCDF), RoundedCornerShape(20.dp))
                                .padding(16.dp)
                        )

                        Spacer(Modifier.height(12.dp))

                        // AI Recommendations
                        val recLines = normalizeSuggestions(item.suggestions)
                        val recDisplay = if (recLines.isEmpty())
                            "No recommendations available."
                        else
                            recLines.joinToString("\n") { "• $it" }

                        Text(
                            text = "AI Recommendations:\n$recDisplay",
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFFCFE6FF), RoundedCornerShape(20.dp))
                                .padding(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
        RmitFooter()
    }
}

