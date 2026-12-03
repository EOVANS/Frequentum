package com.trilink.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.trilink.core.coreVersion
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CoreFfiSmokeTest {
    @Test
    fun rustCoreVersionIsReachableThroughUniffi() {
        assertTrue(coreVersion().isNotEmpty())
    }
}
