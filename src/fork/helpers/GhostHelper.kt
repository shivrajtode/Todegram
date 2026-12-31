package desu.inugram.helpers

import android.os.Handler
import android.os.Looper
import desu.inugram.InuConfig
import org.telegram.messenger.DialogObject
import org.telegram.tgnet.ConnectionsManager
import org.telegram.tgnet.TLObject
import org.telegram.tgnet.TLRPC
import org.telegram.tgnet.tl.TL_account
import org.telegram.tgnet.tl.TL_stories

/**
 * Ghost Mode: stops the packets that reveal activity from reaching Telegram,
 * the same way other clients do it (read receipts, online status, typing,
 * story views, voice-message listened). Blocked requests get a fake success
 * response locally so the rest of the app keeps working as usual.
 */
object GhostHelper {

    /** Returned for requests that must be dropped without any callback. */
    @JvmField
    val DROP: TLObject = TLRPC.TL_boolTrue()

    @Volatile
    private var bypassUntilMs = 0L

    private fun fully() = InuConfig.GHOST_FULLY.value
    private fun hideRead() = fully() || InuConfig.GHOST_HIDE_READ.value
    private fun markReadAfterSend() = fully() || InuConfig.GHOST_MARK_READ_AFTER_SEND.value
    private fun hideOnline() = fully() || InuConfig.GHOST_HIDE_ONLINE.value
    private fun hideTyping() = fully() || InuConfig.GHOST_HIDE_TYPING.value
    private fun hideStoryViews() = fully() || InuConfig.GHOST_HIDE_STORY_VIEWS.value
    private fun hideVoiceRead() = fully() || InuConfig.GHOST_HIDE_VOICE_READ.value

    fun isActive(): Boolean =
        fully() || InuConfig.GHOST_HIDE_READ.value || InuConfig.GHOST_HIDE_ONLINE.value ||
            InuConfig.GHOST_HIDE_TYPING.value || InuConfig.GHOST_HIDE_STORY_VIEWS.value ||
            InuConfig.GHOST_HIDE_VOICE_READ.value

    // parsed once and cached: this runs on the packet path, so no string
    // splitting per request while Ghost Mode is on
    @Volatile
    private var cachedExceptionsRaw: String? = null

    @Volatile
    private var cachedExceptions: Set<Long> = emptySet()

    /** Dialog ids where Ghost Mode does not apply (normal read/typing/story). */
    fun exceptions(): Set<Long> {
        val raw = InuConfig.GHOST_EXCEPTIONS.value
        if (raw == cachedExceptionsRaw) return cachedExceptions
        val parsed = if (raw.isBlank()) emptySet() else raw.split(',')
            .mapNotNull { it.trim().toLongOrNull() }.toSet()
        cachedExceptionsRaw = raw
        cachedExceptions = parsed
        return parsed
    }

    fun setExceptions(ids: Collection<Long>) {
        InuConfig.GHOST_EXCEPTIONS.value = ids.joinToString(",")
    }

    private fun isException(peer: TLRPC.InputPeer?): Boolean =
        peer != null && DialogObject.getPeerDialogId(peer) in exceptions()

    private fun isExceptionChannel(channel: TLRPC.InputChannel?): Boolean =
        channel != null && (-1000000000000L - channel.channel_id) in exceptions()

    /**
     * Called from ConnectionsManager before a request is sent.
     * Returns null to let the request go, or a fake response to block it.
     */
    @JvmStatic
    fun fakeResponse(account: Int, obj: TLObject?): TLObject? {
        if (obj == null || !isActive()) return null
        if (System.currentTimeMillis() < bypassUntilMs) return null
        return when (obj) {
            // read receipts: private chats, groups, mentions, reactions, polls, discussions, secret chats
            is TLRPC.TL_messages_readHistory ->
                if (hideRead() && !isException(obj.peer)) TLRPC.TL_messages_affectedHistory() else null
            is TLRPC.TL_messages_readMentions ->
                if (hideRead() && !isException(obj.peer)) TLRPC.TL_messages_affectedHistory() else null
            is TLRPC.TL_messages_readReactions ->
                if (hideRead() && !isException(obj.peer)) TLRPC.TL_messages_affectedHistory() else null
            is TLRPC.TL_messages_readPollVotes ->
                if (hideRead() && !isException(obj.peer)) TLRPC.TL_messages_affectedHistory() else null
            is TLRPC.TL_messages_readSavedHistory ->
                if (hideRead()) TLRPC.TL_messages_affectedHistory() else null
            is TLRPC.TL_channels_readHistory ->
                if (hideRead() && !isExceptionChannel(obj.channel)) TLRPC.TL_boolTrue() else null
            is TLRPC.TL_messages_readDiscussion ->
                if (hideRead() && !isException(obj.peer)) TLRPC.TL_boolTrue() else null
            is TLRPC.TL_messages_readEncryptedHistory ->
                if (hideRead()) TLRPC.TL_boolTrue() else null
            // voice / video message listened
            is TLRPC.TL_messages_readMessageContents ->
                if (hideVoiceRead()) TLRPC.TL_messages_affectedMessages() else null
            is TLRPC.TL_channels_readMessageContents ->
                if (hideVoiceRead() && !isExceptionChannel(obj.channel)) TLRPC.TL_boolTrue() else null
            // online status: only block "online", always allow going offline
            is TL_account.updateStatus ->
                if (hideOnline() && !obj.offline) TLRPC.TL_boolTrue() else null
            // typing / recording / uploading
            is TLRPC.TL_messages_setTyping ->
                if (hideTyping() && !isException(obj.peer)) TLRPC.TL_boolTrue() else null
            is TLRPC.TL_messages_setEncryptedTyping ->
                if (hideTyping()) TLRPC.TL_boolTrue() else null
            // story views
            is TL_stories.TL_stories_readStories ->
                if (hideStoryViews() && !isException(obj.peer)) DROP else null
            is TL_stories.TL_stories_incrementStoryViews ->
                if (hideStoryViews() && !isException(obj.peer)) TLRPC.TL_boolTrue() else null
            // sending: optionally mark the chat read for real, once you reply
            is TLRPC.TL_messages_sendMessage -> { onSend(account, obj.peer); null }
            is TLRPC.TL_messages_sendMedia -> { onSend(account, obj.peer); null }
            is TLRPC.TL_messages_sendMultiMedia -> { onSend(account, obj.peer); null }
            is TLRPC.TL_messages_forwardMessages -> { onSend(account, obj.to_peer); null }
            else -> null
        }
    }

    private fun onSend(account: Int, peer: TLRPC.InputPeer?) {
        if (peer == null || isException(peer) || !hideRead() || !markReadAfterSend()) return
        // wait a moment so the message itself lands first, then really mark read
        Handler(Looper.getMainLooper()).postDelayed({
            bypassUntilMs = System.currentTimeMillis() + 5000
            val req = TLRPC.TL_messages_readHistory().apply {
                this.peer = peer
                max_id = 0
            }
            ConnectionsManager.getInstance(account).sendRequest(req, null)
        }, 1500)
    }
}
