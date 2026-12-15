package com.beautifuljsonsorter.ui.screens

import android.graphics.BitmapFactory
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MergeType
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import com.beautifuljsonsorter.data.model.AccentColorPreset
import com.beautifuljsonsorter.data.model.AppSettings
import com.beautifuljsonsorter.data.model.AuthType
import com.beautifuljsonsorter.data.model.CustomClubRule
import com.beautifuljsonsorter.data.model.ImageSourceMode
import com.beautifuljsonsorter.data.model.PrivateImageServerConfig
import com.beautifuljsonsorter.data.model.ThemeMode
import com.beautifuljsonsorter.data.model.ViewLayoutMode
import com.beautifuljsonsorter.domain.image.ImageUrlResolver
import com.beautifuljsonsorter.ui.ImageTestUiState
import com.beautifuljsonsorter.ui.components.ScrollChromeState
import com.beautifuljsonsorter.ui.components.layoutTranslationY
import kotlinx.coroutines.flow.distinctUntilChanged

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    suggestedSampleInput: String,
    testState: ImageTestUiState,
    scrollChromeState: ScrollChromeState,
    listBottomClearance: Dp,
    onSaveImageServer: (PrivateImageServerConfig) -> Unit,
    onTestImageServer: (PrivateImageServerConfig, String) -> Unit,
    onClearTestResult: () -> Unit,
    onUpdateAppearance: (ThemeMode?, Boolean?, AccentColorPreset?, Float?, Boolean?) -> Unit,
    onChangeLayoutMode: (ViewLayoutMode) -> Unit,
    onSetAutoClubObvious: (Boolean) -> Unit,
    onUpsertClubRule: (targetLabel: String, aliasesCsv: String, existingId: String?) -> Unit,
    onToggleClubRule: (String) -> Unit,
    onDeleteClubRule: (String) -> Unit
) {
    var draft by remember(settings.imageServer) { mutableStateOf(settings.imageServer) }
    var testInput by remember(suggestedSampleInput) { mutableStateOf(suggestedSampleInput) }
    var showSecret by remember { mutableStateOf(false) }
    var showRuleDialog by remember { mutableStateOf(false) }
    var editingRule by remember { mutableStateOf<CustomClubRule?>(null) }

    val hasUnsavedChanges = draft != settings.imageServer
    val previewResolved = remember(draft, testInput) {
        ImageUrlResolver.resolveTestInput(testInput, draft)
    }

    val listState = rememberLazyListState()
    val density = LocalDensity.current

    LaunchedEffect(Unit) {
        scrollChromeState.canScrollBackwardProvider = { listState.canScrollBackward }
        snapshotFlow { listState.canScrollBackward }
            .distinctUntilChanged()
            .collect { canGoBack ->
                if (!canGoBack) {
                    scrollChromeState.animateToOpen()
                }
            }
    }

    var topBarHeightPx by remember { mutableIntStateOf(0) }
    val fallbackTopHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 64.dp
    val topBarHeightDp = with(density) {
        if (topBarHeightPx > 0) topBarHeightPx.toDp() else fallbackTopHeight
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .clipToBounds()
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = topBarHeightDp + 10.dp,
                bottom = listBottomClearance + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Card 1: Theme & Color Studio
            item {
                AppearanceAndColorCard(
                    settings = settings,
                    onUpdateAppearance = onUpdateAppearance,
                    onChangeLayoutMode = onChangeLayoutMode
                )
            }

            // Card 2: Smart Entry Clubbing & Custom Rules
            item {
                EntryClubbingCard(
                    autoClubObvious = settings.autoClubObvious,
                    rules = settings.customClubRules,
                    onSetAutoClubObvious = onSetAutoClubObvious,
                    onAddRuleClick = {
                        editingRule = null
                        showRuleDialog = true
                    },
                    onEditRuleClick = { rule ->
                        editingRule = rule
                        showRuleDialog = true
                    },
                    onToggleRule = onToggleClubRule,
                    onDeleteRule = onDeleteClubRule
                )
            }

            // Card 3: Private Image Server Configuration
            item {
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (draft.imagesEnabled) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = null,
                                            tint = if (draft.imagesEnabled) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Column {
                                    Text("Private Image Server", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "Allow loading images from your server",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = draft.imagesEnabled,
                                onCheckedChange = {
                                    draft = draft.copy(imagesEnabled = it)
                                    onClearTestResult()
                                }
                            )
                        }

                        HorizontalDivider()

                        Text("Resolution Mode", style = MaterialTheme.typography.titleSmall)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ImageSourceMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = draft.sourceMode == mode,
                                    onClick = {
                                        draft = draft.copy(sourceMode = mode)
                                        onClearTestResult()
                                    },
                                    label = { Text(mode.label) }
                                )
                            }
                        }
                        Text(
                            text = draft.sourceMode.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (draft.sourceMode != ImageSourceMode.JSON_URL_DIRECT) {
                            OutlinedTextField(
                                value = draft.baseUrl,
                                onValueChange = {
                                    draft = draft.copy(baseUrl = it)
                                    onClearTestResult()
                                },
                                label = { Text("Server Base URL") },
                                placeholder = { Text("https://my-server.com/images") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        if (draft.sourceMode == ImageSourceMode.URL_TEMPLATE) {
                            OutlinedTextField(
                                value = draft.urlTemplate,
                                onValueChange = {
                                    draft = draft.copy(urlTemplate = it)
                                    onClearTestResult()
                                },
                                label = { Text("URL Template") },
                                placeholder = { Text("{baseUrl}/{id}.{ext}") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("{baseUrl}", "{id}", "{_key}", "{student_id}", "{id_no}", "{filename}", "{ext}")
                                    .forEach { token ->
                                        AssistChip(
                                            onClick = {
                                                draft = draft.copy(urlTemplate = draft.urlTemplate + token)
                                            },
                                            label = { Text(token) }
                                        )
                                    }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = draft.defaultExtension,
                                onValueChange = { draft = draft.copy(defaultExtension = it) },
                                label = { Text("Extension") },
                                placeholder = { Text("jpeg") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(0.38f)
                            )
                            OutlinedTextField(
                                value = draft.idFieldOverride,
                                onValueChange = { draft = draft.copy(idFieldOverride = it) },
                                label = { Text("ID Field (Optional)") },
                                placeholder = { Text("Auto (_key / student_id)") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(0.62f)
                            )
                        }

                        SettingsSwitchTile(
                            title = "Convert GitHub /blob/ links to raw",
                            subtitle = "Rewrites github.com/.../blob/... to raw.githubusercontent.com",
                            checked = draft.rewriteGithubBlobToRaw,
                            onCheckedChange = { draft = draft.copy(rewriteGithubBlobToRaw = it) }
                        )

                        HorizontalDivider()

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text("Authentication", style = MaterialTheme.typography.titleSmall)
                        }
                        Text(
                            text = "Credentials are encrypted with Android Keystore on-device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AuthType.entries.forEach { auth ->
                                FilterChip(
                                    selected = draft.authType == auth,
                                    onClick = { draft = draft.copy(authType = auth) },
                                    label = { Text(auth.label) }
                                )
                            }
                        }

                        when (draft.authType) {
                            AuthType.NONE -> Unit
                            AuthType.BEARER_TOKEN -> {
                                OutlinedTextField(
                                    value = draft.bearerToken,
                                    onValueChange = { draft = draft.copy(bearerToken = it) },
                                    label = { Text("Bearer Token / PAT") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailingIcon = {
                                        IconButton(onClick = { showSecret = !showSecret }) {
                                            Icon(
                                                imageVector = if (showSecret) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                contentDescription = "Toggle secret visibility"
                                            )
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            AuthType.BASIC_AUTH -> {
                                OutlinedTextField(
                                    value = draft.basicUsername,
                                    onValueChange = { draft = draft.copy(basicUsername = it) },
                                    label = { Text("Username") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = draft.basicPassword,
                                    onValueChange = { draft = draft.copy(basicPassword = it) },
                                    label = { Text("Password") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailingIcon = {
                                        IconButton(onClick = { showSecret = !showSecret }) {
                                            Icon(
                                                imageVector = if (showSecret) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                contentDescription = "Toggle password visibility"
                                            )
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            AuthType.CUSTOM_HEADER -> {
                                OutlinedTextField(
                                    value = draft.customHeaderName,
                                    onValueChange = { draft = draft.copy(customHeaderName = it) },
                                    label = { Text("Header Name") },
                                    placeholder = { Text("X-API-Key") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = draft.customHeaderValue,
                                    onValueChange = { draft = draft.copy(customHeaderValue = it) },
                                    label = { Text("Header Value") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailingIcon = {
                                        IconButton(onClick = { showSecret = !showSecret }) {
                                            Icon(
                                                imageVector = if (showSecret) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                contentDescription = "Toggle secret visibility"
                                            )
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        HorizontalDivider()

                        SettingsSwitchTile(
                            title = "Allow HTTP (Local LAN servers)",
                            subtitle = "Permits http:// addresses such as 192.168.x.x or Tailscale HTTP",
                            checked = draft.allowCleartextHttp,
                            onCheckedChange = { draft = draft.copy(allowCleartextHttp = it) }
                        )

                        SettingsSwitchTile(
                            title = "Allow self-signed SSL certificates",
                            subtitle = "Only enable for your own trusted private HTTPS server",
                            checked = draft.allowSelfSignedCerts,
                            warningIcon = draft.allowSelfSignedCerts,
                            onCheckedChange = { draft = draft.copy(allowSelfSignedCerts = it) }
                        )

                        Button(
                            onClick = { onSaveImageServer(draft) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (hasUnsavedChanges) "Save Server Settings" else "Settings Saved")
                        }
                    }
                }
            }

            // Card 3: Connection Tester
            item {
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Security,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text("Test Image Connection", style = MaterialTheme.typography.titleMedium)
                        }

                        OutlinedTextField(
                            value = testInput,
                            onValueChange = { testInput = it },
                            label = { Text("Sample ID or Image URL") },
                            placeholder = { Text("e.g. 63685 or https://...") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Target URL: ${previewResolved.url ?: previewResolved.blockReason ?: "(none)"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(10.dp)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { testInput = suggestedSampleInput },
                                modifier = Modifier.weight(0.45f)
                            ) {
                                Text("Use Dataset ID")
                            }
                            FilledTonalButton(
                                enabled = !testState.isTesting && testInput.isNotBlank(),
                                onClick = { onTestImageServer(draft, testInput) },
                                modifier = Modifier.weight(0.55f)
                            ) {
                                if (testState.isTesting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("Test Fetch")
                            }
                        }

                        AnimatedVisibility(visible = testState.result != null) {
                            testState.result?.let { res ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (res.success) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.errorContainer
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (res.success) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                                contentDescription = null,
                                                tint = if (res.success) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onErrorContainer
                                                }
                                            )
                                            Text(
                                                text = res.message,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (res.success) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onErrorContainer
                                                }
                                            )
                                        }
                                        val previewBitmap = remember(res.previewBytes) {
                                            res.previewBytes?.let { bytes ->
                                                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                                            }
                                        }
                                        if (previewBitmap != null) {
                                            Image(
                                                bitmap = previewBitmap,
                                                contentDescription = "Test image preview",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(180.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Beautiful JSON Sorter · Made with ❤️ by Punyam Chauhan",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .zIndex(2f)
                .onSizeChanged {
                    if (it.height > 0) {
                        topBarHeightPx = it.height
                        scrollChromeState.updateTopHeight(it.height)
                    }
                }
                .layoutTranslationY { scrollChromeState.topOffsetPx.roundToInt() }
        ) {
            Column {
                TopAppBar(
                    windowInsets = WindowInsets.statusBars,
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = Color.Transparent
                    ),
                    title = {
                        Column {
                            Text("Settings", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = "Theme colors, clubbing rules & private image server",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            }
        }

        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .align(Alignment.TopCenter)
                .zIndex(1f)
                .graphicsLayer {
                    alpha = (scrollChromeState.topCollapseFraction * 1.6f).coerceIn(0f, 0.92f)
                }
                .background(MaterialTheme.colorScheme.surface)
        )
    }

    if (showRuleDialog) {
        CustomClubRuleDialog(
            initialRule = editingRule,
            onSave = { target, aliases ->
                onUpsertClubRule(target, aliases, editingRule?.id)
                showRuleDialog = false
            },
            onDismiss = { showRuleDialog = false }
        )
    }
}

@Composable
private fun AppearanceAndColorCard(
    settings: AppSettings,
    onUpdateAppearance: (ThemeMode?, Boolean?, AccentColorPreset?, Float?, Boolean?) -> Unit,
    onChangeLayoutMode: (ViewLayoutMode) -> Unit
) {
    val supportsDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    var sliderHue by remember(settings.customAccentHue) { mutableFloatStateOf(settings.customAccentHue) }
    val showCustomSlider = !settings.dynamicColor && settings.accentColorPreset == AccentColorPreset.CUSTOM

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column {
                    Text("Appearance & Theme Color", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = if (settings.dynamicColor && supportsDynamic) {
                            "Matching system wallpaper palette"
                        } else {
                            "Accent: ${settings.accentColorPreset.label}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ThemeMode.entries.forEachIndexed { idx, mode ->
                    SegmentedButton(
                        shape = SegmentedButtonDefaults.itemShape(idx, ThemeMode.entries.size),
                        selected = settings.themeMode == mode,
                        onClick = { onUpdateAppearance(mode, null, null, null, null) }
                    ) {
                        Text(mode.label)
                    }
                }
            }

            // Color Palette Swatch Selector
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                if (supportsDynamic) {
                    item(key = "wallpaper") {
                        ColorSwatchItem(
                            label = "Wallpaper",
                            selected = settings.dynamicColor,
                            swatchColor = MaterialTheme.colorScheme.primary,
                            isWallpaper = true,
                            onClick = { onUpdateAppearance(null, true, null, null, null) }
                        )
                    }
                }
                items(AccentColorPreset.entries, key = { it.name }) { preset ->
                    val swatchColor = if (preset == AccentColorPreset.CUSTOM) {
                        Color.hsl(sliderHue, 0.72f, 0.45f)
                    } else {
                        Color(preset.previewHex)
                    }
                    val selected = !settings.dynamicColor && settings.accentColorPreset == preset
                    ColorSwatchItem(
                        label = preset.label,
                        selected = selected,
                        swatchColor = swatchColor,
                        isCustom = preset == AccentColorPreset.CUSTOM,
                        onClick = {
                            onUpdateAppearance(null, false, preset, sliderHue, null)
                        }
                    )
                }
            }

            AnimatedVisibility(visible = showCustomSlider) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Custom Accent Hue", style = MaterialTheme.typography.labelLarge)
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(Color.hsl(sliderHue, 0.72f, 0.45f))
                                    .border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color.Red,
                                            Color.Yellow,
                                            Color.Green,
                                            Color.Cyan,
                                            Color.Blue,
                                            Color.Magenta,
                                            Color.Red
                                        )
                                    )
                                )
                        )
                        Slider(
                            value = sliderHue,
                            onValueChange = { sliderHue = it },
                            onValueChangeFinished = {
                                onUpdateAppearance(null, false, AccentColorPreset.CUSTOM, sliderHue, null)
                            },
                            valueRange = 0f..360f,
                            colors = SliderDefaults.colors(
                                thumbColor = Color.hsl(sliderHue, 0.72f, 0.45f),
                                activeTrackColor = Color.Transparent,
                                inactiveTrackColor = Color.Transparent
                            )
                        )
                    }
                }
            }

            HorizontalDivider()

            Text("Default Card Layout", style = MaterialTheme.typography.titleSmall)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ViewLayoutMode.entries.forEachIndexed { idx, mode ->
                    SegmentedButton(
                        shape = SegmentedButtonDefaults.itemShape(idx, ViewLayoutMode.entries.size),
                        selected = settings.viewLayoutMode == mode,
                        onClick = { onChangeLayoutMode(mode) }
                    ) {
                        Text(mode.label)
                    }
                }
            }

            SettingsSwitchTile(
                title = "Hide empty / null-only rows",
                subtitle = "Automatically skips scraper blank placeholder rows",
                checked = settings.defaultHideEmptyRecords,
                onCheckedChange = { onUpdateAppearance(null, null, null, null, it) }
            )
        }
    }
}

@Composable
private fun ColorSwatchItem(
    label: String,
    selected: Boolean,
    swatchColor: Color,
    isWallpaper: Boolean = false,
    isCustom: Boolean = false,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 2.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(46.dp)
                .border(
                    width = if (selected) 2.5.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    shape = CircleShape
                )
                .padding(4.dp)
                .clip(CircleShape)
                .background(
                    brush = when {
                        isWallpaper -> Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.colorScheme.tertiaryContainer
                            )
                        )
                        isCustom -> Brush.sweepGradient(
                            listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
                        )
                        else -> Brush.linearGradient(listOf(swatchColor, swatchColor))
                    }
                )
        ) {
            val iconColor = if (isWallpaper) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else if (swatchColor.luminance() > 0.5f) {
                Color.Black
            } else {
                Color.White
            }
            when {
                selected -> Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = iconColor, modifier = Modifier.size(20.dp))
                isWallpaper -> Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = iconColor, modifier = Modifier.size(18.dp))
                isCustom -> Icon(Icons.Rounded.ColorLens, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SettingsSwitchTile(
    title: String,
    subtitle: String,
    checked: Boolean,
    warningIcon: Boolean = false,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onCheckedChange(!checked) }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    if (warningIcon) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

@Composable
private fun EntryClubbingCard(
    autoClubObvious: Boolean,
    rules: List<CustomClubRule>,
    onSetAutoClubObvious: (Boolean) -> Unit,
    onAddRuleClick: () -> Unit,
    onEditRuleClick: (CustomClubRule) -> Unit,
    onToggleRule: (String) -> Unit,
    onDeleteRule: (String) -> Unit
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.MergeType,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Entry Clubbing & Aliases", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Merge shortcuts & spelling variants in filters, groups & insights",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            SettingsSwitchTile(
                title = "Auto-club obvious variants",
                subtitle = "Matches Dr. Jalaj = dr.jalaj = jalaj, and ECE = Electronics & Communication Engineering",
                checked = autoClubObvious,
                onCheckedChange = onSetAutoClubObvious
            )

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Custom Club Rules (${rules.size})",
                    style = MaterialTheme.typography.titleSmall
                )
                FilledTonalButton(onClick = onAddRuleClick) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Rule")
                }
            }

            if (rules.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No custom rules yet. Tap \"Add Rule\" to map custom shortcuts (e.g., cn → Chetan Negi).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                rules.forEach { rule ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onEditRuleClick(rule) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = rule.targetLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Aliases: ${rule.aliases.joinToString(", ")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Switch(
                                checked = rule.enabled,
                                onCheckedChange = { onToggleRule(rule.id) }
                            )
                            IconButton(onClick = { onDeleteRule(rule.id) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete rule",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomClubRuleDialog(
    initialRule: CustomClubRule?,
    onSave: (targetLabel: String, aliasesCsv: String) -> Unit,
    onDismiss: () -> Unit
) {
    var targetText by remember(initialRule) { mutableStateOf(initialRule?.targetLabel ?: "") }
    var aliasesText by remember(initialRule) {
        mutableStateOf(initialRule?.aliases?.joinToString(", ") ?: "")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.AutoMirrored.Rounded.MergeType, contentDescription = null) },
        title = { Text(if (initialRule == null) "Add Clubbing Rule" else "Edit Clubbing Rule") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "All aliases below will club together under the standard name across filters, groups, insights & search.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { targetText = it },
                    label = { Text("Standard Name") },
                    placeholder = { Text("e.g. Chetan Negi") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = aliasesText,
                    onValueChange = { aliasesText = it },
                    label = { Text("Aliases (comma separated)") },
                    placeholder = { Text("e.g. cn, c. negi") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = targetText.isNotBlank() && aliasesText.isNotBlank(),
                onClick = { onSave(targetText, aliasesText) }
            ) {
                Text("Save Rule")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
