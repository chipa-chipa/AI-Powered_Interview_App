package com.example.hitechsquadapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavController
import com.example.hitechsquadapp.ui.components.RmitFooter
import com.example.hitechsquadapp.ui.components.RmitHeader
import com.example.hitechsquadapp.model.Recording
import com.example.hitechsquadapp.network.RetrofitClient
import com.example.hitechsquadapp.UserPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.hitechsquadapp.R


@Composable
fun FilesScreen(navController: NavController) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var recordings by remember { mutableStateOf<List<Recording>>(emptyList()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var email by remember { mutableStateOf<String?>(null) }

    // Dialog & progress state
    var pendingDelete by remember { mutableStateOf<Recording?>(null) }
    var deleting by remember { mutableStateOf(false) }

    // Submitting flag + which file is being submitted
    var submitting by remember { mutableStateOf(false) }
    var submittingFile by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        coroutineScope.launch {
            withContext(Dispatchers.IO) {
                val prefs = UserPreferences(context)
                email = prefs.getEmail()
            }

            if (!email.isNullOrBlank()) {
                try {
                    val response = RetrofitClient.apiService.getRecordings(
                        email = email!!,
                        questionSet = ""
                    )
                    recordings = response
                } catch (e: Exception) {
                    errorMessage = "Failed to fetch recordings: ${e.message}"
                }
            } else {
                errorMessage = "User email not found. Please login again."
            }
        }
    }

    Image(
        painter = painterResource(id = R.drawable.bg),
        contentDescription = null,
        modifier = Modifier.fillMaxSize(),
        contentScale = ContentScale.Crop
    )

    Column(modifier = Modifier.fillMaxSize()) {
        RmitHeader()
        Spacer(modifier = Modifier.height(12.dp))

        errorMessage?.let {
            Text(text = it, color = Color.Red, modifier = Modifier.padding(16.dp))
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp)
        ) {
            items(recordings) { item ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp)
                        .background(Color(0xFF838383).copy(alpha = 0.7f), shape = RoundedCornerShape(20.dp))
                        .padding(12.dp)

                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                val displayName = remember(item.interviewee_name) {
                                    (item.interviewee_name ?: "Unknown")
                                        .trim()
                                        .replace(Regex("""^["“”'’]+|["“”'’]+$"""), "")
                                        .ifBlank { "Unknown" }
                                }
                                Text(
                                    text = "$displayName Recording",
                                    color = Color.White,
                                    fontSize = 20.sp
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(text = item.file_name, color = Color.White, fontSize = 16.sp)
                            }
                        }

                        val buttonWidth = 100.dp
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.wrapContentWidth(Alignment.End)
                        ) {
                            Button(
                                onClick = { navController.navigate("recordingfiles/${item.file_name}") },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0061A8)),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.width(buttonWidth).height(36.dp),
                            ) { Text("VIEW", color = Color.White, fontSize = 12.sp, maxLines = 1) }

                            Button(
                                onClick = {
                                    if (email.isNullOrBlank()) {
                                        errorMessage = "User email not found. Please login again."
                                        return@Button
                                    }
                                    coroutineScope.launch {
                                        submitting = true
                                        submittingFile = item.file_name
                                        try {
                                            val resp = RetrofitClient.apiService.submitRecording(
                                                email = email!!,
                                                fileName = item.file_name
                                            )
                                            if (resp.isSuccessful) {
                                                val name = (item.interviewee_name ?: "Unknown")
                                                    .trim()
                                                    .replace(Regex("""^["“”'’]+|["“”'’]+$"""), "")
                                                    .ifBlank { "Unknown" }

                                                Toast.makeText(
                                                    context,
                                                    "Submitted $name recording",
                                                    Toast.LENGTH_SHORT
                                                ).show()

                                                // Do NOT remove from list; do NOT change errorMessage
                                            } else {
                                                errorMessage = "Submit failed (${resp.code()})."
                                            }
                                        } catch (e: Exception) {
                                            errorMessage = "Submit error: ${e.message}"
                                        } finally {
                                            submitting = false
                                            submittingFile = null
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00B050)),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.width(buttonWidth).height(36.dp),
                                enabled = !submitting || submittingFile == item.file_name  // allow spinner on that item
                            ) {
                                if (submitting && submittingFile == item.file_name) {
                                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                                } else {
                                    Text("SUBMIT", color = Color.White, fontSize = 12.sp, maxLines = 1)
                                }
                            }

                            // Delete (confirm dialog)
                            Button(
                                onClick = { pendingDelete = item },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD51224)),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.width(buttonWidth).height(36.dp),
                                enabled = !deleting
                            ) { Text("DELETE", color = Color.White, fontSize = 12.sp, maxLines = 1) }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Button(
                onClick = { navController.navigate(route = "dashboard") },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00B050))
            ) { Text("Back To Homepage", color = Color.White) }
        }

        Spacer(modifier = Modifier.height(12.dp))
        RmitFooter()
    }

    // Confirm dialog for delete
    if (pendingDelete != null) {
        val item = pendingDelete!!
        AlertDialog(
            onDismissRequest = { if (!deleting) pendingDelete = null },
            title = { Text("Delete recording?") },
            text = {
                Text(
                    "Are you sure you want to delete “${item.file_name}”? " +
                            "This will remove it from your account."
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !deleting,
                    onClick = {
                        coroutineScope.launch {
                            if (email.isNullOrBlank()) return@launch
                            deleting = true
                            try {
                                val resp = RetrofitClient.apiService
                                    .deleteRecording(email = email!!, fileName = item.file_name)
                                if (resp.isSuccessful) {
                                    recordings = recordings.filterNot { it.file_name == item.file_name }
                                    pendingDelete = null
                                } else {
                                    val code = resp.code()
                                    errorMessage = "Delete failed ($code)."
                                }
                            } catch (e: Exception) {
                                errorMessage = "Delete error: ${e.message}"
                            } finally {
                                deleting = false
                            }
                        }
                    }
                ) {
                    if (deleting) CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Delete", color = Color(0xFFD51224))
                }
            },
            dismissButton = {
                TextButton(enabled = !deleting, onClick = { pendingDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
