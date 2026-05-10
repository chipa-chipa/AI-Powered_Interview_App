package com.example.hitechsquadapp.network

import com.example.hitechsquadapp.model.Question
import com.example.hitechsquadapp.model.Recording
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.Query

data class LoginRequest(val email: String, val password: String)
data class LoginResponse(val success: Boolean, val message: String)
data class UserProfile(val username: String?, val email: String)

interface ApiService {

    @Headers("Content-Type: application/json")

    //API Logib
    @POST("/api/login")
    suspend fun login(@Body request: LoginRequest): Response<LoginResponse>

    // API Signout
    @POST("/api/signout")
    suspend fun signOut(): Response<LoginResponse>

    // API Recording
    @Headers("Cache-Control: no-cache", "Pragma: no-cache")
    @GET("/api/recordings")
    suspend fun getRecordings(
        @Query("email") email: String,
        @Query("limit") limit: Int = 1000,
        @Query("questionSet") questionSet: String? = null,
        @Query("t") t: Long = System.currentTimeMillis()
    ): List<Recording>

    //Api QuestionSet
    @Headers("Cache-Control: no-cache", "Pragma: no-cache")
    @GET("/api/questions")
    suspend fun getAllQuestions(
        @Query("t") t: Long = System.currentTimeMillis()
    ): List<Question>

    // Delete Function API
    @DELETE("api/recordings")
    suspend fun deleteRecording(
        @Query("email") email: String,
        @Query("file_name") fileName: String
    ): Response<Unit>

    // API Submit
    @POST("/api/submit-recording")
    suspend fun submitRecording(
        @Query("email") email: String,
        @Query("file_name") fileName: String
    ): retrofit2.Response<Unit>

    //API User
    @GET("/api/user")
    suspend fun getUser(@Query("email") email: String): Response<UserProfile>

}
