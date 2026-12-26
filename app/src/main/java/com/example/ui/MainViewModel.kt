package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.ReelDownloadEntity
import com.example.data.local.UserPreferences
import com.example.data.local.UserPreferencesRepository
import com.example.data.model.DownloadProgressUpdate
import com.example.data.model.ExtractionResult
import com.example.data.model.MediaType
import com.example.data.model.ResolvedReel
import com.example.data.model.ThemeMode
import com.example.data.network.ReelExtractor
import com.example.data.network.ReelUrlParser
import com.example.data.repository.ReelDownloadRepository
import com.example.di.AppContainer
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class VaultFilter {
    ALL,
    VIDEOS,
    COVERS,
    FAVORITES
}

sealed class FetchUiState {
    data object Idle : FetchUiState()
    data object Loading : FetchUiState()
    data class Preview(val reel: ResolvedReel, val alreadySavedId: Long?) : FetchUiState()
    data class Error(val error: ExtractionResult.Error) : FetchUiState()
}

data class SaveUiState(
    val urlInput: String = "",
    val fetchState: FetchUiState = FetchUiState.Idle,
    val detectedClipboardUrl: String? = null,
    val dismissedClipboardUrl: String? = null
)

data class VaultUiState(
    val searchQuery: String = "",
    val filter: VaultFilter = VaultFilter.ALL,
    val isGridLayout: Boolean = true
)

