package com.abutorab.routine

import androidx.compose.runtime.compositionLocalOf
import com.abutorab.routine.data.FetchFailure
import java.util.Calendar
import java.util.Locale

enum class Language(val prefValue: String) {
    EN("en"),
    BN("bn");

    companion object {
        fun fromPref(value: String?): Language =
            if (value == BN.prefValue) BN else EN
    }
}

val LocalLanguage = compositionLocalOf { Language.EN }

data class AppStrings(
    val schoolName: String,
    val schoolLocation: String,
    val welcomeSubtitle: String,
    val schoolLogoDesc: String,
    val switchToLightThemeDesc: String,
    val switchToDarkThemeDesc: String,
    val switchToLightModeDesc: String,
    val switchToDarkModeDesc: String,
    val languageToggleDesc: String,
    val languageEnglishDesc: String,
    val languageBengaliDesc: String,
    val statusNeverUpdated: String,
    val statusNeverUpdatedOffline: String,
    val statusNeverUpdatedServer: String,
    val statusNeverUpdatedBadData: String,
    val statusNeverUpdatedRejected: String,
    val modeByTeacher: String,
    val modeByClass: String,
    val modeByPeriod: String,
    val modeByTeacherLabel: String,
    val modeByClassLabel: String,
    val modeByPeriodLabel: String,
    val waitingForInternet: String,
    val waitingServerProblem: String,
    val waitingDataProblem: String,
    val waitingUnverified: String,
    val noScheduleFound: String,
    val noClassesScheduled: String,
    val selectTeacherHint: String,
    val selectClassHint: String,
    val selectTeacherLabel: String,
    val selectClassLabel: String,
    val selectDayLabel: String,
    val selectPeriodLabel: String,
    val teacherFieldLabel: String,
    val classFieldLabel: String,
    val dayFieldLabel: String,
    val periodFieldLabel: String,
    val freeTeachersHeading: String,
    val pleaseSelectTeacher: String,
    val pleaseSelectClass: String,
    val selectTeacherNextStep: String,
    val selectClassNextStep: String,
    val noScheduleNextStep: String,
    val noClassesNextStep: String,
    val errorNextStep: String,
    val dayFallback: String,
    val periodFallback: String,
    val restHeading: String,
    val tableDayHeader: String,
    val tableBreakHeader: String,
    val tiffinVerticalLabel: String,
    val minuteShort: String,
    val previous: String,
    val next: String,
    val free: String,
    val notAvailable: String,
    val close: String,
    val teacherStatisticsTitle: String,
    val expandDesc: String,
    val collapseDesc: String,
    val expandedState: String,
    val collapsedState: String,
    val statTotalClasses: String,
    val statTotalTeachingHours: String,
    val statUniqueSubjects: String,
    val statUniqueClasses: String,
    val statAverageClasses: String,
    val statBusiestWeekday: String,
    val statLeastBusyWeekday: String,
    val statTotalClassesLabel: String,
    val statTotalTeachingHoursLabel: String,
    val statUniqueSubjectsLabel: String,
    val statSubjectClassCombosLabel: String,
    val statUniqueClassesLabel: String,
    val statAverageClassesLabel: String,
    val statBusiestWeekdayLabel: String,
    val statLeastBusyWeekdayLabel: String,
    val statusUpdated: (String) -> String,
    val statusUpdatedOffline: (String) -> String,
    val statusUpdatedServer: (String) -> String,
    val statusUpdatedBadData: (String) -> String,
    val statusUpdatedRejected: (String) -> String,
    val classScheduleTitle: (String) -> String,
    val teacherRoutineTitle: (String) -> String,
    val minutesLeft: (Int) -> String,
    val popupSingleClassTitle: (String) -> String,
    val popupMultiClassTitle: (String) -> String,
    val teachingHoursValue: (Int, Int) -> String,
    val weekdayClassesValue: (String, Int) -> String,
    val tableCellDescription: (String, String, String, String) -> String,
    val tableEmptyCellDescription: (String, String) -> String,
    val subtabToday: String,
    val subtabWeek: String,
    val nextSchoolDay: String,
    val timelineFreePeriod: String,
    val timelineStateDone: String,
    val timelineStateNext: String,
    val classesCount: (Int) -> String,
    val timelineBreakUntil: (String) -> String,
    val timelineStateNow: (Int) -> String,
    val updateAvailableWithSize: (String) -> String,
    val updateDownloadButton: String,
    val updateDownloadingWithPercent: (Int?) -> String,
    val updateReadyTitle: (String) -> String,
    val updateInstallButton: String,
    val updateWhatsNewButton: String,
    val updateWhatsNewTitle: String,
    val updateDefaultNotes: String,
    val updatePermissionTitle: String,
    val updatePermissionMessage: String,
    val updateOpenSettingsButton: String,
    val updateCancelButton: String,
    val updateSizeMb: (Long) -> String,
    val shareRoutineDesc: String,
    val shareOption: String,
    val saveToGalleryOption: String,
    val savedToGalleryToast: String,
    val shareSaveFailedToast: String,
    val shareFooter: (String) -> String,
    val widgetChooseTeacherTitle: String,
    val widgetSearchTeacherHint: String,
    val widgetNoSavedDataTitle: String,
    val widgetNoSavedDataSubtitle: String,
    val widgetNoTeacherMatch: String,
    val widgetStateNow: String,
    val widgetStateNext: String,
    val widgetStateFree: String,
    val widgetStateBreak: String,
    val widgetStateDone: String,
    val widgetStateNoClass: String,
    val widgetOutdated: String,
    val widgetUntil: (String) -> String,
    val widgetNoClassesToday: String,
    val widgetNoUpcomingClass: String,
    val widgetConfigurePrompt: String,
    val widgetSchoolIsOver: String,
    val widgetNoMoreClassesToday: String,
    val widgetTodayClassesChip: (Int) -> String,
    val widgetTodayFreePeriod: String,
    val widgetTodayNowUntil: (String) -> String
)

