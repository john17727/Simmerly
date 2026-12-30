package dev.juanrincon.opensimmer.search.presentation.di

import dev.juanrincon.opensimmer.search.presentation.SearchViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val searchModule = module {
    viewModel { SearchViewModel(get(), get(), get(), get()) }
}
