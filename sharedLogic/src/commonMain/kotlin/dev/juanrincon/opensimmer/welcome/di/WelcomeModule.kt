package dev.juanrincon.opensimmer.welcome.di

import dev.juanrincon.opensimmer.welcome.presentation.WelcomeViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val welcomeModule = module {
    viewModelOf(::WelcomeViewModel)
}