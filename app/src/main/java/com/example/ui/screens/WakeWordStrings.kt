package com.example.ui.screens

import com.example.data.AppLanguage
import com.example.reminder.WakeWordState

data class WakeWordUiCopy(
    val cardTitle: String,
    val cardSubtitle: String,
    val wakeWordToggleTitle: String,
    val wakeWordToggleDesc: String,
    val backgroundToggleTitle: String,
    val backgroundToggleDesc: String,
    val sensitivityLabel: String,
    val sensitivityLow: String,
    val sensitivityBalanced: String,
    val sensitivityHigh: String,
    val micStatusLabel: String,
    val serviceStatusLabel: String,
    val runningText: String,
    val stoppedText: String,
    val grantedText: String,
    val missingText: String,
    val stopListening: String,
    val startListening: String,
    val activeBannerTitle: String,
    val activeBannerSub: String,
    val privacyNotice: String,
    val engineDisclosure: String,
    val samsungBatteryTip: String,
    val openBatterySettings: String,
    val grantMicButton: String,
    val lastDetectedPrefix: String,
    val stateLabel: (WakeWordState) -> String
)

fun wakeWordCopyForLanguage(languageCode: String): WakeWordUiCopy = when (AppLanguage.safeParse(languageCode)) {
    AppLanguage.BENGALI -> WakeWordUiCopy(
        cardTitle = "ওয়েক-ওয়ার্ড ও ব্যাকগ্রাউন্ড লিসেনিং",
        cardSubtitle = "বলুন \"আরিয়া!\" — তাৎক্ষণিক সহায়তা পান",
        wakeWordToggleTitle = "ওয়েক-ওয়ার্ড শনাক্তকরণ (\"আরিয়া!\")",
        wakeWordToggleDesc = "চালু থাকলে \"আরিয়া!\" বললে ARIA জেগে উঠে উত্তর দেবে: \"জি, বলুন। আমি শুনছি।\"",
        backgroundToggleTitle = "ব্যাকগ্রাউন্ড লিসেনিং (ঐচ্ছিক)",
        backgroundToggleDesc = "অ্যাপ মিনিমাইজ থাকলেও স্থায়ী নোটিফিকেশন সহ শুনতে থাকবে। যেকোনো সময় থামাতে পারবেন।",
        sensitivityLabel = "সংবেদনশীলতা",
        sensitivityLow = "কম (কম ভুল অ্যাক্টিভেশন)",
        sensitivityBalanced = "ভারসাম্যপূর্ণ",
        sensitivityHigh = "বেশি (হালকা কণ্ঠে দ্রুত সাড়া)",
        micStatusLabel = "মাইক্রোফোন অনুমতি",
        serviceStatusLabel = "ব্যাকগ্রাউন্ড সার্ভিস",
        runningText = "চালু",
        stoppedText = "বন্ধ",
        grantedText = "দেওয়া হয়েছে",
        missingText = "প্রয়োজন",
        stopListening = "শোনা বন্ধ করুন",
        startListening = "শোনা চালু করুন",
        activeBannerTitle = "ব্যাকগ্রাউন্ড লিসেনিং সক্রিয়",
        activeBannerSub = "ARIA চালু করতে বলুন \"আরিয়া!\"",
        privacyNotice = "আপনি নিজে চালু না করলে মাইক্রোফোন কখনোই চালু হয় না। কোনো অডিও সংরক্ষণ বা ক্রমাগত ক্লাউডে আপলোড করা হয় না।",
        engineDisclosure = "ইঞ্জিন: স্থানীয় VAD এনার্জি গেট + সংক্ষিপ্ত-উইন্ডো স্পিচ ভেরিফায়ার (ফ্রি)। এটি ডেডিকেটেড লো-পাওয়ার নিউরাল DSP ওয়েক-ওয়ার্ড চিপ নয়।",
        samsungBatteryTip = "Samsung Galaxy A54: দীর্ঘক্ষণ ব্যাকগ্রাউন্ডে কাজ করতে চাইলে Settings > Apps > LIFE AI — ARIA > Battery থেকে Unrestricted নির্বাচন করতে পারেন।",
        openBatterySettings = "ব্যাটারি ও অ্যাপ সেটিংস",
        grantMicButton = "মাইক অনুমতি দিন",
        lastDetectedPrefix = "সর্বশেষ শনাক্ত:",
        stateLabel = { st ->
            when (st) {
                WakeWordState.DISABLED -> "বন্ধ"
                WakeWordState.STARTING -> "চালু হচ্ছে..."
                WakeWordState.LISTENING -> "\"আরিয়া!\" শুনছি..."
                WakeWordState.WAKE_WORD_DETECTED -> "\"আরিয়া!\" শনাক্ত!"
                WakeWordState.PROCESSING -> "প্রসেস হচ্ছে..."
                WakeWordState.SPEAKING -> "উত্তর বলছি..."
                WakeWordState.ERROR -> "ত্রুটি"
                WakeWordState.PERMISSION_REQUIRED -> "অনুমতি প্রয়োজন"
            }
        }
    )

    AppLanguage.ENGLISH -> WakeWordUiCopy(
        cardTitle = "Wake Word & Background Listening",
        cardSubtitle = "Say \"আরিয়া!\" or \"ARIA\" for instant help",
        wakeWordToggleTitle = "Wake Word Detection (\"আরিয়া!\")",
        wakeWordToggleDesc = "When enabled, saying \"আরিয়া!\" activates ARIA with: \"জি, বলুন। আমি শুনছি।\"",
        backgroundToggleTitle = "Background Listening (Optional)",
        backgroundToggleDesc = "Keeps listening while minimized with a persistent notification and instant Stop button.",
        sensitivityLabel = "Sensitivity",
        sensitivityLow = "Low (fewer false wakes)",
        sensitivityBalanced = "Balanced",
        sensitivityHigh = "High (easier trigger)",
        micStatusLabel = "Microphone permission",
        serviceStatusLabel = "Foreground service",
        runningText = "Running",
        stoppedText = "Stopped",
        grantedText = "Granted",
        missingText = "Required",
        stopListening = "Stop Listening",
        startListening = "Start Listening",
        activeBannerTitle = "Background Listening Active",
        activeBannerSub = "Say \"আরিয়া!\" to activate ARIA",
        privacyNotice = "Listening is strictly opt-in. No covert recording, no stored audio files, and no continuous cloud audio streaming.",
        engineDisclosure = "Engine: Local PCM VAD gate + on-demand short-window speech verifier (free). Not a dedicated ultra-low-power neural DSP wake chip.",
        samsungBatteryTip = "Samsung Galaxy A54: One UI may pause background apps unless set to Unrestricted under Settings > Apps > LIFE AI — ARIA > Battery.",
        openBatterySettings = "App & Battery Settings",
        grantMicButton = "Allow Mic",
        lastDetectedPrefix = "Last detected:",
        stateLabel = { st ->
            when (st) {
                WakeWordState.DISABLED -> "Disabled"
                WakeWordState.STARTING -> "Starting..."
                WakeWordState.LISTENING -> "Listening for \"আরিয়া!\""
                WakeWordState.WAKE_WORD_DETECTED -> "Wake word detected"
                WakeWordState.PROCESSING -> "Processing..."
                WakeWordState.SPEAKING -> "Speaking..."
                WakeWordState.ERROR -> "Error"
                WakeWordState.PERMISSION_REQUIRED -> "Permission required"
            }
        }
    )

    AppLanguage.ARABIC -> WakeWordUiCopy(
        cardTitle = "كلمة التنبيه والاستماع في الخلفية",
        cardSubtitle = "قل \"আরিয়া!\" أو \"آريا\" للمساعدة الفورية",
        wakeWordToggleTitle = "اكتشاف كلمة التنبيه (\"আরিয়া!\")",
        wakeWordToggleDesc = "عند التفعيل، يستجيب ARIA بعبارة: \"জি, বলুন। আমি শুনছি।\"",
        backgroundToggleTitle = "الاستماع في الخلفية (اختياري)",
        backgroundToggleDesc = "يستمر بالاستماع مع إشعار دائم وزر إيقاف فوري.",
        sensitivityLabel = "الحساسية",
        sensitivityLow = "منخفضة (تفعيل خاطئ أقل)",
        sensitivityBalanced = "متوازنة",
        sensitivityHigh = "عالية (استجابة أسرع)",
        micStatusLabel = "إذن الميكروفون",
        serviceStatusLabel = "خدمة الخلفية",
        runningText = "نشطة",
        stoppedText = "متوقفة",
        grantedText = "ممنوح",
        missingText = "مطلوب",
        stopListening = "إيقاف الاستماع",
        startListening = "بدء الاستماع",
        activeBannerTitle = "الاستماع في الخلفية نشط",
        activeBannerSub = "قل \"আরিয়া!\" لتفعيل ARIA",
        privacyNotice = "لا يتم تشغيل الميكروفون بدون موافقتك. لا يوجد تسجيل سري أو تخزين صوت أو بث سحابي مستمر.",
        engineDisclosure = "المحرك: كاشف طاقة صوتي محلي (VAD) مع محقق عبارات عند الطلب. ليس شريحة DSP عصبية فائقة الانخفاض للطاقة.",
        samsungBatteryTip = "Samsung Galaxy A54: قد يوقف النظام التطبيق في الخلفية ما لم تضبط البطارية على غير مقيدة من إعدادات التطبيق.",
        openBatterySettings = "إعدادات البطارية والتطبيق",
        grantMicButton = "السماح بالميكروفون",
        lastDetectedPrefix = "آخر اكتشاف:",
        stateLabel = { st ->
            when (st) {
                WakeWordState.DISABLED -> "معطل"
                WakeWordState.STARTING -> "جارٍ البدء..."
                WakeWordState.LISTENING -> "أستمع لـ \"আরিয়া!\""
                WakeWordState.WAKE_WORD_DETECTED -> "تم اكتشاف الكلمة"
                WakeWordState.PROCESSING -> "جارٍ المعالجة..."
                WakeWordState.SPEAKING -> "أتحدث..."
                WakeWordState.ERROR -> "خطأ"
                WakeWordState.PERMISSION_REQUIRED -> "الإذن مطلوب"
            }
        }
    )
}
