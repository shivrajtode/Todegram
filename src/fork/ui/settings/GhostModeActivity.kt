package desu.inugram.ui.settings

import android.os.Bundle
import android.view.View
import desu.inugram.InuConfig
import desu.inugram.helpers.GhostHelper
import desu.inugram.helpers.InuUtils
import org.telegram.messenger.LocaleController
import org.telegram.messenger.R
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter
import org.telegram.ui.GroupCreateActivity

class GhostModeActivity : SettingsPageActivity() {
    override fun getTitle(): CharSequence = LocaleController.getString(R.string.InuGhostMode)

    private fun effective(item: InuConfig.BoolItem) = InuConfig.GHOST_FULLY.value || item.value

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        items.add(UItem.asShadow(LocaleController.getString(R.string.InuGhostModeInfo)))
        items.add(
            mkTwoLineCheckItem(
                TOGGLE_FULLY,
                R.string.InuGhostFully,
                R.string.InuGhostFullyInfo,
                InuConfig.GHOST_FULLY.value,
            )
        )
        items.add(UItem.asShadow(null))
        items.add(
            mkTwoLineCheckItem(
                TOGGLE_HIDE_READ,
                R.string.InuGhostHideRead,
                R.string.InuGhostHideReadInfo,
                effective(InuConfig.GHOST_HIDE_READ),
            )
        )
        items.add(
            mkTwoLineCheckItem(
                TOGGLE_MARK_READ_AFTER_SEND,
                R.string.InuGhostMarkReadAfterSend,
                R.string.InuGhostMarkReadAfterSendInfo,
                effective(InuConfig.GHOST_MARK_READ_AFTER_SEND),
            )
        )
        items.add(
            mkTwoLineCheckItem(
                TOGGLE_HIDE_ONLINE,
                R.string.InuGhostHideOnline,
                R.string.InuGhostHideOnlineInfo,
                effective(InuConfig.GHOST_HIDE_ONLINE),
            )
        )
        items.add(
            mkTwoLineCheckItem(
                TOGGLE_HIDE_TYPING,
                R.string.InuGhostHideTyping,
                R.string.InuGhostHideTypingInfo,
                effective(InuConfig.GHOST_HIDE_TYPING),
            )
        )
        items.add(
            mkTwoLineCheckItem(
                TOGGLE_HIDE_STORY_VIEWS,
                R.string.InuGhostHideStoryViews,
                R.string.InuGhostHideStoryViewsInfo,
                effective(InuConfig.GHOST_HIDE_STORY_VIEWS),
            )
        )
        items.add(
            mkTwoLineCheckItem(
                TOGGLE_HIDE_VOICE_READ,
                R.string.InuGhostHideVoiceRead,
                R.string.InuGhostHideVoiceReadInfo,
                effective(InuConfig.GHOST_HIDE_VOICE_READ),
            )
        )
        items.add(UItem.asShadow(LocaleController.getString(R.string.InuGhostExceptionsInfo)))
        val count = GhostHelper.exceptions().size
        items.add(
            UItem.asButton(
                BUTTON_EXCEPTIONS,
                LocaleController.getString(R.string.InuGhostExceptions),
                if (count == 0) LocaleController.getString(R.string.InuGhostExceptionsNone)
                else count.toString(),
            )
        )
        items.add(UItem.asShadow(null))
    }

    private fun openExceptionsPicker() {
        val args = Bundle().apply {
            putBoolean("isNeverShare", true)
            putInt("chatAddType", 2)
            putBoolean("inu_allowChannels", true)
        }
        val fragment = GroupCreateActivity(args)
        fragment.select(ArrayList(GhostHelper.exceptions()), false, false)
        fragment.setDelegate { _, _, ids ->
            GhostHelper.setExceptions(ids)
            listView?.adapter?.update(true)
        }
        presentFragment(fragment)
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        if (item.id == BUTTON_EXCEPTIONS) {
            openExceptionsPicker()
            return
        }
        val config = when (item.id) {
            TOGGLE_FULLY -> InuConfig.GHOST_FULLY
            TOGGLE_HIDE_READ -> InuConfig.GHOST_HIDE_READ
            TOGGLE_MARK_READ_AFTER_SEND -> InuConfig.GHOST_MARK_READ_AFTER_SEND
            TOGGLE_HIDE_ONLINE -> InuConfig.GHOST_HIDE_ONLINE
            TOGGLE_HIDE_TYPING -> InuConfig.GHOST_HIDE_TYPING
            TOGGLE_HIDE_STORY_VIEWS -> InuConfig.GHOST_HIDE_STORY_VIEWS
            TOGGLE_HIDE_VOICE_READ -> InuConfig.GHOST_HIDE_VOICE_READ
            else -> return
        }
        if (config === InuConfig.GHOST_FULLY) {
            config.toggle()
        } else if (InuConfig.GHOST_FULLY.value) {
            // turning one option off while Fully is on: keep the rest on individually
            InuConfig.GHOST_FULLY.value = false
            for (other in ALL) other.value = other !== config
        } else {
            config.toggle()
        }
        (view as? SettingButtonCell)?.isChecked =
            if (config === InuConfig.GHOST_FULLY) config.value else effective(config)
        listView?.adapter?.update(true)
    }

    companion object {
        private val ALL = listOf(
            InuConfig.GHOST_HIDE_READ,
            InuConfig.GHOST_MARK_READ_AFTER_SEND,
            InuConfig.GHOST_HIDE_ONLINE,
            InuConfig.GHOST_HIDE_TYPING,
            InuConfig.GHOST_HIDE_STORY_VIEWS,
            InuConfig.GHOST_HIDE_VOICE_READ,
        )
        private val BUTTON_EXCEPTIONS = InuUtils.generateId()
        private val TOGGLE_FULLY = InuUtils.generateId()
        private val TOGGLE_HIDE_READ = InuUtils.generateId()
        private val TOGGLE_MARK_READ_AFTER_SEND = InuUtils.generateId()
        private val TOGGLE_HIDE_ONLINE = InuUtils.generateId()
        private val TOGGLE_HIDE_TYPING = InuUtils.generateId()
        private val TOGGLE_HIDE_STORY_VIEWS = InuUtils.generateId()
        private val TOGGLE_HIDE_VOICE_READ = InuUtils.generateId()
    }
}
