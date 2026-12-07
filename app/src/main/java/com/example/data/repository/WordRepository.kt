package com.example.data.repository

import com.example.data.AiModelInfo
import com.example.data.ApiKeyManager
import com.example.data.CatalogFallbackReason
import com.example.data.CatalogUiState
import com.example.data.FailoverSwitchNotice
import com.example.data.GeminiCatalogSyncResult
import com.example.data.GeminiClock
import com.example.data.GrammarSearchOutcome
import com.example.data.KeySource
import com.example.data.ModelProvider
import com.example.data.SystemGeminiClock
import com.example.data.local.ExternalHistoryStorage
import com.example.data.local.SearchQueryDao
import com.example.data.local.SearchQueryEntity
import com.example.data.local.WordHistoryDao
import com.example.data.local.WordHistoryEntity
import com.example.data.model.WordDeclensionResult
import com.example.data.model.withResolvedSentenceExamples
import com.example.data.model.withResolvedWordExamples
import com.example.data.remote.GeminiCatalogHttpResult
import com.example.data.remote.GeminiExecutionException
import com.example.data.GenerationErrorState
import com.example.data.remote.GeminiDeclensionService
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Collections

class WordRepository @JvmOverloads constructor(
    private val historyDao: WordHistoryDao,
    private val geminiService: GeminiDeclensionService,
    private val apiKeyManager: ApiKeyManager,
    private val searchQueryDao: SearchQueryDao? = null,
    val externalHistoryStorage: ExternalHistoryStorage? = null,
    val notebookRepository: com.example.data.notebook.NotebookRepository? = null,
    private val clock: GeminiClock = SystemGeminiClock,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    private val historyMutex = Mutex()
    private val prewarmScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    @Volatile
    private var prewarmJob: Job? = null
    @Volatile
    private var inMemoryLiveGeminiCatalog: List<AiModelInfo>? = null
    @Volatile
    private var inMemoryLiveKeyFingerprint: String? = null
    @Volatile
    private var sessionOverrideModelId: String? = null
    @Volatile
    private var sessionOverrideKeyFp: String = ""
    private val sessionInvalidatedIds: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())

    fun clearSessionModelOverride() {
        sessionOverrideModelId = null
        sessionOverrideKeyFp = ""
    }

    val searchHistory: Flow<List<WordHistoryEntity>> = historyDao.getAllHistory()
        .catch { emit(emptyList()) }

    private fun queryPrefix(id: String) = "${id.length}:$id:"
    private fun queryType(type: String) = notebookRepository?.let { queryPrefix(it.getActiveNotebookId()) + type } ?: type

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val recentSearchQueries: Flow<List<SearchQueryEntity>> by lazy {
        notebookRepository?.activeIdChanges?.flatMapLatest { id ->
            if (id.isBlank()) {
                flowOf(emptyList())
            } else {
                val prefix = queryPrefix(id)
                searchQueryDao?.recentForNotebook(prefix)?.map { rows ->
                    rows.map { it.copy(grammarType = it.grammarType.removePrefix(prefix)) }
                } ?: flowOf(emptyList())
            }
        } ?: searchQueryDao?.getAllRecentQueries() ?: flowOf(emptyList())
    }

    fun getRecentQueriesByType(type: com.example.data.model.GrammarType): Flow<List<SearchQueryEntity>> =
        recentSearchQueries.map { rows -> rows.filter { it.grammarType == type.displayName } }

    suspend fun recordSearchQuery(query: String, type: com.example.data.model.GrammarType) {
        val trimmed = query.trim()
        if (trimmed.isBlank() || searchQueryDao == null) return
        if (notebookRepository != null && notebookRepository.getActiveNotebookId().isBlank()) return
        val scopedType = queryType(type.displayName)
        val existing = searchQueryDao.findQuery(trimmed, scopedType)
        if (existing != null) {
            searchQueryDao.insertOrUpdate(
                existing.copy(
                    timestamp = System.currentTimeMillis(),
                    lookupCount = existing.lookupCount + 1
                )
            )
        } else {
            searchQueryDao.insertOrUpdate(
                SearchQueryEntity(
                    query = trimmed,
                    grammarType = scopedType,
                    timestamp = System.currentTimeMillis(),
                    lookupCount = 1
                )
            )
        }
    }

    suspend fun deleteSearchQuery(id: Long) {
        searchQueryDao?.deleteById(id)
    }

    suspend fun clearAllSearchQueries() {
        if (notebookRepository != null) {
            val activeId = notebookRepository.getActiveNotebookId()
            if (activeId.isNotBlank()) {
                searchQueryDao?.clearNotebook(queryPrefix(activeId))
            } else {
                searchQueryDao?.clearAllQueries()
            }
        } else {
            searchQueryDao?.clearAllQueries()
        }
    }

    fun getHistoryByType(type: com.example.data.model.GrammarType): Flow<List<WordHistoryEntity>> =
        historyDao.getHistoryByType(type.displayName)

    fun isApiKeyConfigured(): Boolean = apiKeyManager.isKeyConfigured()

    fun getSelectedProvider(): ModelProvider = apiKeyManager.getSelectedProvider()

    fun saveSelectedProvider(provider: ModelProvider) = apiKeyManager.saveSelectedProvider(provider)

    fun getGeminiApiKey(): String = apiKeyManager.getGeminiApiKey()

    fun getUserEnteredGeminiKey(): String = apiKeyManager.getUserEnteredGeminiKey()

    fun saveGeminiApiKey(key: String) = apiKeyManager.saveGeminiApiKey(key)

    fun clearGeminiApiKey() = apiKeyManager.clearGeminiApiKey()

    fun getOpenRouterApiKey(): String = apiKeyManager.getOpenRouterApiKey()

    fun saveOpenRouterApiKey(key: String) = apiKeyManager.saveOpenRouterApiKey(key)

    fun clearOpenRouterApiKey() = apiKeyManager.clearOpenRouterApiKey()

    fun getOtherApiKey(): String = apiKeyManager.getOpenRouterApiKey()

    fun saveOtherApiKey(key: String) = apiKeyManager.saveOpenRouterApiKey(key)

    fun clearOtherApiKey() = apiKeyManager.clearOpenRouterApiKey()

    fun getActiveApiKey(): String = apiKeyManager.getActiveApiKey()

    fun getApiKey(): String = getActiveApiKey()

    fun getUserEnteredKey(): String = getUserEnteredGeminiKey()

    fun saveApiKey(key: String) = saveGeminiApiKey(key)

    fun clearApiKey() = apiKeyManager.clearApiKey()

    fun getGeminiKeyWithSource(): Pair<String, KeySource> = apiKeyManager.getGeminiKeyWithSource()

    fun isNetworkAvailable(): Boolean = geminiService.checkNetworkAvailable()

    fun getDefaultModel(provider: ModelProvider = getSelectedProvider()): String =
        apiKeyManager.getDefaultModel(provider)

    fun getActiveModel(provider: ModelProvider = getSelectedProvider()): String =
        apiKeyManager.getActiveModel(provider)

    fun isDefaultModelMissingInCatalog(
        models: List<AiModelInfo>,
        provider: ModelProvider = getSelectedProvider()
    ): Boolean = apiKeyManager.isDefaultModelMissingInCatalog(models, provider)

    fun selectUserDefaultModel(modelId: String, provider: ModelProvider = getSelectedProvider()) =
        apiKeyManager.selectUserDefaultModel(modelId, provider)

    fun saveActiveWorkingModel(modelId: String, provider: ModelProvider = getSelectedProvider()) =
        apiKeyManager.saveActiveWorkingModel(modelId, provider)

    fun getSelectedModel(provider: ModelProvider = getSelectedProvider()): String =
        apiKeyManager.getSelectedModel(provider)

    fun saveSelectedModel(modelId: String, provider: ModelProvider = getSelectedProvider()) =
        apiKeyManager.saveSelectedModel(modelId, provider)

    fun getAvailableModelsForProvider(provider: ModelProvider = getSelectedProvider()): List<AiModelInfo> {
        if (provider == ModelProvider.GEMINI) {
            val activeFp = ApiKeyManager.computeKeyFingerprint(apiKeyManager.getGeminiApiKey())
            val live = inMemoryLiveGeminiCatalog
            if (live != null && activeFp.isNotEmpty() && inMemoryLiveKeyFingerprint == activeFp) {
                val invalidated = synchronized(sessionInvalidatedIds) { sessionInvalidatedIds.toSet() }
                return if (invalidated.isEmpty()) live else live.filter { !invalidated.contains(it.id.lowercase()) }
            }
            return apiKeyManager.getCachedGeminiModels()
        }
        return apiKeyManager.getModelsForActiveProvider(provider)
    }

    fun inspectInitialGeminiCatalogState(apiKeyOverride: String? = null): GeminiCatalogSyncResult {
        val trimmedOverride = apiKeyOverride?.trim().orEmpty()
        return if (trimmedOverride.isNotEmpty()) {
            val userSaved = apiKeyManager.getUserEnteredGeminiKey().trim()
            val builtIn = apiKeyManager.getBuiltInGeminiKey()
            val isUnsaved = trimmedOverride != userSaved && !(userSaved.isEmpty() && trimmedOverride == builtIn)
            withSnapshotState(
                apiKey = trimmedOverride,
                keySource = KeySource.USER,
                isUnsavedKey = isUnsaved
            )
        } else {
            withSnapshotState(
                apiKey = apiKeyManager.getGeminiApiKey(),
                keySource = apiKeyManager.getGeminiKeyWithSource().second,
                isUnsavedKey = false
            )
        }
    }

    private fun withSnapshotState(
        apiKey: String,
        keySource: KeySource,
        isUnsavedKey: Boolean
    ): GeminiCatalogSyncResult {
        val snapshot = apiKeyManager.getCachedGeminiModelsSnapshot(apiKey)
        val activeFp = ApiKeyManager.computeKeyFingerprint(apiKey)
        val keyChanged = snapshot.validModels.isNotEmpty() &&
            activeFp.isNotBlank() &&
            snapshot.apiKeyFingerprint.isNotBlank() &&
            snapshot.apiKeyFingerprint != activeFp

        val catalogState = when {
            snapshot.isCorrupt -> CatalogUiState.CorruptCache
            keyChanged -> CatalogUiState.CachedFallback(
                reason = CatalogFallbackReason.KEY_CHANGED,
                cachedAtMillis = snapshot.fetchedAtMillis,
                isStale = snapshot.isStale,
                keySource = keySource
            )
            keySource == KeySource.NONE -> if (snapshot.validModels.isNotEmpty()) {
                CatalogUiState.CachedFallback(
                    reason = CatalogFallbackReason.MISSING_KEY,
                    cachedAtMillis = snapshot.fetchedAtMillis,
                    isStale = snapshot.isStale,
                    keySource = KeySource.NONE
                )
            } else {
                CatalogUiState.MissingKey
            }
            snapshot.validModels.isNotEmpty() -> CatalogUiState.Saved(snapshot.fetchedAtMillis)
            else -> null
        } ?: CatalogUiState.EmptyCompatible(hasPreviousCache = false)

        return GeminiCatalogSyncResult(
            models = snapshot.validModels,
            catalogState = catalogState,
            repairedSelectedModel = null,
            isUnsavedKey = isUnsavedKey,
            showSaveKeyHint = false,
            isKeyChangedFallback = keyChanged,
            keySource = keySource,
            isFromLiveServer = false
        )
    }

    suspend fun refreshGeminiModelsWithState(
        apiKeyOverride: String? = null,
        onPartial: suspend (List<AiModelInfo>) -> Unit = {}
    ): GeminiCatalogSyncResult = withContext(ioDispatcher) {
        val userSavedKey = apiKeyManager.getUserEnteredGeminiKey().trim()
        val builtInKey = apiKeyManager.getBuiltInGeminiKey()
        val trimmedOverride = apiKeyOverride?.trim()

        val (effectiveKey, keySource, isUnsavedKey) = if (!trimmedOverride.isNullOrEmpty()) {
            val isSavedUser = userSavedKey.isNotEmpty() && trimmedOverride == userSavedKey
            val isBuiltIn = userSavedKey.isEmpty() && builtInKey.isNotEmpty() && trimmedOverride == builtInKey
            when {
                isSavedUser -> Triple(trimmedOverride, KeySource.USER, false)
                isBuiltIn -> Triple(trimmedOverride, KeySource.BUILT_IN, false)
                else -> Triple(trimmedOverride, KeySource.USER, true)
            }
        } else {
            val (resolved, src) = apiKeyManager.getGeminiKeyWithSource()
            Triple(resolved, src, false)
        }

        val snapshot = apiKeyManager.getCachedGeminiModelsSnapshot(effectiveKey)
        val activeFp = ApiKeyManager.computeKeyFingerprint(effectiveKey)
        val keyChanged = snapshot.validModels.isNotEmpty() &&
            activeFp.isNotBlank() &&
            snapshot.apiKeyFingerprint.isNotBlank() &&
            snapshot.apiKeyFingerprint != activeFp

        if (keySource == KeySource.NONE || effectiveKey.isBlank()) {
            val fallbackState = when {
                snapshot.isCorrupt -> CatalogUiState.CorruptCache
                snapshot.validModels.isNotEmpty() -> CatalogUiState.CachedFallback(
                    reason = CatalogFallbackReason.MISSING_KEY,
                    cachedAtMillis = snapshot.fetchedAtMillis,
                    isStale = snapshot.isStale,
                    keySource = KeySource.NONE
                )
                else -> CatalogUiState.MissingKey
            }
            return@withContext GeminiCatalogSyncResult(
                models = snapshot.validModels,
                catalogState = fallbackState,
                repairedSelectedModel = null,
                isUnsavedKey = false,
                showSaveKeyHint = false,
                isKeyChangedFallback = keyChanged,
                keySource = KeySource.NONE,
                isFromLiveServer = false
            )
        }

        when (val httpResult = geminiService.fetchGeminiModelsPaginated(effectiveKey, keySource) { json ->
            onPartial(apiKeyManager.parseGeminiModelsJson(json))
        }) {
            is GeminiCatalogHttpResult.Success -> {
                val parsedModels = apiKeyManager.parseGeminiModelsJson(httpResult.aggregatedModelsJson)
                if (parsedModels.isEmpty()) {
                    inMemoryLiveGeminiCatalog = emptyList()
                    inMemoryLiveKeyFingerprint = activeFp
                    if (!isUnsavedKey) {
                        apiKeyManager.saveGeminiCatalogSnapshot(httpResult.aggregatedModelsJson, effectiveKey, clock.nowMillis())
                        apiKeyManager.saveActiveWorkingModel("", ModelProvider.GEMINI)
                    }
                    return@withContext GeminiCatalogSyncResult(
                        models = emptyList(),
                        catalogState = CatalogUiState.EmptyCompatible(hasPreviousCache = false),
                        repairedSelectedModel = "",
                        isUnsavedKey = isUnsavedKey,
                        showSaveKeyHint = false,
                        isKeyChangedFallback = keyChanged,
                        keySource = keySource,
                        isFromLiveServer = true
                    )
                }

                val fetchedAt = clock.nowMillis()
                inMemoryLiveGeminiCatalog = parsedModels
                inMemoryLiveKeyFingerprint = activeFp
                sessionInvalidatedIds.clear()

                if (!isUnsavedKey) {
                    // Atomic write after all pages succeed, clears matching invalidations & prunes >24h
                    apiKeyManager.saveGeminiCatalogSnapshot(
                        aggregatedModelsJson = httpResult.aggregatedModelsJson,
                        apiKey = effectiveKey,
                        fetchedAtMillis = fetchedAt
                    )
                }

                val savedDefault = apiKeyManager.getDefaultModel(ModelProvider.GEMINI)
                val currentActive = apiKeyManager.getActiveModel(ModelProvider.GEMINI)
                val postRefreshInvalidations = if (!isUnsavedKey) {
                    apiKeyManager.getCachedGeminiModelsSnapshot(effectiveKey).invalidatedModels.keys
                } else {
                    emptySet()
                }
                val candidateToKeep = currentActive.ifBlank { savedDefault }
                val repairedActive = apiKeyManager.repairSelectedGeminiModel(
                    models = parsedModels,
                    currentSelected = candidateToKeep,
                    invalidatedIds = postRefreshInvalidations
                )

                if (repairedActive.isBlank()) {
                    if (!isUnsavedKey) {
                        apiKeyManager.saveActiveWorkingModel("", ModelProvider.GEMINI)
                    }
                    return@withContext GeminiCatalogSyncResult(
                        models = emptyList(),
                        catalogState = CatalogUiState.EmptyCompatible(hasPreviousCache = snapshot.validModels.isNotEmpty()),
                        repairedSelectedModel = "",
                        isUnsavedKey = isUnsavedKey,
                        showSaveKeyHint = false,
                        isKeyChangedFallback = false,
                        keySource = keySource,
                        isFromLiveServer = true
                    )
                }

                if (!isUnsavedKey) {
                    // Only initialize Default if the user has never chosen/migrated one yet; never overwrite an existing Default
                    if (savedDefault.isBlank()) {
                        apiKeyManager.selectUserDefaultModel(repairedActive, ModelProvider.GEMINI)
                    } else if (!repairedActive.equals(currentActive, ignoreCase = true)) {
                        apiKeyManager.saveActiveWorkingModel(repairedActive, ModelProvider.GEMINI)
                    }
                }

                GeminiCatalogSyncResult(
                    models = parsedModels,
                    catalogState = CatalogUiState.Fresh(count = parsedModels.size, fetchedAtMillis = fetchedAt),
                    repairedSelectedModel = repairedActive,
                    isUnsavedKey = isUnsavedKey,
                    showSaveKeyHint = isUnsavedKey,
                    isKeyChangedFallback = false,
                    keySource = keySource,
                    isFromLiveServer = true
                )
            }

            is GeminiCatalogHttpResult.Error -> {
                // B10: Unsaved key auth failure emits AuthError immediately without touching cache
                if (isUnsavedKey && httpResult.reason == CatalogFallbackReason.AUTH_ERROR) {
                    return@withContext GeminiCatalogSyncResult(
                        models = snapshot.validModels,
                        catalogState = CatalogUiState.AuthError(httpResult.keySource, httpResult.message),
                        repairedSelectedModel = null,
                        isUnsavedKey = true,
                        showSaveKeyHint = false,
                        isKeyChangedFallback = keyChanged,
                        keySource = httpResult.keySource,
                        isFromLiveServer = false
                    )
                }

                val fallbackState = when {
                    snapshot.isCorrupt -> CatalogUiState.CorruptCache
                    snapshot.validModels.isNotEmpty() -> {
                        val reason = if (keyChanged && httpResult.reason != CatalogFallbackReason.AUTH_ERROR) {
                            CatalogFallbackReason.KEY_CHANGED
                        } else {
                            httpResult.reason
                        }
                        CatalogUiState.CachedFallback(
                            reason = reason,
                            cachedAtMillis = snapshot.fetchedAtMillis,
                            isStale = snapshot.isStale,
                            keySource = httpResult.keySource,
                            detailMessage = httpResult.message
                        )
                    }
                    else -> when (httpResult.reason) {
                        CatalogFallbackReason.MISSING_KEY -> CatalogUiState.MissingKey
                        CatalogFallbackReason.AUTH_ERROR -> CatalogUiState.AuthError(httpResult.keySource, httpResult.message)
                        CatalogFallbackReason.OFFLINE -> CatalogUiState.Offline
                        CatalogFallbackReason.SERVER_ERROR -> CatalogUiState.ServerError(httpResult.statusCode, httpResult.message)
                        CatalogFallbackReason.EMPTY_COMPATIBLE -> CatalogUiState.EmptyCompatible(hasPreviousCache = false)
                        CatalogFallbackReason.KEY_CHANGED -> CatalogUiState.Offline
                    }
                }

                GeminiCatalogSyncResult(
                    models = snapshot.validModels,
                    catalogState = fallbackState,
                    repairedSelectedModel = null,
                    isUnsavedKey = isUnsavedKey,
                    showSaveKeyHint = false,
                    isKeyChangedFallback = keyChanged,
                    keySource = httpResult.keySource,
                    isFromLiveServer = false
                )
            }
        }
    }

    suspend fun refreshGeminiModels(apiKey: String = getGeminiApiKey()): Result<List<AiModelInfo>> {
        val syncResult = refreshGeminiModelsWithState(apiKey)
        return if (syncResult.isFromLiveServer || syncResult.models.isNotEmpty()) {
            Result.success(syncResult.models)
        } else {
            Result.failure(Exception(syncResult.catalogState.toString()))
        }
    }

    suspend fun refreshOpenRouterModels(apiKey: String = getOpenRouterApiKey()): Result<List<AiModelInfo>> {
        return withContext(ioDispatcher) {
            geminiService.fetchOpenRouterModelsFromApi(apiKey).mapCatching { json ->
                val models = apiKeyManager.parseOpenRouterModelsJson(json)
                require(org.json.JSONObject(json).has("data")) { "Invalid OpenRouter catalog" }
                apiKeyManager.saveCachedOpenRouterModels(json)
                models
            }
        }
    }

    fun getDailyUsage(provider: ModelProvider = getSelectedProvider(), modelId: String = getSelectedModel(provider)): Pair<Int, Int> =
        apiKeyManager.getDailyUsage(provider, modelId)

    suspend fun testApiKey(provider: ModelProvider, key: String, modelId: String): Result<String> {
        return geminiService.testApiKey(provider, key, modelId)
    }

    suspend fun searchWord(word: String, translationLang: String = "en"): WordDeclensionResult {
        val grammarResult = searchGrammar(word, com.example.data.model.GrammarType.NOMEN, translationLang)
        return when (grammarResult) {
            is com.example.data.model.GrammarResult.Noun -> grammarResult.declension
            is com.example.data.model.GrammarResult.Sentence -> grammarResult.declension
            is com.example.data.model.GrammarResult.NomenList -> grammarResult.declension
            is com.example.data.model.GrammarResult.Verb -> throw IllegalStateException("Erwartetes Nomen, aber Verb erhalten.")
            is com.example.data.model.GrammarResult.Adjektiv -> throw IllegalStateException("Erwartetes Nomen, aber Adjektiv erhalten.")
        }
    }

    suspend fun searchVerb(word: String, translationLang: String = "en"): com.example.data.model.VerbConjugationResult {
        val grammarResult = searchGrammar(word, com.example.data.model.GrammarType.VERB, translationLang)
        return when (grammarResult) {
            is com.example.data.model.GrammarResult.Verb -> grammarResult.conjugation
            is com.example.data.model.GrammarResult.Noun -> throw IllegalStateException("Erwartetes Verb, aber Nomen erhalten.")
            is com.example.data.model.GrammarResult.Sentence -> throw IllegalStateException("Erwartetes Verb, aber Satz erhalten.")
            is com.example.data.model.GrammarResult.NomenList -> throw IllegalStateException("Erwartetes Verb, aber Nomen erhalten.")
            is com.example.data.model.GrammarResult.Adjektiv -> throw IllegalStateException("Erwartetes Verb, aber Adjektiv erhalten.")
        }
    }

    suspend fun searchAdjektiv(word: String, translationLang: String = "en"): com.example.data.model.AdjektivResult {
        val grammarResult = searchGrammar(word, com.example.data.model.GrammarType.ADJEKTIV, translationLang)
        return when (grammarResult) {
            is com.example.data.model.GrammarResult.Adjektiv -> grammarResult.result
            else -> throw IllegalStateException("Erwartetes Adjektiv, aber anderer Typ erhalten.")
        }
    }

    private val memoryGrammarCache = java.util.concurrent.ConcurrentHashMap<String, com.example.data.model.GrammarResult>()

    private fun buildCacheKey(word: String, type: com.example.data.model.GrammarType, translationLang: String): String {
        return "${word.trim().lowercase()}|${type.displayName.lowercase()}|${translationLang.trim().lowercase()}"
    }

    private val leadingGermanArticleRegex = Regex("(?i)^(der|die|das|ein|eine|den|dem|des)\\s+")
    private val multiSpaceRegex = Regex("\\s+")

    private fun stripLeadingGermanArticle(text: String): String {
        return text.trim().replace(leadingGermanArticleRegex, "").trim()
    }

    /**
     * Checks if the searched word or sentence already exists in the active Primary record
     * (`historyDao` or `notebookRepository.loadActiveHistory()`).
     */
    private suspend fun findExistingInActivePrimaryLocked(
        query: String,
        type: com.example.data.model.GrammarType
    ): WordHistoryEntity? {
        val trimmedQuery = query.trim()
        if (trimmedQuery.isBlank()) return null

        val normalizedQuerySpaces = trimmedQuery.replace(multiSpaceRegex, " ")
        val strippedQuery = if (type == com.example.data.model.GrammarType.NOMEN) {
            stripLeadingGermanArticle(normalizedQuerySpaces)
        } else {
            normalizedQuerySpaces
        }

        val candidates = if (notebookRepository != null) {
            val activeNbId = notebookRepository.getActiveNotebookId()
            if (activeNbId.isBlank()) return null
            notebookRepository.loadNotebookHistoryFastForDisplay(activeNbId).items
        } else {
            historyDao.getAllHistoryList()
        }

        return candidates.firstOrNull { item ->
            val sameType = item.type.trim().equals(type.displayName, ignoreCase = true) ||
                com.example.data.model.GrammarType.fromString(item.type) == type
            if (!sameType) return@firstOrNull false

            val itemWord = item.word.trim().replace(multiSpaceRegex, " ")
            if (itemWord.equals(normalizedQuerySpaces, ignoreCase = true)) return@firstOrNull true

            if (type == com.example.data.model.GrammarType.NOMEN) {
                val strippedItem = stripLeadingGermanArticle(itemWord)
                if (strippedQuery.isNotBlank() && strippedItem.equals(strippedQuery, ignoreCase = true)) {
                    return@firstOrNull true
                }
                val withArticle = "${item.genderArticle.trim()} $strippedItem".trim().replace(multiSpaceRegex, " ")
                if (withArticle.equals(normalizedQuerySpaces, ignoreCase = true)) {
                    return@firstOrNull true
                }
            }
            false
        }
    }

    suspend fun searchGrammar(
        word: String,
        type: com.example.data.model.GrammarType,
        translationLang: String = "en"
    ): com.example.data.model.GrammarResult {
        return searchGrammarWithMetadata(word, type, translationLang).result
    }

    suspend fun searchGrammarWithMetadata(
        word: String,
        type: com.example.data.model.GrammarType,
        translationLang: String = "en",
        persistToStorage: Boolean = true,
        expectedNotebookId: String? = null,
        isCommitStillValid: () -> Boolean = { true }
    ): GrammarSearchOutcome = withContext(ioDispatcher) {
        val trimmedInput = word.trim()
        val startingNotebookId = expectedNotebookId ?: notebookRepository?.getActiveNotebookId()
        val shouldPersist = persistToStorage && (notebookRepository == null || !startingNotebookId.isNullOrBlank())
        val cacheKey = buildCacheKey("${startingNotebookId.orEmpty()}_$trimmedInput", type, translationLang)

        fun isWriteTargetStillValid(): Boolean {
            if (!isCommitStillValid()) return false
            val nbRepo = notebookRepository ?: return true
            val currentActiveId = nbRepo.getActiveNotebookId()
            return if (expectedNotebookId != null) {
                currentActiveId == expectedNotebookId
            } else {
                startingNotebookId == null || currentActiveId == startingNotebookId
            }
        }

        // Check active Primary record (Room / active notebook) for an existing analyzed entry when a saved notebook exists
        val localExisting = if (shouldPersist && isWriteTargetStillValid()) {
            historyMutex.withLock {
                if (!isWriteTargetStillValid()) null
                else findExistingInActivePrimaryLocked(trimmedInput, type)
            }
        } else null
        val targetLangNorm = translationLang.trim().ifBlank { "en" }
        if (localExisting != null &&
            localExisting.translationLanguage.trim().ifBlank { "en" }.equals(targetLangNorm, ignoreCase = true)
        ) {
            val rawJson = localExisting.data.ifBlank { localExisting.rawJsonResult }
            if (rawJson.isNotBlank()) {
                val parsedLocal = runCatching {
                    com.example.data.model.GrammarResult.fromJson(
                        jsonStr = rawJson,
                        fallbackType = type,
                        fallbackWord = localExisting.word
                    )
                }.getOrNull()

                if (parsedLocal != null) {
                    if (isWriteTargetStillValid()) {
                        memoryGrammarCache[cacheKey] = parsedLocal
                        memoryGrammarCache[buildCacheKey("${startingNotebookId.orEmpty()}_${localExisting.word}", type, translationLang)] = parsedLocal
                        historyMutex.withLock {
                            if (isWriteTargetStillValid()) {
                                if (notebookRepository != null && !startingNotebookId.isNullOrBlank()) {
                                    val fastItems = notebookRepository.loadNotebookHistoryFastForDisplay(startingNotebookId).items
                                    historyDao.replaceAllHistory(fastItems)
                                }
                                runCatching { recordSearchQuery(localExisting.word, type) }
                            }
                        }
                    }
                    val modelId = apiKeyManager.getSelectedModel(apiKeyManager.getSelectedProvider())
                    return@withContext GrammarSearchOutcome(
                        result = parsedLocal,
                        requestedModelId = modelId,
                        usedModelId = modelId,
                        failoverNotice = null,
                        isAutoPersisted = isWriteTargetStillValid()
                    )
                }
            }
        }

        val provider = apiKeyManager.getSelectedProvider()
        val (apiKey, keySource) = if (provider == ModelProvider.GEMINI) {
            apiKeyManager.getGeminiKeyWithSource()
        } else {
            apiKeyManager.getActiveApiKey() to KeySource.USER
        }
        val savedDefaultModel = apiKeyManager.getDefaultModel(provider)
        val savedActiveModel = apiKeyManager.getActiveModel(provider)
        var effectiveRequestedModel = savedDefaultModel.ifBlank { savedActiveModel }
        if (provider == ModelProvider.OPENROUTER) {
            val catalog = if (apiKeyManager.isOpenRouterCacheValid()) apiKeyManager.getCachedOpenRouterModels()
                else refreshOpenRouterModels(apiKey).getOrThrow()
            effectiveRequestedModel = catalog.firstOrNull { it.id == effectiveRequestedModel }?.id
                ?: catalog.firstOrNull()?.id ?: throw java.io.IOException("No verified free OpenRouter models")
        }

        val failoverNotice: FailoverSwitchNotice? = null
        var usedModelId = savedActiveModel.ifBlank { effectiveRequestedModel }
        var autoPersisted = false
        var healedInPlace = false

        val result = if (provider == ModelProvider.GEMINI) {
            val activeFp = ApiKeyManager.computeKeyFingerprint(apiKey)
            val snapshot = apiKeyManager.getCachedGeminiModelsSnapshot(apiKey)
            val keyMismatch = snapshot.validModels.isNotEmpty() &&
                activeFp.isNotBlank() &&
                snapshot.apiKeyFingerprint.isNotBlank() &&
                snapshot.apiKeyFingerprint != activeFp

            val live = inMemoryLiveGeminiCatalog
            val hasLiveForKey = live != null && activeFp.isNotBlank() && inMemoryLiveKeyFingerprint == activeFp

            // Live-first candidate sourcing; suppress cross-key cached failover until verified live fetch completes
            var failoverModels = when {
                hasLiveForKey -> live!!
                keyMismatch -> emptyList()
                else -> snapshot.validModels
            }
            if (failoverModels.isEmpty() && apiKey.isNotBlank()) {
                val coldSync = refreshGeminiModelsWithState(apiKey)
                if (coldSync.models.isNotEmpty() && (!keyMismatch || coldSync.isFromLiveServer)) {
                    failoverModels = coldSync.models
                }
            }
            if (failoverModels.isEmpty()) {
                throw GeminiExecutionException(GenerationErrorState.ModelNotFound(savedActiveModel),
                    "No compatible Gemini model in the available catalog")
            }
            val invalidatedSet = if (hasLiveForKey || (inMemoryLiveGeminiCatalog != null && inMemoryLiveKeyFingerprint == activeFp)) {
                sessionInvalidatedIds.toSet()
            } else {
                (snapshot.invalidatedModels.keys + sessionInvalidatedIds).toSet()
            }

            // Always start from saved Default unless missing from live catalog or invalidated;
            // cooldown skipping for Default is enforced inside executeGeminiWithPolicy (R2).
            val defaultMissingInCatalog = savedDefaultModel.isNotBlank() &&
                failoverModels.isNotEmpty() &&
                isDefaultModelMissingInCatalog(failoverModels, ModelProvider.GEMINI)
            val defaultInvalidated = savedDefaultModel.isNotBlank() &&
                invalidatedSet.any { it.equals(savedDefaultModel, ignoreCase = true) }

            val primaryModelForLookup = when {
                savedDefaultModel.isNotBlank() && !defaultMissingInCatalog && !defaultInvalidated ->
                    savedDefaultModel
                failoverModels.isNotEmpty() ->
                    apiKeyManager.repairSelectedGeminiModel(failoverModels, savedActiveModel, invalidatedSet)
                        .ifBlank { savedActiveModel }
                else -> savedActiveModel.ifBlank { savedDefaultModel }
            }
            effectiveRequestedModel = primaryModelForLookup

            val activeWorkingForLookup = savedActiveModel.takeIf { modelId ->
                modelId.isNotBlank() &&
                    !modelId.equals(primaryModelForLookup, ignoreCase = true) &&
                    (failoverModels.isEmpty() || failoverModels.any { it.id.equals(modelId, ignoreCase = true) })
            }

            val versionById = failoverModels.associate { it.id.lowercase() to it.version }

            val fetchOutcome = geminiService.fetchGrammarWithMetadata(
                word = word,
                type = type,
                apiKey = apiKey,
                provider = provider,
                selectedModelId = primaryModelForLookup,
                translationLang = translationLang,
                keySource = keySource,
                failoverCatalogModels = failoverModels,
                initialInvalidatedModelIds = invalidatedSet,
                onModelInvalidated = { deadModelId ->
                    sessionInvalidatedIds.add(deadModelId.lowercase())
                    apiKeyManager.markGeminiModelInvalid(deadModelId, clock.nowMillis())
                },
                lastKnownGoodModelId = apiKeyManager.getLastKnownGoodModel(apiKey),
                activeWorkingModelId = activeWorkingForLookup,
                capabilityOverrideLookup = { id ->
                    apiKeyManager.getCapabilityOverride(id, versionById[id.lowercase()].orEmpty())
                },
                onCapabilityOverrideSaved = { ov ->
                    apiKeyManager.saveCapabilityOverride(ov)
                },
                catalogVersionLookup = { id ->
                    versionById[id.lowercase()].orEmpty()
                }
            )
            usedModelId = fetchOutcome.usedModelId
            healedInPlace = fetchOutcome.healedInPlace

            if (usedModelId.isNotBlank()) {
                // Always update activeGeminiModel (✓) & LKG; NEVER overwrite user-pinned defaultGeminiModel
                if (savedDefaultModel.isNotBlank() && usedModelId.equals(savedDefaultModel, ignoreCase = true)) {
                    apiKeyManager.recordPrimaryModelSuccess(usedModelId, apiKey)
                } else {
                    apiKeyManager.recordFallbackModelSuccess(
                        modelId = usedModelId,
                        apiKey = apiKey,
                        immediatePersist = false
                    )
                }
            }
            fetchOutcome.grammarResult
        } else {
            usedModelId = effectiveRequestedModel
            geminiService.fetchGrammar(
                word = word,
                type = type,
                apiKey = apiKey,
                provider = provider,
                selectedModelId = effectiveRequestedModel,
                translationLang = translationLang
            )
        }

        // Increment daily usage on successful network lookup
        apiKeyManager.incrementDailyUsage(provider)

        val cleanResultWord = com.example.data.model.sanitizeHistoryWord(
            result.word.takeUnless { it.isBlank() || it.equals("null", ignoreCase = true) } ?: word,
            result.rawJson,
            type.displayName
        ).ifBlank { word.trim() }

        if (cleanResultWord.isBlank() ||
            cleanResultWord.equals("null", ignoreCase = true) ||
            !shouldPersist ||
            !isWriteTargetStillValid()
        ) {
            return@withContext GrammarSearchOutcome(
                result = result,
                requestedModelId = effectiveRequestedModel,
                usedModelId = usedModelId,
                failoverNotice = failoverNotice,
                isAutoPersisted = false,
                healedInPlace = healedInPlace
            )
        }

        memoryGrammarCache[cacheKey] = result
        memoryGrammarCache[buildCacheKey("${startingNotebookId.orEmpty()}_$cleanResultWord", type, translationLang)] = result

        val entity = buildEntityFromGrammarResult(
            cleanResultWord = cleanResultWord,
            result = result,
            translationLang = translationLang
        )

        historyMutex.withLock {
            // Enforce notebook isolation at actual save time: if invalidated or switched, discard without writing.
            if (isWriteTargetStillValid()) {
                val existingInPrimary = findExistingInActivePrimaryLocked(cleanResultWord, type)
                    ?: findExistingInActivePrimaryLocked(trimmedInput, type)

                if (existingInPrimary != null) {
                    val mergedExisting = existingInPrimary.copy(
                        data = entity.data.ifBlank { existingInPrimary.data },
                        rawJsonResult = entity.rawJsonResult.ifBlank { existingInPrimary.rawJsonResult },
                        meaningEnglish = entity.meaningEnglish.ifBlank { existingInPrimary.meaningEnglish },
                        gender = entity.gender.ifBlank { existingInPrimary.gender },
                        genderArticle = entity.genderArticle.ifBlank { existingInPrimary.genderArticle },
                        translationLanguage = entity.translationLanguage.ifBlank { existingInPrimary.translationLanguage },
                        manualTranslation = existingInPrimary.manualTranslation.ifBlank { entity.manualTranslation }
                    )
                    if (notebookRepository != null && !startingNotebookId.isNullOrBlank()) {
                        val (savedOk, updatedItems) = notebookRepository.appendOrUpdateItemInNotebookStrict(
                            notebookId = startingNotebookId,
                            item = mergedExisting,
                            translationEdited = false,
                            requireActiveNotebookMatch = true,
                            isCommitStillValid = isCommitStillValid
                        )
                        if (savedOk) {
                            if (updatedItems != null) {
                                historyDao.replaceAllHistory(updatedItems)
                            }
                            autoPersisted = true
                            runCatching { recordSearchQuery(existingInPrimary.word, type) }
                        } else if (isWriteTargetStillValid()) {
                            throw java.io.IOException("Could not save the search result to the notebook")
                        }
                    } else if (notebookRepository == null) {
                        historyDao.insert(mergedExisting)
                        externalHistoryStorage?.appendOrUpdateItem(mergedExisting)
                        autoPersisted = true
                        runCatching { recordSearchQuery(existingInPrimary.word, type) }
                    }
                } else {
                    val preservedManualTranslation = if (notebookRepository == null) {
                        externalHistoryStorage?.loadHistory()
                            ?.find { it.word.equals(cleanResultWord, ignoreCase = true) && it.type.equals(type.displayName, ignoreCase = true) }
                            ?.manualTranslation.orEmpty()
                    } else {
                        ""
                    }
                    val entityToSave = if (preservedManualTranslation.isNotBlank()) {
                        entity.copy(manualTranslation = preservedManualTranslation)
                    } else {
                        entity
                    }

                    if (notebookRepository != null && !startingNotebookId.isNullOrBlank()) {
                        val (savedOk, updatedItems) = notebookRepository.appendOrUpdateItemInNotebookStrict(
                            notebookId = startingNotebookId,
                            item = entityToSave,
                            translationEdited = false,
                            requireActiveNotebookMatch = true,
                            isCommitStillValid = isCommitStillValid
                        )
                        if (savedOk) {
                            if (updatedItems != null) {
                                historyDao.replaceAllHistory(updatedItems)
                            }
                            autoPersisted = true
                            runCatching { recordSearchQuery(cleanResultWord, type) }
                        } else if (isWriteTargetStillValid()) {
                            throw java.io.IOException("Could not save the search result to the notebook")
                        }
                    } else if (notebookRepository == null) {
                        val insertedId = historyDao.insert(entityToSave)
                        externalHistoryStorage?.appendIfAbsent(entityToSave.copy(id = insertedId))
                        autoPersisted = true
                        runCatching { recordSearchQuery(cleanResultWord, type) }
                    }
                }
            }
        }

        return@withContext GrammarSearchOutcome(
            result = result,
            requestedModelId = effectiveRequestedModel,
            usedModelId = usedModelId,
            failoverNotice = failoverNotice,
            isAutoPersisted = autoPersisted,
            healedInPlace = healedInPlace
        )
    }

    private fun buildEntityFromGrammarResult(
        cleanResultWord: String,
        result: com.example.data.model.GrammarResult,
        translationLang: String,
        manualTranslation: String = ""
    ): WordHistoryEntity {
        return when (result) {
            is com.example.data.model.GrammarResult.Noun -> {
                val declension = result.declension
                WordHistoryEntity(
                    word = cleanResultWord,
                    type = com.example.data.model.GrammarType.NOMEN.displayName,
                    data = declension.rawJson,
                    gender = declension.gender.takeUnless { it.equals("null", ignoreCase = true) }.orEmpty(),
                    genderArticle = declension.genderArticle.takeUnless { it.equals("null", ignoreCase = true) }.orEmpty(),
                    meaningEnglish = declension.meaningEnglish.takeUnless { it.equals("null", ignoreCase = true) }.orEmpty(),
                    rawJsonResult = declension.rawJson,
                    timestamp = System.currentTimeMillis(),
                    translationLanguage = translationLang,
                    manualTranslation = manualTranslation
                )
            }
            is com.example.data.model.GrammarResult.Verb -> {
                val conjugation = result.conjugation
                WordHistoryEntity(
                    word = cleanResultWord,
                    type = com.example.data.model.GrammarType.VERB.displayName,
                    data = conjugation.rawJson,
                    gender = conjugation.hilfsverb.takeUnless { it.equals("null", ignoreCase = true) }.orEmpty(),
                    genderArticle = conjugation.partizip2.takeUnless { it.equals("null", ignoreCase = true) }.orEmpty(),
                    meaningEnglish = conjugation.meaningEnglish.takeUnless { it.equals("null", ignoreCase = true) }.orEmpty(),
                    rawJsonResult = conjugation.rawJson,
                    timestamp = System.currentTimeMillis(),
                    translationLanguage = translationLang,
                    manualTranslation = manualTranslation
                )
            }
            is com.example.data.model.GrammarResult.Sentence -> {
                val declension = result.declension.withResolvedSentenceExamples()
                WordHistoryEntity(
                    word = cleanResultWord,
                    type = com.example.data.model.GrammarType.SENTENCE.displayName,
                    data = declension.rawJson,
                    gender = "–",
                    genderArticle = "",
                    meaningEnglish = declension.meaningEnglish.takeUnless { it.equals("null", ignoreCase = true) }.orEmpty(),
                    rawJsonResult = declension.rawJson,
                    timestamp = System.currentTimeMillis(),
                    translationLanguage = translationLang,
                    manualTranslation = manualTranslation
                )
            }
            is com.example.data.model.GrammarResult.NomenList -> {
                val declension = result.declension.withResolvedWordExamples()
                val isMultiple = com.example.data.model.isMultipleWordsInput(declension.word)
                WordHistoryEntity(
                    word = cleanResultWord,
                    type = com.example.data.model.GrammarType.NOMEN_LIST.displayName,
                    data = declension.rawJson,
                    gender = if (isMultiple) "Wörter" else "Wort",
                    genderArticle = "",
                    meaningEnglish = declension.meaningEnglish.takeUnless { it.equals("null", ignoreCase = true) }.orEmpty(),
                    rawJsonResult = declension.rawJson,
                    timestamp = System.currentTimeMillis(),
                    translationLanguage = translationLang,
                    manualTranslation = manualTranslation
                )
            }
            is com.example.data.model.GrammarResult.Adjektiv -> {
                val adj = result.result
                WordHistoryEntity(
                    word = cleanResultWord,
                    type = com.example.data.model.GrammarType.ADJEKTIV.displayName,
                    data = adj.rawJson,
                    gender = "Adjektiv",
                    genderArticle = "",
                    meaningEnglish = adj.meaningEnglish.takeUnless { it.equals("null", ignoreCase = true) }.orEmpty(),
                    rawJsonResult = adj.rawJson,
                    timestamp = System.currentTimeMillis(),
                    translationLanguage = translationLang,
                    manualTranslation = manualTranslation
                )
            }
        }
    }

    /**
     * Persists a temporarily held first search result once into the newly created active notebook.
     */
    suspend fun persistHeldSearchResult(
        query: String,
        outcome: GrammarSearchOutcome,
        translationLang: String,
        manualTranslation: String = "",
        isCommitStillValid: () -> Boolean = { true }
    ): Boolean = withContext(ioDispatcher) {
        val result = outcome.result
        val cleanResultWord = com.example.data.model.sanitizeHistoryWord(
            result.word.takeUnless { it.isBlank() || it.equals("null", ignoreCase = true) } ?: query,
            result.rawJson,
            result.type.displayName
        ).ifBlank { query.trim() }
        if (cleanResultWord.isBlank() || cleanResultWord.equals("null", ignoreCase = true)) {
            return@withContext false
        }
        val targetNotebookId = notebookRepository?.getActiveNotebookId()?.takeIf { it.isNotBlank() }
            ?: return@withContext false

        val entity = buildEntityFromGrammarResult(
            cleanResultWord = cleanResultWord,
            result = result,
            translationLang = translationLang,
            manualTranslation = manualTranslation.trim()
        )

        historyMutex.withLock {
            if (!isCommitStillValid()) return@withContext false
            val (savedOk, updatedItems) = notebookRepository.appendOrUpdateItemInNotebookStrict(
                notebookId = targetNotebookId,
                item = entity,
                translationEdited = false,
                requireActiveNotebookMatch = true,
                isCommitStillValid = isCommitStillValid
            )
            if (!savedOk) return@withContext false
            if (updatedItems != null) {
                historyDao.replaceAllHistory(updatedItems)
            }
            runCatching { recordSearchQuery(cleanResultWord, result.type) }
            memoryGrammarCache[buildCacheKey("${targetNotebookId}_$cleanResultWord", result.type, translationLang)] = result
        }
        true
    }

    /**
     * Synchronizes persistent notebook history / external history with Room database.
     * Uses verified fast Primary storage on startup without blocking on backup scans or SAF.
     */
    suspend fun syncHistoryOnStartup(): com.example.data.notebook.PrimaryHistoryDisplayResult? = withContext(Dispatchers.IO) {
        historyMutex.withLock {
            runCatching { historyDao.deleteCorruptedNullEntries() }

            val rawRoomItems = runCatching { historyDao.getAllHistoryList() }.getOrElse { emptyList() }
            val roomItems = rawRoomItems.mapNotNull { item ->
                val sanitized = com.example.data.model.sanitizeHistoryWord(item.word, item.data.ifBlank { item.rawJsonResult }, item.type)
                if (sanitized.isBlank() || sanitized.equals("null", ignoreCase = true)) null
                else {
                    var repaired = item
                    if (sanitized != item.word) repaired = repaired.copy(word = sanitized)
                    if (repaired.genderArticle.equals("null", ignoreCase = true)) repaired = repaired.copy(genderArticle = "")
                    if (repaired.gender.equals("null", ignoreCase = true)) repaired = repaired.copy(gender = "")
                    repaired
                }
            }

            if (notebookRepository != null) {
                val activeId = notebookRepository.getActiveNotebookId()
                if (activeId.isBlank()) {
                    if (rawRoomItems.isNotEmpty()) {
                        runCatching { historyDao.clearAll() }
                    }
                    return@withContext null
                }
                val fastResult = notebookRepository.loadNotebookHistoryFastForDisplay(activeId)
                val notebookItems = fastResult.items.mapNotNull { item ->
                    val sanitized = com.example.data.model.sanitizeHistoryWord(item.word, item.data.ifBlank { item.rawJsonResult }, item.type)
                    if (sanitized.isBlank() || sanitized.equals("null", ignoreCase = true)) null
                    else {
                        var repaired = item
                        if (sanitized != item.word) repaired = repaired.copy(word = sanitized)
                        if (repaired.genderArticle.equals("null", ignoreCase = true)) repaired = repaired.copy(genderArticle = "")
                        if (repaired.gender.equals("null", ignoreCase = true)) repaired = repaired.copy(gender = "")
                        repaired
                    }
                }

                if (!areRoomAndNotebookHistoriesEquivalent(rawRoomItems, notebookItems)) {
                    historyDao.replaceAllHistory(notebookItems)
                }
                launchPrewarmAsync(notebookItems)
                return@withContext fastResult.copy(items = notebookItems)
            }

            val storage = externalHistoryStorage ?: return@withLock null
            val rawExternalItems = storage.loadHistory()
            val externalItems = rawExternalItems.mapNotNull { item ->
                val sanitized = com.example.data.model.sanitizeHistoryWord(item.word, item.data.ifBlank { item.rawJsonResult }, item.type)
                if (sanitized.isBlank() || sanitized.equals("null", ignoreCase = true)) null
                else if (sanitized != item.word) item.copy(word = sanitized)
                else item
            }

            if (externalItems.isNotEmpty() && roomItems.isEmpty()) {
                runCatching { historyDao.replaceAllHistory(externalItems) }
                withContext(Dispatchers.Default) {
                    com.example.ui.components.HistoryQuickDetailsCache.prewarm(externalItems)
                }
            } else if (roomItems.isNotEmpty() && externalItems.isEmpty()) {
                storage.saveHistory(roomItems)
                withContext(Dispatchers.Default) {
                    com.example.ui.components.HistoryQuickDetailsCache.prewarm(roomItems)
                }
            } else if (externalItems.isNotEmpty() || roomItems.isNotEmpty()) {
                val merged = mergeHistoryLists(externalItems, roomItems)
                if (!areHistoryListsSynced(roomItems, merged)) {
                    runCatching { historyDao.replaceAllHistory(merged) }
                }
                if (!areHistoryListsSynced(externalItems, merged)) {
                    storage.saveHistory(merged)
                }
                withContext(Dispatchers.Default) {
                    com.example.ui.components.HistoryQuickDetailsCache.prewarm(merged)
                }
            }
            null
        }
    }

    private fun areHistoryListsSynced(
        first: List<WordHistoryEntity>,
        second: List<WordHistoryEntity>
    ): Boolean {
        if (first.size != second.size) return false
        for (i in first.indices) {
            val a = first[i]
            val b = second[i]
            if (!a.word.equals(b.word, ignoreCase = false) ||
                !a.type.equals(b.type, ignoreCase = false) ||
                a.timestamp != b.timestamp ||
                a.manualTranslation != b.manualTranslation ||
                a.meaningEnglish != b.meaningEnglish
            ) {
                return false
            }
        }
        return true
    }

    private fun mergeHistoryLists(
        primary: List<WordHistoryEntity>,
        secondary: List<WordHistoryEntity>
    ): List<WordHistoryEntity> {
        val keyMap = mutableMapOf<String, WordHistoryEntity>()

        for (item in primary) {
            val key = "${item.word.trim().lowercase()}_${item.type.trim().lowercase()}"
            keyMap[key] = item
        }

        for (item in secondary) {
            val key = "${item.word.trim().lowercase()}_${item.type.trim().lowercase()}"
            val existing = keyMap[key]
            if (existing == null) {
                keyMap[key] = item
            } else {
                // If one has a non-empty manualTranslation, preserve it!
                val manual = when {
                    existing.manualTranslation.isNotBlank() -> existing.manualTranslation
                    item.manualTranslation.isNotBlank() -> item.manualTranslation
                    else -> ""
                }
                val base = if (item.timestamp > existing.timestamp) item else existing
                val merged = base.copy(
                    manualTranslation = manual,
                    data = base.data.ifBlank { existing.data }.ifBlank { item.data },
                    rawJsonResult = base.rawJsonResult.ifBlank { existing.rawJsonResult }.ifBlank { item.rawJsonResult }
                )
                keyMap[key] = merged
            }
        }

        return keyMap.values.sortedByDescending { it.timestamp }
    }

    private fun launchPrewarmAsync(items: List<WordHistoryEntity>) {
        prewarmJob?.cancel()
        if (items.isEmpty()) return
        prewarmJob = prewarmScope.launch {
            com.example.ui.components.HistoryQuickDetailsCache.prewarm(items)
        }
    }

    private fun areRoomAndNotebookHistoriesEquivalent(
        roomItems: List<WordHistoryEntity>,
        notebookItems: List<WordHistoryEntity>
    ): Boolean {
        if (roomItems.size != notebookItems.size) return false
        if (roomItems.isEmpty()) return true
        val comparator = compareByDescending<WordHistoryEntity> { it.timestamp }
            .thenBy { it.word.trim().lowercase() }
            .thenBy { it.type.trim().lowercase() }
        val sortedRoom = roomItems.sortedWith(comparator)
        val sortedNotebook = notebookItems.sortedWith(comparator)
        for (i in sortedRoom.indices) {
            val a = sortedRoom[i]
            val b = sortedNotebook[i]
            if (a.word != b.word ||
                a.type != b.type ||
                a.data != b.data ||
                a.timestamp != b.timestamp ||
                a.gender != b.gender ||
                a.genderArticle != b.genderArticle ||
                a.meaningEnglish != b.meaningEnglish ||
                a.rawJsonResult != b.rawJsonResult ||
                a.translationLanguage != b.translationLanguage ||
                a.manualTranslation != b.manualTranslation
            ) {
                return false
            }
        }
        return true
    }

    suspend fun clearRoomHistoryOnSwitch() = withContext(ioDispatcher) {
        historyMutex.withLock {
            memoryGrammarCache.clear()
            prewarmJob?.cancel()
            historyDao.clearAll()
        }
    }

    suspend fun reloadRoomWithItems(items: List<WordHistoryEntity>) = withContext(ioDispatcher) {
        historyMutex.withLock {
            memoryGrammarCache.clear()
            historyDao.replaceAllHistory(items)
        }
        launchPrewarmAsync(items)
    }

    suspend fun getGrammarFromHistory(entity: WordHistoryEntity): com.example.data.model.GrammarResult = withContext(Dispatchers.Default) {
        val json = if (entity.data.isNotBlank()) entity.data else entity.rawJsonResult
        val type = com.example.data.model.GrammarType.fromString(entity.type)
        try {
            com.example.data.model.GrammarResult.fromJson(json, fallbackType = type, fallbackWord = entity.word)
        } catch (e: Exception) {
            searchGrammar(entity.word, type)
        }
    }

    suspend fun getWordFromHistory(entity: WordHistoryEntity): WordDeclensionResult {
        val result = getGrammarFromHistory(entity)
        return when (result) {
            is com.example.data.model.GrammarResult.Noun -> result.declension
            is com.example.data.model.GrammarResult.Sentence -> result.declension
            is com.example.data.model.GrammarResult.NomenList -> result.declension
            is com.example.data.model.GrammarResult.Verb -> throw IllegalStateException("Eintrag ist ein Verb")
            is com.example.data.model.GrammarResult.Adjektiv -> throw IllegalStateException("Eintrag ist ein Adjektiv")
        }
    }

    /**
     * Single-Item Deletion: deletes that specific entry from BOTH Primary Storage and Backup Storage.
     */
    suspend fun deleteHistoryItem(
        id: Long,
        expectedNotebookId: String? = null
    ) = withContext(Dispatchers.IO) {
        historyMutex.withLock {
            if (notebookRepository != null) {
                val activeId = notebookRepository.getActiveNotebookId()
                if (activeId.isBlank()) return@withLock
                if (!expectedNotebookId.isNullOrBlank() && activeId != expectedNotebookId) return@withLock
                val entity = runCatching { historyDao.findById(id) }.getOrNull()
                    ?: notebookRepository.loadNotebookHistoryFastForDisplay(activeId).items.find { it.id == id }
                if (entity != null) {
                    val segment = "_${entity.word.trim().lowercase()}|${entity.type.trim().lowercase()}|"
                    val prefix = "${entity.word.trim().lowercase()}|${entity.type.trim().lowercase()}|"
                    memoryGrammarCache.keys.removeIf { it.startsWith(prefix) || it.contains(segment) }
                    check(
                        notebookRepository.deleteItemInActiveHistory(
                            id = id,
                            word = entity.word,
                            type = entity.type,
                            expectedNotebookId = activeId
                        )
                    )
                    historyDao.replaceAllHistory(notebookRepository.loadNotebookHistoryFastForDisplay(activeId).items)
                }
                return@withLock
            }
            val entity = runCatching { historyDao.findById(id) }.getOrNull()
            if (entity != null) {
                val segment = "_${entity.word.trim().lowercase()}|${entity.type.trim().lowercase()}|"
                val prefix = "${entity.word.trim().lowercase()}|${entity.type.trim().lowercase()}|"
                memoryGrammarCache.keys.removeIf { it.startsWith(prefix) || it.contains(segment) }
                runCatching { historyDao.deleteByWordAndType(entity.word, entity.type) }
            }
            runCatching { historyDao.deleteById(id) }
            externalHistoryStorage?.deleteItem(id, entity?.word, entity?.type)
        }
    }

    /**
     * Clear All History Button ("Delete Entire History"):
     * - Deletes all entries from the Primary Storage ONLY.
     * - Does NOT delete or clear anything from the Backup Storage (Backup Storage retains all entries untouched).
     */
    suspend fun clearAllHistory() = withContext(Dispatchers.IO) {
        historyMutex.withLock {
            memoryGrammarCache.clear()
            if (notebookRepository != null) {
                if (notebookRepository.getActiveNotebookId().isNotBlank()) {
                    check(notebookRepository.clearActiveHistory())
                }
                clearAllSearchQueries()
                historyDao.clearAll()
            } else {
                historyDao.clearAll()
                externalHistoryStorage?.clearHistory()
            }
        }
    }

    suspend fun clearHistoryByType(type: com.example.data.model.GrammarType) = withContext(Dispatchers.IO) {
        historyMutex.withLock {
            val typeSegment = "|${type.displayName.lowercase()}|"
            memoryGrammarCache.keys.removeIf { it.contains(typeSegment) }
            runCatching { historyDao.clearByType(type.displayName) }
            val remaining = runCatching { historyDao.getAllHistoryList() }.getOrElse { emptyList() }
            if (notebookRepository != null) {
                if (notebookRepository.getActiveNotebookId().isNotBlank()) {
                    notebookRepository.saveActiveHistoryPrimaryOnly(remaining)
                }
            } else {
                externalHistoryStorage?.saveHistory(remaining)
            }
        }
    }

    fun hasHistoryFolder(): Boolean {
        return externalHistoryStorage?.hasFolderUri() == true
    }

    fun getHistoryFolderName(): String {
        return externalHistoryStorage?.getFolderName() ?: "Kein Ordner ausgewählt"
    }

    suspend fun onFolderSelected(uri: android.net.Uri): Int = withContext(Dispatchers.IO) {
        val storage = externalHistoryStorage ?: return@withContext 0
        storage.saveFolderUri(uri)
        // Automatically import history from history.json if it exists in the selected folder
        syncHistoryOnStartup()
        runCatching { historyDao.getAllHistoryList().size }.getOrDefault(0)
    }

    suspend fun importHistoryFromFile(fileUri: android.net.Uri, replace: Boolean): Int = withContext(Dispatchers.IO) {
        val storage = externalHistoryStorage ?: return@withContext 0
        val importedItems = storage.readHistoryFromUri(fileUri)
        if (importedItems.isEmpty()) return@withContext 0

        val updatedList = historyMutex.withLock {
            val currentNotebookItems = notebookRepository?.loadActiveHistory()
                ?: runCatching { historyDao.getAllHistoryList() }.getOrElse { emptyList() }
            val list = if (replace) {
                notebookRepository?.mergeImportedHistory(importedItems) ?: importedItems
            } else {
                // Merge cumulatively into active notebook preserving existing positions/timestamps
                notebookRepository?.mergeItemsCumulatively(currentNotebookItems, importedItems) ?: run {
                    val currentKeyMap = currentNotebookItems.associateBy { "${it.word.trim().lowercase()}_${it.type.trim().lowercase()}" }.toMutableMap()
                    for (item in importedItems) {
                        val key = "${item.word.trim().lowercase()}_${item.type.trim().lowercase()}"
                        if (!currentKeyMap.containsKey(key)) {
                            currentKeyMap[key] = item
                        }
                    }
                    currentKeyMap.values.sortedByDescending { it.timestamp }
                }
            }

            // Save strictly to the active notebook and cumulatively sync backups
            if (notebookRepository?.saveActiveHistory(list, triggerBackup = true) == false) {
                return@withContext 0
            }

            // Reload Room with active notebook items only
            runCatching { historyDao.replaceAllHistory(list) }

            // Cumulatively merge into external backup storage without losing older backup items
            if (notebookRepository == null) storage.mergeHistoryCumulatively(list)
            list
        }

        withContext(Dispatchers.Default) {
            com.example.ui.components.HistoryQuickDetailsCache.prewarm(updatedList)
        }
        importedItems.size
    }

    suspend fun updateManualTranslation(
        word: String,
        manualTranslation: String,
        type: String? = null,
        grammarResult: com.example.data.model.GrammarResult? = null,
        expectedNotebookId: String? = null,
        isCommitStillValid: () -> Boolean = { true }
    ) = withContext(Dispatchers.IO) {
        val cleanManual = manualTranslation.trim()
        val cleanWord = com.example.data.model.sanitizeHistoryWord(word, null, type).ifBlank { word.trim() }
        if (cleanWord.isBlank() || cleanWord.equals("null", ignoreCase = true)) return@withContext
        val nbRepo = notebookRepository
        val startingNotebookId = if (nbRepo != null) {
            val activeId = nbRepo.getActiveNotebookId()
            if (activeId.isBlank()) return@withContext
            if (!expectedNotebookId.isNullOrBlank() && activeId != expectedNotebookId) return@withContext
            expectedNotebookId ?: activeId
        } else null

        val resolvedType = type?.trim()?.ifBlank { null } ?: when (grammarResult) {
            is com.example.data.model.GrammarResult.Noun -> com.example.data.model.GrammarType.NOMEN.displayName
            is com.example.data.model.GrammarResult.Verb -> com.example.data.model.GrammarType.VERB.displayName
            is com.example.data.model.GrammarResult.Adjektiv -> com.example.data.model.GrammarType.ADJEKTIV.displayName
            is com.example.data.model.GrammarResult.Sentence -> com.example.data.model.GrammarType.SENTENCE.displayName
            is com.example.data.model.GrammarResult.NomenList -> com.example.data.model.GrammarType.NOMEN_LIST.displayName
            null -> null
        }

        historyMutex.withLock {
            if (!isCommitStillValid()) return@withContext
            if (nbRepo != null && nbRepo.getActiveNotebookId() != startingNotebookId) return@withContext

            if (!resolvedType.isNullOrBlank()) {
                runCatching { historyDao.updateManualTranslationByWordAndType(cleanWord, resolvedType, cleanManual) }
            } else {
                // Strictly check if only one type exists to prevent polluting different parts of speech
                val matches = runCatching { historyDao.getAllHistoryList() }.getOrElse { emptyList() }
                    .filter { it.word.equals(cleanWord, ignoreCase = true) }
                if (matches.size == 1) {
                    runCatching { historyDao.updateManualTranslationByWordAndType(cleanWord, matches[0].type, cleanManual) }
                }
            }

            var updated = if (!resolvedType.isNullOrBlank()) {
                runCatching { historyDao.findByWordAndType(cleanWord, resolvedType) }.getOrNull()
                    ?: nbRepo?.let { repo ->
                        repo.loadNotebookHistoryFastForDisplay(startingNotebookId!!).items.find {
                            it.word.trim().equals(cleanWord, ignoreCase = true) &&
                                it.type.trim().equals(resolvedType, ignoreCase = true)
                        }
                    }
            } else {
                val matches = runCatching { historyDao.getAllHistoryList() }.getOrElse { emptyList() }
                    .filter { it.word.trim().equals(cleanWord, ignoreCase = true) }
                if (matches.size == 1) matches[0] else null
            }

            // If not in database yet, create and insert it so the user's manual translation is permanently saved
            if (updated == null && grammarResult != null) {
                val rawGrWord = grammarResult.word.takeUnless { it.isBlank() || it.equals("null", ignoreCase = true) } ?: cleanWord
                val grWord = com.example.data.model.sanitizeHistoryWord(rawGrWord, grammarResult.rawJson, type).ifBlank { cleanWord }
                if (grWord.isNotBlank() && !grWord.equals("null", ignoreCase = true)) {
                    val entity = when (grammarResult) {
                        is com.example.data.model.GrammarResult.Noun -> {
                            val declension = grammarResult.declension
                            WordHistoryEntity(
                                word = grWord,
                                type = com.example.data.model.GrammarType.NOMEN.displayName,
                                data = declension.rawJson,
                                gender = declension.gender.takeUnless { it.equals("null", ignoreCase = true) }.orEmpty(),
                                genderArticle = declension.genderArticle.takeUnless { it.equals("null", ignoreCase = true) }.orEmpty(),
                                meaningEnglish = declension.meaningEnglish.takeUnless { it.equals("null", ignoreCase = true) }.orEmpty(),
                                rawJsonResult = declension.rawJson,
                                timestamp = System.currentTimeMillis(),
                                manualTranslation = cleanManual
                            )
                        }
                        is com.example.data.model.GrammarResult.Verb -> {
                            val conjugation = grammarResult.conjugation
                            WordHistoryEntity(
                                word = grWord,
                                type = com.example.data.model.GrammarType.VERB.displayName,
                                data = conjugation.rawJson,
                                gender = conjugation.hilfsverb.takeUnless { it.equals("null", ignoreCase = true) }.orEmpty(),
                                genderArticle = conjugation.partizip2.takeUnless { it.equals("null", ignoreCase = true) }.orEmpty(),
                                meaningEnglish = conjugation.meaningEnglish.takeUnless { it.equals("null", ignoreCase = true) }.orEmpty(),
                                rawJsonResult = conjugation.rawJson,
                                timestamp = System.currentTimeMillis(),
                                manualTranslation = cleanManual
                            )
                        }
                        is com.example.data.model.GrammarResult.Sentence -> {
                            val declension = grammarResult.declension
                            WordHistoryEntity(
                                word = grWord,
                                type = com.example.data.model.GrammarType.SENTENCE.displayName,
                                data = declension.rawJson,
                                gender = "–",
                                genderArticle = "",
                                meaningEnglish = declension.meaningEnglish.takeUnless { it.equals("null", ignoreCase = true) }.orEmpty(),
                                rawJsonResult = declension.rawJson,
                                timestamp = System.currentTimeMillis(),
                                manualTranslation = cleanManual
                            )
                        }
                        is com.example.data.model.GrammarResult.NomenList -> {
                            val declension = grammarResult.declension
                            WordHistoryEntity(
                                word = grWord,
                                type = com.example.data.model.GrammarType.NOMEN_LIST.displayName,
                                data = declension.rawJson,
                                gender = if (com.example.data.model.isMultipleWordsInput(declension.word)) "Wörter" else "Wort",
                                genderArticle = "",
                                meaningEnglish = declension.meaningEnglish.takeUnless { it.equals("null", ignoreCase = true) }.orEmpty(),
                                rawJsonResult = declension.rawJson,
                                timestamp = System.currentTimeMillis(),
                                manualTranslation = cleanManual
                            )
                        }
                        is com.example.data.model.GrammarResult.Adjektiv -> {
                            val adj = grammarResult.result
                            WordHistoryEntity(
                                word = grWord,
                                type = com.example.data.model.GrammarType.ADJEKTIV.displayName,
                                data = adj.rawJson,
                                gender = "Adjektiv",
                                genderArticle = "",
                                meaningEnglish = adj.meaningEnglish.takeUnless { it.equals("null", ignoreCase = true) }.orEmpty(),
                                rawJsonResult = adj.rawJson,
                                timestamp = System.currentTimeMillis(),
                                manualTranslation = cleanManual
                            )
                        }
                    }
                    val id = runCatching { historyDao.insert(entity) }.getOrDefault(0L)
                    updated = entity.copy(id = id)
                }
            }

            if (updated != null) {
                val finalEntity = updated.copy(manualTranslation = cleanManual)
                if (nbRepo != null && !startingNotebookId.isNullOrBlank()) {
                    val (savedOk, _) = nbRepo.appendOrUpdateItemInNotebookStrict(
                        notebookId = startingNotebookId,
                        item = finalEntity,
                        translationEdited = true,
                        requireActiveNotebookMatch = true,
                        isCommitStillValid = isCommitStillValid
                    )
                    if (savedOk) {
                        val existingInRoom = runCatching {
                            historyDao.findByWordAndType(finalEntity.word, finalEntity.type)
                        }.getOrNull()
                        if (existingInRoom == null) {
                            runCatching { historyDao.insert(finalEntity) }
                        } else if (existingInRoom.manualTranslation != cleanManual) {
                            runCatching {
                                historyDao.updateManualTranslationByWordAndType(
                                    existingInRoom.word,
                                    existingInRoom.type,
                                    cleanManual
                                )
                            }
                        }
                    }
                } else if (nbRepo == null) {
                    historyDao.insert(finalEntity)
                    externalHistoryStorage?.appendOrUpdateItem(finalEntity)
                }
            }
        }
    }

    suspend fun getLiveRoomHistory(): List<WordHistoryEntity> = withContext(ioDispatcher) {
        historyMutex.withLock {
            runCatching { historyDao.getAllHistoryList() }.getOrElse { emptyList() }
        }
    }

    suspend fun replaceRoomHistory(items: List<WordHistoryEntity>) = withContext(ioDispatcher) {
        historyMutex.withLock {
            memoryGrammarCache.clear()
            historyDao.replaceAllHistory(items)
        }
        withContext(Dispatchers.Default) {
            com.example.ui.components.HistoryQuickDetailsCache.prewarm(items)
        }
    }
}
