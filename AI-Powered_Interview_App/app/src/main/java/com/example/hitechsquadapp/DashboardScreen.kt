package com.example.hitechsquadapp.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.hitechsquadapp.ui.components.RmitFooter
import com.example.hitechsquadapp.ui.components.RmitHeader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.hitechsquadapp.network.RetrofitClient
import com.example.hitechsquadapp.UserPreferences
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Brush
import com.example.hitechsquadapp.R

// DashboardScreen.kt
@Composable
fun DashboardScreen(navController: NavController) {
    val coroutineScope = rememberCoroutineScope()
    val api = remember { RetrofitClient.apiService }
    var signingOut by remember { mutableStateOf(false) }
    val context = LocalContext.current

    // Username
    var username by remember { mutableStateOf<String?>(null) }
    var email by remember { mutableStateOf<String?>(null) }

    // Username fetch on enter
    LaunchedEffect(Unit) {
        // get saved email
        email = withContext(Dispatchers.IO) { UserPreferences(context).getEmail() }
        email?.let { em ->
            // try API profile
            runCatching { api.getUser(em) }.onSuccess { resp ->
                if (resp.isSuccessful) {
                    username = resp.body()?.username?.takeIf { it.isNotBlank() }
                }
            }
            if (username.isNullOrBlank()) {
                username = em.substringBefore("@").ifBlank { null }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(id = R.drawable.bghomepage),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.25f),
                            Color.Transparent
                        )
                    )
                )
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        RmitHeader()
        Text(
            text = "FIELD TALKS!",
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 50.dp, start = 16.dp, end = 16.dp),
            fontSize = 50.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            color = Color.White
        )

        if (!username.isNullOrBlank()) {
            Text(
                text = "Welcome Back, $username !",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, start = 16.dp, end = 16.dp),
                fontSize = 26.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                color = Color.White
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(bottom = 100.dp)
        ) {
            OutlinedCard(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp)
                    .fillMaxWidth()
                    .wrapContentHeight(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.outlinedCardColors(
                    containerColor = Color(0xFFD2D2D2).copy(alpha = 0.8f)
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Start Your Recording Here!",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = { navController.navigate("recording") },
                        colors = ButtonDefaults.buttonColors(Color.Red),
                        shape = MaterialTheme.shapes.medium
                    ) { Text("START", color = Color.White) }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Button(
                onClick = { navController.navigate(route = "savedfiles") },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00B050))
            ) { Text("SAVED FILES", color = Color.White) }

            Button(
                onClick = {
                    if (signingOut) return@Button
                    signingOut = true
                    coroutineScope.launch {
                        try {
                            runCatching { api.signOut() }
                            withContext(Dispatchers.IO) { UserPreferences(context).clear() }
                        } finally {
                            signingOut = false
                            navController.navigate("login") {
                                popUpTo(navController.graph.id) { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    }
                },
                enabled = !signingOut,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD51224))
            ) {
                if (signingOut) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp),
                        color = Color.White
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text("SIGN OUT", color = Color.White)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        RmitFooter()
    }
}

