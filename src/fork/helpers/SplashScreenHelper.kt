package desu.inugram.helpers

import android.app.Activity
import android.content.ComponentName
import android.content.pm.PackageManager
import android.os.Build
import org.telegram.messenger.ApplicationLoader
import org.telegram.messenger.R
import org.telegram.ui.LauncherIconController
import org.telegram.ui.LauncherIconController.LauncherIcon

object SplashScreenHelper {
    /**
     * If the previously selected icon was removed in this build (Stock/Vintage/Aqua/
     * Premium/Turbo/Nox), no known launcher alias is enabled; fall back to Default.
     */
    @JvmStatic
    fun ensureValidIcon() {
        // removed aliases stay in the manifest so an old selection still launches;
        // turn them off here so only the current icon remains in the launcher
        val ctx = ApplicationLoader.applicationContext
        for (removed in arrayOf("StockIcon", "VintageIcon", "AquaIcon", "PremiumIcon", "TurboIcon", "NoxIcon")) {
            runCatching {
                ctx.packageManager.setComponentEnabledSetting(
                    ComponentName(ctx.packageName, "org.telegram.messenger.$removed"),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP,
                )
            }
        }
        val current = LauncherIcon.entries.firstOrNull { LauncherIconController.isEnabled(it) }
        if (current == null) {
            LauncherIconController.setIcon(LauncherIcon.DEFAULT)
        }
    }

    @JvmStatic
    fun sync(activity: Activity?) {
        if (activity == null) return
        ensureValidIcon()
        // SplashScreen.setSplashScreenTheme is API 33+; on API 31/32 the launch
        // theme already carries the Default animated splash.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val icon = LauncherIcon.entries.firstOrNull { LauncherIconController.isEnabled(it) }
        val theme = when (icon) {
            LauncherIcon.BLUE -> R.style.Splash_Todegram_Blue
            LauncherIcon.MIDNIGHT -> R.style.Splash_Todegram_Midnight
            LauncherIcon.SUNSET -> R.style.Splash_Todegram_Sunset
            LauncherIcon.MINT -> R.style.Splash_Todegram_Mint
            LauncherIcon.PAPER -> R.style.Splash_Todegram_Paper
            LauncherIcon.GOLD -> R.style.Splash_Todegram_Gold
            LauncherIcon.NEON -> R.style.Splash_Todegram_Neon
            LauncherIcon.AURORA -> R.style.Splash_Todegram_Aurora
            LauncherIcon.SUNRISE -> R.style.Splash_Todegram_Sunrise
            LauncherIcon.GALAXY -> R.style.Splash_Todegram_Galaxy
            LauncherIcon.LONGSHADOW -> R.style.Splash_Todegram_Longshadow
            LauncherIcon.RETRO -> R.style.Splash_Todegram_Retro
            LauncherIcon.BLUEPRINT -> R.style.Splash_Todegram_Blueprint
            LauncherIcon.HOLO -> R.style.Splash_Todegram_Holo
            LauncherIcon.COOKIE -> R.style.Splash_Todegram_Cookie
            LauncherIcon.CLOVER -> R.style.Splash_Todegram_Clover
            LauncherIcon.SUNNY -> R.style.Splash_Todegram_Sunny
            LauncherIcon.FLOWER -> R.style.Splash_Todegram_Flower
            LauncherIcon.MONOCHROME -> R.style.Splash_Todegram_Monochrome
            else -> R.style.Splash_Todegram_Default
        }
        // Android persists the theme by name and uses it before the app starts next time.
        activity.splashScreen.setSplashScreenTheme(theme)
    }
}
