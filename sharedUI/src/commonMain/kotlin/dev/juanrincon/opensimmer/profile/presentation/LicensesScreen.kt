package dev.juanrincon.opensimmer.profile.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.SoupKitchen
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.juanrincon.opensimmer.about.domain.APP_PROJECT_ID
import dev.juanrincon.opensimmer.about.domain.BUNDLED_LICENSE_TEXTS
import dev.juanrincon.opensimmer.about.domain.OpenSourceProject
import dev.juanrincon.opensimmer.about.domain.ProjectKind
import dev.juanrincon.opensimmer.about.domain.ProjectLicense
import dev.juanrincon.opensimmer.about.domain.OPENSIMMER_REPO_URL
import dev.juanrincon.opensimmer.about.presentation.LicensesIntent
import dev.juanrincon.opensimmer.about.presentation.LicensesState
import dev.juanrincon.opensimmer.about.presentation.LicensesViewModel
import dev.juanrincon.opensimmer.core.presentation.BackHandler
import dev.juanrincon.opensimmer.core.presentation.OutlinedSurface
import dev.juanrincon.opensimmer.core.presentation.SyncedTextField
import dev.juanrincon.opensimmer.core.presentation.UiText
import dev.juanrincon.opensimmer.core.presentation.asString
import dev.juanrincon.opensimmer.core.presentation.rememberAppVersion
import dev.juanrincon.opensimmer.profile.presentation.components.SubScreenHeader
import dev.juanrincon.opensimmer.profile.presentation.components.SubScreenScaffold
import dev.juanrincon.opensimmer.theme.OpenSimmerTheme
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import opensimmer.shared.generated.resources.*
import opensimmer.shared.generated.resources.Res

/** The [ProfileDestinations.Sub.page] of one project's license, e.g. "lib:github:ktorio/ktor". */
internal const val LICENSE_PAGE_PREFIX = "lib:"

internal fun licensePage(id: String) = LICENSE_PAGE_PREFIX + id

/** The licenses list as a phone screen. */
@Composable
fun LicensesRoute(
    onBack: () -> Unit,
    onOpenProject: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LicensesViewModel = koinViewModel(),
) {
    val state by viewModel.stateFlow.collectAsState()
    LoadLicenses(viewModel)
    LicensesScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onBack = onBack,
        onOpenProject = onOpenProject,
        modifier = modifier,
    )
}

/** The list as a phone screen drawn from state. */
@Composable
internal fun LicensesScreen(
    state: LicensesState,
    onEvent: (LicensesIntent) -> Unit,
    onBack: () -> Unit,
    onOpenProject: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    SubScreenScaffold(
        title = stringResource(Res.string.profile_row_licenses),
        onBack = onBack,
        modifier = modifier.fillMaxSize(),
    ) { padding ->
        LicensesBody(
            state = state,
            onEvent = onEvent,
            onOpenProject = onOpenProject,
            pane = false,
            modifier = Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        )
    }
}

/** One project's license as a phone screen. */
@Composable
fun LicenseDetailRoute(
    id: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LicensesViewModel = koinViewModel(),
) {
    val state by viewModel.stateFlow.collectAsState()
    LoadLicenses(viewModel)
    val project = state.project(id)
    LicenseDetailScreen(
        project = project,
        text = project?.let(state::textOf),
        onBack = onBack,
        modifier = modifier,
    )
}

/** One project's license as a phone screen; [project] is null until the catalog has loaded. */
@Composable
internal fun LicenseDetailScreen(
    project: OpenSourceProject?,
    text: String?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SubScreenScaffold(
        title = project?.name.orEmpty(),
        onBack = onBack,
        backLabel = stringResource(Res.string.licenses_back),
        modifier = modifier.fillMaxSize(),
    ) { padding ->
        Box(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp)) {
            if (project != null) LicenseDetailBody(project, text)
        }
    }
}

/**
 * Licenses inside the two-pane layout's detail pane. A project's license opens in the same pane,
 * with its own back arrow, like Server details' Storage and Backups.
 */
