package desu.inugram.helpers

import android.content.Context
import android.net.Uri
import desu.inugram.ui.settings.DownloadByLinkActivity
import org.json.JSONArray
import org.json.JSONObject
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.ApplicationLoader
import org.telegram.messenger.FileLoader
import org.telegram.messenger.ImageLocation
import org.telegram.messenger.LocaleController
import org.telegram.messenger.MessageObject
import org.telegram.messenger.MessagesController
import org.telegram.messenger.NotificationCenter
import org.telegram.messenger.R
import org.telegram.tgnet.ConnectionsManager
import org.telegram.tgnet.TLRPC
import org.telegram.ui.ActionBar.BaseFragment
import java.io.File

/**
 * Download by Link: resolves a t.me message link with the logged-in account
 * (public username links and private t.me/c/<id>/<msg> links) and downloads
 * the message file directly through FileLoader at high priority, so the
 * Ultra Fast Download chunk machinery applies. The channel is never opened.
 */
object DownloadByLinkHelper {
    data class HistoryEntry(
        val name: String,
        val link: String,
        val status: String,
        val timeMs: Long,
        val path: String,
        val source: String = "",
    )

    class ActiveDownload(
        val fileName: String,
        val displayName: String,
        val link: String,
        val source: String,
        val account: Int,
        val document: TLRPC.Document?,
        val location: ImageLocation?,
        val parent: MessageObject,
        val photoSize: TLRPC.PhotoSize? = null,
    ) {
        @Volatile var loaded: Long = 0
        @Volatile var total: Long = 0
        @Volatile var paused: Boolean = false
        @Volatile var deleted: Boolean = false
        @Volatile var lastNotifiedPercent: Int = -1
        val percent: Int get() = if (total > 0) (loaded * 100 / total).toInt().coerceIn(0, 100) else 0
    }

    private val active = LinkedHashMap<String, ActiveDownload>()
    private val listeners = mutableSetOf<() -> Unit>()

    fun activeDownloads(): List<ActiveDownload> = synchronized(active) { active.values.toList() }

    fun addListener(listener: () -> Unit) { synchronized(listeners) { listeners.add(listener) } }
    fun removeListener(listener: () -> Unit) { synchronized(listeners) { listeners.remove(listener) } }
    private fun notifyListeners() {
        val copy = synchronized(listeners) { listeners.toList() }
        AndroidUtilities.runOnUIThread { copy.forEach { runCatching { it() } } }
    }

    fun pause(download: ActiveDownload) {
        if (download.paused) return
        download.paused = true
        val loader = FileLoader.getInstance(download.account)
        // cancelLoadFile stops transfer; partial file stays, resume continues it
        download.document?.let { loader.cancelLoadFile(it, false) }
        download.photoSize?.let { loader.cancelLoadFile(it, false) }
        upsertHistory(HistoryEntry(download.displayName, download.link, "Paused", System.currentTimeMillis(), "", download.source))
        notifyListeners()
    }

    fun resume(download: ActiveDownload) {
        if (!download.paused) return
        download.paused = false
        val loader = FileLoader.getInstance(download.account)
        upsertHistory(HistoryEntry(download.displayName, download.link, "Downloading", System.currentTimeMillis(), "", download.source))
        if (download.document != null) {
            loader.loadFile(download.document, download.parent, FileLoader.PRIORITY_HIGH, 1)
        } else if (download.location != null) {
            loader.loadFile(download.location, download.parent, "jpg", FileLoader.PRIORITY_HIGH, 1)
        }
        notifyListeners()
    }

    private fun sourceName(account: Int, message: TLRPC.Message): String {
        val controller = MessagesController.getInstance(account)
        val peer = message.peer_id ?: return ""
        return when {
            peer.channel_id != 0L -> controller.getChat(peer.channel_id)?.title.orEmpty()
            peer.chat_id != 0L -> controller.getChat(peer.chat_id)?.title.orEmpty()
            peer.user_id != 0L -> controller.getUser(peer.user_id)?.let {
                listOfNotNull(it.first_name, it.last_name).joinToString(" ").trim()
                    .ifEmpty { it.username.orEmpty() }
            }.orEmpty()
            else -> ""
        }
    }

    private const val PREFS = "todegram_download_by_link"
    private const val KEY_HISTORY = "history"
    private const val MAX_HISTORY = 50

