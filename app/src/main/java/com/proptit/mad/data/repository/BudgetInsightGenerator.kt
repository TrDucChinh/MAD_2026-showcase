package com.proptit.mad.data.repository

import com.proptit.mad.BuildConfig
import com.proptit.mad.api.ApiService
import com.proptit.mad.api.entity.GroqChatRequest
import com.proptit.mad.api.entity.GroqMessage
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BudgetInsightGenerator @Inject constructor(
    private val apiService: ApiService,
) {
    suspend fun generateInsight(
        budgetName: String,
        categoryName: String,
        usedAmount: Double,
        limitAmount: Double,
        percent: Int,
    ): String {
        val apiKey = BuildConfig.GROQ_API_KEY.trim()
        if (apiKey.isBlank()) {
            return "Ban dang vuot ngan sach $categoryName ($percent%). Hay uu tien cat giam cac khoan chi khong thiet yeu trong 3 ngay toi."
        }
        val prompt = """
            Ban la tro ly tai chinh ca nhan.
            Du lieu:
            - Ten budget: $budgetName
            - Danh muc: $categoryName
            - Da dung: $usedAmount
            - Han muc: $limitAmount
            - Ti le: $percent%
            Hay dua ra 3 goi y ngan gon bang tieng Viet de kiem soat chi tieu ngay lap tuc.
        """.trimIndent()
        return runCatching {
            val response = apiService.generateGroqInsight(
                url = "https://api.groq.com/openai/v1/chat/completions",
                authHeader = "Bearer $apiKey",
                request = GroqChatRequest(
                    model = BuildConfig.GROQ_MODEL.ifBlank { "llama-3.3-70b-versatile" },
                    messages = listOf(
                        GroqMessage(
                            role = "system",
                            content = "Ban la tro ly tai chinh ca nhan, tra loi ngan gon va thuc dung.",
                        ),
                        GroqMessage(
                            role = "user",
                            content = prompt,
                        ),
                    ),
                ),
            )
            response.choices
                ?.firstOrNull()
                ?.message
                ?.content
                ?.trim()
                ?.ifBlank { null }
        }.getOrNull() ?: "Ban da vuot ngan sach $categoryName. Goi y: dat gioi han chi theo ngay va tam dung cac khoan chi phat sinh khong can thiet."
    }
}
