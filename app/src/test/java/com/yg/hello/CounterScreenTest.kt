package com.yg.hello

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.yg.hello.data.CounterRepository
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CounterScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val repository = mockk<CounterRepository>(relaxed = true)

    @Test
    fun counterScreen_showsInitialCount() {
        every { repository.observeCount() } returns MutableStateFlow(0)
        val viewModel = CounterViewModel(repository)
        composeRule.setContent { CounterScreen(viewModel = viewModel) }

        composeRule.onNodeWithText("点击了 0 次").assertIsDisplayed()
        composeRule.onNodeWithText("点我").assertIsDisplayed()
        composeRule.onNodeWithText("加载网络数据").assertIsDisplayed()
    }

    @Test
    fun counterScreen_showsTodoTitleAfterLoad() {
        every { repository.observeCount() } returns MutableStateFlow(0)
        coEvery { repository.fetchTodoTitle() } returns "hello from network"
        val viewModel = CounterViewModel(repository)
        composeRule.setContent { CounterScreen(viewModel = viewModel) }

        composeRule.onNodeWithText("加载网络数据").performClick()
        composeRule.onNodeWithText("hello from network").assertIsDisplayed()
    }
}