@Composable
fun LicensesPaneRoute(
    breadcrumb: String,
    onBack: () -> Unit,
    viewModel: LicensesViewModel = koinViewModel(),
) {
    val state by viewModel.stateFlow.collectAsState()
    LoadLicenses(viewModel)
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    LicensesPane(
        state = state,
        onEvent = viewModel::onEvent,
        openId = openId,
        onOpenProject = { openId = it },
        breadcrumb = breadcrumb,
        onBack = onBack,
    )
}

/** The detail pane drawn from state: the list, or the license of [openId]. A null project goes back to the list. */
@Composable
internal fun LicensesPane(
    state: LicensesState,
    onEvent: (LicensesIntent) -> Unit,
    openId: String?,
    onOpenProject: (String?) -> Unit,
    breadcrumb: String,
    onBack: () -> Unit,
) {
    val project = openId?.let(state::project)
    if (openId != null) {
        val close = { onOpenProject(null) }
        BackHandler(onBack = close)
        SubScreenHeader(
            breadcrumb = stringResource(Res.string.profile_row_licenses),
            title = project?.name.orEmpty(),
            onBack = close,
            backLabel = stringResource(Res.string.licenses_back),
        )
        if (project != null) {
            LicenseDetailBody(project, state.textOf(project), Modifier.padding(bottom = 32.dp))
        }
    } else {
        SubScreenHeader(breadcrumb = breadcrumb, title = stringResource(Res.string.profile_row_licenses), onBack = onBack)
        LicensesBody(
            state = state,
            onEvent = onEvent,
            onOpenProject = onOpenProject,
            pane = true,
            modifier = Modifier.padding(bottom = 32.dp),
        )
    }
}

/** Hands the bundled catalog and license texts to the ViewModel the first time. */
@Composable
private fun LoadLicenses(viewModel: LicensesViewModel) {
    val appVersion = rememberAppVersion()
    LaunchedEffect(viewModel) {
        val catalog = runCatching { Res.readBytes("files/aboutlibraries.json").decodeToString() }.getOrDefault("{}")
        val texts = BUNDLED_LICENSE_TEXTS.mapNotNull { id ->
            runCatching { Res.readBytes("files/licenses/$id.txt").decodeToString() }.getOrNull()?.let { id to it }
        }.toMap()
        viewModel.onEvent(LicensesIntent.Load(catalog, texts, appVersion))
    }
}

@Composable
internal fun LicensesBody(
    state: LicensesState,
    onEvent: (LicensesIntent) -> Unit,
    onOpenProject: (String) -> Unit,
    pane: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(verticalArrangement = Arrangement.spacedBy(20.dp), modifier = modifier.fillMaxWidth()) {
        if (state.loading) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            return@Column
        }
        val app = state.app
        if (app != null && state.query.isBlank()) {
            AppLicenseCard(app, onViewLicense = { onOpenProject(APP_PROJECT_ID) })
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            LicenseSearchField(
                query = state.query,
                total = state.totalCount,
                onQueryChange = { onEvent(LicensesIntent.QueryChanged(it)) },
                onClear = { onEvent(LicensesIntent.ClearSearch) },
            )
            LicenseFilters(
                filters = state.filters,
                selected = state.filter,
                onSelect = { onEvent(LicensesIntent.FilterSelected(it)) },
                wrap = pane,
            )
        }
        val libraries = state.visibleLibraries
        if (libraries.isNotEmpty()) {
            ProjectSection(
                icon = Icons.Rounded.ViewInAr,
                title = stringResource(Res.string.licenses_libraries),
                subtitle = null,
                projects = libraries,
                onOpen = onOpenProject,
            )
        }
        val fonts = state.visibleFonts
        if (fonts.isNotEmpty()) {
            ProjectSection(
                icon = Icons.Rounded.TextFields,
                title = stringResource(Res.string.licenses_fonts),
                subtitle = stringResource(Res.string.licenses_fonts_sub).takeIf { state.browsing },
                projects = fonts,
                onOpen = onOpenProject,
            )
        }
        if (state.isEmpty) {
            LicensesEmpty(state.query, onClear = { onEvent(LicensesIntent.ClearSearch) })
        }
    }
}

