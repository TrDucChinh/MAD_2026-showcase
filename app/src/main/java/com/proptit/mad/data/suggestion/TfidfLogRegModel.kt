package com.proptit.mad.data.suggestion

import android.content.Context
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.BufferedReader
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.ln

/**
 * Lightweight TF-IDF + Logistic Regression inference (offline).
 * Model được export từ Python (sklearn) sang JSON nhỏ trong assets.
 */
@Singleton
class TfidfLogRegModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val gson: Gson,
) {
    private var cached: ExportedModel? = null

    fun isReady(): Boolean = loadOrNull() != null

    /**
     * @return map(label -> probability approx) đã softmax.
     */
    fun predictProba(text: String): Map<String, Double> {
        val model = loadOrNull() ?: return emptyMap()
        val tokens = TextNormalizer.tokenizeUniBi(text)
        if (tokens.isEmpty()) return emptyMap()

        val tf = HashMap<Int, Int>()
        for (tok in tokens) {
            val idx = model.vocab[tok] ?: continue
            tf[idx] = (tf[idx] ?: 0) + 1
        }
        if (tf.isEmpty()) return emptyMap()

        // sparse dot: score_k = intercept_k + sum_j (tfidf_j * coef_kj)
        val scores = DoubleArray(model.classes.size) { i -> model.intercept.getOrElse(i) { 0.0 } }
        for ((j, cnt) in tf) {
            val idf = model.idf.getOrElse(j) { 0.0 }
            val tfWeight = 1.0 + ln(cnt.toDouble())
            val xj = tfWeight * idf
            for (k in scores.indices) {
                val w = model.coef.getOrNull(k)?.getOrNull(j) ?: 0.0
                scores[k] += xj * w
            }
        }

        val probs = softmax(scores)
        val out = LinkedHashMap<String, Double>()
        for (i in model.classes.indices) out[model.classes[i]] = probs[i]
        return out
    }

    private fun softmax(logits: DoubleArray): DoubleArray {
        var max = Double.NEGATIVE_INFINITY
        for (v in logits) if (v > max) max = v
        val exps = DoubleArray(logits.size)
        var sum = 0.0
        for (i in logits.indices) {
            val e = kotlin.math.exp(logits[i] - max)
            exps[i] = e
            sum += e
        }
        if (sum <= 0.0) return DoubleArray(logits.size) { 1.0 / logits.size }
        for (i in exps.indices) exps[i] /= sum
        return exps
    }

    private fun loadOrNull(): ExportedModel? {
        cached?.let { return it }
        val loaded = runCatching {
            context.assets.open(ASSET_PATH).use { input ->
                val json = input.bufferedReader().use(BufferedReader::readText)
                gson.fromJson(json, ExportedModel::class.java)
            }
        }.getOrNull()
        val valid = loaded?.takeIf { it.isStructurallyValid() }
        cached = valid
        return valid
    }

    internal data class ExportedModel(
        @SerializedName("classes") val classes: List<String>,
        @SerializedName("vocab") val vocab: Map<String, Int>,
        @SerializedName("idf") val idf: List<Double>,
        @SerializedName("coef") val coef: List<List<Double>>,
        @SerializedName("intercept") val intercept: List<Double>,
    )

    private fun ExportedModel.isStructurallyValid(): Boolean {
        if (classes.isEmpty() || vocab.isEmpty() || idf.isEmpty()) return false
        if (coef.size != classes.size) return false
        if (intercept.size != classes.size) return false
        val nFeat = idf.size
        if (nFeat <= 0) return false
        if (coef.any { it.size != nFeat }) return false
        // vocab index phải nằm trong [0, nFeat)
        if (vocab.values.any { it < 0 || it >= nFeat }) return false
        return true
    }

    companion object {
        const val ASSET_PATH = "ai/category_model_v1.json"
    }
}

