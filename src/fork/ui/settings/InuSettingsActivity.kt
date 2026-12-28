package desu.inugram.ui.settings

import android.content.Context
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import android.view.View
import desu.inugram.SearchRegistry
import desu.inugram.helpers.InuUtils
import desu.inugram.helpers.SafeModeHelper
import desu.inugram.helpers.update.UpdateHelper
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.LocaleController
import org.telegram.messenger.browser.Browser
import org.telegram.ui.ActionBar.AlertDialog
import org.telegram.messenger.R
import org.telegram.ui.ActionBar.Theme
import org.telegram.ui.Components.UItem
import org.telegram.ui.Components.UniversalAdapter

class InuSettingsActivity : SettingsPageActivity() {
    override fun getTitle(): CharSequence = LocaleController.getString(R.string.InuSettings)

    private var showWhatsNewBadge = UpdateHelper.hasUnseenWhatsNew()
    private var safeModeBanner: WarningBanner? = null

    override fun createView(context: Context): View {
        safeModeBanner = null
        return super.createView(context)
    }

    // opening the page clears the badge: refresh once the page covers this one, not mid-transition
    override fun onTransitionAnimationEnd(isOpen: Boolean, backward: Boolean) {
        super.onTransitionAnimationEnd(isOpen, backward)
        if (!isOpen && !backward && showWhatsNewBadge && !UpdateHelper.hasUnseenWhatsNew()) {
            showWhatsNewBadge = false
            listView?.adapter?.update(false)
        }
    }

    override fun fillItems(items: ArrayList<UItem>, adapter: UniversalAdapter) {
        SafeModeHelper.getNotice()?.let { notice ->
            val banner = safeModeBanner ?: SafeModeHelper.createBanner(this).also { safeModeBanner = it }
            banner.setText(notice)
            items.add(UItem.asCustomShadow(SAFE_MODE_BANNER, banner))
        }
        items.add(
            UItem.asButton(
                BUTTON_WHATS_NEW,
                R.drawable.menu_premium_main,
                LocaleController.getString(R.string.InuWhatsNew).let {
                    if (!showWhatsNewBadge) it
                    else appendTag(
                        it,
                        LocaleController.getString(R.string.InuWhatsNewBadge),
                        Theme.getColor(Theme.key_windowBackgroundWhiteBlueHeader),
                    )
                }
            )
        )
        items.add(
            UItem.asButton(
                BUTTON_DOWNLOAD_BY_LINK,
                R.drawable.msg_download,
                LocaleController.getString(R.string.InuDownloadByLink),
                LocaleController.getString(R.string.InuDownloadByLinkHint),
            )
        )
        items.add(UItem.asShadow(LocaleController.getString(R.string.InuDownloadByLinkInfo)))

        items.add(UItem.asHeader(LocaleController.getString(R.string.InuAppearance)))
        items.add(
            UItem.asButton(
                BUTTON_GENERAL,
                R.drawable.msg_palette,
                LocaleController.getString(R.string.InuLookAndFeel)
            )
        )
        items.add(
            UItem.asButton(
                BUTTON_CHATS,
                R.drawable.msg_discussion,
                LocaleController.getString(R.string.MainTabsChats)
            )
        )
        items.add(
            UItem.asButton(
                BUTTON_MESSAGES,
                R.drawable.msg_discuss,
                LocaleController.getString(R.string.InuMessages)
            )
        )
        items.add(
            UItem.asButton(
                BUTTON_DIALOGS,
                R.drawable.msg_viewchats,
                LocaleController.getString(R.string.InuMainPage)
            )
        )
        items.add(
            UItem.asButton(
                BUTTON_USER_PROFILE,
                R.drawable.msg_openprofile,
                LocaleController.getString(R.string.InuUserProfile)
            )
        )
        items.add(
            UItem.asButton(
                BUTTON_ANNOYANCES,
                R.drawable.menu_hide_gift,
                LocaleController.getString(R.string.InuAnnoyances)
            )
        )
        items.add(UItem.asShadow(null))

        items.add(UItem.asHeader(LocaleController.getString(R.string.InuOther)))
        items.add(
            UItem.asButton(
                BUTTON_BEHAVIOR,
                R.drawable.avd_speed,
                LocaleController.getString(R.string.InuBehavior)
            )
        )
        items.add(
            UItem.asButton(
                BUTTON_TRANSLATOR,
                R.drawable.msg_translate,
                LocaleController.getString(R.string.InuTranslator)
            )
        )
        // #if PLUGINS
        items.add(
            UItem.asButton(
                BUTTON_PLUGINS,
                R.drawable.inu_tabler_code,
                addExperimentalSpan(LocaleController.getString(R.string.InuPlugins))
            )
        )
        // #endif
        items.add(
            UItem.asButton(
                BUTTON_PRIVACY,
                R.drawable.msg_permissions,
                LocaleController.getString(R.string.InuPrivacySecurity)
            )
        )
        items.add(UItem.asShadow(null))

        items.add(
            UItem.asButton(
                BUTTON_BACKUP,
                R.drawable.inu_tabler_cloud,
                LocaleController.getString(R.string.InuBackupSettings)
            )
        )
        items.add(
            UItem.asButton(
                BUTTON_ABOUT,
                R.drawable.msg_info,
                LocaleController.getString(R.string.InuAbout)
            )
        )
        items.add(UItem.asShadow(null))
    }