@Composable
private fun AppLicenseCard(app: OpenSourceProject, onViewLicense: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.primary),
                ) {
                    Icon(Icons.Rounded.SoupKitchen, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.onPrimary)
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(Res.string.licenses_app_title, app.version.orEmpty()).trim(),
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        app.license?.name.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                stringResource(Res.string.licenses_app_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = onViewLicense, modifier = Modifier.weight(1f).height(40.dp)) {
                    Icon(Icons.Rounded.Description, null, Modifier.size(18.dp))
                    Text(stringResource(Res.string.licenses_view_license), modifier = Modifier.padding(start = 8.dp), maxLines = 1)
                }
                OutlinedButton(
                    onClick = { runCatching { uriHandler.openUri(OPENSIMMER_REPO_URL) } },
                    modifier = Modifier.weight(1f).height(40.dp),
                ) {
                    Text(stringResource(Res.string.licenses_source_code), maxLines = 1)
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.padding(start = 8.dp).size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun LicenseSearchField(query: String, total: Int, onQueryChange: (String) -> Unit, onClear: () -> Unit) {
    SyncedTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        placeholder = { Text(stringResource(Res.string.licenses_search, total)) },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = stringResource(Res.string.licenses_search_label)) },
        trailingIcon = if (query.isNotEmpty()) {
            {
                IconButton(onClick = onClear) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(Res.string.licenses_clear_search))
                }
            }
        } else null,
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        modifier = Modifier.fillMaxWidth().height(56.dp),
    )
}

/** All, then each license in use. A row that scrolls on a phone; wraps in a pane. */
@Composable
private fun LicenseFilters(filters: List<String>, selected: String?, onSelect: (String?) -> Unit, wrap: Boolean) {
    val chips: @Composable () -> Unit = {
        LicenseChip(stringResource(Res.string.licenses_filter_all), selected == null) { onSelect(null) }
        filters.forEach { filter -> LicenseChip(filter, selected == filter) { onSelect(filter) } }
    }
    if (wrap) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { chips() }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) { chips() }
    }
}

@Composable
private fun LicenseChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = if (selected) {
            { Icon(Icons.Rounded.Check, null, Modifier.size(FilterChipDefaults.IconSize)) }
        } else null,
    )
}

@Composable
private fun ProjectSection(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    projects: List<OpenSourceProject>,
    onOpen: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(horizontal = 4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.semantics(mergeDescendants = true) { heading() },
            ) {
                Icon(icon, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(projects.size.toString(), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f))
            }
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        OutlinedSurface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
            Column {
                projects.forEachIndexed { index, project ->
                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ProjectRow(project, onClick = { onOpen(project.id) })
                }
            }
        }
    }
}

@Composable
private fun ProjectRow(project: OpenSourceProject, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .defaultMinSize(minHeight = 64.dp)
            .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(project.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(project.byline, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        project.license?.let { LicenseTag(it.short) }
        Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.outline)
    }
}

/** Apache green, MIT blue, OFL amber, anything else neutral. Tuned for light and dark. */
@Composable
private fun LicenseTag(short: String, label: String = short) {
    val dark = MaterialTheme.colorScheme.surface.luminanceBelowHalf()
    val [bg, fg] = when {
        short.startsWith("Apache") -> if (dark) Color(0xFF243B2D) to Color(0xFFBFE3CC) else Color(0xFFEDF3EF) to Color(0xFF1C3D2A)
        short == "MIT" -> if (dark) Color(0xFF22324D) to Color(0xFFC4D6F5) else Color(0xFFE7EEFB) to Color(0xFF1D3D73)
        short.startsWith("OFL") -> if (dark) Color(0xFF3D3016) to Color(0xFFF2D9A0) else Color(0xFFFFF3D6) to Color(0xFF5C3D00)
        else -> MaterialTheme.colorScheme.surfaceContainerHighest to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.height(24.dp).clip(RoundedCornerShape(6.dp)).background(bg).padding(horizontal = 8.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = fg, maxLines = 1)
    }
}

