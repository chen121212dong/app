package com.yg.hello

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yg.hello.data.CounterRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CounterViewModel @Inject constructor(
    private val repository: CounterRepository
) : ViewModel() {
    val count: StateFlow<Int> = repository.observeCount()
        .map { it ?: 0 }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _todoTitle = MutableStateFlow<String?>(null)
    val todoTitle: StateFlow<String?> = _todoTitle.asStateFlow()

    fun increment() {
        viewModelScope.launch {
            repository.saveCount(count.value + 1)
        }
    }

    fun loadTodo() {
        viewModelScope.launch {
            _todoTitle.value = try {
                repository.fetchTodoTitle()
            } catch (e: Exception) {
                "加载失败：${e.message}"
            }
        }
    }
}
