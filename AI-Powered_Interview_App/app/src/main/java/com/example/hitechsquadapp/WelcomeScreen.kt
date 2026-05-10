package com.example.hitechsquadapp

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import kotlinx.coroutines.delay
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import com.example.hitechsquadapp.ui.components.RmitHeader
import com.example.hitechsquadapp.ui.components.RmitFooter

@Composable
fun WelcomeScreen(navController: NavController) {
    LaunchedEffect(Unit) {
        delay(2000)
        navController.navigate("login") {
            popUpTo("welcome") { inclusive = true }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        RmitHeader()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
        ) {
            Image(
                painter = painterResource(id = R.drawable.water_mark),
                contentDescription = null,
                modifier = Modifier
                    .size(250.dp)
                    .align(Alignment.Center),
                alpha = 0.50f
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_megaphone),
                    contentDescription = "Megaphone",
                    modifier = Modifier.size(120.dp)
                )
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = "HiTech Squad",
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Sign in with RMIT Account",
                    fontSize = 18.sp
                )
                Spacer(modifier = Modifier.height(80.dp))
                Text(
                    text = "This app only available for staff and RMIT students",
                    fontSize = 12.sp
                )
            }
        }


        RmitFooter()
    }
}
