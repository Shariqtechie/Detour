package fe.linksheet.module.preference.app

import app.linksheet.api.PreferenceRegistry
import fe.android.preference.helper.Preference

interface UndoPreferences {
    val undoClearUrls: Preference.Boolean
    val undoInstagramShareLinkCleaner: Preference.Boolean
    val undoFastForward: Preference.Boolean
    val undoFollowRedirects: Preference.Boolean
    val undoAmp2Html: Preference.Boolean
    val undoResolveEmbeds: Preference.Boolean
    val undoLibRedirect: Preference.Boolean
}

fun undoPreferences(registry: PreferenceRegistry): UndoPreferences {
    return object : UndoPreferences {
        override val undoClearUrls = registry.boolean("undo_clear_urls", true)
        override val undoInstagramShareLinkCleaner = registry.boolean(
            "undo_instagram_share_link_cleaner",
            true,
        )
        override val undoFastForward = registry.boolean("undo_fastforward", true)
        override val undoFollowRedirects = registry.boolean("undo_follow_redirects", true)
        override val undoAmp2Html = registry.boolean("undo_amp2html", true)
        override val undoResolveEmbeds = registry.boolean("undo_resolve_embeds", true)
        override val undoLibRedirect = registry.boolean("undo_libredirect", true)
    }
}
