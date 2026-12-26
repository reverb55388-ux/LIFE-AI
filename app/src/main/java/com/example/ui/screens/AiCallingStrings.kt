package com.example.ui.screens

import com.example.calling.CallEngineState
import com.example.data.AppLanguage

data class AiCallingCopy(
    val title: String,
    val subtitle: String,
    val searchPlaceholder: String,
    val searchButton: String,
    val speakCallPrompt: String,
    val askWhoToCall: String,
    val contactsPermTitle: String,
    val contactsPermBody: String,
    val grantContacts: String,
    val directCallBadge: String,
    val dialerFallbackBadge: String,
    val grantCallPhone: String,
    val disambiguationHint: String,
    val confirmPrompt: (String) -> String,
    val simSelectionLabel: String,
    val confirmCallButton: String,
    val cancelButton: String,
    val controlsLimitationTitle: String,
    val controlsLimitationBody: String,
    val speakerLabel: String,
    val muteLabel: String,
    val holdLabel: String,
    val endCallLabel: String,
    val emergencyTitle: String,
    val emergencySubtitle: String,
    val emergencyAction: String,
    val emergencyUnknownRegion: String,
    val emergencyConfirmTitle: String,
    val emergencyConfirmBody: String,
    val historyTitle: String,
    val clearHistory: String,
    val emptyHistory: String,
    val noContactsFound: String,
    val invalidNumber: String,
    val privacyFooter: String,
    val callAgain: String,
    val stateLabel: (CallEngineState) -> String
)

