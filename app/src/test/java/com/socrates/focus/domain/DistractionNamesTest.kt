package com.socrates.focus.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DistractionNamesTest {
    @Test fun trimsAndCollapsesWhitespace() {
        assertEquals(setOf("Social media"), DistractionNames.add(emptySet(), "  Social   media  "))
    }

    @Test fun rejectsDuplicateWithoutChangingTheList() {
        val names = setOf("Instagram")
        assertEquals(NameProblem.DUPLICATE, DistractionNames.problem(names, " instagram "))
        assertEquals(names, DistractionNames.add(names, " instagram "))
    }

    @Test fun validatesEmptyLongAndFullLists() {
        assertEquals(NameProblem.EMPTY, DistractionNames.problem(emptySet(), "  "))
        assertEquals(NameProblem.TOO_LONG, DistractionNames.problem(emptySet(), "a".repeat(41)))
        val full = (1..10).map { "Name $it" }.toSet()
        assertEquals(NameProblem.FULL, DistractionNames.problem(full, "Another"))
        assertEquals(full, DistractionNames.add(full, "Another"))
        assertNull(DistractionNames.problem(full - "Name 1", "Another"))
    }
}
