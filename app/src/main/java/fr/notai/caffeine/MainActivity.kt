package fr.notai.caffeine

import android.app.Activity
import android.app.StatusBarManager
import android.content.ComponentName
import android.graphics.drawable.Icon
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.Toast

/** The app's one screen: add the tile, and choose what a normal tap does. */
class MainActivity : Activity() {

    private lateinit var settings: Settings
    private lateinit var content: ViewGroup
    private lateinit var addTile: Button
    private lateinit var hint: View
    private lateinit var chooser: TimeChooser
    private val noAnswer = Runnable { if (hasWindowFocus() && !settings.tileAdded) showHint() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        settings = Settings(this)
        content = findViewById(R.id.content)
        addTile = findViewById(R.id.add_tile)
        hint = findViewById(R.id.add_tile_hint)
        chooser = findViewById(R.id.chooser)

        addTile.setOnClickListener { requestTile() }

        chooser.select(settings.tapMinutes)
        chooser.onCustomToggled = { content.animateNextLayout() }
        chooser.onChosen = ::saveTapTime
    }

    override fun onResume() {
        super.onResume()
        showTileState()
    }

    override fun onPause() {
        if (chooser.isCustomOpen) saveTapTime(chooser.commitCustom())
        super.onPause()
    }

    private fun saveTapTime(minutes: Int) {
        settings.tapMinutes = minutes
        if (chooser.isCustomOpen) settings.customMinutes = minutes
    }

    private fun showTileState() {
        val added = settings.tileAdded
        addTile.setText(if (added) R.string.tile_added else R.string.add_tile)
        addTile.isSelected = !added
        if (added) hint.visibility = View.GONE
    }

    private fun requestTile() {
        getSystemService(StatusBarManager::class.java).requestAddTileService(
            ComponentName(this, CaffeineTile::class.java),
            getString(R.string.app_name),
            Icon.createWithResource(this, R.drawable.ic_cup),
            mainExecutor,
        ) { result ->
            addTile.removeCallbacks(noAnswer)
            when (result) {
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> settings.tileAdded = true
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> {
                    settings.tileAdded = true
                    Toast.makeText(this, R.string.tile_already_added, Toast.LENGTH_SHORT).show()
                }
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED -> Unit // The user said no.
                else -> showHint()
            }
            showTileState()
        }
        // Some phones ignore the request without an answer. The system's question would have
        // taken the focus by now, so if this screen still has it, explain the manual way.
        addTile.postDelayed(noAnswer, 2000)
    }

    private fun showHint() {
        content.animateNextLayout()
        hint.visibility = View.VISIBLE
    }
}
