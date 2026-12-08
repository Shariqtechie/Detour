package fe.linksheet.module.resolver.util

import android.content.pm.ResolveInfo
import fe.composekit.extension.componentName
import fe.linksheet.module.database.entity.PreferredApp
import fe.linksheet.module.resolver.FilteredBrowserList
import fe.linksheet.module.resolver.domainrule.DomainRule
import fe.linksheet.module.resolver.domainrule.matching

/**
 * The most specific rule matching [host] whose target package is one of the apps that can actually handle
 * the link. Returns the list entry so the caller can build the preferred app from a real component.
 */
fun FilteredBrowserList.findDomainRuleTarget(
    host: String?,
    rules: List<DomainRule>,
): DomainRule? {
    if (host.isNullOrBlank() || rules.isEmpty()) return null

    val available = (apps + browsers)
        .mapNotNull { resolveInfo -> resolveInfo.activityInfo?.packageName }

    return rules.matching(host).firstOrNull { it.packageName in available }
}

/**
 * Builds a transient (never persisted) preferred app for a matching domain rule, using the component of the
 * resolved list entry so the existing preferred-app code path picks it up.
 */
fun FilteredBrowserList.domainRulePreferredApp(
    host: String?,
    rules: List<DomainRule>,
): PreferredApp? {
    val rule = findDomainRuleTarget(host, rules) ?: return null
    val resolveInfo = (apps + browsers).firstOrNull { it.activityInfo?.packageName == rule.packageName }
        ?: return null

    return PreferredApp.new(
        host = host ?: rule.pattern,
        pkg = rule.packageName,
        cmp = resolveInfo.activityInfo?.componentName,
        always = true,
    )
}