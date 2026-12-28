package dev.juanrincon.opensimmer.timeline.data.di

import dev.juanrincon.opensimmer.core.di.AuthClient
import dev.juanrincon.opensimmer.core.data.local.OpenSimmerDatabase
import dev.juanrincon.opensimmer.core.domain.ResettableCache
import dev.juanrincon.opensimmer.timeline.data.DefaultTimelineRepository
import dev.juanrincon.opensimmer.timeline.data.local.TimelineEventDao
import dev.juanrincon.opensimmer.timeline.data.remote.TimelineNetworkClient
import dev.juanrincon.opensimmer.timeline.domain.TimelineRepository
import org.koin.dsl.binds
import org.koin.dsl.module

internal val timelineDataModule = module {
    single<TimelineNetworkClient> { TimelineNetworkClient(get(qualifier = AuthClient)) }
    single<TimelineEventDao> { get<OpenSimmerDatabase>().timelineEventDao() }
    single { DefaultTimelineRepository(get(), get(), get(), get(), get(), get(), get()) } binds arrayOf(
        TimelineRepository::class,
        ResettableCache::class,
    )
}