private val EN_STRINGS = AppStrings(
    schoolName = "Abutorab M.L. High School",
    schoolLocation = "Mirsarai, Chattogram",
    welcomeSubtitle = "Welcome to the Official Routine Portal. Stay updated with your daily class schedules seamlessly.",
    schoolLogoDesc = "School Logo",
    switchToLightThemeDesc = "Switch to Light Theme",
    switchToDarkThemeDesc = "Switch to Dark Theme",
    switchToLightModeDesc = "Switch to light mode",
    switchToDarkModeDesc = "Switch to dark mode",
    languageToggleDesc = "Switch language to Bengali",
    languageEnglishDesc = "English",
    languageBengaliDesc = "Bengali",
    statusNeverUpdated = "Saved data - not yet refreshed",
    statusNeverUpdatedOffline = "Offline - waiting for internet",
    statusNeverUpdatedServer = "Server problem - retrying...",
    statusNeverUpdatedBadData = "Data problem - couldn't load routine",
    statusNeverUpdatedRejected = "New routine could not be verified",
    modeByTeacher = "By Teacher",
    modeByClass = "By Class",
    modeByPeriod = "By Period",
    modeByTeacherLabel = "By Teacher",
    modeByClassLabel = "By Class",
    modeByPeriodLabel = "By Period",
    waitingForInternet = "Waiting for internet - the routine will load automatically",
    waitingServerProblem = "Server problem - retrying automatically...",
    waitingDataProblem = "Data problem - retrying automatically...",
    waitingUnverified = "New routine could not be verified - retrying automatically...",
    noScheduleFound = "No schedule found",
    noClassesScheduled = "No classes scheduled.",
    selectTeacherHint = "Select a teacher...",
    selectClassHint = "Select a class...",
    selectTeacherLabel = "SELECT TEACHER",
    selectClassLabel = "SELECT CLASS",
    selectDayLabel = "SELECT DAY",
    selectPeriodLabel = "SELECT PERIOD",
    teacherFieldLabel = "Teacher",
    classFieldLabel = "Class",
    dayFieldLabel = "Day",
    periodFieldLabel = "Period",
    freeTeachersHeading = "Free(at Rest) Teachers:",
    pleaseSelectTeacher = "Please select a teacher.",
    pleaseSelectClass = "Please select a class.",
    selectTeacherNextStep = "Choose a name above to view the weekly schedule.",
    selectClassNextStep = "Choose a class above to view its weekly schedule.",
    noScheduleNextStep = "Select another option above or wait for the next sync.",
    noClassesNextStep = "Try choosing another day or period above.",
    errorNextStep = "The app will retry automatically when ready.",
    dayFallback = "Day",
    periodFallback = "Period",
    restHeading = "Rest(Free Period):",
    tableDayHeader = "Day",
    tableBreakHeader = "Break",
    tiffinVerticalLabel = "T I F F I N   B R E A K",
    minuteShort = "m",
    previous = "Previous",
    next = "Next",
    free = "Free",
    notAvailable = "N/A",
    close = "Close",
    teacherStatisticsTitle = "Teacher Statistics",
    expandDesc = "Expand",
    collapseDesc = "Collapse",
    expandedState = "Expanded",
    collapsedState = "Collapsed",
    statTotalClasses = "Total Classes:",
    statTotalTeachingHours = "Total Teaching Hours:",
    statUniqueSubjects = "Unique Subjects:",
    statUniqueClasses = "Unique Classes:",
    statAverageClasses = "Average Classes per Day:",
    statBusiestWeekday = "Busiest Weekday:",
    statLeastBusyWeekday = "Least Busy Weekday:",
    statTotalClassesLabel = "Total Classes",
    statTotalTeachingHoursLabel = "Teaching Hours",
    statUniqueSubjectsLabel = "Unique Subjects",
    statSubjectClassCombosLabel = "Unique Subject-Class Combinations",
    statUniqueClassesLabel = "Unique Classes",
    statAverageClassesLabel = "Daily Average",
    statBusiestWeekdayLabel = "Busiest Day",
    statLeastBusyWeekdayLabel = "Least Busy Day",
    statusUpdated = { timeText -> "Updated $timeText" },
    statusUpdatedOffline = { timeText -> "Updated $timeText - Offline, showing saved routine" },
    statusUpdatedServer = { timeText -> "Updated $timeText - Server problem, retrying..." },
    statusUpdatedBadData = { timeText -> "Updated $timeText - Data problem, showing saved routine" },
    statusUpdatedRejected = { timeText -> "New routine could not be verified, showing routine from $timeText" },
    classScheduleTitle = { cls -> "Class $cls's Schedule" },
    teacherRoutineTitle = { teacher -> "$teacher's Class Routine" },
    minutesLeft = { mins -> "$mins min left" },
    popupSingleClassTitle = { cls -> "Class $cls" },
    popupMultiClassTitle = { classes -> "Classes $classes" },
    teachingHoursValue = { hours, mins -> "${hours}h ${mins}m" },
    weekdayClassesValue = { dayName, count -> "$dayName ($count classes)" },
    tableCellDescription = { day, period, time, content -> "$day, $period, $time: $content" },
    tableEmptyCellDescription = { day, period -> "$day, $period: no class" },
    subtabToday = "Today",
    subtabWeek = "Week",
    nextSchoolDay = "Next school day",
    timelineFreePeriod = "Free period",
    timelineStateDone = "Done",
    timelineStateNext = "Next",
    classesCount = { count -> if (count == 1) "$count class" else "$count classes" },
    timelineBreakUntil = { time -> "Break · until $time" },
    timelineStateNow = { mins -> "Now, $mins min left" },
    updateAvailableWithSize = { size -> "Update available ($size)" },
    updateDownloadButton = "Download",
    updateDownloadingWithPercent = { pct ->
        if (pct != null) "Downloading update ($pct%)" else "Downloading update"
    },
    updateReadyTitle = { tag ->
        if (tag.isNotBlank()) "Update ready ($tag)" else "Update ready"
    },
    updateInstallButton = "Install",
    updateWhatsNewButton = "What's new",
    updateWhatsNewTitle = "What's new",
    updateDefaultNotes = "Improvements and fixes.",
    updatePermissionTitle = "Allow app installation",
    updatePermissionMessage = "To install the update, allow this app to install packages in Settings. Installation will continue when you return.",
    updateOpenSettingsButton = "Open settings",
    updateCancelButton = "Cancel",
    updateSizeMb = { bytes -> "${formatSizeMbNumber(bytes)} MB" },
    shareRoutineDesc = "Share or save routine",
    shareOption = "Share",
    saveToGalleryOption = "Save to gallery",
    savedToGalleryToast = "Saved to gallery",
    shareSaveFailedToast = "Could not save or share routine image.",
    shareFooter = { date -> "Abutorab Routine · $date" },
    widgetChooseTeacherTitle = "Choose a teacher",
    widgetSearchTeacherHint = "Search teacher...",
    widgetNoSavedDataTitle = "Open the app once to load the routine",
    widgetNoSavedDataSubtitle = "Once the routine is loaded, come back here to choose a teacher.",
    widgetNoTeacherMatch = "No matching teacher found",
    widgetStateNow = "Now",
    widgetStateNext = "Next",
    widgetStateFree = "Free",
    widgetStateBreak = "Break",
    widgetStateDone = "Done",
    widgetStateNoClass = "No class",
    widgetOutdated = "Outdated",
    widgetUntil = { time -> "Until $time" },
    widgetNoClassesToday = "No classes today",
    widgetNoUpcomingClass = "School over",
    widgetConfigurePrompt = "Tap to choose a teacher",
    widgetSchoolIsOver = "School is over",
    widgetNoMoreClassesToday = "No more classes today",
    widgetTodayClassesChip = { count -> if (count == 1) "$count class" else "$count classes" },
    widgetTodayFreePeriod = "Free period",
    widgetTodayNowUntil = { time -> "now · $time" }
)

