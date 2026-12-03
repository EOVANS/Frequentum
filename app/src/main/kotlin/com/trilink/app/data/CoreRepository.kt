package com.trilink.app.data

import com.trilink.core.BleAdvertisement
import com.trilink.core.FavoriteEntry
import com.trilink.core.HistoryEntry
import com.trilink.core.NdefMessage
import com.trilink.core.WifiChannelInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.trilink.core.coreVersion as rustCoreVersion
import com.trilink.core.demoError as rustDemoError
import com.trilink.core.ndefCheckCapacity as rustNdefCheckCapacity
import com.trilink.core.ndefDecode as rustNdefDecode
import com.trilink.core.ndefEmptyMessage as rustNdefEmptyMessage
import com.trilink.core.ndefEncodeMime as rustNdefEncodeMime
import com.trilink.core.ndefEncodeText as rustNdefEncodeText
import com.trilink.core.ndefEncodeUri as rustNdefEncodeUri
import com.trilink.core.ouiVendor as rustOuiVendor
import com.trilink.core.parseBleAdvertisement as rustParseBleAdvertisement
import com.trilink.core.rssiEwma as rustRssiEwma
import com.trilink.core.storeAddHistory as rustStoreAddHistory
import com.trilink.core.storeClearHistory as rustStoreClearHistory
import com.trilink.core.storeInit as rustStoreInit
import com.trilink.core.storeListFavorites as rustStoreListFavorites
import com.trilink.core.storeListHistory as rustStoreListHistory
import com.trilink.core.storeToggleFavorite as rustStoreToggleFavorite
import com.trilink.core.wifiChannelInfo as rustWifiChannelInfo
import com.trilink.core.wifiChannelScore as rustWifiChannelScore
import com.trilink.core.wifiChannelsOverlap as rustWifiChannelsOverlap

/**
 * The only place that talks to the UniFFI bindings (AI_RULES R2:
 * UI -> ViewModel -> Repository -> bindings). All calls stay off the main thread.
 */
interface CoreRepository {
    suspend fun coreVersion(): String

    suspend fun demoError()

    suspend fun storeInit(path: String)

    suspend fun parseBleAdvertisement(raw: ByteArray): BleAdvertisement

    suspend fun rssiEwma(
        previous: Double,
        sample: Int,
    ): Double

    suspend fun ouiVendor(mac: String): String

    suspend fun wifiChannelInfo(
        frequencyMhz: Int,
        widthMhz: Int,
    ): WifiChannelInfo

    suspend fun wifiChannelsOverlap(
        aFrequencyMhz: Int,
        aWidthMhz: Int,
        bFrequencyMhz: Int,
        bWidthMhz: Int,
    ): Boolean

    suspend fun wifiChannelScore(
        candidateFrequencyMhz: Int,
        candidateWidthMhz: Int,
        neighbors: List<com.trilink.core.WifiNeighbor>,
    ): Int

    suspend fun ndefDecode(raw: ByteArray): NdefMessage

    suspend fun ndefEncodeText(
        text: String,
        language: String,
        utf16: Boolean,
    ): ByteArray

    suspend fun ndefEncodeUri(uri: String): ByteArray

    suspend fun ndefEncodeMime(
        mime: String,
        payload: ByteArray,
    ): ByteArray

    suspend fun ndefEmptyMessage(): ByteArray

    suspend fun ndefCheckCapacity(
        needBytes: Int,
        capacityBytes: Int,
    )

    suspend fun addHistory(
        kind: String,
        title: String,
        subtitle: String,
    )

    suspend fun listHistory(limit: Int): List<HistoryEntry>

    suspend fun clearHistory()

    suspend fun toggleFavorite(
        kind: String,
        itemKey: String,
        title: String,
    ): Boolean

    suspend fun listFavorites(): List<FavoriteEntry>
}

class DefaultCoreRepository : CoreRepository {
    private suspend fun <T> io(block: () -> T): T = withContext(Dispatchers.IO) { block() }

    override suspend fun coreVersion(): String = io { rustCoreVersion() }

    override suspend fun demoError() = io { rustDemoError() }

    override suspend fun storeInit(path: String) = io { rustStoreInit(path) }

    override suspend fun parseBleAdvertisement(raw: ByteArray): BleAdvertisement = io { rustParseBleAdvertisement(raw) }

    override suspend fun rssiEwma(
        previous: Double,
        sample: Int,
    ): Double = io { rustRssiEwma(previous, sample) }

    override suspend fun ouiVendor(mac: String): String = io { rustOuiVendor(mac) }

    override suspend fun wifiChannelInfo(
        frequencyMhz: Int,
        widthMhz: Int,
    ): WifiChannelInfo = io { rustWifiChannelInfo(frequencyMhz.toUInt(), widthMhz.toUInt()) }

    override suspend fun wifiChannelsOverlap(
        aFrequencyMhz: Int,
        aWidthMhz: Int,
        bFrequencyMhz: Int,
        bWidthMhz: Int,
    ): Boolean =
        io {
            rustWifiChannelsOverlap(
                aFrequencyMhz.toUInt(),
                aWidthMhz.toUInt(),
                bFrequencyMhz.toUInt(),
                bWidthMhz.toUInt(),
            )
        }

    override suspend fun wifiChannelScore(
        candidateFrequencyMhz: Int,
        candidateWidthMhz: Int,
        neighbors: List<com.trilink.core.WifiNeighbor>,
    ): Int =
        io {
            rustWifiChannelScore(
                candidateFrequencyMhz.toUInt(),
                candidateWidthMhz.toUInt(),
                neighbors,
            ).toInt()
        }

    override suspend fun ndefDecode(raw: ByteArray): NdefMessage = io { rustNdefDecode(raw) }

    override suspend fun ndefEncodeText(
        text: String,
        language: String,
        utf16: Boolean,
    ): ByteArray = io { rustNdefEncodeText(text, language, utf16) }

    override suspend fun ndefEncodeUri(uri: String): ByteArray = io { rustNdefEncodeUri(uri) }

    override suspend fun ndefEncodeMime(
        mime: String,
        payload: ByteArray,
    ): ByteArray = io { rustNdefEncodeMime(mime, payload) }

    override suspend fun ndefEmptyMessage(): ByteArray = io { rustNdefEmptyMessage() }

    override suspend fun ndefCheckCapacity(
        needBytes: Int,
        capacityBytes: Int,
    ) = io { rustNdefCheckCapacity(needBytes.toUInt(), capacityBytes.toUInt()) }

    override suspend fun addHistory(
        kind: String,
        title: String,
        subtitle: String,
    ) = io { rustStoreAddHistory(kind, title, subtitle) }

    override suspend fun listHistory(limit: Int): List<HistoryEntry> = io { rustStoreListHistory(limit.toUInt()) }

    override suspend fun clearHistory() = io { rustStoreClearHistory() }

    override suspend fun toggleFavorite(
        kind: String,
        itemKey: String,
        title: String,
    ): Boolean = io { rustStoreToggleFavorite(kind, itemKey, title) }

    override suspend fun listFavorites(): List<FavoriteEntry> = io { rustStoreListFavorites() }
}
