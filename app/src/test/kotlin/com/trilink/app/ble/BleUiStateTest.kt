package com.trilink.app.ble

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BleUiStateTest {
    @Test
    fun detailMergesAliasAndLiveAudioWithScanObservation() {
        val link = AudioLink(AudioProtocol.A2DP, streaming = true)
        val state =
            BleUiState(
                bonded = listOf(device.copy(bonded = true, alias = "My headphones")),
                connected = listOf(device.copy(connected = true, audioDevice = true, audioLinks = listOf(link))),
                nearby = listOf(device.copy(rssi = -56, history = listOf(-56f))),
            )

        val detail = checkNotNull(state.find(device.address))
        assertEquals("My headphones", detail.name)
        assertEquals("Headphones", detail.originalName)
        assertEquals(-56, detail.rssi)
        assertEquals(listOf(-56f), detail.history)
        assertTrue(detail.bonded)
        assertTrue(detail.connected)
        assertTrue(detail.audioDevice)
        assertEquals(listOf(link), detail.audioLinks)
    }

    @Test
    fun disconnectedDeviceDoesNotKeepAnActiveProfileFromAnOldObservation() {
        val link = AudioLink(AudioProtocol.HEADSET, streaming = true)
        val state = BleUiState(nearby = listOf(device.copy(connected = true, audioLinks = listOf(link))))

        val detail = checkNotNull(state.find(device.address))
        assertFalse(detail.connected)
        assertTrue(detail.audioLinks.isEmpty())
        assertNull(state.find("missing"))
    }

    @Test
    fun removedAliasIsNotRestoredFromOldScanData() {
        val state =
            BleUiState(
                bonded = listOf(device.copy(bonded = true)),
                nearby = listOf(device.copy(name = "Old alias", alias = "Old alias")),
            )

        val detail = checkNotNull(state.find(device.address))
        assertNull(detail.alias)
        assertEquals("Headphones", detail.name)
    }

    private val device =
        BleDeviceUi(
            address = "B8:27:EB:01:02:03",
            name = "Headphones",
            originalName = "Headphones",
            alias = null,
            audioDevice = false,
            deviceType = 1,
            rssi = null,
            smoothedRssi = null,
            vendor = "",
            bonded = false,
            connected = false,
            advertisement = null,
            rawHex = "",
            parseError = null,
            history = emptyList(),
        )
}