private val BN_STRINGS = AppStrings(
    schoolName = "আবুতোরাব বহুমুখী উচ্চ বিদ্যালয়",
    schoolLocation = "মিরসরাই, চট্টগ্রাম",
    welcomeSubtitle = "আমাদের অফিসিয়াল রুটিন পোর্টালে স্বাগতম। প্রতিদিনের ক্লাসের সময়সূচি সম্পর্কে থাকুন সর্বদা হালনাগাদ।",
    schoolLogoDesc = "বিদ্যালয়ের লোগো",
    switchToLightThemeDesc = "লাইট থিমে পরিবর্তন করুন",
    switchToDarkThemeDesc = "ডার্ক থিমে পরিবর্তন করুন",
    switchToLightModeDesc = "লাইট মোডে পরিবর্তন করুন",
    switchToDarkModeDesc = "ডার্ক মোডে পরিবর্তন করুন",
    languageToggleDesc = "ভাষা ইংরেজিতে পরিবর্তন করুন",
    languageEnglishDesc = "ইংরেজি",
    languageBengaliDesc = "বাংলা",
    statusNeverUpdated = "সংরক্ষিত তথ্য - এখনও রিফ্রেশ হয়নি",
    statusNeverUpdatedOffline = "অফলাইন - ইন্টারনেটের জন্য অপেক্ষা করা হচ্ছে",
    statusNeverUpdatedServer = "সার্ভার সমস্যা - আবার চেষ্টা করা হচ্ছে...",
    statusNeverUpdatedBadData = "তথ্যে সমস্যা - রুটিন লোড করা যায়নি",
    statusNeverUpdatedRejected = "নতুন রুটিন যাচাই করা যায়নি",
    modeByTeacher = "শিক্ষক অনুযায়ী",
    modeByClass = "শ্রেণি অনুযায়ী",
    modeByPeriod = "পিরিয়ড অনুযায়ী",
    modeByTeacherLabel = "শিক্ষক অনুযায়ী",
    modeByClassLabel = "শ্রেণি অনুযায়ী",
    modeByPeriodLabel = "পিরিয়ড অনুযায়ী",
    waitingForInternet = "ইন্টারনেটের জন্য অপেক্ষা করা হচ্ছে - রুটিন স্বয়ংক্রিয়ভাবে লোড হবে",
    waitingServerProblem = "সার্ভার সমস্যা - স্বয়ংক্রিয়ভাবে আবার চেষ্টা করা হচ্ছে...",
    waitingDataProblem = "তথ্যে সমস্যা - স্বয়ংক্রিয়ভাবে আবার চেষ্টা করা হচ্ছে...",
    waitingUnverified = "নতুন রুটিন যাচাই করা যায়নি - স্বয়ংক্রিয়ভাবে আবার চেষ্টা করা হচ্ছে...",
    noScheduleFound = "কোনো ক্লাস পাওয়া যায়নি",
    noClassesScheduled = "কোনো ক্লাস নির্ধারিত নেই।",
    selectTeacherHint = "শিক্ষক নির্বাচন করুন...",
    selectClassHint = "শ্রেণি নির্বাচন করুন...",
    selectTeacherLabel = "শিক্ষক নির্বাচন করুন",
    selectClassLabel = "শ্রেণি নির্বাচন করুন",
    selectDayLabel = "দিন নির্বাচন করুন",
    selectPeriodLabel = "পিরিয়ড নির্বাচন করুন",
    teacherFieldLabel = "শিক্ষক",
    classFieldLabel = "শ্রেণি",
    dayFieldLabel = "দিন",
    periodFieldLabel = "পিরিয়ড",
    freeTeachersHeading = "ফ্রি(বিশ্রাম) শিক্ষক:",
    pleaseSelectTeacher = "অনুগ্রহ করে একজন শিক্ষক নির্বাচন করুন।",
    pleaseSelectClass = "অনুগ্রহ করে একটি শ্রেণি নির্বাচন করুন।",
    selectTeacherNextStep = "সাপ্তাহিক রুটিন দেখতে উপরে একটি নাম নির্বাচন করুন।",
    selectClassNextStep = "সাপ্তাহিক রুটিন দেখতে উপরে একটি শ্রেণি নির্বাচন করুন।",
    noScheduleNextStep = "উপরে অন্য একটি অপশন বেছে নিন অথবা পরবর্তী আপডেটের জন্য অপেক্ষা করুন।",
    noClassesNextStep = "উপরে অন্য একটি দিন বা পিরিয়ড নির্বাচন করে দেখুন।",
    errorNextStep = "প্রস্তুত হলে অ্যাপ স্বয়ংক্রিয়ভাবে আবার চেষ্টা করবে।",
    dayFallback = "দিন",
    periodFallback = "পিরিয়ড",
    restHeading = "বিশ্রাম(ফ্রি পিরিয়ড)",
    tableDayHeader = "দিন",
    tableBreakHeader = "বিরতি",
    tiffinVerticalLabel = "টিফিন বিরতি",
    minuteShort = "মি.",
    previous = "পূর্ববর্তী",
    next = "পরবর্তী",
    free = "খালি",
    notAvailable = "প্রযোজ্য নয়",
    close = "বন্ধ করুন",
    teacherStatisticsTitle = "শিক্ষকের পরিসংখ্যান",
    expandDesc = "বিস্তারিত",
    collapseDesc = "সংকুচিত",
    expandedState = "প্রসারিত",
    collapsedState = "সংকুচিত",
    statTotalClasses = "মোট ক্লাস:",
    statTotalTeachingHours = "মোট পাঠদানের সময়:",
    statUniqueSubjects = "মোট স্বতন্ত্র বিষয়:",
    statUniqueClasses = "মোট স্বতন্ত্র শ্রেণি:",
    statAverageClasses = "দৈনিক গড় ক্লাস:",
    statBusiestWeekday = "ব্যস্ততম দিন:",
    statLeastBusyWeekday = "সবচেয়ে কম ব্যস্ত দিন:",
    statTotalClassesLabel = "মোট ক্লাস",
    statTotalTeachingHoursLabel = "মোট পাঠদান",
    statUniqueSubjectsLabel = "স্বতন্ত্র বিষয়",
    statSubjectClassCombosLabel = "স্বতন্ত্র বিষয়-শ্রেণি সংমিশ্রণ",
    statUniqueClassesLabel = "স্বতন্ত্র শ্রেণি",
    statAverageClassesLabel = "দৈনিক গড়",
    statBusiestWeekdayLabel = "ব্যস্ততম দিন",
    statLeastBusyWeekdayLabel = "কম ব্যস্ত দিন",
    statusUpdated = { timeText -> "আপডেট হয়েছে $timeText" },
    statusUpdatedOffline = { timeText -> "আপডেট হয়েছে $timeText - অফলাইন, সংরক্ষিত রুটিন দেখানো হচ্ছে" },
    statusUpdatedServer = { timeText -> "আপডেট হয়েছে $timeText - সার্ভার সমস্যা, আবার চেষ্টা করা হচ্ছে..." },
    statusUpdatedBadData = { timeText -> "আপডেট হয়েছে $timeText - তথ্যে সমস্যা, সংরক্ষিত রুটিন দেখানো হচ্ছে" },
    statusUpdatedRejected = { timeText -> "নতুন রুটিন যাচাই করা যায়নি, $timeText-এর রুটিন দেখানো হচ্ছে" },
    classScheduleTitle = { cls -> "শ্রেণি $cls-এর রুটিন" },
    teacherRoutineTitle = { teacher -> "$teacher-এর ক্লাস রুটিন" },
    minutesLeft = { mins -> "${toBengaliDigits(mins.toString())} মিনিট বাকি" },
    popupSingleClassTitle = { cls -> "শ্রেণি $cls" },
    popupMultiClassTitle = { classes -> "শ্রেণিসমূহ $classes" },
    teachingHoursValue = { hours, mins ->
        "${toBengaliDigits(hours.toString())} ঘণ্টা ${toBengaliDigits(mins.toString())} মি."
    },
    weekdayClassesValue = { dayName, count ->
        "$dayName (${toBengaliDigits(count.toString())}টি ক্লাস)"
    },
    tableCellDescription = { day, period, time, content -> "$day, $period, $time: $content" },
    tableEmptyCellDescription = { day, period -> "$day, $period: কোনো ক্লাস নেই" },
    subtabToday = "আজ",
    subtabWeek = "সপ্তাহ",
    nextSchoolDay = "পরবর্তী কার্যদিবস",
    timelineFreePeriod = "ফ্রি পিরিয়ড",
    timelineStateDone = "সম্পন্ন",
    timelineStateNext = "পরবর্তী",
    classesCount = { count -> "${toBengaliDigits(count.toString())}টি ক্লাস" },
    timelineBreakUntil = { time -> "বিরতি · ${toBengaliDigits(time)} পর্যন্ত" },
    timelineStateNow = { mins -> "চলমান, ${toBengaliDigits(mins.toString())} মিনিট বাকি" },
    updateAvailableWithSize = { size -> "আপডেট পাওয়া গেছে ($size)" },
    updateDownloadButton = "ডাউনলোড",
    updateDownloadingWithPercent = { pct ->
        if (pct != null) {
            "আপডেট ডাউনলোড হচ্ছে (${toBengaliDigits(pct.toString())}%)"
        } else {
            "আপডেট ডাউনলোড হচ্ছে"
        }
    },
    updateReadyTitle = { tag ->
        if (tag.isNotBlank()) "আপডেট প্রস্তুত (${toBengaliDigits(tag)})" else "আপডেট প্রস্তুত"
    },
    updateInstallButton = "ইনস্টল",
    updateWhatsNewButton = "নতুন কী আছে",
    updateWhatsNewTitle = "নতুন কী আছে",
    updateDefaultNotes = "উন্নতি ও ত্রুটি সংশোধন।",
    updatePermissionTitle = "অ্যাপ ইনস্টলের অনুমতি দিন",
    updatePermissionMessage = "আপডেট ইনস্টল করতে সেটিংস থেকে এই অ্যাপটিকে অ্যাপ ইনস্টল করার অনুমতি দিন। ফিরে এলে ইনস্টলেশন শুরু হবে।",
    updateOpenSettingsButton = "সেটিংস খুলুন",
    updateCancelButton = "বাতিল",
    updateSizeMb = { bytes -> "${toBengaliDigits(formatSizeMbNumber(bytes))} মে.বা." },
    shareRoutineDesc = "রুটিন শেয়ার বা সংরক্ষণ করুন",
    shareOption = "শেয়ার",
    saveToGalleryOption = "গ্যালারিতে সংরক্ষণ করুন",
    savedToGalleryToast = "গ্যালারিতে সংরক্ষণ করা হয়েছে",
    shareSaveFailedToast = "রুটিনের ছবি তৈরি করা যায়নি।",
    shareFooter = { date -> "আবুতোরাব রুটিন · $date" },
    widgetChooseTeacherTitle = "শিক্ষক নির্বাচন করুন",
    widgetSearchTeacherHint = "শিক্ষক খুঁজুন...",
    widgetNoSavedDataTitle = "রুটিন লোড করতে একবার অ্যাপটি খুলুন",
    widgetNoSavedDataSubtitle = "রুটিন লোড হয়ে গেলে এখান থেকে শিক্ষক নির্বাচন করতে পারবেন।",
    widgetNoTeacherMatch = "কোনো শিক্ষক পাওয়া যায়নি",
    widgetStateNow = "চলমান",
    widgetStateNext = "পরবর্তী",
    widgetStateFree = "ফ্রি",
    widgetStateBreak = "বিরতি",
    widgetStateDone = "সম্পন্ন",
    widgetStateNoClass = "ক্লাস নেই",
    widgetOutdated = "পুরানো তথ্য",
    widgetUntil = { time -> "$time পর্যন্ত" },
    widgetNoClassesToday = "আজ কোনো ক্লাস নেই",
    widgetNoUpcomingClass = "ক্লাস শেষ",
    widgetConfigurePrompt = "শিক্ষক বেছে নিতে ট্যাপ করুন",
    widgetSchoolIsOver = "আজকের ক্লাস শেষ",
    widgetNoMoreClassesToday = "আজ আর কোনো ক্লাস নেই",
    widgetTodayClassesChip = { count -> "${toBengaliDigits(count.toString())}টি ক্লাস" },
    widgetTodayFreePeriod = "খালি পিরিয়ড",
    widgetTodayNowUntil = { time -> "চলছে · $time" }
)

