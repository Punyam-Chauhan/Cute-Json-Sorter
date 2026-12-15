package com.beautifuljsonsorter.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.beautifuljsonsorter.data.model.AccentColorPreset
import com.beautifuljsonsorter.data.model.AppSettings
import com.beautifuljsonsorter.data.model.CardRoleConfig
import com.beautifuljsonsorter.data.model.CustomClubRule
import com.beautifuljsonsorter.data.model.DatasetSummary
import com.beautifuljsonsorter.data.model.FieldFilter
import com.beautifuljsonsorter.data.model.FilterOperator
import com.beautifuljsonsorter.data.model.ParsedDataset
import com.beautifuljsonsorter.data.model.PrivateImageServerConfig
import com.beautifuljsonsorter.data.model.QuerySpec
import com.beautifuljsonsorter.data.model.SavedDatasetState
import com.beautifuljsonsorter.data.model.SortDirection
import com.beautifuljsonsorter.data.model.SortRule
import com.beautifuljsonsorter.data.model.ThemeMode
import com.beautifuljsonsorter.data.model.ViewLayoutMode
import com.beautifuljsonsorter.data.repository.DatasetRepository
import com.beautifuljsonsorter.data.repository.SettingsRepository
import com.beautifuljsonsorter.domain.export.DatasetExporter
import com.beautifuljsonsorter.domain.export.ExportFormat
import com.beautifuljsonsorter.domain.image.ImageUrlResolver
import com.beautifuljsonsorter.domain.json.JsonValueUtils.asRawString
import com.beautifuljsonsorter.domain.sort.DatasetAnalytics
import com.beautifuljsonsorter.domain.sort.DatasetCombiner
import com.beautifuljsonsorter.domain.sort.DatasetInsights
import com.beautifuljsonsorter.domain.sort.MergeConfig
import com.beautifuljsonsorter.domain.sort.ProcessedRecords
import com.beautifuljsonsorter.domain.sort.RecordSorterAndFilter
import com.beautifuljsonsorter.network.ImageTestResult
import com.beautifuljsonsorter.network.PrivateImageNetworkClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class SampleDatasetType(val assetPath: String, val fileName: String, val title: String, val subtitle: String) {
    STUDENTS_DIRECTORY(
        assetPath = "samples/sample_students_directory.json",
        fileName = "sample_students_directory.json",
        title = "Students Directory",
        subtitle = "ID-keyed profile map with contact details, nulls, and private image URLs"
    ),
    FEE_RECEIPTS(
        assetPath = "samples/sample_fee_receipts.json",
        fileName = "sample_fee_receipts.json",
        title = "Semester Fee Receipts",
        subtitle = "Multi-semester records with dates, comma numbers, and itemized fees"
    )
}

data class ImageTestUiState(
    val isTesting: Boolean = false,
    val result: ImageTestResult? = null
)

