package com.example.buildit.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.buildit.AppContainer
import com.example.buildit.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface LoadState<out T> {
    data object Loading : LoadState<Nothing>
    data object Failed : LoadState<Nothing>
    data class Ready<T>(val data: T) : LoadState<T>
}

/** Loads its data again whenever the user's data or the settings change, without blinking. */
abstract class LoadViewModel<T>(protected val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow<LoadState<T>>(LoadState.Loading)
    val state: StateFlow<LoadState<T>> = _state.asStateFlow()
    private val refresh = MutableStateFlow(0)

    protected abstract suspend fun load(): T

    protected fun start() {
        viewModelScope.launch {
            combine(refresh, container.repository.changes, container.settings.settings) { a, b, c -> Triple(a, b, c) }.collectLatest {
                _state.value = try {
                    LoadState.Ready(load())
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    LoadState.Failed
                }
            }
        }
    }

    protected fun reload() = refresh.update { it + 1 }

    protected fun write(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}

@Composable
inline fun <reified VM : ViewModel> containerViewModel(key: String? = null, crossinline create: () -> VM): VM =
    viewModel(key = key, factory = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = create() as T
    })

@Composable
fun <T> Loaded(viewModel: LoadViewModel<T>, content: @Composable (T) -> Unit) {
    val state by viewModel.state.collectAsState()
    when (val current = state) {
        LoadState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        LoadState.Failed -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(stringResource(R.string.error_message)) }
        is LoadState.Ready -> content(current.data)
    }
}