private fun formatSizeMbNumber(bytes: Long): String {
    val mb = (bytes.toDouble() / (1024.0 * 1024.0)).coerceAtLeast(0.1)
    return String.format(Locale.US, "%.1f", mb).removeSuffix(".0")
}

fun appStrings(language: Language): AppStrings =
    if (language == Language.BN) BN_STRINGS else EN_STRINGS

fun formatStatusLine(
    lastUpdatedMillis: Long,
    lastRefreshFailed: Boolean,
    failure: FetchFailure?,
    isOffline: Boolean,
    language: Language
): String {
    val strings = appStrings(language)
    if (!lastRefreshFailed) {
        return if (lastUpdatedMillis == 0L) {
            strings.statusNeverUpdated
        } else {
            strings.statusUpdated(formatStatusTimestamp(lastUpdatedMillis, language))
        }
    }
    val resolvedFailure = failure ?: if (isOffline) FetchFailure.NoNetwork else FetchFailure.Server(0)
    return if (lastUpdatedMillis == 0L) {
        when (resolvedFailure) {
            is FetchFailure.NoNetwork -> strings.statusNeverUpdatedOffline
            is FetchFailure.Server -> strings.statusNeverUpdatedServer
            is FetchFailure.BadData -> strings.statusNeverUpdatedBadData
            is FetchFailure.Rejected -> strings.statusNeverUpdatedRejected
        }
    } else {
        val formattedTime = formatStatusTimestamp(lastUpdatedMillis, language)
        when (resolvedFailure) {
            is FetchFailure.NoNetwork -> strings.statusUpdatedOffline(formattedTime)
            is FetchFailure.Server -> strings.statusUpdatedServer(formattedTime)
            is FetchFailure.BadData -> strings.statusUpdatedBadData(formattedTime)
            is FetchFailure.Rejected -> strings.statusUpdatedRejected(formattedTime)
        }
    }
}

