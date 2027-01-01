package desu.inugram.ui.settings

import android.app.Dialog
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import desu.inugram.helpers.DownloadByLinkHelper
import desu.inugram.helpers.InuUtils
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.AndroidUtilities.dp
import org.telegram.messenger.LocaleController
import org.telegram.messenger.R
import org.telegram.ui.ActionBar.AlertDialog
import org.telegram.ui.ActionBar.Theme
import org.telegram.ui.Components.BulletinFactory
import org.telegram.ui.Components.LayoutHelper
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import java.io.File
import java.util.Locale

class DownloadByLinkActivity : SettingsPageActivity() {
    override fun getTitle(): CharSequence = LocaleController.getString(R.string.InuDownloadByLink)

    private var header: View? = null
    private var input: EditText? = null
    private var status: TextView? = null
    private var historyEntries: List<DownloadByLinkHelper.HistoryEntry> = emptyList()
    private var activeCount = -1

    private class ActiveRow(val bar: ProgressBar, val info: TextView, val button: Button)
    private val activeRows = HashMap<String, ActiveRow>()

    private val listener: () -> Unit = {
        val actives = DownloadByLinkHelper.activeDownloads()
        if (actives.size != activeCount) {
            safeUpdate()
        } else {
            actives.forEach { updateActiveRow(it) }
        }
    }

    private fun safeUpdate() {
        // Never let a list refresh (or a plugin hook inside it) crash the screen.
        runCatching { listView?.adapter?.update(true) }
    }

    private fun confirmDelete(name: String, onDelete: () -> Unit) {
        val ctx = parentActivity ?: return
        val dialog = AlertDialog.Builder(ctx, resourceProvider)
            .setTitle(LocaleController.getString(R.string.InuDownloadDelete))
            .setMessage(LocaleController.formatString(R.string.InuDownloadDeleteConfirm, name))
            .setNegativeButton(LocaleController.getString(R.string.Cancel), null)
            .setPositiveButton(LocaleController.getString(R.string.InuDownloadDelete)) { _, _ -> onDelete() }
            .create()
        showDialog(dialog)
        (dialog.getButton(Dialog.BUTTON_POSITIVE) as? TextView)
            ?.setTextColor(getThemedColor(Theme.key_text_RedBold))
    }

    override fun onResume() {
        super.onResume()
        DownloadByLinkHelper.addListener(listener)
        safeUpdate()
    }

    override fun onPause() {
        DownloadByLinkHelper.removeListener(listener)
        super.onPause()
    }

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        items.add(UItem.asCustom(getOrCreateHeader()))
        items.add(UItem.asShadow(LocaleController.getString(R.string.InuDownloadByLinkInfo)))

        // Section 1: Downloading (active + paused), progress next to each file
        val actives = DownloadByLinkHelper.activeDownloads()
        activeCount = actives.size
        activeRows.clear()
        items.add(UItem.asHeader(LocaleController.getString(R.string.InuDownloading)))
        if (actives.isEmpty()) {
            items.add(UItem.asShadow(LocaleController.getString(R.string.InuDownloadNoHistory)))
        } else {
            actives.forEach { items.add(UItem.asCustom(activeRowView(it))) }
            items.add(UItem.asShadow(null))
        }

