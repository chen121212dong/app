package com.yg.hello

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.yg.hello.data.AppDatabase
import com.yg.hello.data.CounterEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CounterViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = AppDatabase.get(app).counterDao()

    val count: StateFlow<Int> = dao.getCount()
        .map { it ?: 0 }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    fun increment() {
        viewModelScope.launch {
            dao.save(CounterEntity(id = 0, count = count.value + 1))
        }
    }
}
