package dev.juanrincon.opensimmer.profile.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.juanrincon.opensimmer.profile.domain.ProfileRepository
import dev.juanrincon.opensimmer.profile.presentation.model.UiUser
import dev.juanrincon.opensimmer.settings.domain.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** The signed-in user as the navigation bar shows them: first name, photo and update badge. */
class ProfileViewModel(
    repository: ProfileRepository,
    settings: SettingsRepository,
) : ViewModel() {

    val user: StateFlow<UiUser?> = combine(
        repository.observeUser(),
        repository.observeSnapshot(),
        settings.observe(),
    ) { user, snapshot, deviceSettings ->
        user?.let {
            UiUser(
                name = it.fullName.substringBefore(" ").ifBlank { it.username },
                image = it.image,
                hasUpdate = it.admin && snapshot?.updateAvailable == true &&
                    deviceSettings.dismissedUpdateVersion != snapshot.latestVersion,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)
}
