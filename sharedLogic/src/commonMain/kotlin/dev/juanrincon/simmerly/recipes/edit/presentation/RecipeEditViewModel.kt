package dev.juanrincon.simmerly.recipes.edit.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.juanrincon.simmerly.profile.domain.GroupRepository
import dev.juanrincon.simmerly.profile.domain.ProfileRepository
import dev.juanrincon.simmerly.recipes.edit.domain.CheckLine
import dev.juanrincon.simmerly.recipes.edit.domain.CheckSource
import dev.juanrincon.simmerly.recipes.edit.domain.EditFood
import dev.juanrincon.simmerly.recipes.edit.domain.EditIngredient
import dev.juanrincon.simmerly.recipes.edit.domain.EditNote
import dev.juanrincon.simmerly.recipes.edit.domain.EditOrganizer
import dev.juanrincon.simmerly.recipes.edit.domain.EditSession
import dev.juanrincon.simmerly.recipes.edit.domain.EditStep
import dev.juanrincon.simmerly.recipes.edit.domain.EditSubstitution
import dev.juanrincon.simmerly.recipes.edit.domain.EditUnit
import dev.juanrincon.simmerly.recipes.edit.domain.EditableRecipe
import dev.juanrincon.simmerly.recipes.edit.domain.IngredientReader
import dev.juanrincon.simmerly.recipes.edit.domain.IngredientReaderPreference
import dev.juanrincon.simmerly.recipes.edit.domain.OrganizerKind
import dev.juanrincon.simmerly.recipes.edit.domain.PhotoEdit
import dev.juanrincon.simmerly.recipes.edit.domain.RecipeEditError
import dev.juanrincon.simmerly.recipes.edit.domain.RecipeEditRepository
import dev.juanrincon.simmerly.recipes.edit.domain.cleaned
import dev.juanrincon.simmerly.recipes.edit.domain.newEditKey
import dev.juanrincon.simmerly.recipes.edit.domain.organizers
import dev.juanrincon.simmerly.recipes.edit.domain.toLine
import dev.juanrincon.simmerly.recipes.edit.domain.withFood
import dev.juanrincon.simmerly.recipes.edit.domain.withNote
import dev.juanrincon.simmerly.recipes.edit.domain.withOrganizers
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.CheckIntent
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.CheckPhase
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.CheckPicker
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.CheckSetup
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.CheckState
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.ConflictInfo
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.EditMessage
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.IngredientEditor
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.ParseMode
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.ParseReview
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.ParseRow
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.RecipeEditIntent
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.RecipeEditSideEffect
import dev.juanrincon.simmerly.recipes.edit.presentation.orbit.RecipeEditState
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import org.orbitmvi.orbit.OrbitContainer
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.blockingIntent
import org.orbitmvi.orbit.viewmodel.orbitContainer

/**
 * The recipe editor. The draft lives here and is copied to the device as it changes, so it
 * survives the app closing; nothing reaches the server until Save.
 */
