package com.atol.meetary.data.remote

data class GeminiModelOption(
    val id: String,
    val displayName: String,
    val freeTierAvailable: Boolean,
    val rpmLimit: Int?,
    val tpmLimitLabel: String,
    val rpdLimit: Int?,
    val tierNoteId: String,
    val tierNoteEn: String,
    val isLiveSynced: Boolean = false,
    val tpmLimit: Long? = parseTpmLimit(tpmLimitLabel)
) {
    fun rateLimitCompactLabel(): String {
        if (!freeTierAvailable) return "Paid / Billing"
        val rpm = rpmLimit?.let { "$it RPM" } ?: "-"
        val rpd = rpdLimit?.let { "$it RPD" } ?: "-"
        return "$rpm  |  $tpmLimitLabel  |  $rpd"
    }

    companion object {
        fun parseTpmLimit(label: String): Long? {
            val match = Regex("""(\d+(?:\.\d+)?)\s*([KM])?\b""", RegexOption.IGNORE_CASE)
                .find(label) ?: return null
            val num = match.groupValues[1].toDoubleOrNull() ?: return null
            return when (match.groupValues[2].uppercase()) {
                "M" -> (num * 1_000_000.0).toLong()
                "K" -> (num * 1_000.0).toLong()
                else -> num.toLong()
            }
        }
    }
}

object GeminiModelCatalog {

    const val DEFAULT_MODEL_ID = "gemini-flash-lite-latest"

    // Curated Google AI Studio models with reference Free Tier rate limits (per project).
    val curatedModels: List<GeminiModelOption> = listOf(
        GeminiModelOption(
            id = "gemini-flash-lite-latest",
            displayName = "Gemini Flash-Lite (Latest)",
            freeTierAvailable = true,
            rpmLimit = 15,
            tpmLimitLabel = "250K TPM",
            rpdLimit = 500,
            tierNoteId = "Rekomendasi untuk rekaman chunk: kuota harian Free Tier paling lega.",
            tierNoteEn = "Recommended for chunked meetings: highest Free Tier daily quota."
        ),
        GeminiModelOption(
            id = "gemini-flash-latest",
            displayName = "Gemini Flash (Latest)",
            freeTierAvailable = true,
            rpmLimit = 5,
            tpmLimitLabel = "250K TPM",
            rpdLimit = 20,
            tierNoteId = "Kualitas ringkasan lebih tinggi, namun batas RPD Free Tier lebih ketat.",
            tierNoteEn = "Higher synthesis quality with stricter Free Tier daily request caps."
        ),
        GeminiModelOption(
            id = "gemini-2.5-flash-lite",
            displayName = "Gemini 2.5 Flash-Lite",
            freeTierAvailable = true,
            rpmLimit = 15,
            tpmLimitLabel = "250K TPM",
            rpdLimit = 1000,
            tierNoteId = "Versi stabil terkunci, hemat kuota untuk banyak segmen audio.",
            tierNoteEn = "Version-locked stable Flash-Lite suited for high-frequency audio chunks."
        ),
        GeminiModelOption(
            id = "gemini-2.5-flash",
            displayName = "Gemini 2.5 Flash",
            freeTierAvailable = true,
            rpmLimit = 10,
            tpmLimitLabel = "250K TPM",
            rpdLimit = 250,
            tierNoteId = "Versi stabil seimbang untuk transkrip dan ringkasan MoM.",
            tierNoteEn = "Balanced stable model for transcription and MoM synthesis."
        ),
        GeminiModelOption(
            id = "gemini-2.5-pro",
            displayName = "Gemini 2.5 Pro",
            freeTierAvailable = false,
            rpmLimit = null,
            tpmLimitLabel = "Billing",
            rpdLimit = null,
            tierNoteId = "Penalaran mendalam; umumnya memerlukan billing aktif di AI Studio.",
            tierNoteEn = "Deep reasoning; typically requires an active billing account in AI Studio."
        )
    )

    fun findById(modelId: String): GeminiModelOption {
        val clean = modelId.trim().removePrefix("models/")
        return curatedModels.firstOrNull { it.id.equals(clean, ignoreCase = true) }
            ?: inferMetadata(clean, clean, isLiveSynced = false)
    }

    fun inferMetadata(
        modelId: String,
        displayName: String,
        isLiveSynced: Boolean
    ): GeminiModelOption {
        val cleanId = modelId.trim().removePrefix("models/")
        val curated = curatedModels.firstOrNull { it.id.equals(cleanId, ignoreCase = true) }
        if (curated != null) {
            return curated.copy(
                displayName = displayName.ifBlank { curated.displayName },
                isLiveSynced = isLiveSynced
            )
        }
        val lower = cleanId.lowercase()
        return when {
            lower.contains("flash-lite") -> GeminiModelOption(
                id = cleanId,
                displayName = displayName.ifBlank { cleanId },
                freeTierAvailable = true,
                rpmLimit = 15,
                tpmLimitLabel = "250K TPM",
                rpdLimit = 500,
                tierNoteId = "Estimasi grup Flash-Lite (cek kuota pasti di dashboard AI Studio).",
                tierNoteEn = "Flash-Lite tier reference (check exact live caps in AI Studio).",
                isLiveSynced = isLiveSynced
            )
            lower.contains("flash") -> GeminiModelOption(
                id = cleanId,
                displayName = displayName.ifBlank { cleanId },
                freeTierAvailable = true,
                rpmLimit = 5,
                tpmLimitLabel = "250K TPM",
                rpdLimit = 20,
                tierNoteId = "Estimasi grup Flash Free Tier (cek kuota pasti di dashboard AI Studio).",
                tierNoteEn = "Flash Free Tier reference (check exact live caps in AI Studio).",
                isLiveSynced = isLiveSynced
            )
            else -> GeminiModelOption(
                id = cleanId,
                displayName = displayName.ifBlank { cleanId },
                freeTierAvailable = false,
                rpmLimit = null,
                tpmLimitLabel = "Check AI Studio",
                rpdLimit = null,
                tierNoteId = "Batas kuota mengikuti tier proyek di Google AI Studio.",
                tierNoteEn = "Quota depends on your Google AI Studio project tier.",
                isLiveSynced = isLiveSynced
            )
        }
    }

    fun mergeWithLiveModels(liveModels: List<GeminiModelOption>): List<GeminiModelOption> {
        if (liveModels.isEmpty()) return curatedModels
        val merged = LinkedHashMap<String, GeminiModelOption>()
        curatedModels.forEach { merged[it.id.lowercase()] = it }
        liveModels.forEach { live ->
            val key = live.id.lowercase()
            merged[key] = live
        }
        return merged.values.sortedWith(
            compareByDescending<GeminiModelOption> { it.id == DEFAULT_MODEL_ID }
                .thenByDescending { it.freeTierAvailable }
                .thenByDescending { it.rpdLimit ?: 0 }
                .thenBy { it.id }
        )
    }
}
