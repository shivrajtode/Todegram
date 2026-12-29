package desu.inugram.ui.settings

import android.content.Context
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import desu.inugram.helpers.DownloadByLinkHelper
import desu.inugram.helpers.InuUtils
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.AndroidUtilities.dp
import org.telegram.messenger.LocaleController
import org.telegram.messenger.R
import org.telegram.ui.ActionBar.Theme
import org.telegram.ui.Components.BulletinFactory
import org.telegram.ui.Components.LayoutHelper
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.io.File

class DownloadByLinkActivity : SettingsPageActivity() {
    override fun getTitle(): CharSequence = LocaleController.getString(R.string.InuDownloadByLink)

    private var header: View? = null
    private var input: EditText? = null
    private var status: TextView? = null
    private var historyEntries: List<DownloadByLinkHelper.HistoryEntry> = emptyList()

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        items.add(UItem.asCustom(getOrCreateHeader()))
        items.add(UItem.asShadow(LocaleController.getString(R.string.InuDownloadByLinkInfo)))
        items.add(UItem.asHeader(LocaleController.getString(R.string.InuDownloadHistory)))
        historyEntries = DownloadByLinkHelper.history()
        if (historyEntries.isEmpty()) {
            items.add(UItem.asShadow(LocaleController.getString(R.string.InuDownloadNoHistory)))
        } else {
            historyEntries.forEachIndexed { index, entry ->
                items.add(
                    UItem.asButton(
                        HISTORY_BASE + index,
                        R.drawable.msg_download,
                        entry.name,
                        entry.status,
                    )
                )
            }
            items.add(UItem.asShadow(null))
        }
    }

    private fun getOrCreateHeader(): View {
        header?.let { return it }
        val ctx: Context = context ?: return View(parentActivity)
        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite))
            setPadding(dp(21f), dp(12f), dp(21f), dp(12f))
        }
        val edit = EditText(ctx).apply {
            setTextColor(Theme.getColor(Theme.key_dialogTextBlack))
            setHintTextColor(Theme.getColor(Theme.key_dialogTextHint))
            hint = LocaleController.getString(R.string.InuDownloadByLinkHint)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            isSingleLine = true
            textSize = 16f
        }
        input = edit
        container.addView(edit, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT))
        val button = Button(ctx).apply {
            text = LocaleController.getString(R.string.InuDownloadStart)
            setOnClickListener { startDownload(edit.text.toString()) }
        }
        container.addView(
            button,
            LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0f, 8f, 0f, 0f),
        )
        val statusView = TextView(ctx).apply {
            setTextColor(Theme.getColor(Theme.key_dialogTextGray2))
            textSize = 14f
            gravity = Gravity.START
            setPadding(0, dp(8f), 0, 0)
        }
        status = statusView
        container.addView(statusView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT))
        header = container
        return container
    }

    private fun startDownload(link: String) {
        DownloadByLinkHelper.download(
            this,
            link,
            onStatus = { text ->
                AndroidUtilities.runOnUIThread { status?.text = text }
            },
            onChanged = {
                AndroidUtilities.runOnUIThread { listView?.adapter?.update(true) }
            },
        )
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        val index = item.id - HISTORY_BASE
        val entry = historyEntries.getOrNull(index) ?: return
        val file = entry.path.takeIf { it.isNotEmpty() }?.let { File(it) }
        if (file != null && file.exists()) {
            val activity = parentActivity ?: return
            if (!AndroidUtilities.openForView(file, entry.name, "application/octet-stream", activity, resourceProvider, false)) {
                BulletinFactory.of(this)
                    .createSimpleBulletin(R.raw.chats_infotip, entry.name)
                    .show()
            }
        } else {
            input?.setText(entry.link)
            startDownload(entry.link)
        }
    }

    companion object {
        private val HISTORY_BASE = InuUtils.generateId()
    }
}