fun formatWaitingHeadline(
    lastRefreshFailed: Boolean,
    failure: FetchFailure?,
    isOffline: Boolean,
    language: Language
): String {
    val strings = appStrings(language)
    if (!lastRefreshFailed) return strings.waitingForInternet
    val resolvedFailure = failure ?: if (isOffline) FetchFailure.NoNetwork else FetchFailure.Server(0)
    return when (resolvedFailure) {
        is FetchFailure.NoNetwork -> strings.waitingForInternet
        is FetchFailure.Server -> strings.waitingServerProblem
        is FetchFailure.BadData -> strings.waitingDataProblem
        is FetchFailure.Rejected -> strings.waitingUnverified
    }
}

private val BENGALI_DIGITS = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

fun toBengaliDigits(input: String): String {
    if (input.isEmpty()) return input
    val sb = StringBuilder(input.length)
    for (ch in input) {
        if (ch in '0'..'9') {
            sb.append(BENGALI_DIGITS[ch - '0'])
        } else {
            sb.append(ch)
        }
    }
    return sb.toString()
}

fun formatNumber(value: Int, language: Language): String =
    if (language == Language.BN) toBengaliDigits(value.toString()) else value.toString()

fun formatDecimal(value: String, language: Language): String =
    if (language == Language.BN) toBengaliDigits(value) else value

