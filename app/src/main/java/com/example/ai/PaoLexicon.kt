package com.example.ai

import com.example.model.LanguageTranslation
import com.example.model.VoiceLanguage

/**
 * Verified Taunggyi / Southern Pa'O (ပအိုဝ်ႏ) phrase memory and lexical-grammar grounding.
 * Used both as an exact-match fast path for high-frequency expressions and as an
 * authoritative linguistic reference for the dedicated Pa'O AI translation stage.
 */
object PaoLexicon {

    private data class VerifiedPaoEntry(
        val canonicalKeys: List<String>,
        val paoText: String,
        val paoPhonetic: String
    )

    private val verifiedEntries: List<VerifiedPaoEntry> = listOf(
        VerifiedPaoEntry(
            canonicalKeys = listOf("မင်္ဂလာပါ", "ဟယ်လို", "hello", "hi", "สวัสดี"),
            paoText = "မင်္ဂလာႏဒျာႏဩ",
            paoPhonetic = "Min-ga-la dya aw"
        ),
        VerifiedPaoEntry(
            canonicalKeys = listOf(
                "အားလုံးကိုမင်္ဂလာပါ",
                "အားလုံးမင်္ဂလာပါ",
                "အားလုံးပဲမင်္ဂလာပါ",
                "helloeveryone",
                "helloall",
                "สวัสดีทุกคน"
            ),
            paoText = "မင်္ဂလာႏဒျာႏ ကားကအဝ်ႏဩ",
            paoPhonetic = "Min-ga-la dya ka-ka-aw aw"
        ),
        VerifiedPaoEntry(
            canonicalKeys = listOf(
                "နေကောင်းလား",
                "နေကောင်းသလား",
                "နေကောင်းရဲ့လား",
                "howareyou",
                "สบายดีไหม"
            ),
            paoText = "အုံဟောဝ်နေဟောင်း",
            paoPhonetic = "Ohn haw nay haung"
        ),
        VerifiedPaoEntry(
            canonicalKeys = listOf(
                "နေကောင်းတယ်",
                "နေကောင်း",
                "iamfine",
                "imfine",
                "fine",
                "สบายดี"
            ),
            paoText = "အုံဟောဝ်ဒျာႏဩ",
            paoPhonetic = "Ohn haw dya aw"
        ),
        VerifiedPaoEntry(
            canonicalKeys = listOf(
                "မင်္ဂလာပါနေကောင်းလား",
                "မင်္ဂလာပါနေကောင်းသလား",
                "hellohowareyou",
                "สวัสดีสบายดีไหม"
            ),
            paoText = "မင်္ဂလာႏဒျာႏဩ၊ အုံဟောဝ်နေဟောင်း",
            paoPhonetic = "Min-ga-la dya aw, ohn haw nay haung"
        ),
        VerifiedPaoEntry(
            canonicalKeys = listOf(
                "ကျေးဇူးတင်တယ်",
                "ကျေးဇူးအများကြီးတင်တယ်",
                "ကျေးဇူးပါ",
                "ကျေးဇူးပဲ",
                "thankyou",
                "thankyouverymuch",
                "thanks",
                "ขอบคุณ",
                "ขอบคุณมาก"
            ),
            paoText = "ကေꩻဇူꩻတင်ႏငါႏမွေးစွဉ်ႏဩ",
            paoPhonetic = "Kay-zu tin nga mway sun aw"
        ),
        VerifiedPaoEntry(
            canonicalKeys = listOf(
                "ရတယ်",
                "ကိစ္စမရှိဘူး",
                "ရပါတယ်",
                "itsokay",
                "yourewelcome",
                "noprob",
                "noproblem",
                "ไม่เป็นไร"
            ),
            paoText = "လꩻဒျာႏဩ",
            paoPhonetic = "La dya aw"
        ),
        VerifiedPaoEntry(
            canonicalKeys = listOf(
                "တောင်းပန်တယ်",
                "ခွင့်လွှတ်",
                "sorry",
                "excuseme",
                "ขอโทษ"
            ),
            paoText = "ခွင်ꩻလွစ်ဖေႏသွော့ဩ",
            paoPhonetic = "Khwing lut pay saw aw"
        ),
        VerifiedPaoEntry(
            canonicalKeys = listOf(
                "နားမလည်ဘူး",
                "idontunderstand",
                "dontunderstand",
                "ไม่เข้าใจ"
            ),
            paoText = "သေနာႏတဝ်းဩ",
            paoPhonetic = "Thay-na taw aw"
        ),
        VerifiedPaoEntry(
            canonicalKeys = listOf(
                "နားလည်ပြီ",
                "နားလည်တယ်",
                "iunderstand",
                "understand",
                "เข้าใจแล้ว"
            ),
            paoText = "သေနာႏလဲဉ်းဩ",
            paoPhonetic = "Thay-na len aw"
        ),
        VerifiedPaoEntry(
            canonicalKeys = listOf(
                "မသိဘူး",
                "idontknow",
                "dontknow",
                "ไม่รู้"
            ),
            paoText = "သေတဝ်းဩ",
            paoPhonetic = "Thay taw aw"
        ),
        VerifiedPaoEntry(
            canonicalKeys = listOf(
                "ဖြည်းဖြည်းပြော",
                "ဖြည်းဖြည်းပြောပေး",
                "speakslowly",
                "pleasespeakslowly",
                "พูดช้าๆ"
            ),
            paoText = "ဒေါ့ꩻယွိုက်ꩻယွိုက်ꩻဖေႏသွော့ဩ",
            paoPhonetic = "Daw ywaik ywaik pay saw aw"
        ),
        VerifiedPaoEntry(
            canonicalKeys = listOf(
                "ထပ်ပြော",
                "ထပ်ပြောဦး",
                "ပြန်ပြော",
                "sayagain",
                "repeatplease",
                "พูดอีกครั้ง"
            ),
            paoText = "ဒေါ့ꩻထဲင်းတလဲင်ႏမွိုင်ဩ",
            paoPhonetic = "Daw hten ta-leng mwaing aw"
        ),
        VerifiedPaoEntry(
            canonicalKeys = listOf(
                "ဘယ်သွားမလို့လဲ",
                "ဘယ်သွားမလဲ",
                "ဘယ်သွားလဲ",
                "whereareyougoing",
                "goingwhere",
                "ไปไหน"
            ),
            paoText = "အီႏလွေꩻမုဲင်ꩻကိုဟောင်း",
            paoPhonetic = "Ee lway mai ko haung"
        ),
        VerifiedPaoEntry(
            canonicalKeys = listOf(
                "အိမ်ပြန်မယ်",
                "goinghome",
                "กลับบ้าน"
            ),
            paoText = "အီႏသဲင်ꩻလမ်းဩ",
            paoPhonetic = "Ee theng lam aw"
        ),
        VerifiedPaoEntry(
            canonicalKeys = listOf(
                "ထမင်းစားပြီးပြီလား",
                "စားပြီးပြီလား",
                "haveyoueaten",
                "กินข้าวหรือยัง"
            ),
            paoText = "အံႏဒဲဉ်ထွူလဲဉ်းဟောင်း",
            paoPhonetic = "Am den htu len haung"
        ),
        VerifiedPaoEntry(
            canonicalKeys = listOf(
                "ထမင်းစားပြီးပြီ",
                "စားပြီးပြီ",
                "ihaveeaten",
                "alreadyate",
                "กินข้าวแล้ว"
            ),
            paoText = "အံႏဒဲဉ်ထွူလဲဉ်းဩ",
            paoPhonetic = "Am den htu len aw"
        ),
        VerifiedPaoEntry(
            canonicalKeys = listOf(
                "ဗိုက်ဆာတယ်",
                "ထမင်းဆာတယ်",
                "iamhungry",
                "hungry",
                "หิวข้าว",
                "หิว"
            ),
            paoText = "ဟို့ꩻခိုးဒဲဉ်ဩ",
            paoPhonetic = "Ho kho den aw"
        ),
        VerifiedPaoEntry(
            canonicalKeys = listOf(
                "ရေသောက်ချင်တယ်",
                "ရေဆာတယ်",
                "iamthirsty",
                "thirsty",
                "หิวน้ำ"
            ),
            paoText = "မဲဉ်အွꩻထီဩ",
            paoPhonetic = "Men u htee aw"
        ),
        VerifiedPaoEntry(
            canonicalKeys = listOf(
                "ဒါဘယ်လောက်လဲ",
                "ဘယ်လောက်လဲ",
                "ဘယ်လောက်ကျလဲ",
                "ဘယ်လောက်ပေးရမလဲ",
                "howmuch",
                "howmuchisthis",
                "ราคาเท่าไหร่",
                "เท่าไหร่"
            ),
            paoText = "ယိုတဗာႏနဝ်ꩻ ငိုꩻခွိုင်းမုဲင်ꩻဟောင်း",
            paoPhonetic = "Yo ta ba naw ngoi khoi mai haung"
        ),
        VerifiedPaoEntry(
            canonicalKeys = listOf(
                "ဈေးကြီးတယ်",
                "tooexpensive",
                "expensive",
                "แพง"
            ),
            paoText = "ငိုꩻတန်ငါႏဩ",
            paoPhonetic = "Ngoi tan nga aw"
        ),
        VerifiedPaoEntry(
            canonicalKeys = listOf(
                "လျှော့ပေး",
                "လျှော့ပေးဦး",
                "discountplease",
                "ลดหน่อย"
            ),
            paoText = "ယွမ်ꩻဖေႏသွော့ဩ",
            paoPhonetic = "Ywm pay saw aw"
        ),
        VerifiedPaoEntry(
            canonicalKeys = listOf(
                "အိမ်သာဘယ်မှာလဲ",
                "သန့်စင်ခန်းဘယ်မှာလဲ",
                "သန့်စင်ခန်းဘယ်နားမှာရှိလဲ",
                "whereistherestroom",
                "whereisthetoilet",
                "ห้องน้ำอยู่ที่ไหน"
            ),
            paoText = "အိမ်ႏသာႏ အဝ်ႏမုဲင်ꩻကိုဟောင်း",
            paoPhonetic = "Ein-tha aw mai ko haung"
        ),
        VerifiedPaoEntry(
            canonicalKeys = listOf(
                "ကူညီဦး",
                "ကူညီပေး",
                "ကျေးဇူးပြုပြီးကူညီ",
                "helpme",
                "pleasehelpme",
                "ช่วยหน่อย"
            ),
            paoText = "စွဲးကမ်းကိုဖေႏသွော့ဩ",
            paoPhonetic = "Sway kam ko pay saw aw"
        ),
        VerifiedPaoEntry(
            canonicalKeys = listOf(
                "နာမည်ဘယ်လိုခေါ်လဲ",
                "မင်းနာမည်ဘယ်လိုခေါ်လဲ",
                "whatisyourname",
                "คุณชื่ออะไร"
            ),
            paoText = "နာꩻမဉ်ꩻနဝ်ꩻ ဟဲ့ꩻနုဲင်းမုဲင်ꩻဟောင်း",
            paoPhonetic = "Na min naw heh naing mai haung"
        ),
        VerifiedPaoEntry(
            canonicalKeys = listOf("ဟုတ်ကဲ့", "ဟုတ်တယ်", "yes", "ใช่"),
            paoText = "မွေးဒျာႏဩ",
            paoPhonetic = "Mway dya aw"
        ),
        VerifiedPaoEntry(
            canonicalKeys = listOf("မဟုတ်ဘူး", "no", "ไม่ใช่"),
            paoText = "တမွေးတဝ်းဩ",
            paoPhonetic = "Ta mway taw aw"
        ),
        VerifiedPaoEntry(
            canonicalKeys = listOf("ကောင်းတယ်", "good", "ดี"),
            paoText = "ဟောဝ်ဒျာႏဩ",
            paoPhonetic = "Haw dya aw"
        ),
        VerifiedPaoEntry(
            canonicalKeys = listOf("ချစ်တယ်", "iloveyou", "รักนะ"),
            paoText = "ရက်ငါႏနာꩻ",
            paoPhonetic = "Ret nga na"
        ),
        VerifiedPaoEntry(
            canonicalKeys = listOf(
                "တွေ့ရတာဝမ်းသာတယ်",
                "nicetomeetyou",
                "ยินดีที่ได้รู้จัก"
            ),
            paoText = "မော့ꩻဗာႏနာꩻနဝ်ꩻ သꩻရေꩻငါႏဩ",
            paoPhonetic = "Maw ba na naw tha-ray nga aw"
        ),
        VerifiedPaoEntry(
            canonicalKeys = listOf(
                "ဘာလုပ်နေလဲ",
                "whatareyoudoing",
                "ทำอะไรอยู่"
            ),
            paoText = "မာꩻထာꩻမုဲင်ꩻနေဟောင်း",
            paoPhonetic = "Ma hta-ma mai nay haung"
        ),
        VerifiedPaoEntry(
            canonicalKeys = listOf(
                "ခဏစောင့်",
                "ခဏစောင့်ဦး",
                "waitamoment",
                "wait",
                "รอสักครู่"
            ),
            paoText = "ပွေါးဆေ့ꩻဆေ့ꩻမွိုင်ဩ",
            paoPhonetic = "Paw hsay hsay mwaing aw"
        ),
        VerifiedPaoEntry(
            canonicalKeys = listOf("အိပ်တော့မယ်", "goodnight", "ไปนอนแล้ว"),
            paoText = "အီႏဗေင်ႏခန်းဩ",
            paoPhonetic = "Ee beng khan aw"
        )
    )