    @JvmStatic
    fun show(fragment: BaseFragment) {
        fragment.presentFragment(DownloadByLinkActivity())
    }

    fun history(): List<HistoryEntry> {
        val raw = prefs().getString(KEY_HISTORY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                HistoryEntry(
                    o.optString("name"), o.optString("link"), o.optString("status"),
                    o.optLong("time"), o.optString("path"), o.optString("source"),
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun prefs() =
        ApplicationLoader.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun saveHistory(entries: List<HistoryEntry>) {
        val arr = JSONArray()
        entries.take(MAX_HISTORY).forEach { e ->
            arr.put(JSONObject().apply {
                put("name", e.name); put("link", e.link); put("status", e.status)
                put("time", e.timeMs); put("path", e.path); put("source", e.source)
            })
        }
        prefs().edit().putString(KEY_HISTORY, arr.toString()).apply()
    }

    fun deleteHistory(entry: HistoryEntry) {
        // Fully delete: every history record for this file AND the file itself,
        // so it cannot reappear as already-downloaded on the next download.
        history().filter { it.link == entry.link && it.name == entry.name }
            .forEach { e -> e.path.takeIf { it.isNotEmpty() }?.let { runCatching { File(it).delete() } } }
        entry.path.takeIf { it.isNotEmpty() }?.let { runCatching { File(it).delete() } }
        saveHistory(history().filterNot { it.link == entry.link && it.name == entry.name })
        notifyListeners()
    }

    /** Delete an active or paused download: cancel transfer, drop partial file and history. */
    fun deleteActive(download: ActiveDownload) {
        download.deleted = true
        val loader = FileLoader.getInstance(download.account)
        download.document?.let { runCatching { loader.cancelLoadFile(it, true) } }
        download.photoSize?.let { runCatching { loader.cancelLoadFile(it, true) } }
        synchronized(active) { active.remove(download.fileName) }
        runCatching { loader.getPathToMessage(download.parent.messageOwner)?.delete() }
        download.document?.let { doc ->
            runCatching { loader.getPathToAttach(doc, true)?.delete() }
            runCatching { loader.getPathToAttach(doc, false)?.delete() }
        }
        saveHistory(history().filterNot { it.link == download.link && it.name == download.displayName })
        notifyListeners()
    }

    private fun upsertHistory(entry: HistoryEntry) {
        val list = history().toMutableList()
        val idx = list.indexOfFirst { it.link == entry.link && it.name == entry.name }
        if (idx >= 0) list[idx] = entry else list.add(0, entry)
        saveHistory(list)
    }

    private class Target(val username: String?, val channelId: Long, val messageId: Int)

    private fun parseLink(raw: String): Target? {
        var link = raw.trim()
        if (link.isEmpty()) return null
        if (!link.contains("://")) link = "https://$link"
        val uri = runCatching { Uri.parse(link) }.getOrNull() ?: return null
        if (uri.scheme == "tg") {
            val messageId = uri.getQueryParameter("post")?.toIntOrNull() ?: return null
            if (messageId <= 0) return null
            return when (uri.host?.lowercase()) {
                "resolve" -> Target(uri.getQueryParameter("domain") ?: return null, 0, messageId)
                "privatepost" -> {
                    val channelId = uri.getQueryParameter("channel")?.toLongOrNull() ?: return null
                    if (channelId <= 0) null else Target(null, channelId, messageId)
                }
                else -> null
            }
        }
        val host = uri.host?.lowercase() ?: return null
        if (host != "t.me" && host != "telegram.me" && host != "telegram.dog") return null
        val segments = ArrayList(uri.pathSegments)
        if (segments.firstOrNull() == "s") segments.removeAt(0)
        if (segments.firstOrNull() == "c") {
            if (segments.size < 3) return null
            // t.me/c/<channel>/<msg> and forum form t.me/c/<channel>/<topic>/<msg>
            val channelId = segments[1].toLongOrNull() ?: return null
            val messageId = segments.last().toIntOrNull() ?: return null
            if (channelId <= 0 || messageId <= 0) return null
            return Target(null, channelId, messageId)
        }
        if (segments.size < 2) return null
        val messageId = segments.last().toIntOrNull() ?: return null
        if (messageId <= 0) return null
        return Target(segments[0], 0, messageId)
    }

    /**
     * [onStatus] receives human-readable progress on the UI thread.
     * [onChanged] fires when download history changed, so the screen can refresh.
     */
    fun download(
        fragment: BaseFragment,
        rawLink: String,
        onStatus: (String) -> Unit,
        onChanged: () -> Unit,
    ) {
        val target = parseLink(rawLink)
        if (target == null) {
            onStatus(LocaleController.getString(R.string.InuDownloadInvalidLink))
            return
        }
        val account = fragment.currentAccount
        val controller = MessagesController.getInstance(account)
        onStatus(LocaleController.getString(R.string.InuDownloadResolving))

        fun fetch(dialogId: Long) {
            InuUtils.fetchMessage(account, dialogId, target.messageId) { message ->
                if (message == null || message is TLRPC.TL_messageEmpty) {
                    onStatus(LocaleController.getString(R.string.InuDownloadNotFound))
                    return@fetchMessage
                }
                startFileDownload(fragment, rawLink.trim(), message, onStatus, onChanged)
            }
        }

        if (target.username != null) {
            val peer = controller.getUserOrChat(target.username)
            val dialogId = when (peer) {
                is TLRPC.User -> peer.id
                is TLRPC.Chat -> -peer.id
                else -> 0L
            }
            if (dialogId != 0L) {
                fetch(dialogId)
                return
            }
            controller.userNameResolver.resolve(target.username) { resolved ->
                AndroidUtilities.runOnUIThread {
                    if (resolved == null || resolved == 0L || resolved == Long.MAX_VALUE) {
                        onStatus(LocaleController.getString(R.string.InuDownloadNotFound))
                    } else {
                        fetch(resolved)
                    }
                }
            }
            return
        }

        // Private channel/group: resolve with the logged-in account. If the chat
        // is not cached yet, ask the server for it by id (works for joined chats).
        if (controller.getChat(target.channelId) != null) {
            fetch(-target.channelId)
            return
        }
        val req = TLRPC.TL_channels_getChannels()
        req.id.add(TLRPC.TL_inputChannel().apply { channel_id = target.channelId })
        ConnectionsManager.getInstance(account).sendRequest(req) { response, _ ->
            AndroidUtilities.runOnUIThread {
                val chats = (response as? TLRPC.TL_messages_chats)?.chats
                if (chats.isNullOrEmpty()) {
                    onStatus(LocaleController.getString(R.string.InuDownloadNotFound))
                    return@runOnUIThread
                }
                controller.putChats(chats, false)
                fetch(-target.channelId)
            }
        }
    }

    /** Long-press menu entry: same fast download for any file/document message. */
    fun downloadMessage(fragment: BaseFragment, message: TLRPC.Message) {
        val link = "message:" + (message.peer_id?.channel_id ?: message.peer_id?.chat_id ?: message.peer_id?.user_id ?: 0) + "/" + message.id
        startFileDownload(fragment, link, message, onStatus = {}, onChanged = {})
        fragment.presentFragment(DownloadByLinkActivity())
    }

    private fun startFileDownload(
        fragment: BaseFragment,
        link: String,
        message: TLRPC.Message,
        onStatus: (String) -> Unit,
        onChanged: () -> Unit,
    ) {
        val account = fragment.currentAccount
        val loader = FileLoader.getInstance(account)
        val document: TLRPC.Document?
        val location: ImageLocation?
        var photoSizeForCancel: TLRPC.PhotoSize? = null
        val fileName: String
        val displayName: String
        when (val media = message.media) {
            is TLRPC.TL_messageMediaDocument -> {
                val doc = media.document
                if (doc == null || doc is TLRPC.TL_documentEmpty) {
                    onStatus(LocaleController.getString(R.string.InuDownloadNoFile))
                    return
                }
                document = doc
                location = null
                fileName = FileLoader.getAttachFileName(doc)
                displayName = FileLoader.getDocumentFileName(doc)?.takeIf { it.isNotEmpty() } ?: fileName
            }
            is TLRPC.TL_messageMediaPhoto -> {
                val photo = media.photo
                val size = photo?.let { FileLoader.getClosestPhotoSizeWithSize(it.sizes, Int.MAX_VALUE) }
                val loc = if (photo != null && size != null) ImageLocation.getForObject(size, photo) else null
                if (size == null || loc == null) {
                    onStatus(LocaleController.getString(R.string.InuDownloadNoFile))
                    return
                }
                document = null
                location = loc
                photoSizeForCancel = size
                fileName = FileLoader.getAttachFileName(size, "jpg")
                displayName = fileName
            }
            else -> {
                onStatus(LocaleController.getString(R.string.InuDownloadNoFile))
                return
            }
        }

        val source = sourceName(account, message)
        val existing = loader.getPathToMessage(message)?.takeIf { it.exists() && it.length() > 0 }
        if (existing != null) {
            upsertHistory(HistoryEntry(displayName, link, "Downloaded", System.currentTimeMillis(), existing.absolutePath, source))
            onStatus(LocaleController.formatString(R.string.InuDownloadDone, displayName))
            onChanged()
            return
        }

        upsertHistory(HistoryEntry(displayName, link, "Downloading", System.currentTimeMillis(), "", source))
        onChanged()
        onStatus(LocaleController.formatString(R.string.InuDownloadStarted, displayName))

        val parentObj = MessageObject(account, message, false, false)
        val activeDownload = ActiveDownload(fileName, displayName, link, source, account, document, location, parentObj, photoSizeForCancel)
        document?.size?.let { if (it > 0) activeDownload.total = it }
        synchronized(active) { active[fileName] = activeDownload }
        notifyListeners()
        val center = NotificationCenter.getInstance(account)
        val observer = object : NotificationCenter.NotificationCenterDelegate {
            override fun didReceivedNotification(id: Int, acc: Int, vararg args: Any?) {
                if (args.getOrNull(0) as? String != fileName) return
                if (activeDownload.deleted) return
                when (id) {
                    NotificationCenter.fileLoadProgressChanged -> {
                        val loaded = args.getOrNull(1) as? Long ?: return
                        val total = args.getOrNull(2) as? Long ?: return
                        activeDownload.loaded = loaded
                        if (total > 0) activeDownload.total = total
                        if (!activeDownload.paused) {
                            onStatus("$displayName — ${activeDownload.percent}%")
                        }
                        // Throttle UI updates to whole-percent changes; notifying on
                        // every chunk made the Pause/Resume button text flicker/overlap.
                        if (activeDownload.percent != activeDownload.lastNotifiedPercent) {
                            activeDownload.lastNotifiedPercent = activeDownload.percent
                            notifyListeners()
                        }
                    }
                    NotificationCenter.fileLoaded -> {
                        if (activeDownload.paused) return
                        synchronized(active) { active.remove(fileName) }
                        center.removeObserver(this, NotificationCenter.fileLoadProgressChanged)
                        center.removeObserver(this, NotificationCenter.fileLoaded)
                        center.removeObserver(this, NotificationCenter.fileLoadFailed)
                        val file = (args.getOrNull(1) as? File)
                            ?: loader.getPathToMessage(message)
                        upsertHistory(
                            HistoryEntry(
                                displayName, link, "Downloaded",
                                System.currentTimeMillis(), file?.absolutePath.orEmpty(), source,
                            )
                        )
                        onStatus(LocaleController.formatString(R.string.InuDownloadDone, displayName))
                        notifyListeners()
                        onChanged()
                    }
                    NotificationCenter.fileLoadFailed -> {
                        if (activeDownload.paused) return
                        synchronized(active) { active.remove(fileName) }
                        center.removeObserver(this, NotificationCenter.fileLoadProgressChanged)
                        center.removeObserver(this, NotificationCenter.fileLoaded)
                        center.removeObserver(this, NotificationCenter.fileLoadFailed)
                        upsertHistory(
                            HistoryEntry(displayName, link, "Failed", System.currentTimeMillis(), "", source)
                        )
                        onStatus(LocaleController.formatString(R.string.InuDownloadFailed, displayName))
                        notifyListeners()
                        onChanged()
                    }
                }
            }
        }
        center.addObserver(observer, NotificationCenter.fileLoadProgressChanged)
        center.addObserver(observer, NotificationCenter.fileLoaded)
        center.addObserver(observer, NotificationCenter.fileLoadFailed)

        if (document != null) {
            loader.loadFile(document, parentObj, FileLoader.PRIORITY_HIGH, 1)
        } else if (location != null) {
            loader.loadFile(location, parentObj, "jpg", FileLoader.PRIORITY_HIGH, 1)
        }
    }
}