private val EN_MONTHS_SHORT = arrayOf(
    "Jan", "Feb", "Mar", "Apr", "May", "Jun",
    "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
)

private val BN_MONTHS_SHORT = arrayOf(
    "জানু", "ফেব্রু", "মার্চ", "এপ্রিল", "মে", "জুন",
    "জুলাই", "আগস্ট", "সেপ্টে", "অক্টো", "নভে", "ডিসে"
)

fun formatStatusTimestamp(millis: Long, language: Language): String {
    val cal = SchoolClock.calendarAt(millis)
    val day = cal.get(Calendar.DAY_OF_MONTH)
    val monthIdx = cal.get(Calendar.MONTH).coerceIn(0, 11)
    val hour = cal.get(Calendar.HOUR_OF_DAY)
    val minute = cal.get(Calendar.MINUTE)
    val timePart = String.format(Locale.US, "%02d:%02d", hour, minute)
    return if (language == Language.BN) {
        val raw = "$day ${BN_MONTHS_SHORT[monthIdx]}, $timePart"
        toBengaliDigits(raw)
    } else {
        "$day ${EN_MONTHS_SHORT[monthIdx]}, $timePart"
    }
}

private val DAY_EN_MAP = mapOf(
    2 to "Sunday",
    3 to "Monday",
    4 to "Tuesday",
    5 to "Wednesday",
    6 to "Thursday"
)

