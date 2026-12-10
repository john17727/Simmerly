package dev.juanrincon.simmerly.reminders

import assertk.assertThat
import assertk.assertions.isFalse
import dev.juanrincon.simmerly.profile.presentation.orbit.ProfileRow
import dev.juanrincon.simmerly.recipes.domain.model.UserPermissions
import kotlin.test.Test

class RemindersRowTest {
    @Test
    fun `desktop hides the Reminders row`() {
        assertThat(ProfileRow.Reminders.isVisibleFor(UserPermissions())).isFalse()
    }
}
