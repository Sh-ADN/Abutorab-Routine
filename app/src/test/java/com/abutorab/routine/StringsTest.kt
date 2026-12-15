package com.abutorab.routine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StringsTest {

    private val allPrimarySubjects = listOf(
        "Ben-1",
        "Ben-2",
        "Ben-1 & 2",
        "Eng-1",
        "Eng-2",
        "Math",
        "H-Math",
        "G.Science",
        "BGS",
        "Religion",
        "ICT",
        "Agriculture",
        "Physics",
        "Chemistry",
        "Biology",
        "History",
        "Geography",
        "Civics",
        "Accounting",
        "B.Ent",
        "F&B",
        "P.Ed"
    )

    private val allSubjectAliases = listOf(
        "G.Sci",
        "General Science",
        "Phy",
        "Bio",
        "Geo",
        "Acc",
        "Agri",
        "Higher Math",
        "Physical Education",
        "Finance & Banking",
        "Business Entrepreneurship"
    )

    @Test
    fun all22PrimarySubjectsHaveNonEmptyBengaliTranslation() {
        assertEquals(22, allPrimarySubjects.size)
        for (subject in allPrimarySubjects) {
            val bn = displaySubject(subject, Language.BN)
            assertTrue("Missing Bengali translation for $subject", bn.isNotBlank() && bn != subject)
        }
    }

    @Test
    fun allSubjectAliasesMatchPrimaryBengaliTranslations() {
        for (alias in allSubjectAliases) {
            val bn = displaySubject(alias, Language.BN)
            assertTrue("Missing Bengali translation for alias $alias", bn.isNotBlank() && bn != alias)
        }
        assertEquals(displaySubject("G.Science", Language.BN), displaySubject("G.Sci", Language.BN))
        assertEquals(displaySubject("G.Science", Language.BN), displaySubject("General Science", Language.BN))
        assertEquals(displaySubject("Physics", Language.BN), displaySubject("Phy", Language.BN))
        assertEquals(displaySubject("Biology", Language.BN), displaySubject("Bio", Language.BN))
        assertEquals(displaySubject("Geography", Language.BN), displaySubject("Geo", Language.BN))
        assertEquals(displaySubject("Accounting", Language.BN), displaySubject("Acc", Language.BN))
        assertEquals(displaySubject("Agriculture", Language.BN), displaySubject("Agri", Language.BN))
        assertEquals(displaySubject("H-Math", Language.BN), displaySubject("Higher Math", Language.BN))
        assertEquals(displaySubject("P.Ed", Language.BN), displaySubject("Physical Education", Language.BN))
        assertEquals(displaySubject("F&B", Language.BN), displaySubject("Finance & Banking", Language.BN))
        assertEquals(displaySubject("B.Ent", Language.BN), displaySubject("Business Entrepreneurship", Language.BN))
        assertEquals("ফিন্যান্স ও ব্যাংকিং", displaySubject("F&B", Language.BN))
    }

    @Test
    fun daysPeriodsClassesAndDigitsTranslateAccurately() {
        assertEquals("রবিবার", displayDay(2, Language.BN))
        assertEquals("সোমবার", displayDay(3, Language.BN))
        assertEquals("মঙ্গলবার", displayDay(4, Language.BN))
        assertEquals("বুধবার", displayDay(5, Language.BN))
        assertEquals("বৃহস্পতিবার", displayDay(6, Language.BN))

        assertEquals("১ম পিরিয়ড", displayPeriodName(1, Language.BN))
        assertEquals("টিফিন বিরতি", displayPeriodName(-1, Language.BN))
        assertEquals("৭ম পিরিয়ড", displayPeriodName(7, Language.BN))

        assertEquals("১০ম-খ", displayClass("X-B", Language.BN))
        assertEquals("৬ষ্ঠ-ক", displayClass("VI-A", Language.BN))
        assertEquals("৯ম", displayClass("IX", Language.BN))

        assertEquals("১০:২৬-১১:১০", toBengaliDigits("10:26-11:10"))
    }

    @Test
    fun unknownClassAndSubjectFallbackToOriginalEnglish() {
        assertEquals("Robotics", displaySubject("Robotics", Language.BN))
        assertEquals("XI-C", displayClass("XI-C", Language.BN))
        assertEquals("X-B", displayClass("X-B", Language.EN))
        assertEquals("Math", displaySubject("Math", Language.EN))
    }

    @Test
    fun statusLineFailureMessagesNeverMisreportOffline() {
        val savedMillis = 1_700_000_000_000L
        for (lang in listOf(Language.EN, Language.BN)) {
            val serverLine = formatStatusLine(
                lastUpdatedMillis = savedMillis,
                lastRefreshFailed = true,
                failure = com.abutorab.routine.data.FetchFailure.Server(500),
                isOffline = false,
                language = lang
            )
            assertTrue("Server status should not say Offline ($lang): $serverLine", !serverLine.contains("Offline", ignoreCase = true) && !serverLine.contains("অফলাইন"))

            val badDataLine = formatStatusLine(
                lastUpdatedMillis = savedMillis,
                lastRefreshFailed = true,
                failure = com.abutorab.routine.data.FetchFailure.BadData("empty"),
                isOffline = false,
                language = lang
            )
            assertTrue("BadData status should not say Offline ($lang): $badDataLine", !badDataLine.contains("Offline", ignoreCase = true) && !badDataLine.contains("অফলাইন"))
        }

        val rejectedEn = formatStatusLine(
            lastUpdatedMillis = savedMillis,
            lastRefreshFailed = true,
            failure = com.abutorab.routine.data.FetchFailure.Rejected("too small"),
            isOffline = false,
            language = Language.EN
        )
        assertTrue(rejectedEn.contains("new routine could not be verified, showing routine from", ignoreCase = true))

        val rejectedBn = formatStatusLine(
            lastUpdatedMillis = savedMillis,
            lastRefreshFailed = true,
            failure = com.abutorab.routine.data.FetchFailure.Rejected("too small"),
            isOffline = false,
            language = Language.BN
        )
        assertTrue(rejectedBn.contains("নতুন রুটিন যাচাই করা যায়নি"))
    }

    @Test
    fun subjectClassCombinationsLabelIsLocalized() {
        assertEquals(
            "Unique Subject-Class Combinations:",
            appStrings(Language.EN).statSubjectClassCombosLabel
        )
        assertEquals(
            "স্বতন্ত্র বিষয়-শ্রেণি সংমিশ্রণ:",
            appStrings(Language.BN).statSubjectClassCombosLabel
        )
        assertEquals(
            "Free(at Rest) Teachers:",
            appStrings(Language.EN).freeTeachersHeading
        )
        assertEquals(
            "ফ্রি(বিশ্রাম) শিক্ষক:",
            appStrings(Language.BN).freeTeachersHeading
        )
    }

    @Test
    fun accessibilityDescriptionsAreLocalizedInEnAndBn() {
        val en = appStrings(Language.EN)
        val bn = appStrings(Language.BN)

        assertEquals("Switch to dark mode", en.switchToDarkModeDesc)
        assertEquals("Switch to light mode", en.switchToLightModeDesc)
        assertEquals("ডার্ক মোডে পরিবর্তন করুন", bn.switchToDarkModeDesc)
        assertEquals("লাইট মোডে পরিবর্তন করুন", bn.switchToLightModeDesc)

        assertEquals("English", en.languageEnglishDesc)
        assertEquals("Bengali", en.languageBengaliDesc)
        assertEquals("ইংরেজি", bn.languageEnglishDesc)
        assertEquals("বাংলা", bn.languageBengaliDesc)

        assertEquals("Break", en.tableBreakHeader)
        assertEquals("বিরতি", bn.tableBreakHeader)

        assertEquals(
            "Tuesday, 6th Period, 02:41-03:20: IX Physics",
            en.tableCellDescription(
                displayDay(4, Language.EN),
                displayPeriodName(6, Language.EN),
                displayPeriodTime("02:41-03:20", Language.EN),
                "${displayClass("IX", Language.EN)} ${displaySubject("Physics", Language.EN)}"
            )
        )
        assertEquals(
            "Tuesday, 5th Period: no class",
            en.tableEmptyCellDescription(
                displayDay(4, Language.EN),
                displayPeriodName(5, Language.EN)
            )
        )

        assertEquals(
            "মঙ্গলবার, ৬ষ্ঠ পিরিয়ড, ০২:৪১-০৩:২০: ৯ম পদার্থবিজ্ঞান",
            bn.tableCellDescription(
                displayDay(4, Language.BN),
                displayPeriodName(6, Language.BN),
                displayPeriodTime("02:41-03:20", Language.BN),
                "${displayClass("IX", Language.BN)} ${displaySubject("Physics", Language.BN)}"
            )
        )
        assertEquals(
            "মঙ্গলবার, ৫ম পিরিয়ড: কোনো ক্লাস নেই",
            bn.tableEmptyCellDescription(
                displayDay(4, Language.BN),
                displayPeriodName(5, Language.BN)
            )
        )
    }
}