    private val lookupMap: Map<String, VerifiedPaoEntry> by lazy {
        buildMap {
            verifiedEntries.forEach { entry ->
                entry.canonicalKeys.forEach { key ->
                    put(normalizeKey(key), entry)
                }
            }
        }
    }

    fun findVerifiedMatch(
        sourceTranscript: String,
        burmeseTranslation: String,
        meaningInEnglish: String
    ): LanguageTranslation? {
        val candidates = listOf(sourceTranscript, burmeseTranslation, meaningInEnglish)
        for (candidate in candidates) {
            val normalized = normalizeKey(candidate)
            if (normalized.isNotEmpty()) {
                lookupMap[normalized]?.let { entry ->
                    return LanguageTranslation(
                        language = VoiceLanguage.PAO,
                        text = entry.paoText,
                        phonetic = entry.paoPhonetic
                    )
                }
            }
        }
        return null
    }

    private fun normalizeKey(raw: String): String {
        var text = raw.trim().lowercase()
        if (text.isEmpty()) return ""
        // Strip Burmese, Thai, Shan, and ASCII punctuation/spaces
        text = text.replace(Regex("[\\s.,!?။၊'\"“”’()\\[\\]{}…]"), "")
        // Strip common polite sentence-final particles in Burmese, Thai, and English
        val suffixes = listOf(
            "ခင်ဗျား", "ခင်ဗျာ", "ခင်ဗျ", "ရှင့်", "ရှင်", "ဗျာ", "ဗျ", "ပါတယ်", "ပါ", "နော်", "ဦးနော်",
            "นะครับ", "นะคะ", "ครับ", "ค่ะ", "คะ", "จ้า", "นะ",
            "please"
        )
        var changed = true
        while (changed) {
            changed = false
            for (suffix in suffixes) {
                if (text.endsWith(suffix) && text.length > suffix.length + 1) {
                    text = text.removeSuffix(suffix)
                    changed = true
                }
            }
        }
        // Strip "ပါ" after stripping honorifics if verb remains meaningful (e.g., နေကောင်းပါ -> နေကောင်း)
        if (text.endsWith("ပါ") && text.length >= 5) {
            text = text.removeSuffix("ပါ")
        }
        return text
    }

