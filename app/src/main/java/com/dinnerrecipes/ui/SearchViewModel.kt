package com.dinnerrecipes.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dinnerrecipes.data.SearchApi
import com.dinnerrecipes.data.SearchHit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class SearchMode { SITES, WEB }

sealed interface SearchState {
    data object Idle : SearchState
    data object Loading : SearchState
    data class Loaded(val hits: List<SearchHit>) : SearchState
    data class Error(val message: String) : SearchState
}

class SearchViewModel : ViewModel() {

    private val _state = MutableStateFlow<SearchState>(SearchState.Idle)
    val state: StateFlow<SearchState> = _state.asStateFlow()

    private val _mode = MutableStateFlow(SearchMode.SITES)
    val mode: StateFlow<SearchMode> = _mode.asStateFlow()

    private var lastQuery: String = ""

    fun setMode(mode: SearchMode) {
        if (_mode.value == mode) return
        _mode.value = mode
        if (lastQuery.isNotEmpty()) search(lastQuery)
    }

    fun search(query: String) {
        val q = query.trim()
        if (q.isEmpty()) return
        lastQuery = q
        _state.value = SearchState.Loading
        viewModelScope.launch {
            try {
                val hits = if (_mode.value == SearchMode.WEB) {
                    SearchApi.searchWeb(q)
                } else {
                    SearchApi.search(q)
                }
                _state.value = SearchState.Loaded(hits)
            } catch (e: Exception) {
                _state.value = SearchState.Error(e.message ?: "Search failed.")
            }
        }
    }

    fun retry() = search(lastQuery)
}