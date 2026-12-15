package com.yg.hello

import com.yg.hello.data.CounterRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CounterViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = mockk<CounterRepository>(relaxed = true)

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
        every { repository.observeCount() } returns flowOf(0)
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `increment saves count to repository`() = runTest(dispatcher) {
        val vm = CounterViewModel(repository)
        vm.increment()
        advanceUntilIdle()
        coVerify { repository.saveCount(1) }
    }

    @Test
    fun `loadTodo updates title on success`() = runTest(dispatcher) {
        coEvery { repository.fetchTodoTitle() } returns "hello world"
        val vm = CounterViewModel(repository)
        vm.loadTodo()
        advanceUntilIdle()
        assertEquals("hello world", vm.todoTitle.value)
    }

    @Test
    fun `loadTodo shows error message on failure`() = runTest(dispatcher) {
        coEvery { repository.fetchTodoTitle() } throws RuntimeException("boom")
        val vm = CounterViewModel(repository)
        vm.loadTodo()
        advanceUntilIdle()
        assertEquals("加载失败：boom", vm.todoTitle.value)
    }
}
