package io.github.tux4us.miriquidihub.sms

import android.content.Context
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import io.github.tux4us.miriquidihub.R
import java.security.SecureRandom

/** Startet den Versand einer SOS-Meldung an alle SOS-Kontakte. */
object SosLauncher {

    private const val TAG = "SosLauncher"

    /** Anzahl der Kontakte, an die der Versand gestartet wurde. */
    fun send(context: Context, preset: Int, text: String, plain: Boolean): Int {
        val app = context.applicationContext
        val store = SmsLocationStore(app)
        val alert = SosAlert(
            preset = preset,
            text = SmsLocationProtocol.truncateUtf8(text.trim(), SmsLocationProtocol.MAX_ALERT_TEXT_BYTES),
            plain = plain,
            senderName = store.ownName.ifBlank { Build.MODEL }
        )
        store.sosPreset = preset
        store.sosPlainSms = plain
        val alertId = SecureRandom().nextInt()
        var started = 0
        for (contact in store.sosContacts()) {
            store.log(app.getString(R.string.smsloc_log_sos_started, contact.name))
            try {
                ContextCompat.startForegroundService(app, SmsLocationService.alertIntent(app, contact.pairId, alertId, alert))
                started++
            } catch (e: RuntimeException) {
                // Vordergrund-Start abgelehnt: ohne Standortdienst trotzdem den Text senden.
                Log.e(TAG, "Dienst nicht startbar: ${e.javaClass.simpleName}")
                sendWithoutService(app, store, contact, alertId, alert)
                started++
            }
        }
        return started
    }

    private fun sendWithoutService(app: Context, store: SmsLocationStore, contact: SmsContact, alertId: Int, alert: SosAlert) {
        val last = DeviceState.lastKnownLocation(app)?.let { DeviceState.toPosition(it) }
        val status = if (last != null) SmsLocationProtocol.Status.LAST_KNOWN_FINAL else SmsLocationProtocol.Status.NO_FIX
        val battery = DeviceState.batteryPercent(app)
        contact.secretBytes()?.let { secret ->
            val message = SmsLocationProtocol.Message.Alert(
                alertId, System.currentTimeMillis() / 1000, 0, status, alert.preset, alert.text, last, battery
            )
            SmsSender.sendAndForget(app, contact.number, SmsLocationProtocol.encode(message, secret, contact.ownRole()), SmsSender.NO_SUBSCRIPTION)
        }
        if (alert.plain) {
            SmsSender.sendAndForget(app, contact.number, SosTexts.plainSms(app, alert, status, last, battery), SmsSender.NO_SUBSCRIPTION)
        }
        store.log(app.getString(R.string.smsloc_log_sos_handed, contact.name))
    }
}
