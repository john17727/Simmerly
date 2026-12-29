package dev.juanrincon.opensimmer.profile.presentation.orbit

import dev.juanrincon.opensimmer.recipes.domain.model.UserPermissions
import dev.juanrincon.opensimmer.reminders.domain.remindersSupported

enum class ProfileSection { Device, Household, Group, Server, About }

enum class ProfileRowKind { Link, Switch, Web, Danger }

/** Every row on the Profile screen, in display order within its section. */
enum class ProfileRow(
    val section: ProfileSection,
    val kind: ProfileRowKind,
    /** Mealie web path for [ProfileRowKind.Web] rows. */
    val webPath: String? = null,
) {
    Appearance(ProfileSection.Device, ProfileRowKind.Link),
    StartScreen(ProfileSection.Device, ProfileRowKind.Link),
    Amounts(ProfileSection.Device, ProfileRowKind.Link),
    KeepScreenOn(ProfileSection.Device, ProfileRowKind.Switch),
    CheckedToBottom(ProfileSection.Device, ProfileRowKind.Switch),
    Reminders(ProfileSection.Device, ProfileRowKind.Link),
    OfflineRecipes(ProfileSection.Device, ProfileRowKind.Link),
    Haptics(ProfileSection.Device, ProfileRowKind.Switch),

    HouseholdSettings(ProfileSection.Household, ProfileRowKind.Link),
    Members(ProfileSection.Household, ProfileRowKind.Link),
    Webhooks(ProfileSection.Household, ProfileRowKind.Web, "/household/webhooks"),
    Notifiers(ProfileSection.Household, ProfileRowKind.Web, "/household/notifiers"),

    GroupSettings(ProfileSection.Group, ProfileRowKind.Link),
    ManageData(ProfileSection.Group, ProfileRowKind.Web, "/group/data/foods"),
    DataMigrations(ProfileSection.Group, ProfileRowKind.Web, "/group/migrations"),

    ServerStatus(ProfileSection.Server, ProfileRowKind.Link),
    SwitchServer(ProfileSection.Server, ProfileRowKind.Link),
    SignOut(ProfileSection.Server, ProfileRowKind.Danger),

    SourceCode(ProfileSection.About, ProfileRowKind.Web, "https://github.com/john17727/OpenSimmer"),
    SendFeedback(ProfileSection.About, ProfileRowKind.Link),
    PrivacyPolicy(ProfileSection.About, ProfileRowKind.Web, "https://john17727.github.io/OpenSimmer/privacy"),
    Licenses(ProfileSection.About, ProfileRowKind.Link),

    // Buttons on the account header; not listed in a section.
    EditProfile(ProfileSection.Device, ProfileRowKind.Link),
    Invite(ProfileSection.Household, ProfileRowKind.Link);

    /** Whether this row is shown for a user with [permissions] on this platform. Hidden, not disabled. */
    fun isVisibleFor(permissions: UserPermissions): Boolean = when (this) {
        // Household and Group settings open read-only for everyone else.
        Webhooks, Notifiers -> permissions.canManageHousehold
        DataMigrations -> permissions.canManage
        ManageData -> permissions.canOrganize
        Reminders -> remindersSupported
        else -> true
    }

    /**
     * Rows that need the server; disabled while offline. Household settings, Members and Group
     * settings keep their own copies and show their offline state instead.
     */
    val needsServer: Boolean
        get() = this != HouseholdSettings && this != Members && this != GroupSettings &&
            (section == ProfileSection.Household || section == ProfileSection.Group)
}

private val HEADER_ROWS = setOf(ProfileRow.EditProfile, ProfileRow.Invite)

data class ProfileSectionUi(
    val section: ProfileSection,
    val rows: List<ProfileRow>,
)

/** Sections hide entirely when every row in them is hidden; the error state hides server-backed sections. */
internal fun visibleSections(state: ProfileState): List<ProfileSectionUi> =
    ProfileSection.entries.mapNotNull { section ->
        if (state.status == ProfileStatus.Error &&
            (section == ProfileSection.Household || section == ProfileSection.Group)
        ) {
            return@mapNotNull null
        }
        val rows = ProfileRow.entries.filter {
            it.section == section && it !in HEADER_ROWS && it.isVisibleFor(state.permissions)
        }
        rows.takeIf { it.isNotEmpty() }?.let { ProfileSectionUi(section, it) }
    }
