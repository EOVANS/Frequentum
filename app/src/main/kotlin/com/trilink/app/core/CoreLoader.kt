package com.trilink.app.core

import android.os.Build
import com.trilink.app.error.ErrorDomain
import com.trilink.app.error.RecoveryAction
import com.trilink.app.error.TriLinkError

/**
 * Loads the UniFFI shared library exactly once and converts a load failure
 * into the contract's fatal `CORE_LIBRARY_LOAD_FAILED` state (R5).
 */
object CoreLoader {
    private const val LIBRARY_NAME = "trilink_core"

    @Volatile
    var failure: TriLinkError? = null
        private set

    val isLoaded: Boolean
        get() = failure == null

    fun load() {
        if (failure != null) return
        try {
            System.loadLibrary(LIBRARY_NAME)
        } catch (error: UnsatisfiedLinkError) {
            val abi = Build.SUPPORTED_ABIS.joinToString()
            failure =
                TriLinkError(
                    code = "CORE_LIBRARY_LOAD_FAILED",
                    domain = ErrorDomain.CORE,
                    recoverable = false,
                    action = RecoveryAction.None,
                    debugDetail = "abi=$abi; ${error.message}",
                    formatArgs = listOf(abi),
                )
        }
    }
}