        // Section 2: Downloaded history
        items.add(UItem.asHeader(LocaleController.getString(R.string.InuDownloadHistory)))
        val activeLinks = actives.map { it.link }.toSet()
        historyEntries = DownloadByLinkHelper.history()
            .filter { it.link !in activeLinks || it.status == "Downloaded" }
        if (historyEntries.isEmpty()) {
            items.add(UItem.asShadow(LocaleController.getString(R.string.InuDownloadNoHistory)))
        } else {
            historyEntries.forEach { entry -> items.add(UItem.asCustom(historyRowView(entry))) }
            items.add(UItem.asShadow(null))
        }
    }

    private fun fmtMb(bytes: Long): String =
        String.format(Locale.US, "%.1f MB", bytes / 1048576.0)

    private fun updateActiveRow(d: DownloadByLinkHelper.ActiveDownload) {
        val row = activeRows[d.fileName] ?: return
        row.bar.progress = d.percent
        val state = if (d.paused) LocaleController.getString(R.string.InuDownloadPaused)
            else LocaleController.getString(R.string.InuDownloading)
        val size = if (d.total > 0) "${fmtMb(d.loaded)} / ${fmtMb(d.total)}" else fmtMb(d.loaded)
        val from = d.source.takeIf { it.isNotEmpty() }
            ?.let { LocaleController.formatString(R.string.InuDownloadFrom, it) + " • " } ?: ""
        row.info.text = "$from$state • ${d.percent}% • $size"
        val label = LocaleController.getString(
            if (d.paused) R.string.InuDownloadResume else R.string.InuDownloadPause)
        if (row.button.text != label) row.button.text = label
    }


    private fun fileBadge(ctx: Context, name: String): TextView {
        val ext = name.substringAfterLast('.', "").uppercase(Locale.US).take(4).ifEmpty { "FILE" }
        return TextView(ctx).apply {
            text = ext
            textSize = 11f
            gravity = Gravity.CENTER
            setTextColor(Theme.getColor(Theme.key_windowBackgroundWhite))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Theme.getColor(Theme.key_featuredStickers_addButton))
            }
        }
    }

    private fun actionButton(ctx: Context, label: String, onClick: () -> Unit): Button =
        Button(ctx).apply {
            text = label
            textSize = 13f
            isAllCaps = false
            isSingleLine = true
            stateListAnimator = null
            minWidth = dp(84f)
            setOnClickListener { onClick() }
        }

    private fun activeRowView(d: DownloadByLinkHelper.ActiveDownload): View {
        val ctx: Context = context ?: return View(parentActivity)
        // Telegram downloads style: file badge, name, status line, thin progress.
        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite))
            setPadding(dp(16f), dp(10f), dp(12f), dp(10f))
        }
        container.addView(fileBadge(ctx, d.displayName),
            LayoutHelper.createLinear(48, 48, 0f, 0f, 12f, 0f))
        val texts = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(TextView(ctx).apply {
            text = d.displayName
            setTextColor(Theme.getColor(Theme.key_dialogTextBlack))
            textSize = 15f
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.MIDDLE
        }, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT))
        val info = TextView(ctx).apply {
            setTextColor(Theme.getColor(Theme.key_dialogTextGray2))
            textSize = 13f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(0, dp(2f), 0, 0)
        }
        texts.addView(info, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT))
        val bar = ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = d.percent
        }
        texts.addView(bar, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0f, 6f, 0f, 0f))
        val actions = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        val button = actionButton(ctx, LocaleController.getString(
            if (d.paused) R.string.InuDownloadResume else R.string.InuDownloadPause)) {
            if (d.paused) DownloadByLinkHelper.resume(d) else DownloadByLinkHelper.pause(d)
            updateActiveRow(d)
        }
        actions.addView(button, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT))
        // Paused (and active) downloads can be deleted, with confirmation.
        actions.addView(actionButton(ctx, LocaleController.getString(R.string.InuDownloadDelete)) {
            confirmDelete(d.displayName) {
                DownloadByLinkHelper.deleteActive(d)
                safeUpdate()
            }
        }, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, 8f, 0f, 0f, 0f))
        texts.addView(actions, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, 0f, 6f, 0f, 0f))
        container.addView(texts, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f))
        activeRows[d.fileName] = ActiveRow(bar, info, button)
        updateActiveRow(d)
        return container
    }

    private fun historyRowView(entry: DownloadByLinkHelper.HistoryEntry): View {
        val ctx: Context = context ?: return View(parentActivity)
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite))
            setPadding(dp(16f), dp(10f), dp(12f), dp(10f))
        }
        val texts = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(TextView(ctx).apply {
            text = entry.name
            setTextColor(Theme.getColor(Theme.key_dialogTextBlack))
            textSize = 16f; maxLines = 2; ellipsize = TextUtils.TruncateAt.MIDDLE
        }, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT))
        val sub = listOf(entry.source.takeIf { it.isNotEmpty() }
            ?.let { LocaleController.formatString(R.string.InuDownloadFrom, it) },
            entry.status).filterNotNull().joinToString(" • ")
        texts.addView(TextView(ctx).apply {
            text = sub
            setTextColor(Theme.getColor(Theme.key_dialogTextGray2))
            textSize = 13f
        }, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT))
        texts.setOnClickListener { openHistory(entry) }
        row.addView(fileBadge(ctx, entry.name),
            LayoutHelper.createLinear(48, 48, 0f, 0f, 12f, 0f))
        row.addView(texts, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f))
        row.addView(actionButton(ctx, LocaleController.getString(R.string.InuDownloadDelete)) {
            confirmDelete(entry.name) {
                DownloadByLinkHelper.deleteHistory(entry)
                safeUpdate()
            }
        }, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT))
        return row
    }

    private fun openHistory(entry: DownloadByLinkHelper.HistoryEntry) {
        val file = entry.path.takeIf { it.isNotEmpty() }?.let { File(it) }
        if (file != null && file.exists()) {
            val activity = parentActivity ?: return
            if (!AndroidUtilities.openForView(file, entry.name, "application/octet-stream", activity, resourceProvider, false)) {
                BulletinFactory.of(this).createSimpleBulletin(R.raw.chats_infotip, entry.name).show()
            }
        } else if (!entry.link.startsWith("message:")) {
            input?.setText(entry.link)
            startDownload(entry.link)
        }
    }

    private fun getOrCreateHeader(): View {
        header?.let { return it }
        val ctx: Context = context ?: return View(parentActivity)
        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite))
            setPadding(dp(21f), dp(14f), dp(21f), dp(14f))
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
        container.addView(button, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0f, 8f, 0f, 0f))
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
            this, link,
            onStatus = { text -> AndroidUtilities.runOnUIThread { status?.text = text } },
            onChanged = { AndroidUtilities.runOnUIThread { safeUpdate() } },
        )
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        val index = item.id - HISTORY_BASE
        val entry = historyEntries.getOrNull(index) ?: return
        val file = entry.path.takeIf { it.isNotEmpty() }?.let { File(it) }
        if (file != null && file.exists()) {
            val activity = parentActivity ?: return
            if (!AndroidUtilities.openForView(file, entry.name, "application/octet-stream", activity, resourceProvider, false)) {
                BulletinFactory.of(this).createSimpleBulletin(R.raw.chats_infotip, entry.name).show()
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
