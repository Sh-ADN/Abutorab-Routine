package com.abutorab.routine

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClassMatchingTest {

    @Test
    fun combinedGradeAppliesToItsSections() {
        assertTrue(lessonAppliesToClass("X", "X-A"))
        assertTrue(lessonAppliesToClass("X", "X-B"))
        assertTrue(lessonAppliesToClass("X", "X"))
    }

    @Test
    fun sectionDoesNotApplyToOtherSectionsOrParentGrade() {
        assertFalse(lessonAppliesToClass("X-A", "X-B"))
        assertFalse(lessonAppliesToClass("X-B", "X-A"))
        assertFalse(lessonAppliesToClass("X-A", "X"))
        assertTrue(lessonAppliesToClass("X-A", "X-A"))
    }

    @Test
    fun romanNumeralPrefixDoesNotFalseMatchNextGrade() {
        assertFalse(lessonAppliesToClass("VI", "VII-A"))
        assertFalse(lessonAppliesToClass("VI", "VII"))
        assertFalse(lessonAppliesToClass("X", "XI-A"))
    }

    @Test
    fun eleventhGradeSectionWorks() {
        assertTrue(lessonAppliesToClass("XI-A", "XI-A"))
        assertTrue(lessonAppliesToClass("XI", "XI-A"))
        assertFalse(lessonAppliesToClass("XI-A", "XI-B"))
    }

    @Test
    fun blankClassesReturnFalse() {
        assertFalse(lessonAppliesToClass("", "X-A"))
        assertFalse(lessonAppliesToClass("X", ""))
    }
}
