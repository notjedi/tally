# Foundation Phase 4c-ii — Categories + Tags — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: superpowers:subagent-driven-development. Steps use `- [ ]`.

**Goal:** A Category manager (2-level tree: add/edit/archive) and a Tag manager (CRUD), in `:app`, reached later from the More menu (4c-iv adds the entry; this phase adds the routes + screens).

**Architecture:** UDF screens over `:core` `CategoryRepository` (`observeTopLevel`, `observeChildren`, `upsert: SaveResult` — enforces 2-level, `setArchived`) and `TagRepository` (`observeAll`, `upsert: Long`). `:design` `CategoryChip` reused.

> **REALITY NOTES:** `--console=plain` on every gradle call; per-task `:app:testDebugUnitTest`; final verify = test + assemble separately; no whole-project clean build. Touch `:app` only. Idiomatic UDF (immutable state, sealed events, `update {}`, exhaustive `when`). Color picked from a small preset swatch row (no full color wheel). `CategoryRepository.upsert` returns `SaveResult` (`CategoryTooDeep` for 3rd level) — surface its message.

---

## File Structure (`app/src/main/java/com/notjedi/tally/ui/`)

| File | Responsibility |
|---|---|
| `categories/CategoriesUiState.kt`, `CategoriesViewModel.kt`, `CategoriesScreen.kt`, `CategoryEditSheet.kt` | category tree + add/edit |
| `tags/TagsUiState.kt`, `TagsViewModel.kt`, `TagsScreen.kt`, `TagEditSheet.kt` | tag list + add/edit |
| `nav/Routes.kt`, `nav/TallyNavHost.kt` | `Categories`, `Tags` routes |

---

## Task 1: Categories ViewModel

**Files:** `categories/CategoriesUiState.kt`, `categories/CategoriesViewModel.kt`; Test `CategoriesViewModelTest.kt`

- [ ] **Step 1: Failing tests** (in-memory Room): emits top-level categories each with its children (group); `addCategory(name, kind, parentId=null)` inserts a top-level; `addCategory(parentId=child)` → state.error has the `CategoryTooDeep` message (nothing inserted); `archive(id)` excludes it.
- [ ] **Step 2: FAIL → Step 3: Implement**
```kotlin
@Immutable data class CategoryNodeUi(val category: CategoryEntity, val children: List<CategoryEntity>)
@Immutable data class CategoriesUiState(val nodes: List<CategoryNodeUi> = emptyList(), val error: String? = null)
sealed interface CategoriesEvent {
    data class Add(val name: String, val kind: CategoryKind, val parentId: Long?, val color: Int) : CategoriesEvent
    data class Edit(val category: CategoryEntity) : CategoriesEvent
    data class Archive(val id: Long) : CategoriesEvent
}
```
`CategoriesViewModel(@HiltViewModel, categoryRepo)`: build `nodes` by combining `observeTopLevel()` with each parent's children (use `observeTopLevel().flatMapLatest { parents -> combine(parents.map { observeChildren(it.id) }) {...} }`, or load children per parent). `onEvent(Add/Edit)` → `categoryRepo.upsert(...)`; map `SaveResult.Invalid` → `error`. `Archive` → `setArchived(id, true)`.
- [ ] **Step 4: PASS. Step 5: Commit** `feat(app): add Categories ViewModel`

---

## Task 2: Categories screen + edit sheet + nav

**Files:** `categories/CategoriesScreen.kt`, `categories/CategoryEditSheet.kt`; Modify `nav/Routes.kt`, `nav/TallyNavHost.kt`; Test screenshot

- [ ] **Step 1:** add `@Serializable data object Categories` to `Routes.kt`.
- [ ] **Step 2: Failing screenshot** for `CategoriesScreen(state, ...)`.
- [ ] **Step 3: Implement** — `LazyColumn` of top-level rows (color dot + name + kind), each expandable to show children (`CategoryChip`s); "+ Add" FAB opens `CategoryEditSheet` (`ModalBottomSheet`: name field, kind `SegmentedSelector`, parent picker [None or a top-level], color swatch row). Tapping a row's edit opens the sheet prefilled. `CategoriesRoute`.
- [ ] **Step 4: Wire nav** — `composable<Categories> { CategoriesRoute() }`.
- [ ] **Step 5: Record + verify. Step 6: Commit** `feat(app): add Categories screen`

---

## Task 3: Tags ViewModel

**Files:** `tags/TagsUiState.kt`, `tags/TagsViewModel.kt`; Test `TagsViewModelTest.kt`

- [ ] **Step 1: Failing tests** — emits all tags; `add(name, color)` inserts; `edit(tag)` updates.
- [ ] **Step 2: FAIL → Step 3: Implement** — `TagsUiState(tags: List<TagEntity>)`; `TagsViewModel(tagRepo)`: `tagRepo.observeAll().map { TagsUiState(it) }.stateIn(...)`; `onEvent(Add/Edit)` → `tagRepo.upsert(...)`.
- [ ] **Step 4: PASS. Step 5: Commit** `feat(app): add Tags ViewModel`

---

## Task 4: Tags screen + edit sheet + nav

**Files:** `tags/TagsScreen.kt`, `tags/TagEditSheet.kt`; Modify `nav/Routes.kt`, `nav/TallyNavHost.kt`; Test screenshot

- [ ] **Step 1:** add `@Serializable data object Tags` to `Routes.kt`.
- [ ] **Step 2: Failing screenshot** for `TagsScreen(state, ...)`.
- [ ] **Step 3: Implement** — `LazyColumn`/`FlowRow` of `CategoryChip`-style tag pills; "+ Add" FAB → `TagEditSheet` (name + color swatch). `TagsRoute`. Empty state.
- [ ] **Step 4: Wire nav** — `composable<Tags> { TagsRoute() }`.
- [ ] **Step 5: Record + verify. Step 6: Commit** `feat(app): add Tags screen`

---

## Task 5: Verify

- [ ] `./gradlew :app:testDebugUnitTest --console=plain` → green. `./gradlew :app:assembleDebug --console=plain` → green. Commit `build: verify Phase 4c-ii categories+tags green` (allow-empty).

## Done when

- Category 2-level tree CRUD (add/edit/archive), 3rd-level blocked with a message; Tag CRUD. Both screens have `Categories`/`Tags` routes (wired into More in 4c-iv). Tests + screenshots green.
