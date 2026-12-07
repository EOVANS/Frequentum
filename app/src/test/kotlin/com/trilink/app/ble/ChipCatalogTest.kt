package com.trilink.app.ble

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChipCatalogTest {
    @Test
    fun catalogueParsesCompletely() {
        assertEquals(132, ChipCatalog.models.size)
        assertEquals(44, ChipCatalog.chips.size)
    }

    @Test
    fun matchesChineseAndEnglishXiaomiNames() {
        val chinese = ChipCatalog.match("小米 Buds 5")
        val english = ChipCatalog.match("Xiaomi Buds 5")

        assertEquals("小米 Buds 5", chinese?.model?.model)
        assertEquals("小米 Buds 5", english?.model?.model)
        assertEquals(chinese?.model?.chip, english?.model?.chip)
    }

    @Test
    fun prefersTheLongerModelWhenBothShareAPrefix() {
        assertEquals("小米 Buds 5", ChipCatalog.match("Xiaomi Buds 5")?.model?.model)
        assertEquals("小米 Buds 5 Pro", ChipCatalog.match("Xiaomi Buds 5 Pro")?.model?.model)
        assertEquals("REDMI Buds 8", ChipCatalog.match("Redmi Buds 8")?.model?.model)
        assertEquals("REDMI Buds 8 Pro", ChipCatalog.match("Redmi Buds 8 Pro")?.model?.model)
    }

    @Test
    fun resolvesGenerationAliasesForAppleAndSamsung() {
        assertEquals("AirPods Pro（第一代）", ChipCatalog.match("AirPods Pro")?.model?.model)
        assertEquals("AirPods Pro 2", ChipCatalog.match("AirPods Pro 2")?.model?.model)
        assertEquals("AirPods 4", ChipCatalog.match("AirPods 4")?.model?.model)
        assertEquals("AirPods 4（支持主动降噪）", ChipCatalog.match("AirPods 4 ANC")?.model?.model)
        assertEquals("Galaxy Buds+", ChipCatalog.match("Galaxy Buds+")?.model?.model)
        assertEquals("Galaxy Buds", ChipCatalog.match("Galaxy Buds")?.model?.model)
    }

    @Test
    fun matchesVendorPrefixedAdvertisingNames() {
        assertEquals("FreeBuds Pro 4", ChipCatalog.match("HUAWEI FreeBuds Pro 4")?.model?.model)
        assertEquals("Enco X2", ChipCatalog.match("OPPO Enco X2")?.model?.model)
        assertEquals("TWS 5 Pro", ChipCatalog.match("vivo TWS 5 Pro")?.model?.model)
        assertEquals("小米 Air 2 SE", ChipCatalog.match("Xiaomi Air 2 SE")?.model?.model)
    }

    @Test
    fun resolvesChipPlatformDetails() {
        val buds = ChipCatalog.match("Xiaomi Buds 5")
        assertNotNull(buds?.spec)
        assertTrue(buds?.spec?.name.orEmpty().contains("QCC3081"))

        val redmi = ChipCatalog.match("Redmi Buds 8")
        assertNotNull(redmi?.spec)
        assertTrue(redmi?.spec?.name.orEmpty().contains("BES2710"))
    }

    @Test
    fun resolvesSeriesSuffixesWithoutLosingExactMatches() {
        val freeBuds = ChipCatalog.match("HUAWEI FreeBuds Pro 2")
        assertNotNull(freeBuds?.spec)
        assertTrue(freeBuds?.spec?.name.orEmpty().contains("BES2700"))

        val buds3 = ChipCatalog.match("Galaxy Buds3")
        assertNotNull(buds3?.spec)
        assertTrue(buds3?.spec?.name.orEmpty().contains("BES2700"))

        val qcc3040 = ChipCatalog.findChipSpec("高通 QCC3040")
        assertTrue(qcc3040?.name.orEmpty().contains("QCC3040"))

        val redmiPro = ChipCatalog.match("Redmi Buds 5 Pro")
        assertNotNull(redmiPro?.spec)
        assertTrue(redmiPro?.spec?.name.orEmpty().contains("AB1565"))
    }

    @Test
    fun leavesUnknownDevicesUnmatched() {
        assertNull(ChipCatalog.match("SoundCore Space Q45"))
        assertNull(ChipCatalog.match(""))
        assertNull(ChipCatalog.match(null))
    }
}
