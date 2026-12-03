package com.trilink.app.error

import com.trilink.core.CoreException

/** Maps UniFFI exceptions to the stable codes in docs/error-contract.md. */
object ErrorMapper {
    fun from(throwable: Throwable): TriLinkError =
        when (throwable) {
            is CoreException.ParseMalformed -> {
                TriLinkError(
                    code = "CORE_PARSE_MALFORMED",
                    domain = ErrorDomain.CORE,
                    recoverable = true,
                    action = RecoveryAction.None,
                    debugDetail = throwable.detail,
                )
            }

            is CoreException.NdefTooLarge -> {
                TriLinkError(
                    code = "NFC_TAG_TOO_SMALL",
                    domain = ErrorDomain.NFC,
                    recoverable = true,
                    action = RecoveryAction.EditPayload,
                    debugDetail = "need=${throwable.needBytes}, capacity=${throwable.capacityBytes}",
                    formatArgs = listOf(throwable.needBytes.toLong(), throwable.capacityBytes.toLong()),
                )
            }

            is CoreException.NdefInvalid -> {
                TriLinkError(
                    code = "CORE_INVALID_INPUT",
                    domain = ErrorDomain.CORE,
                    recoverable = true,
                    action = RecoveryAction.EditPayload,
                    debugDetail = throwable.detail,
                    formatArgs = listOf(throwable.detail),
                )
            }

            is CoreException.UriUnsupported -> {
                TriLinkError(
                    code = "CORE_INVALID_INPUT",
                    domain = ErrorDomain.CORE,
                    recoverable = true,
                    action = RecoveryAction.EditPayload,
                    debugDetail = throwable.scheme,
                    formatArgs = listOf(throwable.scheme),
                )
            }

            is CoreException.Storage -> {
                TriLinkError(
                    code = "CORE_STORAGE_FAILED",
                    domain = ErrorDomain.CORE,
                    recoverable = true,
                    action = RecoveryAction.Retry,
                    debugDetail = throwable.op,
                )
            }

            is CoreException.InvalidInput -> {
                TriLinkError(
                    code = "CORE_INVALID_INPUT",
                    domain = ErrorDomain.CORE,
                    recoverable = true,
                    action = RecoveryAction.EditPayload,
                    debugDetail = throwable.field,
                    formatArgs = listOf(throwable.field),
                )
            }

            else -> {
                TriLinkError(
                    code = "CORE_UNKNOWN",
                    domain = ErrorDomain.CORE,
                    recoverable = true,
                    action = RecoveryAction.Retry,
                    debugDetail = throwable.stackTraceToString(),
                )
            }
        }
}
