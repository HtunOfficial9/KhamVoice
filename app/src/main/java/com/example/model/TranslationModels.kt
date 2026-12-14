package com.example.model

data class LanguageTranslation(
    val language: VoiceLanguage,
    val text: String,
    val phonetic: String
)

data class VoiceTranslationResult(
    val id: String,
    val timestampMillis: Long,
    val detectedSourceLanguage: VoiceLanguage,
    val targetLanguage: VoiceLanguage,
    val sourceTranscript: String,
    val sourcePhonetic: String,
    val targetTranslation: String,
    val targetPhonetic: String,
    val culturalNote: String,
    val allTranslations: Map<VoiceLanguage, LanguageTranslation>
)

data class QuickPhrase(
    val id: String,
    val categoryBurmese: String,
    val meaningBurmese: String,
    val translations: Map<VoiceLanguage, LanguageTranslation>
)

object QuickPhraseCatalog {
    val phrases: List<QuickPhrase> = listOf(
        QuickPhrase(
            id = "greet_hello",
            categoryBurmese = "နှုတ်ဆက်စကား",
            meaningBurmese = "မင်္ဂလာပါ / နေကောင်းလား",
            translations = mapOf(
                VoiceLanguage.BURMESE to LanguageTranslation(
                    VoiceLanguage.BURMESE,
                    "မင်္ဂလာပါ၊ နေကောင်းပါသလား။",
                    "Min-ga-la-ba, nay-kaung-ba-tha-la?"
                ),
                VoiceLanguage.THAI to LanguageTranslation(
                    VoiceLanguage.THAI,
                    "สวัสดีครับ สบายดีไหมครับ",
                    "Sa-wat-dee khrap, sa-bai-dee mai khrap"
                ),
                VoiceLanguage.PAO to LanguageTranslation(
                    VoiceLanguage.PAO,
                    "မင်္ဂလာႏဒျာႏဩ၊ အုံဟောဝ်နေဟောင်း",
                    "Ming-ga-la dya aw, ohn haw nay haung"
                ),
                VoiceLanguage.SHAN to LanguageTranslation(
                    VoiceLanguage.SHAN,
                    "မႂ်ႇသုင်ၶႃႈ၊ ယူႇလီယူႇၶႃႈႁႃႉ",
                    "Mai sung kha, yuu lee yuu kha ha"
                )
            )
        ),
        QuickPhrase(
            id = "thank_you",
            categoryBurmese = "ကျေးဇူးတင်စကား",
            meaningBurmese = "ကျေးဇူးအများကြီးတင်ပါတယ်",
            translations = mapOf(
                VoiceLanguage.BURMESE to LanguageTranslation(
                    VoiceLanguage.BURMESE,
                    "ကျေးဇူးအများကြီးတင်ပါတယ်။",
                    "Kyay-zu a-myar-gyi tin-ba-de"
                ),
                VoiceLanguage.THAI to LanguageTranslation(
                    VoiceLanguage.THAI,
                    "ขอบคุณมากครับ",
                    "Khop-khun mak khrap"
                ),
                VoiceLanguage.PAO to LanguageTranslation(
                    VoiceLanguage.PAO,
                    "ကေꩻဇူꩻတင်ႏငါႏမွေးစွဉ်ႏဩ",
                    "Kay-zu tin nga mway sun aw"
                ),
                VoiceLanguage.SHAN to LanguageTranslation(
                    VoiceLanguage.SHAN,
                    "ယိၼ်းၸူမ်းၼမ်ၼမ်ၶႃႈ",
                    "Yin zoom nam nam kha"
                )
            )
        ),
        QuickPhrase(
            id = "how_much",
            categoryBurmese = "ဈေးဝယ်စကား",
            meaningBurmese = "ဒါ ဘယ်လောက်ကျလဲ",
            translations = mapOf(
                VoiceLanguage.BURMESE to LanguageTranslation(
                    VoiceLanguage.BURMESE,
                    "ဒါ ဘယ်လောက်ပေးရမလဲ။",
                    "Da be-lauk pay-ya-ma-le?"
                ),
                VoiceLanguage.THAI to LanguageTranslation(
                    VoiceLanguage.THAI,
                    "อันนี้ราคาเท่าไหร่ครับ",
                    "An-nee ra-kha thao-rai khrap"
                ),
                VoiceLanguage.PAO to LanguageTranslation(
                    VoiceLanguage.PAO,
                    "ယိုတဗာႏနဝ်ꩻ ငိုꩻခွိုင်းမုဲင်ꩻဟောင်း",
                    "Yo ta ba naw ngoi khoi mai haung"
                ),
                VoiceLanguage.SHAN to LanguageTranslation(
                    VoiceLanguage.SHAN,
                    "ဢၼ်ၼႆႉၵႃႈႁိုဝ်ၶႃႈ",
                    "An nai ka hue kha"
                )
            )
        ),
        QuickPhrase(
            id = "eat_rice",
            categoryBurmese = "အစားအသောက်",
            meaningBurmese = "ထမင်းစားပြီးပြီလား",
            translations = mapOf(
                VoiceLanguage.BURMESE to LanguageTranslation(
                    VoiceLanguage.BURMESE,
                    "ထမင်းစားပြီးပြီလား။",
                    "Htamin sa-pyi-bi-la?"
                ),
                VoiceLanguage.THAI to LanguageTranslation(
                    VoiceLanguage.THAI,
                    "กินข้าวหรือยังครับ",
                    "Kin khao rue yang khrap"
                ),
                VoiceLanguage.PAO to LanguageTranslation(
                    VoiceLanguage.PAO,
                    "အံႏဒဲဉ်ထွူလဲဉ်းဟောင်း",
                    "Am den htu len haung"
                ),
                VoiceLanguage.SHAN to LanguageTranslation(
                    VoiceLanguage.SHAN,
                    "ၵိၼ်ၶဝ်ႈယဝ်ႉႁႃႉ",
                    "Kin khao yao ha"
                )
            )
        ),
        QuickPhrase(
            id = "help_me",
            categoryBurmese = "အကူအညီ",
            meaningBurmese = "ကျေးဇူးပြုပြီး ကူညီပါဦး",
            translations = mapOf(
                VoiceLanguage.BURMESE to LanguageTranslation(
                    VoiceLanguage.BURMESE,
                    "ကျေးဇူးပြုပြီး ကူညီပေးပါဦး။",
                    "Kyay-zu-pyu-pyi ku-nyi pay-ba-oo"
                ),
                VoiceLanguage.THAI to LanguageTranslation(
                    VoiceLanguage.THAI,
                    "กรุณาช่วยหน่อยได้ไหมครับ",
                    "Ka-ru-na chuai noi dai mai khrap"
                ),
                VoiceLanguage.PAO to LanguageTranslation(
                    VoiceLanguage.PAO,
                    "ကေꩻဇူꩻပျုပျု စွဲးကမ်းကိုဖေႏသွော့ဩ",
                    "Kay-zu pyu pyu sway kam ko pay saw aw"
                ),
                VoiceLanguage.SHAN to LanguageTranslation(
                    VoiceLanguage.SHAN,
                    "ၶႅၼ်းတေႃႈ ၸွႆႈထႅမ်ပၼ်ၵမ်းၼိုင်ႈၶႃႈ",
                    "Khen taw zoi them pan kam nueng kha"
                )
            )
        ),
        QuickPhrase(
            id = "where_restroom",
            categoryBurmese = "ခရီးသွား",
            meaningBurmese = "သန့်စင်ခန်း ဘယ်မှာလဲ",
            translations = mapOf(
                VoiceLanguage.BURMESE to LanguageTranslation(
                    VoiceLanguage.BURMESE,
                    "သန့်စင်ခန်း ဘယ်နားမှာရှိလဲ။",
                    "Than-sin-khan be-na-hma shi-le?"
                ),
                VoiceLanguage.THAI to LanguageTranslation(
                    VoiceLanguage.THAI,
                    "ห้องน้ำอยู่ที่ไหนครับ",
                    "Hong-nam yu thi-nai khrap"
                ),
                VoiceLanguage.PAO to LanguageTranslation(
                    VoiceLanguage.PAO,
                    "ထာꩻလွေꩻတဖူꩻခန်ꩻ အဝ်ႏမုဲင်ꩻကိုဟောင်း",
                    "Hta lway ta-phu khan aw mai ko haung"
                ),
                VoiceLanguage.SHAN to LanguageTranslation(
                    VoiceLanguage.SHAN,
                    "ႁွင်ႈၼမ်ႉမီးတီႈလႂ်ၶႃႈ",
                    "Hong nam mee tee lai kha"
                )
            )
        )
    )
}
