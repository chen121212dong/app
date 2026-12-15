package com.yg.hello

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yg.hello.data.CounterDao
import com.yg.hello.data.CounterEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CounterViewModel @Inject constructor(
    private val dao: CounterDao
) : ViewModel() {
    val count: StateFlow<Int> = dao.getCount()
        .map { it ?: 0 }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    fun increment() {
        viewModelScope.launch {
            dao.save(CounterEntity(id = 0, count = count.value + 1))
        }
    }
}