fun aiCallingCopyForLanguage(languageCode: String): AiCallingCopy = when (AppLanguage.safeParse(languageCode)) {
    AppLanguage.BENGALI -> AiCallingCopy(
        title = "ARIA AI কলিং",
        subtitle = "ভয়েসে বলুন — নিরাপদে কল করুন",
        searchPlaceholder = "নাম বা নম্বর লিখুন (যেমন: রহিম)",
        searchButton = "খুঁজুন",
        speakCallPrompt = "ভয়েসে বলুন",
        askWhoToCall = "আপনি কাকে ফোন করতে চান?",
        contactsPermTitle = "কন্টাক্ট অ্যাক্সেস প্রয়োজন",
        contactsPermBody = "নাম দিয়ে নম্বর খোঁজার জন্য READ_CONTACTS অনুমতি প্রয়োজন। আপনার কন্টাক্ট তালিকা কখনোই ক্লাউডে বা AI সার্ভারে আপলোড করা হয় না।",
        grantContacts = "অনুমতি দিন",
        directCallBadge = "ডাইরেক্ট কল (ACTION_CALL)",
        dialerFallbackBadge = "সিস্টেম ডায়ালার ফ্যালব্যাক (ACTION_DIAL)",
        grantCallPhone = "ডাইরেক্ট কল অনুমতি",
        disambiguationHint = "একাধিক কন্টাক্ট/নম্বর পাওয়া গেছে। অনুগ্রহ করে সঠিকটি নির্বাচন করুন:",
        confirmPrompt = { name -> "ঠিক আছে! $name-কে কল করবো?" },
        simSelectionLabel = "সিম নির্বাচন করুন",
        confirmCallButton = "কল করুন",
        cancelButton = "বাতিল",
        controlsLimitationTitle = "ইন-কল কন্ট্রোল (সিস্টেম সীমাবদ্ধতা)",
        controlsLimitationBody = "Android নিরাপত্তার কারণে সাধারণ অ্যাপ স্পিকার, মিউট, হোল্ড বা সেলুলার কল কাটার অধিকার রাখে না (Default Dialer role প্রয়োজন)। অনুগ্রহ করে সিস্টেম ফোন অ্যাপে কল পরিচালনা করুন।",
        speakerLabel = "স্পিকার",
        muteLabel = "মিউট",
        holdLabel = "হোল্ড",
        endCallLabel = "কল কাটুন",
        emergencyTitle = "জরুরি কল (Emergency)",
        emergencySubtitle = "কখনোই স্বয়ংক্রিয়ভাবে কল করা হয় না। সিস্টেম ডায়ালার খুলবে।",
        emergencyAction = "জরুরি ডায়ালার খুলুন",
        emergencyUnknownRegion = "নেটওয়ার্ক থেকে দেশের কোড জানা যায়নি। সিস্টেম ডায়ালারে স্থানীয় জরুরি নম্বর দিন।",
        emergencyConfirmTitle = "জরুরি ডায়ালার খুলবেন?",
        emergencyConfirmBody = "LIFE AI নিজে থেকে জরুরি কল করবে না। আপনি সিস্টেম ডায়ালারে দেখে নিশ্চিত করবেন।",
        historyTitle = "কল হিস্ট্রি (শুধু LIFE AI)",
        clearHistory = "মুছুন",
        emptyHistory = "এখনও কোনো কল রেকর্ড নেই।",
        noContactsFound = "কোনো মিল পাওয়া যায়নি। পুরো নাম বা নম্বর লিখে চেষ্টা করুন।",
        invalidNumber = "বৈধ ফোন নম্বর দিন (৭–১৫ সংখ্যা)।",
        privacyFooter = "সব কন্টাক্ট অনুসন্ধান স্থানীয়ভাবে হয় • নিশ্চিতকরণ ছাড়া কল করা হয় না • সিস্টেম Call Log পড়া হয় না",
        callAgain = "আবার",
        stateLabel = { st ->
            when (st) {
                CallEngineState.IDLE -> "প্রস্তুত"
                CallEngineState.CONTACT_SEARCHING -> "কন্টাক্ট খোঁজা হচ্ছে..."
                CallEngineState.AWAITING_CONFIRMATION -> "নিশ্চিতকরণ প্রয়োজন"
                CallEngineState.DIALING -> "ডায়ালারে পাঠানো হয়েছে"
                CallEngineState.RINGING -> "রিং হচ্ছে"
                CallEngineState.ACTIVE -> "কল চালু"
                CallEngineState.ENDED -> "সমাপ্ত"
                CallEngineState.FAILED -> "ব্যর্থ"
                CallEngineState.CANCELLED -> "বাতিল"
            }
        }
    )

    AppLanguage.ENGLISH -> AiCallingCopy(
        title = "ARIA AI Calling",
        subtitle = "Speak naturally • Confirm safely",
        searchPlaceholder = "Search name or number (e.g. Rahim)",
        searchButton = "Search",
        speakCallPrompt = "Voice command",
        askWhoToCall = "Who would you like to call?",
        contactsPermTitle = "Contacts Access Needed",
        contactsPermBody = "READ_CONTACTS is used locally to match names and numbers. Your contacts are never uploaded to any AI provider or cloud service.",
        grantContacts = "Allow Contacts",
        directCallBadge = "Direct Call (ACTION_CALL)",
        dialerFallbackBadge = "System Dialer Fallback (ACTION_DIAL)",
        grantCallPhone = "Enable Direct Call",
        disambiguationHint = "Multiple matches found. Please select the exact contact and number:",
        confirmPrompt = { name -> "Ready to call $name?" },
        simSelectionLabel = "Select SIM",
        confirmCallButton = "Confirm Call",
        cancelButton = "Cancel",
        controlsLimitationTitle = "In-Call Controls (Android Role Limit)",
        controlsLimitationBody = "Standard third-party apps cannot toggle Speaker, Mute, Hold, or End live cellular calls without Default Dialer privileges (InCallService). Use Android's phone screen during the call.",
        speakerLabel = "Speaker",
        muteLabel = "Mute",
        holdLabel = "Hold",
        endCallLabel = "End Call",
        emergencyTitle = "Emergency Call",
        emergencySubtitle = "Never auto-dials. Opens the Android system dialer for your confirmation.",
        emergencyAction = "Open Emergency Dialer",
        emergencyUnknownRegion = "Country ISO could not be reliably detected. Enter your local emergency number in the system dialer.",
        emergencyConfirmTitle = "Open Emergency Dialer?",
        emergencyConfirmBody = "LIFE AI will never place emergency calls automatically. You must confirm and press Call in Android's dialer.",
        historyTitle = "Call History (LIFE AI Only)",
        clearHistory = "Clear",
        emptyHistory = "No app-initiated calls yet.",
        noContactsFound = "No matching contact found. Try another name or enter a phone number.",
        invalidNumber = "Enter a valid phone number (7–15 digits).",
        privacyFooter = "Local contact search only • Explicit confirmation required • System call log is never read",
        callAgain = "Dial",
        stateLabel = { st ->
            when (st) {
                CallEngineState.IDLE -> "Ready"
                CallEngineState.CONTACT_SEARCHING -> "Searching contacts..."
                CallEngineState.AWAITING_CONFIRMATION -> "Awaiting confirmation"
                CallEngineState.DIALING -> "Handed off to dialer"
                CallEngineState.RINGING -> "Ringing"
                CallEngineState.ACTIVE -> "Active"
                CallEngineState.ENDED -> "Ended"
                CallEngineState.FAILED -> "Failed"
                CallEngineState.CANCELLED -> "Cancelled"
            }
        }
    )

    AppLanguage.ARABIC -> AiCallingCopy(
        title = "اتصال ARIA الذكي",
        subtitle = "تحدث • تأكد • اتصل بأمان",
        searchPlaceholder = "ابحث بالاسم أو الرقم (مثل: أحمد)",
        searchButton = "بحث",
        speakCallPrompt = "أمر صوتي",
        askWhoToCall = "بمن ترغب أن تتصل؟",
        contactsPermTitle = "إذن جهات الاتصال مطلوب",
        contactsPermBody = "يُستخدم READ_CONTACTS محليًا فقط للبحث عن الاسم والرقم. لا يتم رفع جهات الاتصال إلى السحابة أو أي مزود ذكاء اصطناعي.",
        grantContacts = "السماح",
        directCallBadge = "اتصال مباشر (ACTION_CALL)",
        dialerFallbackBadge = "لوحة الاتصال الاحتياطية (ACTION_DIAL)",
        grantCallPhone = "تفعيل الاتصال المباشر",
        disambiguationHint = "تم العثور على أكثر من نتيجة. اختر الشخص والرقم الصحيح:",
        confirmPrompt = { name -> "هل تريد الاتصال بـ $name؟" },
        simSelectionLabel = "اختر شريحة SIM",
        confirmCallButton = "تأكيد الاتصال",
        cancelButton = "إلغاء",
        controlsLimitationTitle = "أزرار المكالمة (قيود Android)",
        controlsLimitationBody = "لا تستطيع التطبيقات العادية التحكم في مكبر الصوت أو الكتم أو الانتظار أو إنهاء المكالمة الخلوية بدون دور تطبيق الهاتف الافتراضي.",
        speakerLabel = "مكبر الصوت",
        muteLabel = "كتم",
        holdLabel = "انتظار",
        endCallLabel = "إنهاء",
        emergencyTitle = "اتصال الطوارئ",
        emergencySubtitle = "لا يتصل تلقائيًا أبدًا. يفتح لوحة اتصال النظام لتأكيدك.",
        emergencyAction = "فتح اتصال الطوارئ",
        emergencyUnknownRegion = "تعذر تحديد رمز الدولة بثقة. أدخل رقم الطوارئ المحلي في لوحة النظام.",
        emergencyConfirmTitle = "فتح لوحة الطوارئ؟",
        emergencyConfirmBody = "لن يقوم LIFE AI بالاتصال بالطوارئ تلقائيًا. يمكنك التأكيد في لوحة الهاتف.",
        historyTitle = "سجل المكالمات (LIFE AI فقط)",
        clearHistory = "مسح",
        emptyHistory = "لا توجد مكالمات مسجلة بعد.",
        noContactsFound = "لم يتم العثور على جهة اتصال مطابقة.",
        invalidNumber = "أدخل رقم هاتف صالحًا (7–15 رقمًا).",
        privacyFooter = "بحث محلي فقط • يتطلب تأكيدًا صريحًا • لا يقرأ سجل مكالمات النظام",
        callAgain = "اتصال",
        stateLabel = { st ->
            when (st) {
                CallEngineState.IDLE -> "جاهز"
                CallEngineState.CONTACT_SEARCHING -> "جارٍ البحث..."
                CallEngineState.AWAITING_CONFIRMATION -> "بانتظار التأكيد"
                CallEngineState.DIALING -> "تم الفتح في الهاتف"
                CallEngineState.RINGING -> "يرن"
                CallEngineState.ACTIVE -> "مكالمة نشطة"
                CallEngineState.ENDED -> "انتهت"
                CallEngineState.FAILED -> "فشلت"
                CallEngineState.CANCELLED -> "ملغاة"
            }
        }
    )
}
