package com.example.hitechsquadapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun RmitFooter() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFFC8102E))
            .padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "© 2025 RMIT University",
            fontSize = 12.sp,
            color = Color.White
        )
    }
}
