package dev.juanrincon.opensimmer.profile.di

import dev.juanrincon.opensimmer.core.data.local.OpenSimmerDatabase
import dev.juanrincon.opensimmer.core.di.AuthClient
import dev.juanrincon.opensimmer.core.domain.ResettableCache
import dev.juanrincon.opensimmer.profile.data.DefaultGroupRepository
import dev.juanrincon.opensimmer.profile.data.DefaultHouseholdRepository
import dev.juanrincon.opensimmer.about.presentation.FeedbackViewModel
import dev.juanrincon.opensimmer.about.presentation.LicensesViewModel
import dev.juanrincon.opensimmer.profile.data.DefaultInviteRepository
import dev.juanrincon.opensimmer.profile.data.DefaultMembersRepository
import dev.juanrincon.opensimmer.profile.data.DefaultProfileRepository
import dev.juanrincon.opensimmer.profile.data.local.AccountDao
import dev.juanrincon.opensimmer.profile.data.local.GroupSettingsDao
import dev.juanrincon.opensimmer.profile.data.local.HouseholdDao
import dev.juanrincon.opensimmer.profile.data.local.HouseholdMemberDao
import dev.juanrincon.opensimmer.profile.data.local.ProfileSnapshotDao
import dev.juanrincon.opensimmer.profile.data.remote.AccountNetworkClient
import dev.juanrincon.opensimmer.profile.data.remote.GroupNetworkClient
import dev.juanrincon.opensimmer.profile.data.remote.HouseholdNetworkClient
import dev.juanrincon.opensimmer.profile.data.remote.InviteNetworkClient
import dev.juanrincon.opensimmer.profile.data.remote.ProfileNetworkClient
import dev.juanrincon.opensimmer.profile.domain.GroupRepository
import dev.juanrincon.opensimmer.profile.domain.HouseholdRepository
import dev.juanrincon.opensimmer.profile.domain.InviteRepository
import dev.juanrincon.opensimmer.profile.domain.MembersRepository
import dev.juanrincon.opensimmer.profile.domain.ProfileRepository
import dev.juanrincon.opensimmer.profile.presentation.AppearanceViewModel
import dev.juanrincon.opensimmer.profile.presentation.EditProfileViewModel
import dev.juanrincon.opensimmer.profile.presentation.AiPromptEditViewModel
import dev.juanrincon.opensimmer.profile.presentation.AiPromptsViewModel
import dev.juanrincon.opensimmer.profile.presentation.GroupSettingsViewModel
import dev.juanrincon.opensimmer.profile.presentation.HouseholdSettingsViewModel
import dev.juanrincon.opensimmer.profile.presentation.InviteViewModel
import dev.juanrincon.opensimmer.profile.presentation.MembersViewModel
import dev.juanrincon.opensimmer.profile.presentation.ProfileScreenViewModel
import dev.juanrincon.opensimmer.profile.presentation.SwitchServerViewModel
import dev.juanrincon.opensimmer.profile.presentation.ProfileViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.binds
import org.koin.dsl.module

val profileModule = module {
    single { ProfileNetworkClient(get(qualifier = AuthClient)) }
    single { AccountNetworkClient(get(qualifier = AuthClient)) }
    single { InviteNetworkClient(get(qualifier = AuthClient)) }
    single { HouseholdNetworkClient(get(qualifier = AuthClient)) }
    single<HouseholdDao> { get<OpenSimmerDatabase>().householdDao() }
    single<HouseholdRepository> { DefaultHouseholdRepository(get(), get(), get(), get(), get()) }
    single { GroupNetworkClient(get(qualifier = AuthClient)) }
    single<GroupSettingsDao> { get<OpenSimmerDatabase>().groupSettingsDao() }
    single { DefaultGroupRepository(get(), get(), get(), get()) } binds arrayOf(
        GroupRepository::class,
        ResettableCache::class,
    )
    single<HouseholdMemberDao> { get<OpenSimmerDatabase>().householdMemberDao() }
    single<MembersRepository> { DefaultMembersRepository(get(), get(), get(), get(), get()) }
    single<ProfileSnapshotDao> { get<OpenSimmerDatabase>().profileSnapshotDao() }
    single<AccountDao> { get<OpenSimmerDatabase>().accountDao() }
    single<ProfileRepository> {
        DefaultProfileRepository(get(), get(), get(), get(), get(), get(), get(), get(), get())
    }
    single<InviteRepository> { DefaultInviteRepository(get(), get(), get()) }
    viewModelOf(::ProfileViewModel)
    viewModelOf(::ProfileScreenViewModel)
    viewModelOf(::SwitchServerViewModel)
    viewModelOf(::AppearanceViewModel)
    viewModelOf(::EditProfileViewModel)
    viewModelOf(::InviteViewModel)
    viewModelOf(::HouseholdSettingsViewModel)
    viewModelOf(::MembersViewModel)
    viewModelOf(::GroupSettingsViewModel)
    viewModelOf(::AiPromptsViewModel)
    viewModelOf(::AiPromptEditViewModel)
    viewModelOf(::FeedbackViewModel)
    viewModelOf(::LicensesViewModel)
}
