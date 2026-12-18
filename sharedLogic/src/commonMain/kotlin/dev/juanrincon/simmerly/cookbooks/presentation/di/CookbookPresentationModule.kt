package dev.juanrincon.simmerly.cookbooks.presentation.di

import dev.juanrincon.simmerly.cookbooks.presentation.CookbookViewModel
import dev.juanrincon.simmerly.cookbooks.presentation.CookbooksViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val cookbookPresentationModule = module {
    viewModelOf(::CookbooksViewModel)
    viewModel { (cookbookId: String) -> CookbookViewModel(cookbookId, get()) }
}
