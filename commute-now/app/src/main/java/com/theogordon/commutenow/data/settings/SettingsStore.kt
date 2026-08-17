package com.theogordon.commutenow.data.settings

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Reads and writes [CommuteSettings].
 *
 * Scaffold note: the real implementation is DataStore-backed (see DESIGN.md, "Storage"). This
 * interface exists now so the repository and view model are written against the final shape.
 */
interface SettingsStore {
    val settings: Flow<CommuteSettings>
    suspend fun update(settings: CommuteSettings)
}

/** Non-persistent stand-in used until the DataStore implementation lands. */
class InMemorySettingsStore(
    initial: CommuteSettings = CommuteSettings.PLACEHOLDER,
) : SettingsStore {
    private val state = MutableStateFlow(initial)
    override val settings: Flow<CommuteSettings> = state.asStateFlow()

    override suspend fun update(settings: CommuteSettings) {
        state.value = settings
    }
}