@OptIn(FlowPreview::class)
class RecipeEditViewModel(
    private val recipeId: String,
    private val repository: RecipeEditRepository,
    private val readerPreference: IngredientReaderPreference,
    private val group: GroupRepository,
    private val profile: ProfileRepository,
    private val autosaveMillis: Long = AUTOSAVE_MILLIS,
    private val onlineCheckMillis: Long = ONLINE_CHECK_MILLIS,
) : OrbitContainerHost<RecipeEditState, RecipeEditState, RecipeEditSideEffect>, ViewModel() {

    override val container: OrbitContainer<RecipeEditState, RecipeEditState, RecipeEditSideEffect> =
        orbitContainer(initialState = RecipeEditState()) {
            load()
            observeOrganizers()
            observeCheckSetup()
        }

    val stateFlow: StateFlow<RecipeEditState> get() = container.stateFlow
    val sideEffectFlow: Flow<RecipeEditSideEffect> get() = container.sideEffectFlow

    private var session: EditSession? = null
    private var undoSnapshot: EditableRecipe? = null
    private val autosave = MutableStateFlow<EditableRecipe?>(null)
    private var autosaveJob: Job? = null
    private var onlineJob: Job? = null
    private var foodSearchJob: Job? = null
    private var closed = false
    private var lastReadId = 0

    fun onEvent(event: RecipeEditIntent) {
        when (event) {
            is RecipeEditIntent.NameChanged -> edit { copy(name = event.text) }
            is RecipeEditIntent.DescriptionChanged -> edit { copy(description = event.text) }
            is RecipeEditIntent.ServingsChanged -> edit { copy(servings = (servings + event.delta).coerceAtLeast(1)) }
            is RecipeEditIntent.YieldQuantityChanged -> edit { copy(yieldQuantity = event.text) }
            is RecipeEditIntent.YieldTextChanged -> edit { copy(yieldText = event.text) }
            is RecipeEditIntent.PrepTimeChanged -> edit { copy(prepTime = event.text) }
            is RecipeEditIntent.CookTimeChanged -> edit { copy(cookTime = event.text) }
            is RecipeEditIntent.TotalTimeChanged -> edit { copy(totalTime = event.text) }
            is RecipeEditIntent.OriginalUrlChanged -> edit { copy(originalUrl = event.text) }
            is RecipeEditIntent.OrganizerToggled -> edit {
                val list = organizers(event.kind)
                val has = list.any { it.sameAs(event.organizer) }
                withOrganizers(event.kind, if (has) list.filterNot { it.sameAs(event.organizer) } else list + event.organizer)
            }
            is RecipeEditIntent.OrganizerRemoved -> edit {
                withOrganizers(event.kind, organizers(event.kind).filterNot { it.sameAs(event.organizer) })
            }
            is RecipeEditIntent.OrganizerCreated -> edit {
                val name = event.name.trim()
                val list = organizers(event.kind)
                if (name.isEmpty() || list.any { it.name.equals(name, ignoreCase = true) }) this
                else withOrganizers(event.kind, list + EditOrganizer(id = null, name = name))
            }

            is RecipeEditIntent.PhotoPicked -> intent {
                val file = repository.storePhoto(recipeId, event.bytes, event.extension)
                applyEdit { copy(photo = file) }
                postSideEffect(RecipeEditSideEffect.ShowMessage(EditMessage.PhotoReady))
            }
            is RecipeEditIntent.PhotoUrlChosen -> {
                val url = event.url.trim()
                if (url.isNotEmpty()) {
                    edit { copy(photo = PhotoEdit.Url(url)) }
                    message(EditMessage.PhotoReady)
                }
            }
            RecipeEditIntent.PhotoRemoved -> editWithUndo(EditMessage.PhotoRemoved) { copy(photo = PhotoEdit.Remove) }

            is RecipeEditIntent.OpenIngredient -> intent {
                val existing = event.index?.let { state.draft.ingredients.getOrNull(it) as? EditIngredient.Item }
                val item = existing ?: EditIngredient.Item(key = newEditKey(), substitutions = emptyList())
                reduce { state.copy(ingredientEditor = IngredientEditor(existing?.let { event.index }, item)) }
            }
            is RecipeEditIntent.EditingQuantityChanged -> editIngredient { copy(quantity = event.text) }
            is RecipeEditIntent.EditingNoteChanged -> editIngredient { copy(note = event.text) }
            is RecipeEditIntent.EditingUnitPicked -> editIngredient { copy(unit = event.unit) }
            is RecipeEditIntent.EditingFoodPicked -> editIngredient { copy(food = event.food) }
            is RecipeEditIntent.EditingUnitCreated -> editIngredient {
                event.name.trim().takeIf { it.isNotEmpty() }?.let { copy(unit = EditUnit(id = null, name = it)) } ?: this
            }
            is RecipeEditIntent.EditingFoodCreated -> editIngredient {
                event.name.trim().takeIf { it.isNotEmpty() }?.let { copy(food = EditFood(id = null, name = it)) } ?: this
            }
            RecipeEditIntent.EditingSubstitutionAdded -> editSubstitutions { it + EditSubstitution() }
            is RecipeEditIntent.EditingSubstitutionNoteChanged -> editSubstitutions { it.withNote(event.index, event.text) }
            is RecipeEditIntent.EditingSubstitutionFoodPicked -> editSubstitutions { it.withFood(event.index, event.food) }
            is RecipeEditIntent.EditingSubstitutionRemoved ->
                editSubstitutions { list -> list.filterIndexed { i, _ -> i != event.index } }
            RecipeEditIntent.CommitIngredient -> intent {
                val editor = state.ingredientEditor ?: return@intent
                // Linked to a food, the line is no longer plain text.
                val item = (if (editor.item.food != null) editor.item.copy(raw = "") else editor.item)
                    .let { it.copy(substitutions = it.substitutions?.cleaned(it.food)) }
                reduce { state.copy(ingredientEditor = null) }
                applyEdit {
                    val list = ingredients.toMutableList()
                    if (editor.index == null) list += item else list[editor.index] = item
                    copy(ingredients = list)
                }
            }
            RecipeEditIntent.CloseIngredient -> intent { reduce { state.copy(ingredientEditor = null) } }
            RecipeEditIntent.DeleteIngredient -> intent {
                val index = state.ingredientEditor?.index
                reduce { state.copy(ingredientEditor = null) }
                if (index != null) {
                    editWithUndo(EditMessage.IngredientDeleted) {
                        val removed = ingredients[index].key
                        copy(
                            ingredients = ingredients.filterIndexed { i, _ -> i != index },
                            steps = steps.map { s -> s.copy(linkedKeys = s.linkedKeys - removed) },
                        )
                    }
                }
            }
            RecipeEditIntent.AddSection -> edit {
                copy(ingredients = ingredients + EditIngredient.Section(newEditKey(), ""))
            }
            is RecipeEditIntent.SectionTitleChanged -> edit {
                copy(ingredients = ingredients.map { if (it is EditIngredient.Section && it.key == event.key) it.copy(title = event.title) else it })
            }
            is RecipeEditIntent.RemoveSection -> edit { copy(ingredients = ingredients.filterNot { it.key == event.key }) }
            is RecipeEditIntent.MoveIngredient -> edit { copy(ingredients = ingredients.moved(event.from, event.to)) }
            RecipeEditIntent.LoadUnits -> intent {
                if (state.units.isNotEmpty()) return@intent
                repository.units().onRight { units -> reduce { state.copy(units = units) } }
            }
            is RecipeEditIntent.FoodQueryChanged -> searchFoods(event.query)
            is RecipeEditIntent.ReadPaste -> parse(
                ParseMode.Paste,
                event.text.lines().map { it.trim() }.filter { it.isNotEmpty() },
            )
            RecipeEditIntent.MatchPlainText -> intent {
                parse(ParseMode.Match, state.draft.items.filter { it.isPlainText }.map { it.raw })
            }
            is RecipeEditIntent.ToggleParsedAsText -> intent {
                val review = state.parseReview ?: return@intent
                reduce {
                    state.copy(parseReview = review.copy(rows = review.rows.mapIndexed { i, r -> if (i == event.index) r.copy(asText = !r.asText) else r }))
                }
            }
            RecipeEditIntent.ApplyParsed -> applyParsed()
            RecipeEditIntent.DismissParsed -> intent { reduce { state.copy(parseReview = null) } }

            is CheckIntent -> onCheckEvent(event)

            RecipeEditIntent.AddStep -> edit { copy(steps = steps + EditStep(key = newEditKey())) }
            is RecipeEditIntent.StepTextChanged -> editStep(event.key) { copy(text = event.text) }
            is RecipeEditIntent.StepTitleChanged -> editStep(event.key) { copy(title = event.title) }
            is RecipeEditIntent.StepSummaryChanged -> editStep(event.key) { copy(summary = event.summary) }
            is RecipeEditIntent.StepSectionToggled -> editStep(event.key) { copy(isSection = !isSection, title = "") }
            is RecipeEditIntent.StepTimerChanged -> editStep(event.key) { copy(timerMinutes = event.minutes.coerceAtLeast(0)) }
            is RecipeEditIntent.StepLinkToggled -> editStep(event.stepKey) {
                copy(linkedKeys = if (event.ingredientKey in linkedKeys) linkedKeys - event.ingredientKey else linkedKeys + event.ingredientKey)
            }
            is RecipeEditIntent.MoveStep -> edit { copy(steps = steps.moved(event.from, event.to)) }
            is RecipeEditIntent.DeleteStep -> editWithUndo(EditMessage.StepDeleted) { copy(steps = steps.filterNot { it.key == event.key }) }

            is RecipeEditIntent.NutrientChanged -> edit {
                val value = event.value
                copy(nutrition = if (value.isBlank()) nutrition - event.nutrient else nutrition + (event.nutrient to value))
            }
            RecipeEditIntent.AddNote -> edit { copy(notes = notes + EditNote(key = newEditKey())) }
            is RecipeEditIntent.NoteTitleChanged -> edit { copy(notes = notes.map { if (it.key == event.key) it.copy(title = event.title) else it }) }
            is RecipeEditIntent.NoteTextChanged -> edit { copy(notes = notes.map { if (it.key == event.key) it.copy(text = event.text) else it }) }
            is RecipeEditIntent.DeleteNote -> edit { copy(notes = notes.filterNot { it.key == event.key }) }

            RecipeEditIntent.Save -> save(force = false)
            RecipeEditIntent.SaveAnyway -> intent {
                reduce { state.copy(conflict = null) }
                save(force = true)
            }
            RecipeEditIntent.DismissConflict -> intent { reduce { state.copy(conflict = null) } }
            RecipeEditIntent.Discard -> intent {
                closed = true
                autosaveJob?.cancel()
                repository.discard(recipeId)
                postSideEffect(RecipeEditSideEffect.Close)
            }
            RecipeEditIntent.DiscardForLatest -> intent {
                closed = true
                autosaveJob?.cancel()
                reduce { state.copy(conflict = null) }
                repository.discard(recipeId)
                repository.refreshRecipe(recipeId)
                postSideEffect(RecipeEditSideEffect.Close)
            }
            RecipeEditIntent.Undo -> {
                val snapshot = undoSnapshot ?: return
                undoSnapshot = null
                edit { snapshot }
            }
        }
    }

    private fun load() = intent {
        repository.open(recipeId).fold(
            ifLeft = { error -> reduce { state.copy(isLoading = false, loadError = error) } },
            ifRight = { opened ->
                session = opened
                reduce {
                    state.copy(
                        isLoading = false,
                        original = opened.original,
                        draft = opened.draft,
                        photoUrl = opened.photoUrl,
                        isOffline = opened.offline,
                    )
                }
                if (opened.resumed) postSideEffect(RecipeEditSideEffect.ShowMessage(EditMessage.Resumed))
                if (opened.offline) watchForConnection()
                startAutosave()
            },
        )
    }

    private fun observeOrganizers() {
        OrganizerKind.entries.forEach { kind ->
            intent {
                repository.organizers(kind).collect { list ->
                    reduce { state.copy(organizerOptions = state.organizerOptions + (kind to list)) }
                }
            }
        }
    }

    /** Copies the draft to the device a moment after the user stops typing. */
    private fun startAutosave() {
        autosaveJob?.cancel()
        autosaveJob = viewModelScope.launch {
            autosave.filterNotNull().debounce(autosaveMillis.milliseconds).collect { draft ->
                val current = stateFlow.value
                val s = session ?: return@collect
                if (closed || current.isSaving || !current.isDirty) return@collect
                repository.saveDraft(s, draft)
            }
        }
    }

    /** While offline, asks the server now and then whether it's back, to turn Save on again. */
    private fun watchForConnection() {
        if (onlineJob?.isActive == true) return
        onlineJob = viewModelScope.launch {
            while (true) {
                delay(onlineCheckMillis.milliseconds)
                if (repository.isOnline()) {
                    intent { reduce { state.copy(isOffline = false) } }
                    return@launch
                }
            }
        }
    }

    /**
     * Blocking, so the new text is in the state before the field's next keystroke. Through a plain
     * intent the field briefly got the previous text back and the caret jumped mid-word.
     */
    private fun edit(change: EditableRecipe.() -> EditableRecipe) = blockingIntent { applyEdit(change) }

    /** The edit itself, for intents that change the draft partway through. */
    private suspend fun applyEdit(change: EditableRecipe.() -> EditableRecipe) = subIntent {
        val next = state.draft.change()
        if (next == state.draft) return@subIntent
        reduce { state.copy(draft = next) }
        autosave.value = next
    }

    private fun editWithUndo(message: EditMessage, change: EditableRecipe.() -> EditableRecipe) = intent {
        undoSnapshot = state.draft
        applyEdit(change)
        postSideEffect(RecipeEditSideEffect.ShowMessage(message))
    }

    // Blocking for the same reason as edit: the ingredient sheet's amount and note are typed.
    private fun editIngredient(change: EditIngredient.Item.() -> EditIngredient.Item) = blockingIntent {
        val editor = state.ingredientEditor ?: return@blockingIntent
        reduce { state.copy(ingredientEditor = editor.copy(item = editor.item.change())) }
    }

    private fun editSubstitutions(change: (List<EditSubstitution>) -> List<EditSubstitution>) =
        editIngredient { copy(substitutions = substitutions?.let(change)) }

    private fun editStep(key: String, change: EditStep.() -> EditStep) = edit {
        copy(steps = steps.map { if (it.key == key) it.change() else it })
    }

    private fun message(message: EditMessage) = intent {
        postSideEffect(RecipeEditSideEffect.ShowMessage(message))
    }

    private fun searchFoods(query: String) {
        // The food search field is typed into too.
        blockingIntent { reduce { state.copy(foodQuery = query, isSearchingFoods = true) } }
        foodSearchJob?.cancel()
        foodSearchJob = viewModelScope.launch {
            delay(FOOD_SEARCH_DEBOUNCE_MILLIS.milliseconds)
            val result = repository.searchFoods(query.trim())
            intent {
                if (state.foodQuery != query) return@intent
                reduce { state.copy(foodResults = result.getOrNull() ?: state.foodResults, isSearchingFoods = false) }
            }
        }
    }

    private fun parse(mode: ParseMode, lines: List<String>) = intent {
        if (lines.isEmpty()) return@intent
        if (state.isOffline) {
            postSideEffect(RecipeEditSideEffect.ShowMessage(EditMessage.NeedsConnection))
            return@intent
        }
        reduce { state.copy(isParsing = true) }
        repository.parseIngredients(lines).fold(
            ifLeft = { error ->
                reduce { state.copy(isParsing = false, isOffline = state.isOffline || error == RecipeEditError.Offline) }
                if (error == RecipeEditError.Offline) watchForConnection()
                postSideEffect(RecipeEditSideEffect.ShowMessage(EditMessage.NeedsConnection))
            },
            ifRight = { parsed ->
                reduce { state.copy(isParsing = false, parseReview = ParseReview(mode, parsed.map { ParseRow(it) })) }
            },
        )
    }

    private fun applyParsed() = intent {
        val review = state.parseReview ?: return@intent
        val made = review.rows.map { row ->
            if (row.asText) EditIngredient.Item(key = row.line.item.key, raw = row.line.input)
            else row.line.item.copy(raw = "")
        }
        reduce { state.copy(parseReview = null) }
        when (review.mode) {
            ParseMode.Paste -> edit { copy(ingredients = ingredients + made) }
            ParseMode.Match -> edit {
                // Each plain line is replaced in place, keeping its key so step links survive.
                var next = 0
                copy(ingredients = ingredients.map { row ->
                    if (row is EditIngredient.Item && row.isPlainText && next < made.size) made[next++].copy(key = row.key) else row
                })
            }
        }
        val message = when (review.mode) {
            ParseMode.Paste -> EditMessage.IngredientsAdded(made.size)
            ParseMode.Match -> EditMessage.IngredientsMatched(made.size)
        }
        postSideEffect(RecipeEditSideEffect.ShowMessage(message))
    }

    // region Checking ingredients

    /** The reader and AI provider to offer, and whether this user may add foods. */
    private fun observeCheckSetup() = intent {
        combine(readerPreference.observe(), group.observe(), profile.observeUser()) { reader, details, user ->
            val ai = details?.ai?.takeIf { it.enabled }
            CheckSetup(
                reader = if (reader == IngredientReader.Ai && ai == null) readerPreference.default else reader,
                aiProvider = ai?.let { it.providers.firstOrNull { provider -> provider.id == it.main }?.name.orEmpty() },
                canCreate = user?.permissions?.canOrganize == true,
            )
        }.distinctUntilChanged().collect { setup -> reduce { state.copy(checkSetup = setup) } }
    }

    private fun onCheckEvent(event: CheckIntent) {
        when (event) {
            is CheckIntent.ReadPasted -> intent {
                val sources = event.text.lines().map { it.trim() }.filter { it.isNotEmpty() }.map { CheckSource(newEditKey(), it) }
                read(CheckState(ParseMode.Paste, sources, state.checkSetup.reader, opensFirst = event.openFirst))
            }
            is CheckIntent.ReadPlainText -> intent {
                if (state.isOffline) {
                    postSideEffect(RecipeEditSideEffect.ShowMessage(EditMessage.NeedsConnection))
                    return@intent
                }
                val sources = state.draft.items.filter { it.isPlainText }.map { CheckSource(it.key, it.raw.trim()) }
                read(CheckState(ParseMode.Match, sources, state.checkSetup.reader, opensFirst = event.openFirst))
            }
            is CheckIntent.ReadAllAgain -> intent {
                val check = state.check ?: return@intent
                event.reader?.let { readerPreference.set(it) }
                read(check.copy(reader = event.reader ?: check.reader))
            }
            is CheckIntent.ReadOneAgain -> readOne(event.reader)
            CheckIntent.Apply -> applyChecked()
            CheckIntent.AddAsText -> intent {
                val check = state.check?.takeIf { it.mode == ParseMode.Paste } ?: return@intent
                reduce { state.copy(check = check.copy(lines = check.sources.map { CheckLine(it.key, it.text, asText = true) })) }
                applyChecked()
            }
            CheckIntent.Close -> intent { reduce { state.copy(check = null) } }
            else -> {
                // Blocking like edit: the amount, note and search fields are typed into.
                blockingIntent { reduce { state.copy(check = state.check?.after(event)) } }
                // Without the server's list, the picker shows what a search finds.
                val check = stateFlow.value.check
                if (check != null && check.book == null && check.picker != null && check.picker != CheckPicker.Unit) {
                    val typed = check.query.trim().ifEmpty { check.current?.missingFood.orEmpty() }
                    if (event is CheckIntent.PickerOpened || event is CheckIntent.QueryChanged) searchFoods(typed)
                }
            }
        }
    }

    /** Reads every line of [start] from the beginning, showing the reading and failed screens. */
    private suspend fun read(start: CheckState) = subIntent {
        if (start.sources.isEmpty()) return@subIntent
        val id = ++lastReadId
        reduce {
            state.copy(
                check = start.copy(
                    phase = CheckPhase.Reading, lines = emptyList(), index = null, isRereading = false,
                    picker = null, query = "", readId = id,
                )
            )
        }
        val result = repository.readIngredients(start.sources.map { it.text }, start.reader, start.book)
        // Closed or started again meanwhile: this answer is no longer wanted.
        if (state.check?.readId != id) return@subIntent
        result.fold(
            ifLeft = { error ->
                reduce { state.copy(check = state.check?.copy(phase = CheckPhase.Failed), isOffline = state.isOffline || error == RecipeEditError.Offline) }
                if (error == RecipeEditError.Offline) watchForConnection()
            },
            ifRight = { reading -> reduce { state.copy(check = state.check?.withReading(reading)) } },
        )
    }

    private fun readOne(reader: IngredientReader) = intent {
        val check = state.check ?: return@intent
        val line = check.current ?: return@intent
        val id = ++lastReadId
        reduce { state.copy(check = check.copy(isRereading = true, reader = reader, readId = id).after(CheckIntent.PickerClosed)) }
        readerPreference.set(reader)
        val source = CheckSource(line.key, line.input)
        val result = repository.readIngredients(listOf(line.input), reader, check.book)
        if (state.check?.readId != id) return@intent
        result.fold(
            ifLeft = {
                reduce { state.copy(check = state.check?.copy(isRereading = false)) }
                postSideEffect(RecipeEditSideEffect.ShowMessage(EditMessage.ReadFailed))
            },
            ifRight = { reading ->
                val fresh = source.toLine(reading.lines.single(), wasFlagged = line.flagged)
                reduce {
                    state.copy(
                        check = state.check?.let { now ->
                            now.copy(
                                isRereading = false,
                                book = now.book ?: reading.book,
                                lines = now.lines.map { if (it.key == fresh.key) fresh else it },
                            )
                        }
                    )
                }
            },
        )
    }

    private fun applyChecked() = intent {
        val check = state.check ?: return@intent
        if (check.lines.isEmpty()) return@intent
        reduce { state.copy(check = null) }
        applyEdit { withChecked(check) }
        val message = when (check.mode) {
            ParseMode.Paste -> EditMessage.IngredientsAdded(check.keptCount).takeIf { check.keptCount > 0 }
            ParseMode.Match -> EditMessage.IngredientsMatched(check.matchedCount).takeIf { check.matchedCount > 0 }
        }
        message?.let { postSideEffect(RecipeEditSideEffect.ShowMessage(it)) }
    }

    // endregion

    private fun save(force: Boolean) = intent {
        val current = session ?: return@intent
        if (!state.isDirty || state.isSaving) return@intent
        if (state.isOffline) {
            postSideEffect(RecipeEditSideEffect.ShowMessage(EditMessage.SaveOffline))
            return@intent
        }
        if (state.draft.name.isBlank()) {
            reduce { state.copy(showNameError = true) }
            postSideEffect(RecipeEditSideEffect.ShowMessage(EditMessage.NameRequired))
            return@intent
        }
        reduce { state.copy(isSaving = true, showNameError = false) }
        val draft = state.draft
        repository.save(current, draft, force).fold(
            ifLeft = { error ->
                reduce { state.copy(isSaving = false) }
                when (error) {
                    is RecipeEditError.Conflict -> reduce { state.copy(conflict = ConflictInfo(error.savedAt)) }
                    RecipeEditError.Offline -> {
                        reduce { state.copy(isOffline = true) }
                        watchForConnection()
                        postSideEffect(RecipeEditSideEffect.ShowMessage(EditMessage.SaveOffline))
                    }
                    RecipeEditError.Forbidden -> postSideEffect(RecipeEditSideEffect.ShowMessage(EditMessage.Forbidden))
                    else -> postSideEffect(RecipeEditSideEffect.ShowMessage(EditMessage.SaveFailed))
                }
                // Part of the save may have gone through (new foods, the fields before the photo);
                // the stored draft knows, so pick it up as the new starting point.
                repository.open(recipeId).onRight { reopened ->
                    session = reopened
                    // With the ids of anything it made, unless more was typed while it was saving.
                    reduce { state.copy(original = reopened.original, draft = if (state.draft == draft) reopened.draft else state.draft) }
                }
            },
            ifRight = { saved ->
                // Read the recipe again: its slug, photo and timestamps may all have changed.
                val reopened = repository.open(recipeId).getOrNull()
                session = reopened ?: current.copy(original = draft, draft = draft)
                reduce {
                    state.copy(
                        isSaving = false,
                        original = reopened?.original ?: draft,
                        draft = reopened?.draft ?: draft,
                        photoUrl = reopened?.photoUrl ?: state.photoUrl,
                    )
                }
                postSideEffect(RecipeEditSideEffect.ShowMessage(if (saved.aliasesSaved) EditMessage.Saved else EditMessage.SavedWithoutAliases))
            },
        )
    }

    private companion object {
        const val AUTOSAVE_MILLIS = 400L
        const val ONLINE_CHECK_MILLIS = 15_000L
        const val FOOD_SEARCH_DEBOUNCE_MILLIS = 250L
    }
}

private fun EditOrganizer.sameAs(other: EditOrganizer): Boolean =
    if (id != null && other.id != null) id == other.id else name.equals(other.name, ignoreCase = true)

private fun <T> List<T>.moved(from: Int, to: Int): List<T> {
    if (from !in indices || to !in indices || from == to) return this
    val list = toMutableList()
    list.add(to, list.removeAt(from))
    return list
}
