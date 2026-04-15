package com.proptit.mad.api

import com.proptit.mad.api.entity.HomeSectionEntity
import com.proptit.mad.api.entity.GroqChatRequest
import com.proptit.mad.api.entity.GroqChatResponse
import com.proptit.mad.domain.model.ReceiptRequest
import com.proptit.mad.domain.model.ReceiptResponse
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Url

interface ApiService {
    @GET
    suspend fun downloadFile(@Url fileUrl: String): Response<ResponseBody>

    @GET("home-sections.json")
    suspend fun getApiData(): BaseResponse<ArrayList<HomeSectionEntity>>

    @POST
    suspend fun processReceipt(
        @Url url: String,
        @Body request: ReceiptRequest
    ): ReceiptResponse

    @POST
    suspend fun generateGroqInsight(
        @Url url: String,
        @Header("Authorization") authHeader: String,
        @Body request: GroqChatRequest,
    ): GroqChatResponse
}
