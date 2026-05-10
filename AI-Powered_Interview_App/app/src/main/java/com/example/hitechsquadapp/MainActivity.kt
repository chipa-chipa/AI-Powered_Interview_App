package com.example.hitechsquadapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.hitechsquadapp.ui.screens.DashboardScreen
import com.example.hitechsquadapp.ui.screens.FilesScreen
import com.example.hitechsquadapp.ui.theme.HiTechSquadAppTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HiTechSquadAppTheme {
                AppNavigation()
            }

        }
    }
}

@Composable
fun AppNavigation() {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = "welcome") {
        composable("welcome") { WelcomeScreen(navController) }
        composable("login") { LoginScreen(navController) }
        composable("dashboard") { DashboardScreen(navController) }
        composable("recording") { RecordingScreen(navController) }
        composable("savedfiles") { FilesScreen(navController) }
        composable("recordingfiles/{fileName}") { backStackEntry ->
            val fileName = backStackEntry.arguments?.getString("fileName")
            ViewRecordingScreen(navController, fileName)
        }



    }
}
