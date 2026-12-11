package fe.linksheet.module.update

import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

val UpdateModule = module {
    singleOf(::UpdateManager)
}
