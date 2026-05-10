package com.example.hitechsquadapp

import android.content.Context
import android.media.MediaRecorder
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material3.RadioButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.hitechsquadapp.ui.components.RmitFooter
import com.example.hitechsquadapp.ui.components.RmitHeader
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.PermissionStatus
import com.google.accompanist.permissions.rememberPermissionState
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import retrofit2.Retrofit
import retrofit2.Response
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.*
import java.io.File
import kotlin.random.Random
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

// ========================== MainActivity ==========================
class RecordingFlowActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { RecordingAppNavHost() }
    }
}

// ============================= Navigation Graph =============================
@Composable
fun RecordingAppNavHost() {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = "home") {
        composable("home") { HomeScreen(nav) }
        composable(
            route = "recording?preselect={preselect}",
            arguments = listOf(
                navArgument("preselect") {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) { backStackEntry ->
            val pre = backStackEntry.arguments?.getString("preselect").orEmpty()
            RecordingScreen(navController = nav, preselectTitle = pre)
        }
    }
}

// ================================ API DTOs ==================================
data class QuestionSetSummaryDto(
    val title: String,
    val description: String,
    val questionsCount: Int,
    val estimatedTime: String? = null
)

data class QuestionSetDetailDto(
    val title: String,
    val description: String?,
    val questions: List<String>,
    val estimatedTime: String? = null
)

// ---- backend response format ----
data class UploadResponse(
    val success: Boolean,
    val url: String?,
    val transcript: String?,
    val ai_summary: AiSummary?
)

data class AiSummary(
    val summary: String,
    val key_points: List<String>,
    val action_items: List<String>,
    val suggestions: List<String>,
    val sentiment: String
)

// =============================== API Service ================================
interface UploadApiService {
    @Multipart
    @POST("upload-audio")
    suspend fun uploadAudio(
        @Part audio: MultipartBody.Part,
        @Part("email") email: String,
        @Part("questionSetName") questionSetName: RequestBody,
        @Part("interviewee_name") intervieweeName: String
    ): Response<UploadResponse>

    @GET("question-sets")
    suspend fun getQuestionSets(): Response<List<QuestionSetSummaryDto>>

    @GET("question-sets/{title}")
    suspend fun getQuestionSetDetail(@Path("title") title: String): Response<QuestionSetDetailDto>
}

private fun provideRetrofit(): Retrofit {
    val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.MINUTES)
        .readTimeout(10, TimeUnit.MINUTES)
        .writeTimeout(10, TimeUnit.MINUTES)
        .build()

    return Retrofit.Builder()
        .baseUrl("https://tsfpem0dl8kzr5-3001.proxy.runpod.net/")
        .client(client)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
}
// ================================ Home Screen ===============================
@Composable
fun HomeScreen(navController: NavController) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val api = remember { provideRetrofit().create(UploadApiService::class.java) }

    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var sets by remember { mutableStateOf<List<QuestionSetSummaryDto>>(emptyList()) }

    LaunchedEffect(Unit) {
        loading = true; error = null
        try {
            val res = api.getQuestionSets()
            if (res.isSuccessful) sets = res.body().orEmpty()
            else error = "Failed to load sets (${res.code()})"
        } catch (e: Exception) {
            error = "Error: ${e.message}"
        } finally {
            loading = false
        }
    }

    Column(Modifier.fillMaxSize()) {
        RmitHeader()
        Spacer(Modifier.height(12.dp))
        Text(
            "CHOOSE YOUR QUESTIONS SET TO RECORD AN INTERVIEW",
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(12.dp))

        when {
            loading -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            error != null -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(error!!, color = Color.Red)
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = { scope.launch {
                        loading = true; error = null
                        try {
                            val r = api.getQuestionSets()
                            if (r.isSuccessful) sets = r.body().orEmpty()
                            else error = "Failed (${r.code()})"
                        } catch (e: Exception) { error = e.message }
                        finally { loading = false }
                    } }) { Text("Retry") }
                }
            }
            else -> LazyColumn(
                modifier = Modifier.weight(1f).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(sets) { set ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFE6E6))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(set.title, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Color(0xFFD51224))
                                Text(set.description, fontSize = 14.sp)
                                val time = set.estimatedTime ?: "—"
                                Text("${set.questionsCount} QUESTIONS   •   ESTIMATION: $time", fontSize = 12.sp)
                            }
                            Button(onClick = {
                                val encoded = Uri.encode(set.title)
                                navController.navigate("recording?preselect=$encoded")
                            }) { Text("START") }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Button(onClick = { /* navigate to saved files */ }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00B050))) {
                Text("SAVED FILES", color = Color.White)
            }
            Button(onClick = { /* sign out flow */ }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD51224))) {
                Text("SIGN OUT", color = Color.White)
            }
        }
        RmitFooter()
    }
}

