package io.github.tux4us.miriquidihub.sms

import android.app.Activity
import android.content.Intent
import android.os.CountDownTimer
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.Spanned
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import io.github.tux4us.miriquidihub.R

/**
 * SOS-Dialog der Startseite: Vorlage oder Freitext wählen, dann nach einem Countdown von
 * [COUNTDOWN_SECONDS] Sekunden an alle SOS-Kontakte senden. Der Countdown schützt vor versehentlichem Auslösen.
 */
object SosDialog {

    private const val COUNTDOWN_SECONDS = 5

    fun show(activity: Activity) {
        val store = SmsLocationStore(activity)
        val contacts = store.sosContacts()
        if (contacts.isEmpty()) {
            showSetupHint(activity, R.string.smsloc_sos_no_contact)
            return
        }
        if (!io.github.tux4us.miriquidihub.sms.DeviceState.hasSmsPermissions(activity)) {
            showSetupHint(activity, R.string.smsloc_sos_no_permission)
            return
        }
        showForm(activity, store, contacts)
    }

    private fun showSetupHint(activity: Activity, message: Int) {
        MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.smsloc_sos_title)
            .setMessage(message)
            .setPositiveButton(R.string.smsloc_sos_open_settings) { _, _ ->
                activity.startActivity(Intent(activity, SmsLocationActivity::class.java))
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showForm(activity: Activity, store: SmsLocationStore, contacts: List<SmsContact>) {
        val density = activity.resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()

        val column = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(8), dp(24), dp(8))
        }
        column.addView(TextView(activity).apply {
            text = activity.getString(R.string.smsloc_sos_recipients, contacts.joinToString(", ") { it.name })
        })

        val group = RadioGroup(activity).apply {
            orientation = RadioGroup.VERTICAL
            setPadding(0, dp(8), 0, 0)
        }
        val ids = IntArray(SosTexts.PRESET_RES.size)
        for (preset in SosTexts.PRESET_RES.indices) {
            val button = RadioButton(activity).apply {
                id = View.generateViewId()
                text = if (preset == 0) activity.getString(R.string.smsloc_sos_no_template)
                else activity.getString(SosTexts.PRESET_RES[preset])
            }
            ids[preset] = button.id
            group.addView(button, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        group.check(ids[store.sosPreset.coerceIn(0, ids.size - 1)])
        column.addView(group)

        val input = EditText(activity).apply {
            hint = activity.getString(R.string.smsloc_sos_free_text)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            maxLines = 3
            filters = arrayOf(Utf8Limit(SmsLocationProtocol.MAX_ALERT_TEXT_BYTES))
        }
        val counter = TextView(activity).apply { gravity = android.view.Gravity.END }
        fun updateCounter() {
            counter.text = activity.getString(
                R.string.smsloc_sos_counter,
                input.text.toString().toByteArray(Charsets.UTF_8).size,
                SmsLocationProtocol.MAX_ALERT_TEXT_BYTES
            )
        }
        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) = updateCounter()
        })
        updateCounter()
        column.addView(input)
        column.addView(counter)

        val plain = CheckBox(activity).apply {
            text = activity.getString(R.string.smsloc_sos_plain_checkbox)
            isChecked = store.sosPlainSms
        }
        column.addView(plain)
        column.addView(TextView(activity).apply {
            text = activity.getString(R.string.smsloc_sos_cost_hint)
            textSize = 12f
            alpha = 0.8f
        })

        val dialog = MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.smsloc_sos_title)
            .setView(ScrollView(activity).apply { addView(column) })
            .setPositiveButton(R.string.smsloc_sos_send, null)
            .setNegativeButton(R.string.cancel, null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val preset = ids.indexOf(group.checkedRadioButtonId).coerceAtLeast(0)
                val text = input.text.toString()
                val plainSms = plain.isChecked
                dialog.dismiss()
                countdown(activity, preset, text, plainSms)
            }
        }
        dialog.show()
    }

    private fun countdown(activity: Activity, preset: Int, text: String, plain: Boolean) {
        var timer: CountDownTimer? = null
        val dialog = MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.smsloc_sos_title)
            .setMessage(activity.getString(R.string.smsloc_sos_countdown, COUNTDOWN_SECONDS))
            .setCancelable(false)
            .setNegativeButton(R.string.smsloc_sos_abort) { _, _ ->
                timer?.cancel()
                Toast.makeText(activity, R.string.smsloc_sos_aborted, Toast.LENGTH_SHORT).show()
            }
            .create()
        timer = object : CountDownTimer(COUNTDOWN_SECONDS * 1000L, 250L) {
            override fun onTick(millisUntilFinished: Long) {
                val seconds = ((millisUntilFinished + 999) / 1000).toInt()
                dialog.setMessage(activity.getString(R.string.smsloc_sos_countdown, seconds))
            }

            override fun onFinish() {
                if (dialog.isShowing) dialog.dismiss()
                val count = SosLauncher.send(activity, preset, text, plain)
                Toast.makeText(activity, activity.getString(R.string.smsloc_sos_started, count), Toast.LENGTH_LONG).show()
            }
        }
        // Wird die Activity beendet, bevor der Countdown abläuft, wird nichts gesendet.
        dialog.setOnDismissListener { if (activity.isFinishing || activity.isDestroyed) timer.cancel() }
        dialog.show()
        timer.start()
    }

    /** Begrenzt die Eingabe auf [max] Bytes in UTF-8 (Umlaute und Sonderzeichen zählen mehrfach). */
    private class Utf8Limit(private val max: Int) : InputFilter {
        private fun size(text: CharSequence) = text.toString().toByteArray(Charsets.UTF_8).size

        override fun filter(source: CharSequence, start: Int, end: Int, dest: Spanned, dstart: Int, dend: Int): CharSequence? {
            var room = max - (size(dest) - size(dest.subSequence(dstart, dend)))
            if (room <= 0) return ""
            val out = StringBuilder()
            var i = start
            while (i < end) {
                val codePoint = Character.codePointAt(source, i)
                val bytes = size(String(Character.toChars(codePoint)))
                if (bytes > room) break
                room -= bytes
                out.appendCodePoint(codePoint)
                i += Character.charCount(codePoint)
            }
            return if (i >= end) null else out.toString()
        }
    }
}
