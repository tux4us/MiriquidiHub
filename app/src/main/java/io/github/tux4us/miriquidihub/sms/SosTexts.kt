package io.github.tux4us.miriquidihub.sms

import android.content.Context
import io.github.tux4us.miriquidihub.R
import java.text.DateFormat
import java.util.Date
import java.util.Locale

/** Angaben einer ausgehenden SOS-Meldung. [preset] 0 = keine Vorlage. */
data class SosAlert(val preset: Int, val text: String, val plain: Boolean, val senderName: String)

/** Vorlagen und Texte der SOS-Funktion. Vorlagen werden als Nummer übertragen und beim Empfänger in dessen Sprache angezeigt. */
object SosTexts {

    /** Index = Vorlagennummer; Nummer 0 bedeutet „keine Vorlage“. */
    val PRESET_RES = intArrayOf(
        0,
        R.string.smsloc_sos_preset_1,
        R.string.smsloc_sos_preset_2,
        R.string.smsloc_sos_preset_3,
        R.string.smsloc_sos_preset_4,
        R.string.smsloc_sos_preset_5,
        R.string.smsloc_sos_preset_6
    )

    fun presetText(context: Context, preset: Int): String? =
        PRESET_RES.getOrNull(preset)?.takeIf { it != 0 }?.let { context.getString(it) }

    /** Vorlage und Zusatztext in einer Zeile. */
    fun message(context: Context, preset: Int, text: String): String =
        listOfNotNull(presetText(context, preset), text.trim().ifEmpty { null }).joinToString(" ")

    private fun clock(seconds: Long): String =
        DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(seconds * 1000))

    private fun osmLink(lat: Double, lon: Double): String {
        val la = String.format(Locale.US, "%.6f", lat)
        val lo = String.format(Locale.US, "%.6f", lon)
        return "https://www.openstreetmap.org/?mlat=$la&mlon=$lo#map=17/$la/$lo"
    }

    /**
     * Lesbare Fassung für Empfänger, bei denen die verschlüsselte SMS nicht verarbeitet wird
     * (App nicht eingerichtet oder Berechtigung entzogen). Bewusst ohne Emojis, damit die SMS im
     * GSM-Zeichensatz bleibt und weniger Teile benötigt.
     */
    fun plainSms(
        context: Context,
        alert: SosAlert,
        status: SmsLocationProtocol.Status,
        position: SmsLocationProtocol.Position?,
        batteryPercent: Int?
    ): String {
        val lines = mutableListOf(
            context.getString(R.string.smsloc_sos_plain_head, alert.senderName, message(context, alert.preset, alert.text))
        )
        if (position != null) {
            val coords = String.format(Locale.US, "%.6f,%.6f", position.lat, position.lon)
            val res = if (status == SmsLocationProtocol.Status.FRESH) R.string.smsloc_sos_plain_pos_fresh
            else R.string.smsloc_sos_plain_pos_old
            lines.add(context.getString(res, clock(position.fixTimeSeconds), coords))
            lines.add(osmLink(position.lat, position.lon))
        } else {
            lines.add(
                context.getString(
                    if (status == SmsLocationProtocol.Status.LAST_KNOWN_MORE) R.string.smsloc_sos_plain_pos_wait
                    else R.string.smsloc_sos_plain_pos_none
                )
            )
        }
        batteryPercent?.let { lines.add(context.getString(R.string.smsloc_sos_plain_battery, it)) }
        return lines.joinToString("\n")
    }

    /** Anzeige einer empfangenen SOS-Meldung (Benachrichtigung und Kopplungskarte). */
    fun receivedSummary(context: Context, alert: ReceivedAlert, position: ReceivedPosition?): String {
        val lines = mutableListOf<String>()
        message(context, alert.preset, alert.text).takeIf { it.isNotEmpty() }?.let { lines.add(it) }
        if (position != null) {
            lines.add(SmsLocationTexts.positionDetails(context, position))
        } else {
            lines.add(
                context.getString(
                    if (alert.status == SmsLocationProtocol.Status.LAST_KNOWN_MORE.name) R.string.smsloc_sos_position_pending
                    else R.string.smsloc_sos_no_position
                )
            )
        }
        return lines.joinToString("\n")
    }
}