private fun Color.luminanceBelowHalf(): Boolean = (0.299f * red + 0.587f * green + 0.114f * blue) < 0.5f

@Composable
private fun LicensesEmpty(query: String, onClear: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 32.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            Icon(Icons.Rounded.SearchOff, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(stringResource(Res.string.licenses_empty_title, query.trim()), style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center)
        Text(stringResource(Res.string.licenses_empty_body), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        FilledTonalButton(onClick = onClear) { Text(stringResource(Res.string.licenses_clear_search)) }
    }
}

@Composable
internal fun LicenseDetailBody(project: OpenSourceProject, text: String?, modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current
    val openSite = { project.website?.let { runCatching { uriHandler.openUri(it) } } }
    Column(verticalArrangement = Arrangement.spacedBy(20.dp), modifier = modifier.fillMaxWidth()) {
        OutlinedSurface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
            Column {
                val facts = buildList {
                    if (project.author.isNotBlank()) add(Res.string.license_author to UiText.Dynamic(project.author))
                    when {
                        project.kind == ProjectKind.Font -> project.usedFor?.let { add(Res.string.license_used_for to it) }
                        project.version != null -> add(Res.string.license_version to UiText.Dynamic(project.version!!))
                    }
                }
                facts.forEachIndexed { index, [label, value] ->
                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    FactRow(stringResource(label)) {
                        Text(value.asString(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    }
                }
                if (facts.isNotEmpty()) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                FactRow(stringResource(Res.string.license_license)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        project.licenses.forEach { LicenseTag(it.short, it.name) }
                    }
                }
                project.website?.let { site ->
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ProjectPageRow(site, onClick = { openSite() })
                }
            }
        }
        if (text != null) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(Res.string.license_text),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp).semantics { heading() },
                )
                OutlinedSurface(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        } else {
            MissingLicenseText(onOpen = project.website?.let { { openSite() } })
        }
    }
}

@Composable
private fun FactRow(label: String, value: @Composable () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp).padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(72.dp))
        Box(Modifier.weight(1f)) { value() }
    }
}

@Composable
private fun ProjectPageRow(site: String, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .defaultMinSize(minHeight = 56.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Icon(Icons.Rounded.Language, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f)) {
            Text(stringResource(Res.string.license_project_page), style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.primary)
            Text(site.removePrefix("https://").removePrefix("http://").removeSuffix("/"),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.outline)
    }
}

@Composable
private fun MissingLicenseText(onOpen: (() -> Unit)?) {
    OutlinedSurface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(56.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh),
            ) {
                Icon(Icons.Rounded.FindInPage, null, Modifier.size(28.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(stringResource(Res.string.license_missing_title), style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center)
            Text(stringResource(Res.string.license_missing_body), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            if (onOpen != null) {
                FilledTonalButton(onClick = onOpen) {
                    Text(stringResource(Res.string.license_open_project_page))
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.padding(start = 8.dp).size(18.dp))
                }
            }
        }
    }
}

@Preview
@Composable
private fun LicensesPreview() = OpenSimmerTheme(darkTheme = false) {
    LicensesScreen(
        state = LicensesState(loading = false, libraries = listOf(previewProject("Ktor"), previewProject("Koin"))),
        onEvent = {},
        onBack = {},
        onOpenProject = {},
    )
}

@Preview
@Composable
private fun LicenseDetailPreview() = OpenSimmerTheme(darkTheme = false) {
    LicenseDetailScreen(project = previewProject("Ktor"), text = "Apache License, Version 2.0", onBack = {})
}

private fun previewProject(name: String) = OpenSourceProject(
    id = name,
    name = name,
    author = "$name authors",
    version = "4.0.0",
    licenses = listOf(ProjectLicense("Apache-2.0", "Apache License 2.0", "Apache 2.0")),
    website = null,
    kind = ProjectKind.Library,
)