    const val GRAMMAR_AND_GLOSSARY_GUIDE: String = """
AUTHENTIC SOUTHERN TAUNGGYI PA'O (ပအိုဝ်ႏ) LINGUISTIC GUIDE:
1. ORTHOGRAPHY:
   - Always write authentic Pa'O Unicode script using true Pa'O finals and tone marks: ႏ, ꩻ, ဝ်, ဉ်, ဩ, ဲ, ွ, ံ, ့, း.
   - NEVER invent fake syllables or write Burmese words with random Pa'O marks glued on.
2. GRAMMAR STRUCTURE (SOV):
   - Word order: Subject + Time + Object + Verb + Tense/Aspect + Politeness.
   - Future / going to: အီႏ + [Verb] (e.g., အီႏလွေꩻ = will go, အီႏအံႏ = will eat).
   - Progressive / now: [Verb] + နေ (e.g., မာꩻထာꩻမာꩻနေ = working now).
   - Completed / already: [Verb] + ထွူလဲဉ်း (e.g., အံႏထွူလဲဉ်း = already ate, လွေꩻလဲဉ်း = already went).
   - Want to: မဲဉ် + [Verb] (e.g., မဲဉ်လွေꩻ = want to go, မဲဉ်အွꩻ = want to drink).
   - Can / able to: [Verb] + ဒါႏ / လꩻ (e.g., ဒေါ့ꩻဒါႏ = can speak, လꩻဒျာႏ = can / okay).
   - Negation: တ + [Verb] + တဝ်း (e.g., တမွေးတဝ်း = is not, တသေတဝ်း = don't know, တလွေꩻတဝ်း = don't go).
   - Polite request / imperative: [Verb] + ဖေႏသွော့ဩ (please do for me) or [Verb] + သွော့ဩ.
   - Polite statement ending: ဒျာႏဩ / ဩ.
   - Question particles: ဟောင်း / နဲ့ (yes/no or wh-question).
   - Topic marker: နဝ်ꩻ (as for / that).
3. CORE VERIFIED PA'O VOCABULARY:
   - Pronouns: ခွေ / ခွေသွဉ်း (I/me), နာꩻ / ဗွေႏ (you), ဝွေꩻ (he/she), နီ (we), ကားကအဝ်ႏ (everyone/all), သီးဖုံႏ (plural people).
   - Demonstratives: ယို (this), နဝ်ꩻ (that), တဗာႏ (one item/thing), ယိုကို (here), နဝ်ꩻကို (there).
   - Question words: ထာꩻမုဲင်ꩻ (what), မုဲင်ꩻကို (where), ပါꩻမုဲင်ꩻ (who), ခွိုင်းမုဲင်ꩻ (how much/many), မုဲင်ꩻခါ (when), နုဲင်းမုဲင်ꩻ (how), ပွိုးထာꩻမုဲင်ꩻ (why).
   - Common nouns: လမ်း (house/home), ဒဲဉ် (rice/food), ထီ (water), ထာꩻမာꩻ (work), တဖူꩻ (road/way), ငိုꩻ (price/money), မဉ်ꩻ (name), မွူးနီꩻ (day), ယိုခါ (now), မွူးရဝ်ꩻ (tomorrow), မဟာ (yesterday), သွꩻပေႏ (friend), မွိုးဖါ (parents), အိမ်ႏသာႏ (restroom), တသီႏယွုံႏ (hospital).
   - Common verbs: လွေꩻ (go), လွဉ် (come), သဲင်ꩻ (return home), အုံ (stay/live), အံႏ (eat), အွꩻ (drink), ဒေါ့ꩻ (speak/say), ဟွုန် (hear), ထီႏ (see), သေ (know), သေနာႏ (understand), မာꩻ (do/work), ဖေႏ (give), ထူႏ (take), ဖြေꩻ (buy), စာ (sell), စွဲးကမ်း (help), ပွေါး (wait), ဗေင်ႏ (sleep), ရက် (love).
   - Common adjectives: ဟောဝ် (good), ဟောဝ်တဝ်း (bad), တန် (big/expensive), ပေႏ (small), ဆေ့ꩻဆေ့ꩻ (a little), အာ/နမ်/ငါႏ (very/many), လျား (hot), ခွꩻ (cold), ယွိုက်ꩻယွိုက်ꩻ (slowly), မွိုင်မွိုင် (fast/quickly).
"""
}