class MainViewModel(
    private val extractor: ReelExtractor,
    private val downloadRepository: ReelDownloadRepository,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferences
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = UserPreferences()
        )

    val allDownloads: StateFlow<List<ReelDownloadEntity>> = downloadRepository.allDownloads
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val activeDownloads: StateFlow<List<ReelDownloadEntity>> = downloadRepository.activeDownloads
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val progressMap: StateFlow<Map<Long, DownloadProgressUpdate>> = downloadRepository.progressMap

    private val _saveState = MutableStateFlow(SaveUiState())
    val saveState: StateFlow<SaveUiState> = _saveState.asStateFlow()

    private val _vaultState = MutableStateFlow(VaultUiState())
    val vaultState: StateFlow<VaultUiState> = _vaultState.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    fun onUrlInputChanged(value: String) {
        val cleaned = value.replace("\r", " ").replace("\n", " ")
        _saveState.update { state ->
            state.copy(
                urlInput = cleaned,
                fetchState = when {
                    cleaned.isBlank() -> FetchUiState.Idle
                    state.fetchState is FetchUiState.Error && cleaned != state.urlInput -> FetchUiState.Idle
                    else -> state.fetchState
                }
            )
        }
    }

    fun clearUrlInput() {
        _saveState.update { it.copy(urlInput = "", fetchState = FetchUiState.Idle) }
    }

    fun onClipboardChecked(rawText: String?) {
        if (!preferences.value.autoDetectClipboard || rawText.isNullOrBlank()) {
            _saveState.update { it.copy(detectedClipboardUrl = null) }
            return
        }
        val parsed = ReelUrlParser.parse(rawText)
        if (parsed != null && (parsed.isInstagram || parsed.isDirectVideo)) {
            val currentInput = _saveState.value.urlInput.trim()
            val dismissed = _saveState.value.dismissedClipboardUrl
            if (parsed.normalizedUrl != currentInput && parsed.normalizedUrl != dismissed) {
                _saveState.update { it.copy(detectedClipboardUrl = parsed.normalizedUrl) }
            } else {
                _saveState.update { it.copy(detectedClipboardUrl = null) }
            }
        } else {
            _saveState.update { it.copy(detectedClipboardUrl = null) }
        }
    }

    fun useClipboardLink(autoFetch: Boolean = true) {
        val url = _saveState.value.detectedClipboardUrl ?: return
        _saveState.update {
            it.copy(
                urlInput = url,
                detectedClipboardUrl = null,
                dismissedClipboardUrl = url
            )
        }
        if (autoFetch) {
            fetchReel(url)
        }
    }

    fun dismissClipboardBanner() {
        val url = _saveState.value.detectedClipboardUrl
        _saveState.update {
            it.copy(
                detectedClipboardUrl = null,
                dismissedClipboardUrl = url
            )
        }
    }

    fun handleIncomingSharedText(sharedText: String) {
        val extracted = ReelUrlParser.extractFirstUrl(sharedText) ?: sharedText.trim()
        if (extracted.isBlank()) return
        _saveState.update {
            it.copy(
                urlInput = extracted,
                detectedClipboardUrl = null
            )
        }
        fetchReel(extracted)
    }

    fun fetchReel(overrideUrl: String? = null, autoDownload: Boolean = true) {
        val target = (overrideUrl ?: _saveState.value.urlInput).trim()
        if (target.isBlank()) {
            _events.tryEmit("Tap 'Paste Link' first to add a Reel link.")
            return
        }
        _saveState.update { it.copy(urlInput = target, fetchState = FetchUiState.Loading) }
        viewModelScope.launch {
            val resolverUrl = preferences.value.customResolverUrl
            when (val result = extractor.resolve(target, resolverUrl)) {
                is ExtractionResult.Success -> {
                    val existing = downloadRepository.findExisting(
                        result.reel.shortcode,
                        if (result.reel.videoUrl != null) MediaType.VIDEO else MediaType.IMAGE
                    )
                    _saveState.update {
                        it.copy(
                            urlInput = result.reel.sourceUrl,
                            fetchState = FetchUiState.Preview(result.reel, existing?.id)
                        )
                    }
                    if (autoDownload && existing == null && result.reel.videoUrl != null) {
                        downloadRepository.enqueueVideo(result.reel, preferences.value.wifiOnlyDownloads)
                        _events.tryEmit("Download started → Movies/ReelVault")
                    } else if (existing != null) {
                        _events.tryEmit("Already saved in your Vault")
                    }
                }
                is ExtractionResult.Error -> {
                    _saveState.update { it.copy(fetchState = FetchUiState.Error(result)) }
                }
            }
        }
    }

    fun onBrowserVideoCaptured(reel: ResolvedReel) {
        viewModelScope.launch {
            _saveState.update {
                it.copy(
                    urlInput = reel.sourceUrl,
                    fetchState = FetchUiState.Preview(reel, null)
                )
            }
            downloadRepository.enqueueVideo(reel, preferences.value.wifiOnlyDownloads)
            _events.tryEmit("Download started → Movies/ReelVault")
        }
    }

    fun downloadPreviewVideo(reel: ResolvedReel) {
        viewModelScope.launch {
            if (reel.videoUrl != null) {
                downloadRepository.enqueueVideo(reel, preferences.value.wifiOnlyDownloads)
                _events.tryEmit("Saving video to Movies/ReelVault…")
            } else if (reel.thumbnailUrl != null) {
                downloadRepository.enqueueCover(
                    sourceUrl = reel.sourceUrl,
                    shortcode = reel.shortcode,
                    title = reel.title,
                    caption = reel.caption,
                    authorHandle = reel.authorHandle,
                    thumbnailUrl = reel.thumbnailUrl,
                    wifiOnly = preferences.value.wifiOnlyDownloads
                )
                _events.tryEmit("Saving image to Pictures/ReelVault…")
            }
        }
    }

    fun downloadPreviewCover(reel: ResolvedReel) {
        val thumb = reel.thumbnailUrl ?: return
        viewModelScope.launch {
            downloadRepository.enqueueCover(
                sourceUrl = reel.sourceUrl,
                shortcode = reel.shortcode,
                title = reel.title,
                caption = reel.caption,
                authorHandle = reel.authorHandle,
                thumbnailUrl = thumb,
                wifiOnly = preferences.value.wifiOnlyDownloads
            )
            _events.tryEmit("Saving cover to Pictures/ReelVault…")
        }
    }

    fun downloadErrorFallbackCover(error: ExtractionResult.Error) {
        val thumb = error.thumbnailFallbackUrl ?: return
        viewModelScope.launch {
            val parsed = ReelUrlParser.parse(error.sourceUrl)
            downloadRepository.enqueueCover(
                sourceUrl = error.sourceUrl,
                shortcode = parsed?.shortcode,
                title = error.captionFallback?.lineSequence()?.firstOrNull()?.take(60)
                    ?: "Reel Cover",
                caption = error.captionFallback.orEmpty(),
                authorHandle = error.authorFallback ?: "@instagram",
                thumbnailUrl = thumb,
                wifiOnly = preferences.value.wifiOnlyDownloads
            )
            _events.tryEmit("Saving cover image to Pictures/ReelVault…")
        }
    }

    fun cancelDownload(id: Long) {
        downloadRepository.cancel(id)
        _events.tryEmit("Download cancelled")
    }

    fun retryDownload(id: Long) {
        viewModelScope.launch {
            downloadRepository.retry(id, preferences.value.wifiOnlyDownloads)
            _events.tryEmit("Retrying download…")
        }
    }

    fun toggleFavorite(entity: ReelDownloadEntity) {
        viewModelScope.launch {
            downloadRepository.setFavorite(entity.id, !entity.isFavorite)
        }
    }

    fun deleteDownload(entity: ReelDownloadEntity, deleteMediaFile: Boolean) {
        viewModelScope.launch {
            downloadRepository.delete(entity, deleteMediaFile)
            _events.tryEmit(
                if (deleteMediaFile) "Deleted item and saved file" else "Removed from history"
            )
        }
    }

    fun clearInactiveFailures() {
        viewModelScope.launch {
            downloadRepository.clearInactiveFailures()
            _events.tryEmit("Cleared failed & cancelled entries")
        }
    }

    fun updateVaultSearch(query: String) {
        _vaultState.update { it.copy(searchQuery = query) }
    }

    fun updateVaultFilter(filter: VaultFilter) {
        _vaultState.update { it.copy(filter = filter) }
    }

    fun toggleVaultLayout() {
        _vaultState.update { it.copy(isGridLayout = !it.isGridLayout) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setAutoDetectClipboard(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAutoDetectClipboard(enabled) }
    }

    fun setWifiOnlyDownloads(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setWifiOnlyDownloads(enabled) }
    }

    fun setCustomResolverUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isNotEmpty() && !ReelUrlParser.isSafeHttpsUrl(trimmed)) {
            _events.tryEmit("Resolver endpoint must be a valid public HTTPS URL")
            return false
        }
        viewModelScope.launch {
            preferencesRepository.setCustomResolverUrl(trimmed)
            _events.tryEmit(
                if (trimmed.isEmpty()) "Custom resolver cleared" else "Custom resolver saved"
            )
        }
        return true
    }

    fun showMessage(message: String) {
        _events.tryEmit(message)
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(
                extractor = container.reelExtractor,
                downloadRepository = container.downloadRepository,
                preferencesRepository = container.preferencesRepository
            ) as T
        }
    }
}
