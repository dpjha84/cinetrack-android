package com.example.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DemoPosterBlurTest {
    @Test
    fun blursPostersBackdropsAndPhotos() {
        assertTrue(DemoPosterBlur.shouldBlur(500, 750))   // poster 2:3
        assertTrue(DemoPosterBlur.shouldBlur(1280, 720))  // backdrop 16:9
        assertTrue(DemoPosterBlur.shouldBlur(185, 278))   // profile photo
    }

    @Test
    fun keepsSquareAppLogosSharp() {
        assertFalse(DemoPosterBlur.shouldBlur(92, 92))
        assertFalse(DemoPosterBlur.shouldBlur(100, 96))
        assertFalse(DemoPosterBlur.shouldBlur(0, 0))
    }
}