    override fun onClick(item: UItem, view: View, position: Int, x: Float, y: Float) {
        when (item.id) {
            BUTTON_WHATS_NEW -> presentFragment(WhatsNewActivity())
            BUTTON_DOWNLOAD_BY_LINK -> showDownloadByLinkDialog()
            BUTTON_GENERAL -> presentFragment(AppearanceSettingsActivity())
            BUTTON_CHATS -> presentFragment(ChatsSettingsActivity())
            BUTTON_MESSAGES -> presentFragment(MessagesSettingsActivity())
            BUTTON_DIALOGS -> presentFragment(DialogsSettingsActivity())
            BUTTON_USER_PROFILE -> presentFragment(UserProfileSettingsActivity())
            BUTTON_ANNOYANCES -> presentFragment(AnnoyancesSettingsActivity())
            BUTTON_BEHAVIOR -> presentFragment(BehaviorSettingsActivity())
            BUTTON_TRANSLATOR -> presentFragment(TranslatorSettingsActivity())
            // #if PLUGINS
            BUTTON_PLUGINS -> presentFragment(PluginsActivity())
            // #endif
            BUTTON_PRIVACY -> presentFragment(PrivacySecurityActivity())
            BUTTON_ABOUT -> presentFragment(AboutActivity())
            BUTTON_BACKUP -> presentFragment(BackupSettingsActivity())
        }
    }

    private fun showDownloadByLinkDialog() {
        val ctx = context ?: return
        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(AndroidUtilities.dp(24f), AndroidUtilities.dp(8f), AndroidUtilities.dp(24f), 0)
        }
        val input = EditText(ctx).apply {
            setTextColor(Theme.getColor(Theme.key_dialogTextBlack))
            setHintTextColor(Theme.getColor(Theme.key_dialogTextHint))
            hint = LocaleController.getString(R.string.InuDownloadByLinkHint)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            isSingleLine = true
            textSize = 16f
        }
        container.addView(input, LinearLayout.LayoutParams(-1, -2))
        val builder = AlertDialog.Builder(ctx)
            .setTitle(LocaleController.getString(R.string.InuDownloadByLink))
            .setView(container)
            .setPositiveButton(LocaleController.getString(R.string.OK)) { _, _ ->
                var link = input.text.toString().trim()
                if (link.isEmpty()) return@setPositiveButton
                if (!link.startsWith("http://") && !link.startsWith("https://") && !link.startsWith("tg://")) {
                    link = "https://" + link
                }
                Browser.openUrl(ctx, link)
            }
            .setNegativeButton(LocaleController.getString(R.string.Cancel), null)
        showDialog(builder.create())
    }

    companion object {
        private val SAFE_MODE_BANNER = InuUtils.generateId()
        private val BUTTON_WHATS_NEW = InuUtils.generateId()
        private val BUTTON_DOWNLOAD_BY_LINK = InuUtils.generateId()
        private val BUTTON_GENERAL = InuUtils.generateId()
        private val BUTTON_CHATS = InuUtils.generateId()
        private val BUTTON_MESSAGES = InuUtils.generateId()
        private val BUTTON_DIALOGS = InuUtils.generateId()
        private val BUTTON_USER_PROFILE = InuUtils.generateId()
        private val BUTTON_ANNOYANCES = InuUtils.generateId()
        private val BUTTON_BEHAVIOR = InuUtils.generateId()
        private val BUTTON_TRANSLATOR = InuUtils.generateId()
        private val BUTTON_PLUGINS = InuUtils.generateId()
        private val BUTTON_PRIVACY = InuUtils.generateId()
        private val BUTTON_ABOUT = InuUtils.generateId()
        private val BUTTON_BACKUP = InuUtils.generateId()

        @JvmField
        val PAGE = SearchRegistry.Page(
            slug = "root",
            titleRes = R.string.InuSettings,
            iconRes = R.drawable.msg_settings,
            factory = ::InuSettingsActivity,
            entries = listOf(
                SearchRegistry.Entry("whats-new", R.string.InuWhatsNew, BUTTON_WHATS_NEW),
                SearchRegistry.Entry("about", R.string.InuAbout, BUTTON_ABOUT),
            ),
        )
    }
}
