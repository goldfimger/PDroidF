package com.example.data

data class AiAnalysisResult(
    val summary: String,
    val isPlaceholder: Boolean,
    val notice: String
)

interface AiRepository {
    suspend fun analyzeDocumentWithHighThinking(
        documentTitle: String,
        extractedText: String,
        userPrompt: String
    ): AiAnalysisResult
}

/**
 * Fallback placeholder repository used when Firebase AI Logic is not enabled.
 * Provides clearly labeled sample output and an in-app notice explaining that
 * live Gemini cloud reasoning requires enabling Firebase.
 */
class PlaceholderAiRepository : AiRepository {
    override suspend fun analyzeDocumentWithHighThinking(
        documentTitle: String,
        extractedText: String,
        userPrompt: String
    ): AiAnalysisResult {
        val wordCount = extractedText.trim().split(Regex("\\s+")).count { it.isNotBlank() }
        val preview = extractedText.trim().take(180).ifBlank { "(Teks kosong atau belum dipindai OCR)" }
        return AiAnalysisResult(
            summary = "[Contoh Respons Placeholder — Mode AI Belum Terhubung]\n\n" +
                "Dokumen: $documentTitle ($wordCount kata)\n" +
                "Permintaan: $userPrompt\n\n" +
                "Cuplikan isi terdeteksi:\n\"$preview\"\n\n" +
                "Catatan: Pemrosesan PDF, OCR lokal (ML Kit), tanda tangan digital, kata sandi, dan konversi DOCX/Gambar tetap berjalan 100% secara lokal di perangkat Anda.",
            isPlaceholder = true,
            notice = "Fitur asisten AI Gemini memerlukan aktivasi Firebase AI Logic."
        )
    }
}
