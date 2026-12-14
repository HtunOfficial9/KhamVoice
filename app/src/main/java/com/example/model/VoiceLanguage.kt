package com.example.model

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import com.example.ui.theme.BurmeseAccent
import com.example.ui.theme.NotoSansMyanmarFamily
import com.example.ui.theme.NotoSansThaiFamily
import com.example.ui.theme.PaoAccent
import com.example.ui.theme.PlusJakartaSansFamily
import com.example.ui.theme.ShanAccent
import com.example.ui.theme.ThaiAccent

enum class VoiceLanguage(
    val code: String,
    val burmeseName: String,
    val shortBurmeseName: String,
    val nativeName: String,
    val englishName: String,
    val accentColor: Color,
    val scriptFont: FontFamily
) {
    AUTO(
        code = "auto",
        burmeseName = "အလိုအလျောက်",
        shortBurmeseName = "Auto",
        nativeName = "Auto",
        englishName = "Auto-detect",
        accentColor = BurmeseAccent,
        scriptFont = PlusJakartaSansFamily
    ),
    THAI(
        code = "thai",
        burmeseName = "ထိုင်း",
        shortBurmeseName = "ထိုင်း",
        nativeName = "ภาษาไทย",
        englishName = "Thai",
        accentColor = ThaiAccent,
        scriptFont = NotoSansThaiFamily
    ),
    PAO(
        code = "pao",
        burmeseName = "ပအိုဝ်း",
        shortBurmeseName = "ပအိုဝ်း",
        nativeName = "ပအိုဝ်ႏဘာႏသာႏ",
        englishName = "Pa'O",
        accentColor = PaoAccent,
        scriptFont = NotoSansMyanmarFamily
    ),
    BURMESE(
        code = "burmese",
        burmeseName = "မြန်မာ",
        shortBurmeseName = "မြန်မာ",
        nativeName = "မြန်မာဘာသာ",
        englishName = "Burmese",
        accentColor = BurmeseAccent,
        scriptFont = NotoSansMyanmarFamily
    ),
    SHAN(
        code = "shan",
        burmeseName = "ရှမ်း",
        shortBurmeseName = "ရှမ်း",
        nativeName = "ၵႂၢမ်းတႆး",
        englishName = "Shan",
        accentColor = ShanAccent,
        scriptFont = NotoSansMyanmarFamily
    );

    companion object {
        val selectableTargets: List<VoiceLanguage> = listOf(THAI, PAO, BURMESE, SHAN)
        val selectableSources: List<VoiceLanguage> = listOf(AUTO, THAI, PAO, BURMESE, SHAN)

        fun fromCode(code: String?): VoiceLanguage {
            val normalized = code.orEmpty().trim().lowercase()
            return entries.firstOrNull {
                it.code == normalized || it.englishName.lowercase() == normalized
            } ?: BURMESE
        }
    }
}
