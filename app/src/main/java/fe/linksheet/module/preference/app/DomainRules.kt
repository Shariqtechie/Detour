package fe.linksheet.module.preference.app

import app.linksheet.api.PreferenceRegistry
import app.linksheet.api.mapped
import fe.android.preference.helper.Mapper
import fe.android.preference.helper.TypeMapper
import fe.android.preference.helper.Unmapper
import fe.linksheet.module.resolver.domainrule.DomainRule
import fe.linksheet.module.resolver.domainrule.RuleTarget
import fe.linksheet.module.resolver.domainrule.parseDomainRules
import fe.linksheet.module.resolver.domainrule.parseRuleTargets
import fe.linksheet.module.resolver.domainrule.serializeDomainRules
import fe.linksheet.module.resolver.domainrule.serializeRuleTargets

class DomainRules(registry: PreferenceRegistry) {
    val rules = registry.mapped(
        key = "domain_rules",
        default = emptyList<DomainRule>(),
        mapper = DomainRulesTypeMapper,
    )

    val targets = registry.mapped(
        key = "domain_rule_targets",
        default = emptyList<RuleTarget>(),
        mapper = RuleTargetsTypeMapper,
    )
}

private object DomainRulesTypeMapper : TypeMapper<List<DomainRule>, String> {
    override val map: Mapper<List<DomainRule>, String> = { rules ->
        serializeDomainRules(rules)
    }

    override val unmap: Unmapper<String, List<DomainRule>> = { value ->
        parseDomainRules(value)
    }
}

private object RuleTargetsTypeMapper : TypeMapper<List<RuleTarget>, String> {
    override val map: Mapper<List<RuleTarget>, String> = { targets ->
        serializeRuleTargets(targets)
    }

    override val unmap: Unmapper<String, List<RuleTarget>> = { value ->
        parseRuleTargets(value)
    }
}
