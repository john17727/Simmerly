package dev.juanrincon.opensimmer.cookbooks.presentation.di

import dev.juanrincon.opensimmer.cookbooks.presentation.CookbookViewModel
import dev.juanrincon.opensimmer.cookbooks.presentation.CookbooksViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val cookbookPresentationModule = module {
    viewModelOf(::CookbooksViewModel)
    viewModel { [cookbookId: String] -> CookbookViewModel(cookbookId, get()) }
}
