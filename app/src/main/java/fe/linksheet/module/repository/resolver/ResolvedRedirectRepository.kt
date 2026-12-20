package fe.linksheet.module.repository.resolver

import app.linksheet.feature.backup.api.CommonImport
import app.linksheet.feature.backup.api.ExportableRepository
import app.linksheet.feature.backup.api.ImportSettings
import app.linksheet.feature.backup.model.ResolvedRedirectExportModel
import app.linksheet.feature.backup.model.ResolvedRedirectExportModelV1
import app.linksheet.feature.backup.model.fromExportModel
import app.linksheet.feature.backup.model.toExportModel
import fe.linksheet.module.database.dao.resolver.ResolvedRedirectDao
import fe.linksheet.module.database.entity.resolver.ResolvedRedirect
import fe.linksheet.util.privacy.InstagramShareTokenPolicy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlin.reflect.KClass

class ResolvedRedirectRepository(
    private val dao: ResolvedRedirectDao,
    private val incognitoMode: () -> Boolean
) : ExportableRepository<ResolvedRedirect, ResolvedRedirectExportModel> {

    override val modelClass: KClass<ResolvedRedirectExportModel>
        get() = ResolvedRedirectExportModel::class

    fun getAll(): Flow<List<ResolvedRedirect>> {
        return dao.getAll()
    }

    suspend fun insert(inputUrl: String, resolvedUrl: String): ResolvedRedirect? {
        if (incognitoMode()) return null
        if (InstagramShareTokenPolicy.containsToken(inputUrl)) return null
        if (InstagramShareTokenPolicy.containsToken(resolvedUrl)) return null
        val item = ResolvedRedirect(inputUrl, resolvedUrl)
        dao.insertReplace(item)
        return item
    }

    fun getForInputUrl(inputUrl: String): Pair<ResolvedRedirect, String?>? {
        val item = dao.getForInputUrl(inputUrl)
        return item?.let { it to it.resolvedUrl }
    }

    override suspend fun exportAll(): List<ResolvedRedirectExportModel> {
        return dao.getAll().first()
            .filterNot { redirect ->
                InstagramShareTokenPolicy.containsToken(redirect.shortUrl) ||
                    InstagramShareTokenPolicy.containsToken(redirect.resolvedUrl.orEmpty())
            }
            .map { it.toExportModel() }
    }

    override suspend fun eraseAll() {
        dao.deleteAll()
    }

    override suspend fun import(
        settings: ImportSettings,
        models: List<ResolvedRedirectExportModel>
    ): List<Pair<ResolvedRedirect, Long>> {
        if (incognitoMode()) return emptyList()
        val sanitizedModels = models.map { model ->
            when (model) {
                is ResolvedRedirectExportModelV1 -> model.copy(
                    shortUrl = InstagramShareTokenPolicy.redactUrl(model.shortUrl),
                    resolvedUrl = model.resolvedUrl?.let(InstagramShareTokenPolicy::redactUrl),
                )
            }
        }
        return CommonImport.import(dao, settings, sanitizedModels) { it.fromExportModel() }
    }
}