// ============================== Recording Screen ============================
@OptIn(ExperimentalPermissionsApi::class, ExperimentalMaterial3Api::class)
@Composable
fun RecordingScreen(
    navController: NavController,
    preselectTitle: String = ""
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    // mic permission
    val recordAudioPermissionState = rememberPermissionState(android.Manifest.permission.RECORD_AUDIO)

    var isRecording by remember { mutableStateOf(false) }
    var isPaused by remember { mutableStateOf(false) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var recordedFile by remember { mutableStateOf<File?>(null) }

    // Networking
    val retrofit = remember { provideRetrofit() }
    val api = remember { retrofit.create(UploadApiService::class.java) }

    // Question sets list
    var setsLoading by remember { mutableStateOf(true) }
    var setsError by remember { mutableStateOf<String?>(null) }
    var questionSets by remember { mutableStateOf<List<QuestionSetSummaryDto>>(emptyList()) }

    // Selected and detail
    var selectedSetTitle by remember { mutableStateOf<String?>(null) }
    var detailLoading by remember { mutableStateOf(false) }
    var detailError by remember { mutableStateOf<String?>(null) }
    var selectedSetDetail by remember { mutableStateOf<QuestionSetDetailDto?>(null) }

    // interviewee name
    var intervieweeName by remember { mutableStateOf("") }

    // Bottom sheet
    val bottomSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showSheet by remember { mutableStateOf(false) }

    // Ask permission on enter
    LaunchedEffect(Unit) {
        if (recordAudioPermissionState.status != PermissionStatus.Granted) {
            recordAudioPermissionState.launchPermissionRequest()
        }
    }

    // Load sets
    LaunchedEffect(Unit) {
        setsLoading = true; setsError = null
        try {
            val res = api.getQuestionSets()
            if (res.isSuccessful) questionSets = res.body().orEmpty()
            else setsError = "Failed to load sets (${res.code()})"
        } catch (e: Exception) {
            setsError = "Error: ${e.message}"
        } finally {
            setsLoading = false
        }
    }

    // auto-open the set that came from Home START
    LaunchedEffect(setsLoading, preselectTitle) {
        if (!setsLoading && preselectTitle.isNotBlank()) {
            val exists = questionSets.any { it.title == preselectTitle }
            if (exists) {
                selectedSetTitle = preselectTitle
                detailLoading = true
                detailError = null
                selectedSetDetail = null
                showSheet = true
                try {
                    val res = api.getQuestionSetDetail(preselectTitle)
                    if (res.isSuccessful) {
                        selectedSetDetail = res.body()
                    } else detailError = "Failed to load questions (${res.code()})"
                } catch (e: Exception) {
                    detailError = "Error: ${e.message}"
                } finally {
                    detailLoading = false
                }
            }
        }
    }

    // ============================= UI Layout =============================

    Image(
        painter = painterResource(id = R.drawable.recordingscreen),
        contentDescription = null,
        modifier = Modifier.fillMaxSize(),
        contentScale = ContentScale.Crop
    )
    Column(modifier = Modifier.fillMaxSize()) {
        RmitHeader()
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Select Question Set",
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))

        when {
            setsLoading -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            setsError != null -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(setsError!!, color = Color.Red)
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = {
                        coroutineScope.launch {
                            setsLoading = true; setsError = null
                            try {
                                val res = api.getQuestionSets()
                                if (res.isSuccessful) questionSets = res.body().orEmpty()
                                else setsError = "Failed to load sets (${res.code()})"
                            } catch (e: Exception) { setsError = "Error: ${e.message}" }
                            finally { setsLoading = false }
                        }
                    }) { Text("Retry") }
                }
            }
            else -> LazyColumn(
                modifier = Modifier.weight(1f).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                items(questionSets) { set ->
                    val picked = selectedSetTitle == set.title
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .background(
                                if (picked) Color(0xFF90CAF9) else Color(0xFFFFDEDE),
                                shape = RoundedCornerShape(20.dp)
                            )
                            .border(1.dp, Color.Black, shape = RoundedCornerShape(20.dp))
                            .clickable {
                                selectedSetTitle = set.title
                                detailLoading = true
                                detailError = null
                                selectedSetDetail = null
                                showSheet = true
                                coroutineScope.launch {
                                    try {
                                        val res = api.getQuestionSetDetail(set.title)
                                        if (res.isSuccessful) selectedSetDetail = res.body()
                                        else detailError = "Failed to load questions (${res.code()})"
                                    } catch (e: Exception) { detailError = "Error: ${e.message}" }
                                    finally { detailLoading = false }
                                }
                            }
                            .padding(16.dp)
                    ) {
                        RadioButton(
                            selected = picked,
                            onClick = {
                                selectedSetTitle = set.title
                                detailLoading = true
                                detailError = null
                                selectedSetDetail = null
                                showSheet = true
                                coroutineScope.launch {
                                    try {
                                        val res = api.getQuestionSetDetail(set.title)
                                        if (res.isSuccessful) selectedSetDetail = res.body()
                                        else detailError = "Failed to load questions (${res.code()})"
                                    } catch (e: Exception) { detailError = "Error: ${e.message}" }
                                    finally { detailLoading = false }
                                }
                            }
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(set.title, fontWeight = FontWeight.Bold)
                            val randomTime = remember { Random.nextInt(10, 16) }
                            Text(
                                "${set.questionsCount} QUESTIONS   •   ESTIMATION: $randomTime minutes",
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }

        //Interviewee name field under the list
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Interviewee Name",
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            fontWeight = FontWeight.SemiBold,
            color = Color.White
        )
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = intervieweeName,
            onValueChange = { intervieweeName = it },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            textStyle = LocalTextStyle.current.copy(color = Color.White),   // <- typed text
            placeholder = { Text("Type Your Name Here", color = Color.LightGray) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                cursorColor = Color.White,
                focusedBorderColor = Color.White,
                unfocusedBorderColor = Color.White,
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent
            )
        )
        Spacer(Modifier.height(12.dp))

        // Controls
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = R.drawable.recording),
                contentDescription = "Recording Icon",
                modifier = Modifier
                    .size(100.dp)
                    .padding(bottom = 8.dp)
                    .graphicsLayer {
                        alpha = if (isRecording && !isPaused) {
                            val blink = (System.currentTimeMillis() % 1000) / 1000f
                            0.5f + 0.5f * kotlin.math.abs(kotlin.math.cos(blink * 3.14f))
                        } else 1f
                    }
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Button(
                    onClick = {
                        if (recordAudioPermissionState.status != PermissionStatus.Granted) {
                            Toast.makeText(context, "Microphone permission not granted!", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        if (selectedSetTitle.isNullOrBlank()) {
                            Toast.makeText(context, "Please pick a question set first.", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        if (!isRecording) {
                            val file = File(context.cacheDir, "record_${System.currentTimeMillis()}.m4a")
                            recordedFile = file
                            recorder = MediaRecorder().apply {
                                setAudioSource(MediaRecorder.AudioSource.MIC)
                                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                                setOutputFile(file.absolutePath)
                                prepare()
                                start()
                            }
                            isRecording = true
                            isPaused = false
                        } else if (isPaused) {
                            recorder?.resume()
                            isPaused = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00B050)),
                    enabled = !isRecording || isPaused
                ) { Text(if (!isRecording) "START" else "RESUME", color = Color.White) }

                Button(
                    onClick = {
                        if (isRecording && !isPaused) {
                            recorder?.pause()
                            isPaused = true
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD51224)),
                    enabled = isRecording && !isPaused
                ) { Text("PAUSE", color = Color.White) }
            }

            Spacer(Modifier.height(10.dp))

            Button(
                onClick = {
                    if (isRecording) {
                        try { recorder?.apply { stop(); release() } } catch (_: Exception) {}
                        recorder = null
                        isRecording = false
                        isPaused = false

                        val setName = selectedSetTitle
                        if (setName.isNullOrBlank()) {
                            Toast.makeText(context, "No question set picked.", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        // NEW — require a name
                        if (intervieweeName.isBlank()) {
                            Toast.makeText(context, "Please enter the interviewee name.", Toast.LENGTH_SHORT).show()
                            return@Button
                        }

                        coroutineScope.launch {
                            recordedFile?.let { file ->
                                uploadAudioAndNavigate(
                                    file = file,
                                    context = context,
                                    navController = navController,
                                    selectedSetName = setName,
                                    intervieweeName = intervieweeName // NEW
                                )
                            } ?: Toast.makeText(context, "Nothing to save!", Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        Toast.makeText(context, "Nothing to save!", Toast.LENGTH_SHORT).show()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0061A8)),
                enabled = isRecording
            ) { Text("Save Recording", color = Color.White) }
        }

        Spacer(Modifier.height(12.dp))
        RmitFooter()
    }

    // ---------------- Bottom Sheet (questions) ----------------
    if (showSheet) {
        ModalBottomSheet(onDismissRequest = { showSheet = false }, sheetState = bottomSheetState) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Text(text = selectedSetTitle ?: "Question Set", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                when {
                    detailLoading -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        CircularProgressIndicator()
                    }
                    detailError != null -> {
                        Text(detailError!!, color = Color.Red)
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = {
                            val title = selectedSetTitle ?: return@Button
                            detailLoading = true; detailError = null; selectedSetDetail = null
                            coroutineScope.launch {
                                try {
                                    val res = api.getQuestionSetDetail(title)
                                    if (res.isSuccessful) selectedSetDetail = res.body()
                                    else detailError = "Failed to load questions (${res.code()})"
                                } catch (e: Exception) { detailError = "Error: ${e.message}" }
                                finally { detailLoading = false }
                            }
                        }) { Text("Retry") }
                    }
                    selectedSetDetail != null -> {
                        val d = selectedSetDetail!!
                        if (!d.description.isNullOrBlank()) { Text(d.description!!); Spacer(Modifier.height(8.dp)) }
                        if (!d.estimatedTime.isNullOrBlank()) { Text("Estimated time: ${d.estimatedTime}"); Spacer(Modifier.height(8.dp)) }
                        Text("Questions:", fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                            items(d.questions) { q -> Text("• $q"); Spacer(Modifier.height(6.dp)) }
                        }
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { showSheet = false }, modifier = Modifier.fillMaxWidth()) { Text("Close") }
                    }
                    else -> {
                        Text("No questions found.")
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { showSheet = false }, modifier = Modifier.fillMaxWidth()) { Text("Close") }
                    }
                }
            }
        }
    }
}

