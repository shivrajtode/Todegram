package desu.inugram.helpers

import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.LocaleController
import org.telegram.messenger.R
import org.telegram.messenger.browser.Browser
import org.telegram.ui.ActionBar.AlertDialog
import org.telegram.ui.ActionBar.BaseFragment
import org.telegram.ui.ActionBar.Theme

object DownloadByLinkHelper {
    @JvmStatic
    fun show(fragment: BaseFragment) {
        val ctx = fragment.context ?: return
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
        val dialog = AlertDialog.Builder(ctx)
            .setTitle(LocaleController.getString(R.string.InuDownloadByLink))
            .setView(container)
            .setPositiveButton(LocaleController.getString(R.string.OK)) { _, _ ->
                var link = input.text.toString().trim()
                if (link.isNotEmpty()) {
                    if (!link.startsWith("http://") && !link.startsWith("https://") && !link.startsWith("tg://")) {
                        link = "https://" + link
                    }
                    Browser.openUrl(ctx, link)
                }
            }
            .setNegativeButton(LocaleController.getString(R.string.Cancel), null)
            .create()
        fragment.showDialog(dialog)
    }
}