private val DAY_BN_MAP = mapOf(
    2 to "রবিবার",
    3 to "সোমবার",
    4 to "মঙ্গলবার",
    5 to "বুধবার",
    6 to "বৃহস্পতিবার"
)

fun displayDay(day: Int, language: Language): String {
    val map = if (language == Language.BN) DAY_BN_MAP else DAY_EN_MAP
    return map[day] ?: day.toString()
}

private val SHORT_DAY_EN_MAP = mapOf(
    2 to "Sun",
    3 to "Mon",
    4 to "Tue",
    5 to "Wed",
    6 to "Thu"
)

private val SHORT_DAY_BN_MAP = mapOf(
    2 to "রবি",
    3 to "সোম",
    4 to "মঙ্গল",
    5 to "বুধ",
    6 to "বৃহ"
)

fun displayShortDay(day: Int, language: Language): String {
    val map = if (language == Language.BN) SHORT_DAY_BN_MAP else SHORT_DAY_EN_MAP
    return map[day] ?: day.toString()
}

fun formatTimelineDate(cal: Calendar, language: Language): String {
    val day = cal.get(Calendar.DAY_OF_MONTH)
    val monthIdx = cal.get(Calendar.MONTH).coerceIn(0, 11)
    return if (language == Language.BN) {
        "${toBengaliDigits(day.toString())} ${BN_MONTHS_SHORT[monthIdx]}"
    } else {
        "$day ${EN_MONTHS_SHORT[monthIdx]}"
    }
}

