/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.innertube.YouTube
import com.music.innertube.pages.ChartsPage
import com.music.vivi.utils.PureMusicFilter
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ChartsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
) : ViewModel() {
    private val _chartsPage = MutableStateFlow<ChartsPage?>(null)
    val chartsPage = _chartsPage.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()

    fun loadCharts() {
        viewModelScope.launch(Dispatchers.IO) {
            _isLoading.value = true
            _error.value = null

            val config = PureMusicFilter.getConfig(context)
            YouTube.getChartsPage()
                .onSuccess { page ->
                    val filtered = PureMusicFilter.filterChartsPage(page, config)
                    _chartsPage.value = filtered
                    if (filtered.sections.isEmpty()) {
                        _error.value = "No chart sections returned for your region"
                    }
                }
                .onFailure { e ->
                    _error.value = "Failed to load charts: ${e.message}"
                }

            _isLoading.value = false
        }
    }

    fun loadMore() {
        viewModelScope.launch(Dispatchers.IO) {
            _chartsPage.value?.continuation?.let { continuation ->
                _isLoading.value = true
                val config = PureMusicFilter.getConfig(context)
                YouTube.getChartsPage(continuation)
                    .onSuccess { newPage ->
                        val filteredNew = PureMusicFilter.filterChartsPage(newPage, config)
                        _chartsPage.value = _chartsPage.value?.copy(
                            sections = _chartsPage.value?.sections.orEmpty() + filteredNew.sections,
                            continuation = filteredNew.continuation
                        )
                    }
                    .onFailure { e ->
                        _error.value = "Failed to load more: ${e.message}"
                    }
                _isLoading.value = false
            }
        }
    }
}
