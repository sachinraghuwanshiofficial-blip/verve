package com.example

import com.example.data.model.BiologicalSex
import com.example.data.model.RecoveryState
import com.example.data.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class ExampleRobolectricTest {

    @Test
    fun `user profile computes estimated max heart rate using Tanaka formula`() {
        val profile = UserProfile(age = 30, biologicalSex = BiologicalSex.MALE)
        // 208 - (0.7 * 30) = 208 - 21 = 187
        assertEquals(187, profile.estimatedMaxHeartRate)
    }

    @Test
    fun `recovery state enum values are correct`() {
        assertEquals("GREEN", RecoveryState.GREEN.name)
        assertEquals("YELLOW", RecoveryState.YELLOW.name)
        assertEquals("RED", RecoveryState.RED.name)
    }
}
