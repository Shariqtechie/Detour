package fe.linksheet.module.resolver.util

import android.content.pm.ResolveInfo
import fe.composekit.extension.componentName
import fe.linksheet.module.database.entity.PreferredApp
import fe.linksheet.module.resolver.FilteredBrowserList
import fe.linksheet.module.resolver.domainrule.DomainRule
import fe.linksheet.module.resolver.domainrule.Evaluation
import fe.linksheet.module.resolver.domainrule.RuleQuery
import fe.linksheet.module.resolver.domainrule.RuleTarget
import fe.linksheet.module.resolver.domainrule.evaluate

/**
 * The outcome of applying the domain rules to a link.
 *
 * [hasMatchedRule] is copied from the evaluation: it tells a "no rule applies" apart from "the rule
 * applies, but its app is gone", which is what the fallback and the bypass of the sheet need.
 */
data class DomainRuleResult(
    val preferredApp: PreferredApp?,
    val resolveInfo: ResolveInfo?,
    val evaluation: Evaluation,
    val hasMatchedRule: Boolean,
) {
    companion object {
        /**
         * The result when the rules were not consulted at all, because an exact "Always" choice already
         * decided the link.
         */
        fun notConsulted(): DomainRuleResult = DomainRuleResult(
            preferredApp = null,
            resolveInfo = null,
            evaluation = Evaluation(applied = null, considered = emptyList(), hasMatchedRule = false),
            hasMatchedRule = false,
        )
    }
}

/**
 * Applies the domain rules to a link and returns the app the link should open in.
 *
 * [candidates] are the handlers of this link before the browser mode filtered them: a rule pointing at
 * an app that the browser mode removed must still win. The winning entry is returned as well, so the
 * caller can put it back into the list it sorts.
 *
 * [fallbackBrowser] is the global fallback browser. It is only used when a rule matched but none of
 * the matched rules had an app that can open this link; a link no rule applies to is never handed to
 * the fallback.
 *
 * Only web links are routed by rules, so a link with any other scheme never matches.
 */
fun domainRulePreferredApp(
    scheme: String?,
    host: String?,
    sourcePackage: String?,
    candidates: List<ResolveInfo>,
    rules: List<DomainRule>,
    targets: List<RuleTarget>,
    fallbackBrowser: String? = null,
): DomainRuleResult {
    val isWebLink = scheme.equals("http", ignoreCase = true) || scheme.equals("https", ignoreCase = true)

    val evaluation = evaluate(
        query = RuleQuery(
            host = host?.takeIf { isWebLink },
            sourcePackage = sourcePackage,
            viablePackages = candidates.mapNotNull { it.activityInfo?.packageName }.toSet(),
            fallbackBrowser = fallbackBrowser?.takeIf { it.isNotBlank() },
        ),
        rules = rules,
        targets = targets,
    )

    val applied = evaluation.applied
    val resolveInfo = applied?.let { winner ->
        candidates.firstOrNull { it.activityInfo?.packageName == winner.effectivePackage }
    }

    if (applied == null || resolveInfo == null) {
        return DomainRuleResult(
            preferredApp = null,
            resolveInfo = null,
            evaluation = evaluation,
            hasMatchedRule = evaluation.hasMatchedRule,
        )
    }

    return DomainRuleResult(
        preferredApp = PreferredApp.new(
            host = host ?: applied.rule.pattern,
            pkg = applied.effectivePackage,
            cmp = resolveInfo.activityInfo?.componentName,
            always = true,
        ),
        resolveInfo = resolveInfo,
        evaluation = evaluation,
        hasMatchedRule = evaluation.hasMatchedRule,
    )
}

/**
 * The apps that can open the link, for the domain rules.
 *
 * [handlers] holds only the apps that declare this very host, so the browsers are missing from it:
 * a browser declares every host with a scheme-only filter. [browsers] has to be added, or a rule
 * whose target is a browser (and the fallback browser) looks like its app is gone.
 */
fun domainRuleCandidates(
    handlers: List<ResolveInfo>,
    browsers: List<ResolveInfo>,
): List<ResolveInfo> = (handlers + browsers).distinctBy { it.activityInfo?.componentName }

/**
 * The app that sent the link, or null when the source is unknown.
 *
 * Detour itself is not a source: a link Detour resolves for itself (the clipboard tile, the quick
 * settings tile) has no known sender, so only unscoped rules may apply to it.
 */
fun knownSourcePackage(referringPackage: String?, selfPackage: String): String? {
    return referringPackage?.takeIf { it != selfPackage }
}

/**
 * Puts the target of a winning rule back into the list the user sees.
 *
 * The browser mode filters the list before the rules are applied, so the target of a rule can be missing
 * from it. It has to be added back before the list is sorted, because the sorter can only find the
 * preferred app inside the list it is given.
 */
fun FilteredBrowserList.reInjectRuleTarget(
    resolveInfo: ResolveInfo?,
    browserCandidates: List<ResolveInfo>,
): FilteredBrowserList {
    if (resolveInfo == null) return this

    val packageName = resolveInfo.activityInfo?.packageName ?: return this
    val isBrowser = browserCandidates.any { it.activityInfo?.packageName == packageName }
    val current = if (isBrowser) browsers else apps
    if (current.any { it.activityInfo?.packageName == packageName }) return this

    return if (isBrowser) {
        copy(browsers = browsers + resolveInfo)
    } else {
        copy(apps = apps + resolveInfo)
    }
}