class MainViewModel(
    private val datasetRepository: DatasetRepository,
    private val settingsRepository: SettingsRepository,
    private val networkClient: PrivateImageNetworkClient
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val datasetSummaries: StateFlow<List<DatasetSummary>> = datasetRepository.summaries

    private val _openDatasetIds = MutableStateFlow<List<String>>(emptyList())
    val openDatasetIds: StateFlow<List<String>> = _openDatasetIds.asStateFlow()

    val openDatasetSummaries: StateFlow<List<DatasetSummary>> = combine(
        datasetSummaries,
        _openDatasetIds
    ) { allSummaries, openIds ->
        val byId = allSummaries.associateBy { it.id }
        openIds.mapNotNull { byId[it] }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val parsedDatasetCache = LinkedHashMap<String, ParsedDataset>(4, 0.75f, true)

    private val _activeDataset = MutableStateFlow<ParsedDataset?>(null)
    val activeDataset: StateFlow<ParsedDataset?> = _activeDataset.asStateFlow()

    private val _cardRoles = MutableStateFlow(CardRoleConfig())
    val cardRoles: StateFlow<CardRoleConfig> = _cardRoles.asStateFlow()

    private val _querySpec = MutableStateFlow(QuerySpec())
    val querySpec: StateFlow<QuerySpec> = _querySpec.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _dismissedServerBanner = MutableStateFlow(false)
    val dismissedServerBanner: StateFlow<Boolean> = _dismissedServerBanner.asStateFlow()

    private val _imageTestState = MutableStateFlow(ImageTestUiState())
    val imageTestState: StateFlow<ImageTestUiState> = _imageTestState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private data class ProcessInputs(
        val dataset: ParsedDataset?,
        val query: QuerySpec,
        val roles: CardRoleConfig,
        val appSettings: AppSettings
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val processedRecords: StateFlow<ProcessedRecords> = combine(
        _activeDataset,
        _querySpec,
        _cardRoles,
        settings
    ) { dataset, query, roles, currentSettings ->
        ProcessInputs(dataset, query, roles, currentSettings)
    }
        .mapLatest { (dataset, query, roles, currentSettings) ->
            if (dataset == null) {
                ProcessedRecords(emptyList(), emptyList(), 0, 0)
            } else {
                RecordSorterAndFilter.process(
                    records = dataset.records,
                    fields = dataset.fields,
                    query = query,
                    imageField = roles.imageField,
                    highlightField = roles.highlightField,
                    titleField = roles.titleField,
                    autoClubObvious = currentSettings.autoClubObvious,
                    customClubRules = currentSettings.customClubRules
                )
            }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            ProcessedRecords(emptyList(), emptyList(), 0, 0)
        )

    val datasetInsights: StateFlow<DatasetInsights?> = combine(
        _activeDataset,
        _cardRoles,
        settings
    ) { dataset, roles, currentSettings ->
        if (dataset == null) {
            null
        } else {
            DatasetAnalytics.computeInsights(
                records = dataset.records,
                fields = dataset.fields,
                roles = roles,
                totalDatasetCount = dataset.records.size,
                emptyDatasetCount = dataset.emptyRecordCount,
                autoClubObvious = currentSettings.autoClubObvious,
                customClubRules = currentSettings.customClubRules
            )
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val filteredInsights: StateFlow<DatasetInsights?> = combine(
        _activeDataset,
        processedRecords,
        _cardRoles,
        settings
    ) { dataset, processed, roles, currentSettings ->
        if (dataset == null) {
            null
        } else {
            DatasetAnalytics.computeInsights(
                records = processed.visibleRecords,
                fields = dataset.fields,
                roles = roles,
                totalDatasetCount = processed.visibleRecords.size,
                emptyDatasetCount = processed.visibleRecords.count { it.isEmptySkeleton },
                autoClubObvious = currentSettings.autoClubObvious,
                customClubRules = currentSettings.customClubRules
            )
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        viewModelScope.launch {
            val summaries = datasetRepository.refreshIndex()
            val validIds = summaries.map { it.id }.toSet()
            val savedOpenIds = settingsRepository.openDatasetIdsFlow.first().filter { it in validIds }
            val lastActiveId = settingsRepository.activeDatasetIdFlow.first()?.takeIf { it in validIds }
            val initialOpenIds = when {
                savedOpenIds.isNotEmpty() -> if (lastActiveId != null && lastActiveId !in savedOpenIds) {
                    listOf(lastActiveId) + savedOpenIds
                } else {
                    savedOpenIds
                }
                lastActiveId != null -> listOf(lastActiveId)
                summaries.isNotEmpty() -> listOf(summaries.first().id)
                else -> emptyList()
            }
            _openDatasetIds.value = initialOpenIds
            settingsRepository.setOpenDatasetIds(initialOpenIds)
            val targetId = lastActiveId ?: initialOpenIds.firstOrNull()
            val target = summaries.firstOrNull { it.id == targetId }
            if (target != null) {
                _isLoading.value = true
                openSummaryInternal(target, showErrors = false)
                _isLoading.value = false
            }
        }
    }

    fun importFromUri(uri: Uri) {
        importFromUris(listOf(uri))
    }

    fun importFromUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        if (uris.size == 1) {
            viewModelScope.launch {
                _isLoading.value = true
                val result = datasetRepository.importFromUri(uris.first())
                handleImportResult(result)
                _isLoading.value = false
            }
            return
        }

        viewModelScope.launch {
            _isLoading.value = true
            val importedDatasets = mutableListOf<ParsedDataset>()
            var failureCount = 0
            var firstError: String? = null

            for (uri in uris) {
                datasetRepository.importFromUri(uri)
                    .onSuccess { parsed ->
                        cacheParsedDataset(parsed)
                        importedDatasets.add(parsed)
                    }
                    .onFailure { err ->
                        failureCount += 1
                        if (firstError == null) {
                            firstError = err.localizedMessage ?: "Failed to parse JSON"
                        }
                    }
            }

            if (importedDatasets.isNotEmpty()) {
                val importedIds = importedDatasets.map { it.id }
                val updatedOpen = (importedIds + _openDatasetIds.value).distinct()
                _openDatasetIds.value = updatedOpen
                settingsRepository.setOpenDatasetIds(updatedOpen)
                activateParsedDataset(importedDatasets.first())

                val totalRows = importedDatasets.sumOf { it.records.size }
                val msg = if (failureCount == 0) {
                    "Loaded ${importedDatasets.size} datasets ($totalRows total records)"
                } else {
                    "Loaded ${importedDatasets.size}/${uris.size} datasets ($failureCount failed)"
                }
                _messages.emit(msg)
            } else {
                _messages.emit(firstError ?: "Failed to import selected files")
            }
            _isLoading.value = false
        }
    }

    fun importFromText(rawText: String, fileName: String) {
        viewModelScope.launch {
            _isLoading.value = true
            val result = datasetRepository.importFromText(rawText, fileName)
            handleImportResult(result)
            _isLoading.value = false
        }
    }

    fun importFromUrl(url: String, usePrivateAuth: Boolean) {
        viewModelScope.launch {
            _isLoading.value = true
            val result = datasetRepository.importFromUrl(url, usePrivateAuth)
            handleImportResult(result)
            _isLoading.value = false
        }
    }

    fun importSample(sample: SampleDatasetType) {
        viewModelScope.launch {
            _isLoading.value = true
            val result = datasetRepository.importFromAsset(sample.assetPath, sample.fileName)
            handleImportResult(result)
            _isLoading.value = false
        }
    }

    suspend fun loadDatasetForInspect(summary: DatasetSummary): Result<ParsedDataset> {
        val cached = parsedDatasetCache[summary.id]
        if (cached != null) return Result.success(cached)
        return datasetRepository.loadDataset(summary).onSuccess { parsed ->
            cacheParsedDataset(parsed)
        }
    }

    fun combineDatasets(
        primary: ParsedDataset,
        secondary: ParsedDataset,
        config: MergeConfig,
        outputFileName: String,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isLoading.value = true
            val mergeResult = withContext(Dispatchers.Default) {
                runCatching { DatasetCombiner.merge(primary, secondary, config) }
            }
            mergeResult.onSuccess { merged ->
                val rawName = outputFileName.trim().ifEmpty {
                    DatasetCombiner.defaultMergedFileName(primary.fileName, secondary.fileName)
                }
                val finalName = if (rawName.endsWith(".json", ignoreCase = true)) rawName else "$rawName.json"
                val importRes = datasetRepository.importFromText(merged.mergedJson, finalName)
                importRes.onSuccess { parsed ->
                    cacheParsedDataset(parsed)
                    ensureDatasetInWorkspace(parsed.id, prepend = true)
                    activateParsedDataset(parsed)
                    _messages.emit(
                        "Combined ${merged.outputRecordCount} records (${merged.matchedKeyCount} matched keys)"
                    )
                    onComplete()
                }.onFailure { err ->
                    _messages.emit(err.localizedMessage ?: "Failed to save merged dataset")
                }
            }.onFailure { err ->
                _messages.emit(err.localizedMessage ?: "Failed to merge datasets")
            }
            _isLoading.value = false
        }
    }

    fun selectDataset(summary: DatasetSummary) {
        if (_activeDataset.value?.id == summary.id) return
        viewModelScope.launch {
            _isLoading.value = true
            ensureDatasetInWorkspace(summary.id)
            openSummaryInternal(summary, showErrors = true)
            _isLoading.value = false
        }
    }

    fun openMultipleDatasets(datasetIds: List<String>, activeTargetId: String? = null) {
        viewModelScope.launch {
            val all = datasetSummaries.value
            val byId = all.associateBy { it.id }
            val validOpen = datasetIds.distinct().filter { it in byId }
            if (validOpen.isEmpty()) return@launch

            _openDatasetIds.value = validOpen
            settingsRepository.setOpenDatasetIds(validOpen)

            val desiredActiveId = when {
                activeTargetId != null && activeTargetId in validOpen -> activeTargetId
                _activeDataset.value?.id in validOpen -> _activeDataset.value!!.id
                else -> validOpen.first()
            }
            val targetSummary = byId[desiredActiveId] ?: return@launch
            if (_activeDataset.value?.id != targetSummary.id) {
                _isLoading.value = true
                openSummaryInternal(targetSummary, showErrors = true)
                _isLoading.value = false
            }
        }
    }

    fun closeWorkspaceDataset(datasetId: String) {
        viewModelScope.launch {
            val remaining = _openDatasetIds.value.filterNot { it == datasetId }
            if (remaining.isEmpty()) {
                return@launch
            }
            _openDatasetIds.value = remaining
            settingsRepository.setOpenDatasetIds(remaining)
            if (_activeDataset.value?.id == datasetId) {
                val nextSummary = datasetSummaries.value.firstOrNull { it.id == remaining.first() }
                if (nextSummary != null) {
                    _isLoading.value = true
                    openSummaryInternal(nextSummary, showErrors = false)
                    _isLoading.value = false
                }
            }
        }
    }

    fun deleteDataset(datasetId: String) {
        deleteDatasets(setOf(datasetId))
    }

    fun deleteDatasets(datasetIds: Set<String>) {
        if (datasetIds.isEmpty()) return
        viewModelScope.launch {
            datasetIds.forEach { id ->
                parsedDatasetCache.remove(id)
                datasetRepository.deleteDataset(id)
            }
            val remainingSummaries = datasetRepository.summaries.value
            val validIds = remainingSummaries.map { it.id }.toSet()
            val remainingOpen = _openDatasetIds.value.filter { it in validIds }.ifEmpty {
                remainingSummaries.firstOrNull()?.let { listOf(it.id) } ?: emptyList()
            }
            _openDatasetIds.value = remainingOpen
            settingsRepository.setOpenDatasetIds(remainingOpen)

            val currentActive = _activeDataset.value?.id
            if (currentActive == null || currentActive in datasetIds) {
                val nextId = remainingOpen.firstOrNull()
                val next = remainingSummaries.firstOrNull { it.id == nextId } ?: remainingSummaries.firstOrNull()
                if (next != null) {
                    openSummaryInternal(next, showErrors = false)
                } else {
                    _activeDataset.value = null
                    _cardRoles.value = CardRoleConfig()
                    _querySpec.value = QuerySpec(hideEmptyRecords = settings.value.defaultHideEmptyRecords)
                    settingsRepository.setActiveDatasetId(null)
                }
            }
            val label = if (datasetIds.size == 1) "Dataset removed" else "Removed ${datasetIds.size} datasets"
            _messages.emit(label)
        }
    }

    private suspend fun handleImportResult(result: Result<ParsedDataset>) {
        result.onSuccess { parsed ->
            cacheParsedDataset(parsed)
            ensureDatasetInWorkspace(parsed.id, prepend = true)
            activateParsedDataset(parsed)
            _messages.emit("Loaded ${parsed.records.size} records (${parsed.shape.label})")
        }.onFailure { err ->
            _messages.emit(err.localizedMessage ?: "Failed to parse JSON")
        }
    }

    private suspend fun ensureDatasetInWorkspace(datasetId: String, prepend: Boolean = false) {
        val current = _openDatasetIds.value
        if (datasetId !in current) {
            val updated = if (prepend) listOf(datasetId) + current else current + datasetId
            _openDatasetIds.value = updated
            settingsRepository.setOpenDatasetIds(updated)
        }
    }

    private suspend fun openSummaryInternal(summary: DatasetSummary, showErrors: Boolean) {
        val cached = parsedDatasetCache[summary.id]
        if (cached != null) {
            activateParsedDataset(cached)
            return
        }
        datasetRepository.loadDataset(summary)
            .onSuccess { parsed ->
                cacheParsedDataset(parsed)
                activateParsedDataset(parsed)
            }
            .onFailure { err ->
                if (showErrors) {
                    _messages.emit(err.localizedMessage ?: "Failed to load dataset")
                }
            }
    }

    private fun cacheParsedDataset(parsed: ParsedDataset) {
        // Keep RAM bounded so opening multiple large datasets never risks OOM
        if (parsed.records.size > 10_000) return
        parsedDatasetCache[parsed.id] = parsed
        var totalCachedRows = parsedDatasetCache.values.sumOf { it.records.size }
        val iterator = parsedDatasetCache.entries.iterator()
        while ((parsedDatasetCache.size > 4 || totalCachedRows > 16_000) && iterator.hasNext()) {
            val oldest = iterator.next()
            if (oldest.key != parsed.id) {
                totalCachedRows -= oldest.value.records.size
                iterator.remove()
            }
        }
    }

    private suspend fun activateParsedDataset(parsed: ParsedDataset) {
        val saved = settingsRepository.loadSavedDatasetState(parsed.id, parsed.schemaFingerprint)
        val effectiveRoles = saved?.cardRoles ?: parsed.defaultRoles
        val effectiveQuery = (saved?.querySpec ?: QuerySpec(
            hideEmptyRecords = settings.value.defaultHideEmptyRecords
        )).copy(searchQuery = "")
        _activeDataset.value = parsed
        _cardRoles.value = effectiveRoles
        _querySpec.value = effectiveQuery
        _dismissedServerBanner.value = false
        settingsRepository.setActiveDatasetId(parsed.id)
    }

    private fun persistCurrentDatasetState() {
        val ds = _activeDataset.value ?: return
        val roles = _cardRoles.value
        val query = _querySpec.value.copy(searchQuery = "")
        viewModelScope.launch {
            settingsRepository.saveDatasetState(
                datasetId = ds.id,
                schemaFingerprint = ds.schemaFingerprint,
                state = SavedDatasetState(cardRoles = roles, querySpec = query)
            )
        }
    }

    fun updateSearchQuery(queryText: String) {
        _querySpec.value = _querySpec.value.copy(searchQuery = queryText)
    }

    fun toggleHideEmptyRecords() {
        _querySpec.value = _querySpec.value.copy(hideEmptyRecords = !_querySpec.value.hideEmptyRecords)
        persistCurrentDatasetState()
    }

    fun toggleOnlyWithImages() {
        _querySpec.value = _querySpec.value.copy(onlyWithImages = !_querySpec.value.onlyWithImages)
        persistCurrentDatasetState()
    }

    fun updateSortRules(rules: List<SortRule>, nullsFirst: Boolean) {
        _querySpec.value = _querySpec.value.copy(sortRules = rules, nullsFirst = nullsFirst)
        persistCurrentDatasetState()
    }

    fun quickToggleSort(fieldPath: String) {
        val current = _querySpec.value.sortRules
        val updated = if (current.firstOrNull()?.fieldPath == fieldPath) {
            val flipped = if (current.first().direction == SortDirection.ASCENDING) {
                SortDirection.DESCENDING
            } else {
                SortDirection.ASCENDING
            }
            listOf(current.first().copy(direction = flipped)) + current.drop(1)
        } else {
            listOf(SortRule(fieldPath = fieldPath, direction = SortDirection.ASCENDING))
        }
        _querySpec.value = _querySpec.value.copy(sortRules = updated)
        persistCurrentDatasetState()
    }

    fun addOrUpdateFieldFilter(filter: FieldFilter) {
        val existing = _querySpec.value.fieldFilters.filterNot { it.fieldPath == filter.fieldPath }
        _querySpec.value = _querySpec.value.copy(fieldFilters = existing + filter)
        persistCurrentDatasetState()
    }

    fun removeFieldFilter(fieldPath: String) {
        val existing = _querySpec.value.fieldFilters.filterNot { it.fieldPath == fieldPath }
        _querySpec.value = _querySpec.value.copy(fieldFilters = existing)
        persistCurrentDatasetState()
    }

    fun replaceFieldFilters(filters: List<FieldFilter>) {
        _querySpec.value = _querySpec.value.copy(fieldFilters = filters)
        persistCurrentDatasetState()
    }

    fun clearAllFilters() {
        _querySpec.value = _querySpec.value.copy(
            searchQuery = "",
            onlyWithImages = false,
            fieldFilters = emptyList()
        )
        persistCurrentDatasetState()
    }

    fun toggleBreakdownFilterValue(fieldPath: String, value: String) {
        val existing = _querySpec.value.fieldFilters.firstOrNull { it.fieldPath == fieldPath }
        if (value == "(Empty)") {
            if (existing?.operator == FilterOperator.NULL_ONLY) {
                removeFieldFilter(fieldPath)
            } else {
                addOrUpdateFieldFilter(FieldFilter(fieldPath = fieldPath, operator = FilterOperator.NULL_ONLY))
            }
            return
        }

        val currentValues = if (existing?.operator == FilterOperator.IN_VALUES) {
            existing.selectedValues
        } else {
            emptySet()
        }
        val alreadySelected = currentValues.any { it.equals(value, ignoreCase = true) }
        val updatedValues = if (alreadySelected) {
            currentValues.filterNot { it.equals(value, ignoreCase = true) }.toSet()
        } else {
            currentValues + value
        }

        if (updatedValues.isEmpty()) {
            removeFieldFilter(fieldPath)
        } else {
            addOrUpdateFieldFilter(
                FieldFilter(
                    fieldPath = fieldPath,
                    operator = FilterOperator.IN_VALUES,
                    selectedValues = updatedValues
                )
            )
        }
    }

    fun filterToIdentity(identityFieldPath: String, identityValue: String) {
        _querySpec.value = _querySpec.value.copy(
            searchQuery = "",
            fieldFilters = listOf(
                FieldFilter(
                    fieldPath = identityFieldPath,
                    operator = FilterOperator.IN_VALUES,
                    selectedValues = setOf(identityValue)
                )
            )
        )
        persistCurrentDatasetState()
        notifyMessage("Filtered to $identityValue")
    }

    fun setGroupByField(fieldPath: String?) {
        _querySpec.value = _querySpec.value.copy(groupByField = fieldPath)
        persistCurrentDatasetState()
    }

    fun updateCardRoles(roles: CardRoleConfig) {
        _cardRoles.value = roles
        persistCurrentDatasetState()
    }

    fun resetCardRoles() {
        val ds = _activeDataset.value ?: return
        _cardRoles.value = ds.defaultRoles
        persistCurrentDatasetState()
    }

    fun updateViewLayoutMode(mode: ViewLayoutMode) {
        viewModelScope.launch {
            settingsRepository.updateAppearance(viewLayoutMode = mode)
        }
    }

    fun updateAppearance(
        themeMode: ThemeMode? = null,
        dynamicColor: Boolean? = null,
        accentColorPreset: AccentColorPreset? = null,
        customAccentHue: Float? = null,
        defaultHideEmptyRecords: Boolean? = null
    ) {
        viewModelScope.launch {
            settingsRepository.updateAppearance(
                themeMode = themeMode,
                dynamicColor = dynamicColor,
                accentColorPreset = accentColorPreset,
                customAccentHue = customAccentHue,
                defaultHideEmptyRecords = defaultHideEmptyRecords
            )
        }
    }

    fun setAutoClubObvious(enabled: Boolean) {
        val currentRules = settings.value.customClubRules
        viewModelScope.launch {
            settingsRepository.saveClubbingConfig(autoClubObvious = enabled, customClubRules = currentRules)
        }
    }

    fun upsertCustomClubRule(targetLabel: String, aliasesCsv: String, existingId: String? = null) {
        val cleanTarget = targetLabel.trim()
        val parsedAliases = aliasesCsv.split(',', ';', '|')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
        if (cleanTarget.isEmpty() || parsedAliases.isEmpty()) return

        val current = settings.value
        val existingRule = existingId?.let { id -> current.customClubRules.firstOrNull { it.id == id } }
        val newRule = CustomClubRule(
            id = existingRule?.id ?: "rule_${System.currentTimeMillis()}",
            targetLabel = cleanTarget,
            aliases = parsedAliases,
            enabled = existingRule?.enabled ?: true
        )
        val updated = if (existingRule != null) {
            current.customClubRules.map { if (it.id == newRule.id) newRule else it }
        } else {
            listOf(newRule) + current.customClubRules
        }
        viewModelScope.launch {
            settingsRepository.saveClubbingConfig(current.autoClubObvious, updated)
            _messages.emit("Saved clubbing rule: $cleanTarget")
        }
    }

    fun toggleCustomClubRule(ruleId: String) {
        val current = settings.value
        val updated = current.customClubRules.map {
            if (it.id == ruleId) it.copy(enabled = !it.enabled) else it
        }
        viewModelScope.launch {
            settingsRepository.saveClubbingConfig(current.autoClubObvious, updated)
        }
    }

    fun deleteCustomClubRule(ruleId: String) {
        val current = settings.value
        val updated = current.customClubRules.filterNot { it.id == ruleId }
        viewModelScope.launch {
            settingsRepository.saveClubbingConfig(current.autoClubObvious, updated)
        }
    }

    fun saveImageServerConfig(config: PrivateImageServerConfig) {
        viewModelScope.launch {
            settingsRepository.saveImageServerConfig(config)
            _messages.emit(
                if (config.imagesEnabled) {
                    "Image server settings saved"
                } else {
                    "Image loading disabled"
                }
            )
        }
    }

    fun setImagesEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setImagesEnabled(enabled)
        }
    }

    fun dismissServerBanner() {
        _dismissedServerBanner.value = true
    }

    fun testPrivateImageServer(draftConfig: PrivateImageServerConfig, sampleInput: String) {
        viewModelScope.launch {
            _imageTestState.value = ImageTestUiState(isTesting = true, result = null)
            val resolved = ImageUrlResolver.resolveTestInput(sampleInput, draftConfig)
            if (resolved.url == null) {
                _imageTestState.value = ImageTestUiState(
                    isTesting = false,
                    result = ImageTestResult(
                        success = false,
                        resolvedUrl = "",
                        message = resolved.blockReason ?: "Could not construct an image URL from your settings & test input."
                    )
                )
                return@launch
            }
            val result = networkClient.testImageFetch(resolved.url, draftConfig)
            _imageTestState.value = ImageTestUiState(isTesting = false, result = result)
        }
    }

    fun clearImageTestResult() {
        _imageTestState.value = ImageTestUiState()
    }

    fun suggestSampleTestInput(): String {
        val records = _activeDataset.value?.records ?: return "63685"
        val roles = _cardRoles.value
        val firstNonEmpty = records.firstOrNull { !it.isEmptySkeleton } ?: records.firstOrNull() ?: return "63685"
        roles.imageField?.let { imgField ->
            val raw = firstNonEmpty.flatValues[imgField].asRawString()
            if (!raw.isNullOrBlank()) return raw
        }
        return firstNonEmpty.recordKey
            ?: firstNonEmpty.flatValues["student_id"].asRawString()
            ?: firstNonEmpty.flatValues["id_no"].asRawString()
            ?: "63685"
    }

    fun buildExportContent(format: ExportFormat): String {
        val ds = _activeDataset.value ?: return ""
        val visible = processedRecords.value.visibleRecords
        return DatasetExporter.export(
            records = visible,
            shape = ds.shape,
            fields = ds.fields,
            format = format
        )
    }

    fun notifyMessage(message: String) {
        viewModelScope.launch {
            _messages.emit(message)
        }
    }

    companion object {
        fun provideFactory(
            datasetRepository: DatasetRepository,
            settingsRepository: SettingsRepository,
            networkClient: PrivateImageNetworkClient
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return MainViewModel(datasetRepository, settingsRepository, networkClient) as T
            }
        }
    }
}
