package com.example.hitechsquadapp.model

import com.google.gson.JsonElement

data class Recording(
        val file_name: String = "",
        val interviewee_name: String? = null,
        val s3_url: String = "",
        val transcript: String = "",
        val summary: String?,
        val suggestions: JsonElement?,
        val questions: String = "",
        val questionSetName: String? = null,
        val question_set: String? = null,
        val questionId: String? = null,
        val uploaded_at: String? = null
)

