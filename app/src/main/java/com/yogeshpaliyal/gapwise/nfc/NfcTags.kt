package com.yogeshpaliyal.gapwise.nfc

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable

/**
 * NFC stickers that log an item when the phone touches them: put one on the plant pot or the
 * water filter. The tag holds gapwise://log/<id> plus an app record, so Android opens GapWise
 * (LogShortcutActivity) without asking. The id is this phone's, so a tag works with this phone.
 */
object NfcTags {
    private const val SCHEME = "gapwise"
    private const val HOST = "log"

    fun uri(eventId: Long): Uri = Uri.parse("$SCHEME://$HOST/$eventId")

    fun eventId(uri: Uri?): Long? =
        uri?.takeIf { it.scheme == SCHEME && it.host == HOST }?.lastPathSegment?.toLongOrNull()?.takeIf { it > 0 }

    fun available(context: Context): Boolean = NfcAdapter.getDefaultAdapter(context) != null

    fun enabled(context: Context): Boolean = NfcAdapter.getDefaultAdapter(context)?.isEnabled == true

    enum class Result { WRITTEN, READ_ONLY, TOO_SMALL, FAILED }

    /** Waits for a tag and writes [eventId] to it. Call [stop] when done or cancelled. */
    fun startWriting(activity: Activity, eventId: Long, onResult: (Result) -> Unit) {
        val adapter = NfcAdapter.getDefaultAdapter(activity) ?: return onResult(Result.FAILED)
        val message = NdefMessage(
            arrayOf(
                NdefRecord.createUri(uri(eventId)),
                NdefRecord.createApplicationRecord(activity.packageName),
            ),
        )
        val flags = NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_NFC_B or
            NfcAdapter.FLAG_READER_NFC_F or NfcAdapter.FLAG_READER_NFC_V or
            NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK or NfcAdapter.FLAG_READER_NO_PLATFORM_SOUNDS
        adapter.enableReaderMode(activity, { tag -> onResult(write(tag, message)) }, flags, null)
    }

    fun stop(activity: Activity) {
        runCatching { NfcAdapter.getDefaultAdapter(activity)?.disableReaderMode(activity) }
    }

    private fun write(tag: Tag, message: NdefMessage): Result = runCatching {
        val ndef = Ndef.get(tag)
        if (ndef != null) {
            ndef.use {
                it.connect()
                when {
                    !it.isWritable -> Result.READ_ONLY
                    it.maxSize < message.toByteArray().size -> Result.TOO_SMALL
                    else -> { it.writeNdefMessage(message); Result.WRITTEN }
                }
            }
        } else {
            val blank = NdefFormatable.get(tag) ?: return@runCatching Result.FAILED
            blank.use { it.connect(); it.format(message) }
            Result.WRITTEN
        }
    }.getOrDefault(Result.FAILED)
}
