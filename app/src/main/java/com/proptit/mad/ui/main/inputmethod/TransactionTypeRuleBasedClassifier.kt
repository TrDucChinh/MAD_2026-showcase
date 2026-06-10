package com.proptit.mad.ui.main.inputmethod

import java.text.Normalizer
import java.util.Locale

/**
 * Bộ phân loại loại giao dịch dựa trên rule (NLP cục bộ).
 *
 * ## Phương pháp:
 * - Tính điểm cho hai nhóm từ khóa: CHI TIÊU và THU NHẬP
 * - Mỗi từ khóa có trọng số khác nhau (1-4)
 * - Nhóm nào điểm cao hơn → đó là loại giao dịch
 * - Mặc định: EXPENSE nếu bằng điểm hoặc không có tín hiệu
 *
 * ## Ví dụ:
 * - "mua cà phê 35k" → EXPENSE (từ "mua" = 3 điểm)
 * - "nhận lương tháng 7" → INCOME (từ "nhận" = 4, "lương" = 4)
 *
 * Object Kotlin (singleton), không cần inject.
 */
object TransactionTypeRuleBasedClassifier {

    /** Kết quả phân loại */
    enum class TransactionType {
        EXPENSE,  // Chi tiêu
        INCOME,   // Thu nhập
    }

    /**
     * Phân loại văn bản giao dịch thành Thu nhập hoặc Chi tiêu.
     *
     * @param rawText văn bản thô từ nhận diện giọng nói (có dấu OK)
     * @return [TransactionType.INCOME] hoặc [TransactionType.EXPENSE]
     */
    fun classify(rawText: String): TransactionType {
        val text = normalize(rawText)
        if (text.isBlank()) return TransactionType.EXPENSE

        var expenseScore = 0
        var incomeScore = 0

        // Tính điểm cho từng keyword có trong văn bản
        EXPENSE_KEYWORDS.forEach { keyword ->
            if (containsWord(text, keyword)) expenseScore += keywordWeight(keyword)
        }
        INCOME_KEYWORDS.forEach { keyword ->
            if (containsWord(text, keyword)) incomeScore += keywordWeight(keyword)
        }

        // Thu nhập thắng chỉ khi điểm cao hơn rõ ràng
        return when {
            incomeScore > expenseScore -> TransactionType.INCOME
            else -> TransactionType.EXPENSE
        }
    }

    /**
     * Chuẩn hóa văn bản trước khi so khớp:
     * - Lowercase
     * - Bỏ dấu tiếng Việt
     * - Xóa ký tự đặc biệt, giữ chữ-số-khoảng trắng
     *
     * @param text văn bản thô
     * @return văn bản đã chuẩn hóa
     */
    private fun normalize(text: String): String {
        val lower = text.lowercase(Locale.getDefault()).trim()
        return Normalizer.normalize(lower, Normalizer.Form.NFD)
            .replace("\\p{M}+".toRegex(), "")
            .replace("[^a-z0-9\\s]".toRegex(), " ")
            .replace("\\s+".toRegex(), " ")
            .trim()
    }

    /**
     * Kiểm tra keyword có xuất hiện như từ độc lập trong text không (word boundary).
     * Tránh khớp sai: "mua" không nằm trong "mua sắm" nếu dùng contains đơn thuần.
     *
     * @param text văn bản đã chuẩn hóa
     * @param keyword từ khóa cần tìm
     * @return true nếu từ khóa xuất hiện ở ranh giới từ
     */
    private fun containsWord(text: String, keyword: String): Boolean {
        val escaped = Regex.escape(keyword)
        return Regex("(^|\\s)$escaped(\\s|$)").containsMatchIn(text)
    }

    /**
     * Trọng số của từ khóa.
     * Từ khóa đặc trưng hơn → điểm cao hơn.
     *
     * Thang điểm:
     * - 4: Rất đặc trưng ("lương", "thưởng", "thanh toán")
     * - 3: Đặc trưng khá ("mua", "đóng", "nộp")
     * - 2: Chung chung (mặc định)
     *
     * @param keyword từ khóa cần tra cứu trọng số
     */
    private fun keywordWeight(keyword: String): Int {
        return when (keyword) {
            "thuong", "nhan", "luong", "thu nhap", "hoan tien", "bonus", "hoa hong" -> 4
            "mua", "dong", "thanh toan", "tra", "dong hoc", "nop", "chi" -> 3
            else -> 2
        }
    }

    // ──────────────────────── Keyword Lists ─────────────────────────

    /** Từ khóa đặc trưng cho CHI TIÊU */
    private val EXPENSE_KEYWORDS = listOf(
        "mua",        // mua hàng
        "dong",       // đóng tiền
        "thanh toan", // thanh toán
        "tra",        // trả nợ, trả tiền
        "dong hoc",   // đóng học phí
        "nop",        // nộp tiền
        "chi",        // chi tiêu
        "an",         // ăn uống
        "uong",       // uống nước
        "xang",       // xăng xe
        "grab",       // đặt xe
        "taxi",       // taxi
        "sua",        // sửa chữa
        "sua tam",    // sữa tắm
        "dau goi",    // dầu gội
        "hoc phi",    // học phí
    )

    /** Từ khóa đặc trưng cho THU NHẬP */
    private val INCOME_KEYWORDS = listOf(
        "thuong",      // thưởng
        "nhan",        // nhận tiền
        "luong",       // lương
        "thu nhap",    // thu nhập
        "hoan tien",   // hoàn tiền
        "bonus",       // tiền thưởng
        "hoa hong",    // hoa hồng
        "chuyen khoan", // chuyển khoản nhận
        "kiem",        // kiếm được
        "lai",         // lãi suất
        "phu cap",     // phụ cấp
    )
}
