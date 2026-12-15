package com.yg.hello.data

import javax.inject.Inject

class CounterRepository @Inject constructor(
    private val api: ApiService,
    private val dao: CounterDao
) {
    suspend fun fetchTodoTitle(): String = api.getTodo().title

    suspend fun saveCount(value: Int) {
        dao.save(CounterEntity(id = 0, count = value))
    }

    fun observeCount() = dao.getCount()
}
