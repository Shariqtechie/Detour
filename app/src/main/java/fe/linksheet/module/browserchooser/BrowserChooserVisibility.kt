package fe.linksheet.module.browserchooser

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

object BrowserChooserVisibility {
    private const val VIEW_INTENT_HANDLER = "fe.linksheet.intent.ViewIntentHandler"

    fun sync(context: Context, hidden: Boolean) {
        val component = ComponentName(context, VIEW_INTENT_HANDLER)
        val desiredState = if (hidden) {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        } else {
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
        }

        if (context.packageManager.getComponentEnabledSetting(component) != desiredState) {
            context.packageManager.setComponentEnabledSetting(
                component,
                desiredState,
                PackageManager.DONT_KILL_APP
            )
        }
    }
}
