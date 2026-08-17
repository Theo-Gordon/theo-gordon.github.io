package com.theogordon.commutenow.di

import com.theogordon.commutenow.BuildConfig
import com.theogordon.commutenow.data.CommuteRepository
import com.theogordon.commutenow.data.FakeSources
import com.theogordon.commutenow.data.TransitSourceProvider
import com.theogordon.commutenow.data.bikeshare.GbfsBikeShareSource
import com.theogordon.commutenow.data.settings.CommuteSettings
import com.theogordon.commutenow.data.settings.InMemorySettingsStore
import com.theogordon.commutenow.data.settings.SettingsStore
import com.theogordon.commutenow.data.transit.FiveElevenTransitSource

/**
 * Hand-rolled wiring.
 *
 * A one-screen personal app does not earn a DI framework — the whole graph is four objects and
 * it is visible in one screen of code. Revisit if the widget and the app start needing genuinely
 * different scopes.
 */
object ServiceLocator {

    /**
     * Flipped to false once the real sources are implemented. Until then the app runs end to end
     * on [FakeSources], which is what makes the scaffold reviewable rather than a pile of TODOs.
     */
    private const val USE_FAKE_SOURCES = true

    val settingsStore: SettingsStore by lazy { InMemorySettingsStore() }

    val repository: CommuteRepository by lazy {
        if (USE_FAKE_SOURCES) {
            CommuteRepository(
                settingsStore = settingsStore,
                transitSource = TransitSourceProvider { FakeSources.transit() },
                bikeShareSource = FakeSources.bikeShare(),
            )
        } else {
            CommuteRepository(
                settingsStore = settingsStore,
                transitSource = TransitSourceProvider { FiveElevenTransitSource(BuildConfig.FIVE_ELEVEN_API_KEY) },
                // TODO: read the discovery URL from settings once SettingsStore persists —
                //  the repository resolves settings per-fetch, this constructor does not.
                bikeShareSource = GbfsBikeShareSource(CommuteSettings.PLACEHOLDER.gbfsDiscoveryUrl),
            )
        }
    }
}
