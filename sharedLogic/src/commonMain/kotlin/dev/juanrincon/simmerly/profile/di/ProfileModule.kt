package dev.juanrincon.simmerly.profile.di

import dev.juanrincon.simmerly.core.data.local.SimmerlyDatabase
import dev.juanrincon.simmerly.core.di.AuthClient
import dev.juanrincon.simmerly.core.domain.ResettableCache
import dev.juanrincon.simmerly.profile.data.DefaultGroupRepository
import dev.juanrincon.simmerly.profile.data.DefaultHouseholdRepository
import dev.juanrincon.simmerly.about.presentation.FeedbackViewModel
import dev.juanrincon.simmerly.about.presentation.LicensesViewModel
import dev.juanrincon.simmerly.profile.data.DefaultInviteRepository
import dev.juanrincon.simmerly.profile.data.DefaultMembersRepository
import dev.juanrincon.simmerly.profile.data.DefaultProfileRepository
import dev.juanrincon.simmerly.profile.data.local.AccountDao
import dev.juanrincon.simmerly.profile.data.local.GroupSettingsDao
import dev.juanrincon.simmerly.profile.data.local.HouseholdDao
import dev.juanrincon.simmerly.profile.data.local.HouseholdMemberDao
import dev.juanrincon.simmerly.profile.data.local.ProfileSnapshotDao
import dev.juanrincon.simmerly.profile.data.remote.AccountNetworkClient
import dev.juanrincon.simmerly.profile.data.remote.GroupNetworkClient
import dev.juanrincon.simmerly.profile.data.remote.HouseholdNetworkClient
import dev.juanrincon.simmerly.profile.data.remote.InviteNetworkClient
import dev.juanrincon.simmerly.profile.data.remote.ProfileNetworkClient
import dev.juanrincon.simmerly.profile.domain.GroupRepository
import dev.juanrincon.simmerly.profile.domain.HouseholdRepository
import dev.juanrincon.simmerly.profile.domain.InviteRepository
import dev.juanrincon.simmerly.profile.domain.MembersRepository
import dev.juanrincon.simmerly.profile.domain.ProfileRepository
import dev.juanrincon.simmerly.profile.presentation.AppearanceViewModel
import dev.juanrincon.simmerly.profile.presentation.EditProfileViewModel
import dev.juanrincon.simmerly.profile.presentation.AiPromptEditViewModel
import dev.juanrincon.simmerly.profile.presentation.AiPromptsViewModel
import dev.juanrincon.simmerly.profile.presentation.GroupSettingsViewModel
import dev.juanrincon.simmerly.profile.presentation.HouseholdSettingsViewModel
import dev.juanrincon.simmerly.profile.presentation.InviteViewModel
import dev.juanrincon.simmerly.profile.presentation.MembersViewModel
import dev.juanrincon.simmerly.profile.presentation.ProfileScreenViewModel
import dev.juanrincon.simmerly.profile.presentation.SwitchServerViewModel
import dev.juanrincon.simmerly.profile.presentation.ProfileViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.binds
import org.koin.dsl.module

val profileModule = module {
    single { ProfileNetworkClient(get(qualifier = AuthClient)) }
    single { AccountNetworkClient(get(qualifier = AuthClient)) }
    single { InviteNetworkClient(get(qualifier = AuthClient)) }
    single { HouseholdNetworkClient(get(qualifier = AuthClient)) }
    single<HouseholdDao> { get<SimmerlyDatabase>().householdDao() }
    single<HouseholdRepository> { DefaultHouseholdRepository(get(), get(), get(), get(), get()) }
    single { GroupNetworkClient(get(qualifier = AuthClient)) }
    single<GroupSettingsDao> { get<SimmerlyDatabase>().groupSettingsDao() }
    single { DefaultGroupRepository(get(), get(), get(), get()) } binds arrayOf(
        GroupRepository::class,
        ResettableCache::class,
    )
    single<HouseholdMemberDao> { get<SimmerlyDatabase>().householdMemberDao() }
    single<MembersRepository> { DefaultMembersRepository(get(), get(), get(), get(), get()) }
    single<ProfileSnapshotDao> { get<SimmerlyDatabase>().profileSnapshotDao() }
    single<AccountDao> { get<SimmerlyDatabase>().accountDao() }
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