private val PERIOD_EN_MAP = mapOf(
    1 to "1st Period",
    2 to "2nd Period",
    3 to "3rd Period",
    4 to "4th Period",
    -1 to "Tiffin Break",
    5 to "5th Period",
    6 to "6th Period",
    7 to "7th Period"
)

private val PERIOD_BN_MAP = mapOf(
    1 to "১ম পিরিয়ড",
    2 to "২য় পিরিয়ড",
    3 to "৩য় পিরিয়ড",
    4 to "৪র্থ পিরিয়ড",
    -1 to "টিফিন বিরতি",
    5 to "৫ম পিরিয়ড",
    6 to "৬ষ্ঠ পিরিয়ড",
    7 to "৭ম পিরিয়ড"
)

fun displayPeriodName(periodNum: Int, language: Language): String {
    val map = if (language == Language.BN) PERIOD_BN_MAP else PERIOD_EN_MAP
    return map[periodNum] ?: periodNum.toString()
}

fun displayPeriodTime(time: String, language: Language): String =
    if (language == Language.BN) toBengaliDigits(time) else time

private val CLASS_GRADE_BN_MAP = mapOf(
    "VI" to "৬ষ্ঠ",
    "VII" to "৭ম",
    "VIII" to "৮ম",
    "IX" to "৯ম",
    "X" to "১০ম"
)

private val CLASS_SECTION_BN_MAP = mapOf(
    "A" to "ক",
    "B" to "খ"
)

fun displayClass(className: String, language: Language): String {
    if (language == Language.EN) return className
    val trimmed = className.trim()
    if (trimmed.isEmpty()) return className
    val parts = trimmed.split("-", limit = 2)
    val gradeBn = CLASS_GRADE_BN_MAP[parts[0].trim()] ?: return className
    if (parts.size == 1) return gradeBn
    val sectionBn = CLASS_SECTION_BN_MAP[parts[1].trim()] ?: return className
    return "$gradeBn-$sectionBn"
}

private val SUBJECT_BN_EXACT_MAP = mapOf(
    "Ben-1" to "বাংলা ১ম",
    "Ben-2" to "বাংলা ২য়",
    "Ben-1 & 2" to "বাংলা ১ম ও ২য়",
    "Eng-1" to "ইংরেজি ১ম",
    "Eng-2" to "ইংরেজি ২য়",
    "Math" to "গণিত",
    "H-Math" to "উচ্চতর গণিত",
    "Higher Math" to "উচ্চতর গণিত",
    "G.Science" to "সাধারণ বিজ্ঞান",
    "G.Sci" to "সাধারণ বিজ্ঞান",
    "General Science" to "সাধারণ বিজ্ঞান",
    "BGS" to "বা. ও বিশ্বপরিচয়",
    "Religion" to "ধর্ম",
    "ICT" to "আইসিটি",
    "Agriculture" to "কৃষিশিক্ষা",
    "Agri" to "কৃষিশিক্ষা",
    "Physics" to "পদার্থবিজ্ঞান",
    "Phy" to "পদার্থবিজ্ঞান",
    "Chemistry" to "রসায়ন",
    "Biology" to "জীববিজ্ঞান",
    "Bio" to "জীববিজ্ঞান",
    "History" to "ইতিহাস",
    "Geography" to "ভূগোল",
    "Geo" to "ভূগোল",
    "Civics" to "পৌরনীতি",
    "Accounting" to "হিসাববিজ্ঞান",
    "Acc" to "হিসাববিজ্ঞান",
    "B.Ent" to "ব্যবসায় উদ্যোগ",
    "Business Entrepreneurship" to "ব্যবসায় উদ্যোগ",
    "F&B" to "ফিন্যান্স ও ব্যাংকিং",
    "Finance & Banking" to "ফিন্যান্স ও ব্যাংকিং",
    "P.Ed" to "শারীরিক শিক্ষা",
    "Physical Education" to "শারীরিক শিক্ষা"
)

private val SUBJECT_BN_LOWER_MAP = SUBJECT_BN_EXACT_MAP.entries.associate { (k, v) ->
    k.lowercase(Locale.US) to v
}

fun displaySubject(subject: String, language: Language): String {
    if (language == Language.EN) return subject
    val trimmed = subject.trim()
    if (trimmed.isEmpty()) return subject
    return SUBJECT_BN_EXACT_MAP[trimmed]
        ?: SUBJECT_BN_LOWER_MAP[trimmed.lowercase(Locale.US)]
        ?: subject
}
