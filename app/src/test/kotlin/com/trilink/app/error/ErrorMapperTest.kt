package com.trilink.app.error

import com.trilink.core.CoreException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ErrorMapperTest {
    @Test
    fun storageMapsToCoreStorageFailed() {
        val mapped = ErrorMapper.from(CoreException.Storage("demo"))

        assertEquals("CORE_STORAGE_FAILED", mapped.code)
        assertEquals(ErrorDomain.CORE, mapped.domain)
        assertTrue(mapped.recoverable)
        assertEquals(RecoveryAction.Retry, mapped.action)
    }

    @Test
    fun parseMalformedMapsToCoreParseMalformed() {
        val mapped = ErrorMapper.from(CoreException.ParseMalformed("truncated"))

        assertEquals("CORE_PARSE_MALFORMED", mapped.code)
        assertEquals(RecoveryAction.None, mapped.action)
    }

    @Test
    fun ndefTooLargeMapsToTagTooSmall() {
        val mapped = ErrorMapper.from(CoreException.NdefTooLarge(needBytes = 120u, capacityBytes = 64u))

        assertEquals("NFC_TAG_TOO_SMALL", mapped.code)
        assertEquals(ErrorDomain.NFC, mapped.domain)
        assertEquals(RecoveryAction.EditPayload, mapped.action)
    }

    @Test
    fun ndefInvalidMapsToCoreInvalidInput() {
        val mapped = ErrorMapper.from(CoreException.NdefInvalid("bad header"))

        assertEquals("CORE_INVALID_INPUT", mapped.code)
        assertEquals(RecoveryAction.EditPayload, mapped.action)
        assertEquals(listOf("bad header"), mapped.formatArgs)
    }

    @Test
    fun uriUnsupportedMapsToCoreInvalidInput() {
        val mapped = ErrorMapper.from(CoreException.UriUnsupported("ftp"))

        assertEquals("CORE_INVALID_INPUT", mapped.code)
        assertEquals(RecoveryAction.EditPayload, mapped.action)
        assertEquals(listOf("ftp"), mapped.formatArgs)
    }

    @Test
    fun invalidInputMapsToCoreInvalidInput() {
        val mapped = ErrorMapper.from(CoreException.InvalidInput("lang"))

        assertEquals("CORE_INVALID_INPUT", mapped.code)
        assertEquals(RecoveryAction.EditPayload, mapped.action)
        assertEquals(listOf("lang"), mapped.formatArgs)
    }

    @Test
    fun unmappedExceptionFallsBackToCoreUnknown() {
        val mapped = ErrorMapper.from(IllegalStateException("boom"))

        assertEquals("CORE_UNKNOWN", mapped.code)
        assertEquals(RecoveryAction.Retry, mapped.action)
    }
}