// ====================== Upload + navigate (updated) ==================
private suspend fun uploadAudioAndNavigate(
    file: File,
    context: Context,
    navController: NavController,
    selectedSetName: String,
    intervieweeName: String
) {
    try {
        val email = UserPreferences(context).getEmail()
        if (email.isNullOrBlank()) {
            Toast.makeText(context, "Email not found. Please login again.", Toast.LENGTH_SHORT).show()
            return
        }
        val requestFile = file.asRequestBody("audio/m4a".toMediaTypeOrNull())
        val audioBody = MultipartBody.Part.createFormData("audio", file.name, requestFile)
        val textPlain = "text/plain".toMediaType()

        val retrofit = provideRetrofit()
        val service = retrofit.create(UploadApiService::class.java)
        val res = service.uploadAudio(
            audio = audioBody,
            email = email,
            questionSetName = selectedSetName.toRequestBody(textPlain),
            intervieweeName = intervieweeName
        )
        if (res.isSuccessful) {
            val body = res.body()
            if (body != null) {
                Toast.makeText(context, "✅ Upload success", Toast.LENGTH_SHORT).show()
                navController.navigate("savedfiles")
            } else {
                Toast.makeText(context, "❌ Empty response.", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(context, "❌ Upload failed: ${res.code()}", Toast.LENGTH_SHORT).show()
        }
    } catch (e: Exception) {
        Toast.makeText(context, "❌ Error: ${e.message}", Toast.LENGTH_SHORT).show()
    }
}

private fun String.urlEncode(): String =
    java.net.URLEncoder.encode(this, Charsets.UTF_8.name())
