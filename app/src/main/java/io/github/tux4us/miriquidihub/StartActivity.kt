package io.github.tux4us.miriquidihub

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.graphics.Typeface
import android.view.View
import android.view.ViewGroup
import android.widget.GridLayout
import android.widget.LinearLayout
import androidx.core.content.ContextCompat
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import io.github.tux4us.miriquidihub.databinding.ActivityStartBinding
import io.github.tux4us.miriquidihub.databinding.ItemStartTileBinding
import io.github.tux4us.miriquidihub.sms.SosDialog

class StartActivity : AppCompatActivity() {
    private lateinit var binding: ActivityStartBinding

    /** Eintrag der Startseite: Icon, Titel und Ziel-Activity. Reihenfolge = Reihenfolge im Grid. */
    private data class Tile(
        @DrawableRes val icon: Int,
        @StringRes val title: Int,
        val target: Class<out Activity>
    )

    private val tiles = listOf(
        Tile(R.drawable.ic_report, R.string.btn_report_support, DeviceReportActivity::class.java),
        Tile(R.drawable.ic_location, R.string.location_sharing, LocationShareActivity::class.java),
        Tile(R.drawable.ic_simple_screenshot, R.string.btn_simple_screenshot, SimpleScreenshotActivity::class.java),
        Tile(R.drawable.ic_long_screenshot, R.string.btn_screenshot, ScreenshotActivity::class.java),
        Tile(R.drawable.ic_storage, R.string.btn_storage_analysis, StorageAnalysisActivity::class.java),
        Tile(R.drawable.ic_fm_folder, R.string.fm_title, FileManagerActivity::class.java),
        Tile(R.drawable.ic_network, R.string.btn_network_diagnostic, NetworkDiagnosticActivity::class.java),
        Tile(R.drawable.ic_hardware, R.string.btn_hardware_test, HardwareTestActivity::class.java),
        Tile(R.drawable.ic_tools, R.string.tools_title, ToolsActivity::class.java)
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityStartBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.title = "MiriquidiHub"

        setupTiles()
        UpdateNotice.showIfUpgraded(this)
    }

    private fun setupTiles() {
        val grid = binding.startGrid
        grid.columnCount = GridColumns.count(this, MIN_TILE_DP, HORIZONTAL_INSET_DP)
        tiles.forEach { tile ->
            val item = ItemStartTileBinding.inflate(layoutInflater, grid, false)
            item.tileIcon.setImageResource(tile.icon)
            item.tileTitle.setText(tile.title)
            item.root.setOnClickListener { startActivity(Intent(this, tile.target)) }
            val view = if (tile.target == LocationShareActivity::class.java) locationAndSosRow(grid, item) else item.root
            // Spalten teilen sich die Breite gleichmäßig, Kacheln einer Zeile werden auf gleiche Höhe gestreckt
            (view.layoutParams as GridLayout.LayoutParams).apply {
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1, GridLayout.FILL, 1f)
                rowSpec = GridLayout.spec(GridLayout.UNDEFINED, 1, GridLayout.FILL)
            }
            grid.addView(view)
        }

        binding.btnNavDonate.apply {
            tileIcon.setImageResource(R.drawable.ic_donate)
            tileTitle.setText(R.string.donate_card_title)
            root.setOnClickListener { DonationDialog.show(this@StartActivity) }
        }
    }

    /**
     * Ein Rasterfeld mit zwei Kacheln nebeneinander: „Ortung“ (halbe Breite) und die rote SOS-Kachel.
     * Die Kachel „Ortung“ bleibt die bereits aufgebaute [location]; das Feld nimmt den Platz im Raster ein.
     */
    private fun locationAndSosRow(grid: GridLayout, location: ItemStartTileBinding): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = GridLayout.LayoutParams()
            // Beide Kacheln gleich hoch, auch wenn eine Schrift umbricht
            isBaselineAligned = false
        }
        val sos = ItemStartTileBinding.inflate(layoutInflater, row, false)
        sos.tileIcon.setImageResource(R.drawable.ic_sos)
        sos.tileTitle.setText(R.string.sos_tile_title)
        sos.tileTitle.setTypeface(sos.tileTitle.typeface, Typeface.BOLD)
        sos.tileContent.setPadding(dp(12), dp(12), dp(12), dp(12))
        sos.root.setCardBackgroundColor(ContextCompat.getColor(this, R.color.gl_sos_fill))
        sos.root.strokeColor = ContextCompat.getColor(this, R.color.gl_sos_stroke)
        sos.root.contentDescription = getString(R.string.sos_tile_description)
        sos.root.setOnClickListener { SosDialog.show(this) }
        location.tileContent.setPadding(dp(12), dp(12), dp(12), dp(12))
        for (tile in listOf(location, sos)) {
            tile.root.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                setMargins(dp(6), dp(6), dp(6), dp(6))
            }
            row.addView(tile.root)
        }
        return row
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private companion object {
        /** Mindestbreite einer Kachel bei Standardschrift; Richtwerte: Handy hochkant 1, quer 2–3, Tablet 3–4 Spalten. */
        const val MIN_TILE_DP = 260f

        /** Seitenrand 2 × 10 dp (zuzüglich 6 dp Kachelabstand je Seite, im Kachelmaß enthalten). */
        const val HORIZONTAL_INSET_DP = 20
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_main, menu)
        // Auf der Startseite ohne Funktion (kein Suchen/Aktualisieren/Speichern/Home).
        menu.findItem(R.id.action_home)?.isVisible = false
        menu.findItem(R.id.action_save)?.isVisible = false
        menu.findItem(R.id.action_search)?.isVisible = false
        menu.findItem(R.id.action_refresh)?.isVisible = false
        menu.findItem(R.id.action_report)?.isVisible = false
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_developer -> {
                AppInfoDialog.show(this)
                true
            }
            R.id.action_lang_de -> {
                LanguageHelper.setLanguage(this, LanguageHelper.LANG_DE)
                true
            }
            R.id.action_lang_en -> {
                LanguageHelper.setLanguage(this, LanguageHelper.LANG_EN)
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }
}
