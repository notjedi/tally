package com.notjedi.tally.ui.tags

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.notjedi.tally.core.db.entity.TagEntity
import com.notjedi.tally.core.repository.TagRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TagsViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    private val tagsFlow = MutableStateFlow<List<TagEntity>>(emptyList())
    private var nextId = 1L

    private val fakeTagRepo = object : TagRepository {
        override fun observeAll() = tagsFlow

        override suspend fun upsert(tag: TagEntity): Long {
            return if (tag.id == 0L) {
                val id = nextId++
                tagsFlow.value = tagsFlow.value + tag.copy(id = id)
                id
            } else {
                tagsFlow.value = tagsFlow.value.map { if (it.id == tag.id) tag else it }
                tag.id
            }
        }

        override suspend fun setTransactionTags(transactionId: Long, tagIds: List<Long>) = Unit
    }

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
    }

    private fun makeVm() = TagsViewModel(tagRepo = fakeTagRepo)

    @Test
    fun `empty state has no tags`() = runTest {
        val vm = makeVm()
        vm.state.test {
            val s = awaitItem()
            assertThat(s.tags).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `all tags are shown`() = runTest {
        val vm = makeVm()
        vm.state.test {
            awaitItem() // initial empty

            tagsFlow.value = listOf(
                TagEntity(id = 1L, name = "Work", color = 0xFF1E88E5.toInt()),
                TagEntity(id = 2L, name = "Personal", color = 0xFF8E24AA.toInt()),
            )
            val s = awaitItem()
            assertThat(s.tags).hasSize(2)
            assertThat(s.tags.map { it.name }).containsExactly("Work", "Personal")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `add inserts a new tag`() = runTest {
        val vm = makeVm()
        vm.state.test {
            awaitItem() // empty

            vm.onEvent(TagsEvent.Add(name = "Travel", color = 0xFF43A047.toInt()))
            val s = awaitItem()
            assertThat(s.tags).hasSize(1)
            assertThat(s.tags[0].name).isEqualTo("Travel")
            assertThat(s.tags[0].color).isEqualTo(0xFF43A047.toInt())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `edit updates a tag name`() = runTest {
        tagsFlow.value = listOf(TagEntity(id = 1L, name = "Work", color = 0))
        val vm = makeVm()
        vm.state.test {
            var s = awaitItem()
            while (s.tags.isEmpty()) s = awaitItem()

            val updated = s.tags[0].copy(name = "Office")
            vm.onEvent(TagsEvent.Edit(updated))
            s = awaitItem()
            assertThat(s.tags[0].name).isEqualTo("Office")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `edit updates a tag color`() = runTest {
        tagsFlow.value = listOf(TagEntity(id = 1L, name = "Work", color = 0xFF1E88E5.toInt()))
        val vm = makeVm()
        vm.state.test {
            var s = awaitItem()
            while (s.tags.isEmpty()) s = awaitItem()

            val updated = s.tags[0].copy(color = 0xFF8E24AA.toInt())
            vm.onEvent(TagsEvent.Edit(updated))
            s = awaitItem()
            assertThat(s.tags[0].color).isEqualTo(0xFF8E24AA.toInt())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
