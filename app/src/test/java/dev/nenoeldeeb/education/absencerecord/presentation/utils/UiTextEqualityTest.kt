package dev.nenoeldeeb.education.absencerecord.presentation.utils

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class UiTextEqualityTest {
    @Test
    fun `StringResource equals and hashCode compare resId and args without JVM class checks`() {
        val first = UiText.StringResource(101, "Alice", 3)
        val same = UiText.StringResource(101, "Alice", 3)
        val differentResId = UiText.StringResource(202, "Alice", 3)
        val differentArgs = UiText.StringResource(101, "Bob", 3)

        assertTrue(first.equals(first))
        assertEquals(first, same)
        assertEquals(first.hashCode(), same.hashCode())
        assertNotEquals(first, differentResId)
        assertNotEquals(first, differentArgs)
        assertFalse(first.equals(null))
        assertFalse(first.equals(UiText.DynamicString("Alice")))
        assertFalse(first.equals(UiText.PluralResource(101, 1, "Alice", 3)))
        assertFalse(first.equals("text"))
    }

    @Test
    fun `PluralResource equals and hashCode compare resId quantity and args without JVM class checks`() {
        val first = UiText.PluralResource(301, 2, 2, "days")
        val same = UiText.PluralResource(301, 2, 2, "days")
        val differentResId = UiText.PluralResource(401, 2, 2, "days")
        val differentQuantity = UiText.PluralResource(301, 5, 2, "days")
        val differentArgs = UiText.PluralResource(301, 2, 5, "days")

        assertTrue(first.equals(first))
        assertEquals(first, same)
        assertEquals(first.hashCode(), same.hashCode())
        assertNotEquals(first, differentResId)
        assertNotEquals(first, differentQuantity)
        assertNotEquals(first, differentArgs)
        assertFalse(first.equals(null))
        assertFalse(first.equals(UiText.DynamicString("days")))
        assertFalse(first.equals(UiText.StringResource(301, 2, "days")))
        assertFalse(first.equals("text"))
    }
}