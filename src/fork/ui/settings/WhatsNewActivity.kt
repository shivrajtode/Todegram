package desu.inugram.ui.settings

import android.content.Context
import android.graphics.Typeface
import android.util.TypedValue
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import desu.inugram.InuConfig
import desu.inugram.helpers.InuUtils
import desu.inugram.helpers.update.UpdateHelper
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.LocaleController
import org.telegram.messenger.R
import org.telegram.ui.ActionBar.Theme
import org.telegram.ui.Cells.TextCheckCell
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter

class WhatsNewActivity : SettingsPageActivity() {
    private var releaseViews: List<View>? = null
    private var failed = false

    override fun getTitle(): CharSequence = LocaleController.getString(R.string.InuWhatsNew)

    override fun onFragmentCreate(): Boolean {
        UpdateHelper.markWhatsNewSeen()
        return super.onFragmentCreate()
    }

    override fun createView(context: Context): View {
        releaseViews = null
        failed = false
        // changelogs come from our own GitHub repo releases
        UpdateHelper.loadGitHubReleases { releases ->
            failed = releases == null
            releaseViews = releases?.map { release -> makeReleaseView(context, release) }
            listView?.adapter?.update(true)
        }
        return super.createView(context)
    }

    private fun makeReleaseView(context: Context, release: UpdateHelper.GitHubRelease): View {
        val layout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(
                AndroidUtilities.dp(23f), AndroidUtilities.dp(14f),
                AndroidUtilities.dp(23f), AndroidUtilities.dp(10f),
            )
        }
        val title = TextView(context).apply {
            text = release.name.ifBlank { "Todegram ${release.tag}" }
            setTextSize(TypedValue.COMPLEX_UNIT_DIP, 17f)
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText))
        }
        layout.addView(title)
        val bodyText = release.body.trim()
            .replace(Regex("(?m)^#{1,6}\\s*"), "")
            .replace("**", "")
        if (bodyText.isNotBlank()) {
            val body = TextView(context).apply {
                text = bodyText
                setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15f)
                setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText))
                setPadding(0, AndroidUtilities.dp(6f), 0, 0)
            }
            layout.addView(body)
        }
        return layout
    }

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        items.add(
            UItem.asCheck(
                TOGGLE_SHOW_ON_UPDATE,
                LocaleController.getString(R.string.InuWhatsNewOnUpdate),
            ).setChecked(InuConfig.WHATS_NEW_ON_UPDATE.value)
        )
        items.add(UItem.asShadow(null))

        val views = releaseViews
        if (views == null) {
            items.add(UItem.asShadow(LocaleController.getString(if (failed) R.string.ErrorOccurred else R.string.Loading)))
            return
        }
        for (view in views) {
            items.add(UItem.asCustom(view))
            items.add(UItem.asShadow(null))
        }
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        if (item.id == TOGGLE_SHOW_ON_UPDATE) {
            (view as? TextCheckCell)?.isChecked = InuConfig.WHATS_NEW_ON_UPDATE.toggle()
        }
    }

    companion object {
        private val TOGGLE_SHOW_ON_UPDATE = InuUtils.generateId()
    }
}
