package com.abutorab.routine

fun lessonAppliesToClass(entryClass: String, selectedClass: String): Boolean {
    val entry = entryClass.trim()
    val selected = selectedClass.trim()
    if (entry.isEmpty() || selected.isEmpty()) return false
    return entry == selected || selected.startsWith("$entry-")
}
