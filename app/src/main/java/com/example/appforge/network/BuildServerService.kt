package com.example.appforge.network

import com.example.appforge.data.models.BuildRequest
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

interface BuildServerService {

    @POST("build")
    suspend fun buildApk(@Body request: BuildRequest): Response<ResponseBody>
}
