package com.jaseruss.coopertube.ui.manage

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaseruss.coopertube.BuildConfig
import com.jaseruss.coopertube.R
import com.jaseruss.coopertube.data.repository.SyncStatus
import com.jaseruss.coopertube.data.repository.WhitelistRow
import com.jaseruss.coopertube.data.update.AppUpdater
import com.jaseruss.coopertube.data.update.UpdateState
import com.jaseruss.coopertube.ui.setup.NewPinForm

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageScreen(viewModel: ManageViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val sync by viewModel.syncStatus.collectAsStateWithLifecycle()
    val addState by viewModel.addState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.manage_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                    }
                },
            )
        },
    ) { innerPadding ->
        val current = state ?: return@Scaffold
        Box(
            Modifier.fillMaxSize().padding(innerPadding).imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 760.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { AddCard(addState, viewModel) }
                section(R.string.manage_channels, R.string.manage_no_channels, current.channels) { row ->
                    EntryRow(row, viewModel::setChannelEnabled, viewModel::removeChannel)
                }
                section(R.string.manage_videos, R.string.manage_no_videos, current.videos) { row ->
                    EntryRow(row, viewModel::setVideoEnabled, viewModel::removeVideo)
                }
                item {
                    GitHubCard(
                        savedUrl = current.settings.githubWhitelistUrl.orEmpty(),
                        lastSyncedAt = current.settings.githubLastSyncedAt,
                        sync = sync,
                        viewModel = viewModel,
                    )
                }
                item { PlayerCard(current.settings.usePlayerGuard, viewModel::setPlayerGuard) }
                item { UpdatesCard(viewModel.updater) }
                item { SecurityCard(viewModel::changePin) }
            }
        }
    }
}

private fun LazyListScope.section(
    title: Int,
    emptyText: Int,
    rows: List<WhitelistRow>,
    content: @Composable (WhitelistRow) -> Unit,
) {
    item { Text(stringResource(title), style = MaterialTheme.typography.titleLarge) }
    if (rows.isEmpty()) item { Text(stringResource(emptyText)) }
    items(rows, key = { it.id }) { content(it) }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            content()
        }
    }
}

@Composable
private fun AddCard(addState: AddState, viewModel: ManageViewModel) {
    var input by rememberSaveable { mutableStateOf("") }
    SectionCard(stringResource(R.string.manage_add)) {
        OutlinedTextField(
            value = input,
            onValueChange = { input = it; viewModel.clearAdd() },
            label = { Text(stringResource(R.string.manage_add_hint)) },
            singleLine = true,
            isError = addState is AddState.Problem,
            supportingText = problemText(addState)?.let { { Text(it) } },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { viewModel.lookUp(input) }),
            modifier = Modifier.fillMaxWidth(),
        )
        when (addState) {
            AddState.LookingUp -> CircularProgressIndicator()
            is AddState.FoundChannel -> Found(
                title = addState.channel.title,
                detail = stringResource(R.string.manage_found_channel),
                onAdd = { viewModel.confirmAdd(); input = "" },
                onCancel = viewModel::clearAdd,
            )
            is AddState.FoundVideo -> Found(
                title = addState.video.title,
                detail = stringResource(R.string.manage_found_video, addState.video.channelTitle.orEmpty()),
                onAdd = { viewModel.confirmAdd(); input = "" },
                onCancel = viewModel::clearAdd,
            )
            else -> Button(onClick = { viewModel.lookUp(input) }, enabled = input.isNotBlank()) {
                Text(stringResource(R.string.manage_look_up))
            }
        }
    }
}

@Composable
private fun problemText(addState: AddState): String? = when (addState) {
    AddState.Problem.NOT_A_LINK -> stringResource(R.string.manage_not_a_link)
    AddState.Problem.NOT_FOUND -> stringResource(R.string.manage_not_found)
    AddState.Problem.OFFLINE -> stringResource(R.string.manage_offline)
    else -> null
}

@Composable
private fun Found(title: String, detail: String, onAdd: () -> Unit, onCancel: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(detail, style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onAdd) { Text(stringResource(R.string.manage_add_confirm)) }
            TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) }
        }
    }
}

@Composable
private fun EntryRow(row: WhitelistRow, onSetEnabled: (String, Boolean) -> Unit, onRemove: (String) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(row.title, style = MaterialTheme.typography.bodyLarge)
            val label = when {
                row.isLocal && row.isOnGitHub -> R.string.manage_on_both
                row.isOnGitHub -> R.string.manage_on_github
                else -> R.string.manage_on_device
            }
            Text(
                stringResource(label),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (row.isLocal) {
            Switch(checked = row.isEnabled, onCheckedChange = { onSetEnabled(row.id, it) })
            IconButton(onClick = { onRemove(row.id) }) {
                Icon(Icons.Default.Delete, stringResource(R.string.manage_remove, row.title))
            }
        }
    }
}

@Composable
private fun GitHubCard(savedUrl: String, lastSyncedAt: Long?, sync: SyncStatus, viewModel: ManageViewModel) {
    var url by rememberSaveable(savedUrl) { mutableStateOf(savedUrl) }
    SectionCard(stringResource(R.string.manage_github)) {
        OutlinedTextField(
            value = url,
            onValueChange = { url = it },
            label = { Text(stringResource(R.string.manage_github_url)) },
            supportingText = { Text(stringResource(R.string.manage_github_hint)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (url.trim() != savedUrl) {
                Button(onClick = { viewModel.saveGitHubUrl(url) }) { Text(stringResource(R.string.manage_save)) }
            }
            OutlinedButton(onClick = viewModel::sync, enabled = sync.activity == null) {
                Text(stringResource(R.string.manage_sync_now))
            }
        }
        Text(
            sync.activity ?: lastSyncedAt?.let {
                stringResource(R.string.manage_last_synced, DateUtils.getRelativeTimeSpanString(it).toString())
            } ?: stringResource(R.string.manage_never_synced),
            style = MaterialTheme.typography.bodyMedium,
        )
        (listOfNotNull(sync.gitHubError) + sync.channelErrors).forEach {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun PlayerCard(usePlayerGuard: Boolean, onSetPlayerGuard: (Boolean) -> Unit) {
    SectionCard(stringResource(R.string.manage_player)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.manage_player_guard), style = MaterialTheme.typography.bodyLarge)
                Text(
                    stringResource(R.string.manage_player_guard_detail),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = usePlayerGuard, onCheckedChange = onSetPlayerGuard)
        }
    }
}

@Composable
private fun UpdatesCard(updater: AppUpdater) {
    val context = LocalContext.current
    val state by updater.state.collectAsStateWithLifecycle()
    var isAllowed by remember { mutableStateOf(updater.isAllowedToInstall) }
    LifecycleResumeEffect(Unit) {
        isAllowed = updater.isAllowedToInstall
        updater.refreshReady()
        onPauseOrDispose { }
    }
    SectionCard(stringResource(R.string.manage_updates)) {
        Text(stringResource(R.string.update_installed, BuildConfig.VERSION_NAME))
        val current = state
        when (current) {
            UpdateState.NotChecked -> null
            UpdateState.Checking -> stringResource(R.string.update_checking)
            UpdateState.UpToDate -> stringResource(R.string.update_none)
            is UpdateState.Downloading -> stringResource(R.string.update_downloading, current.version.toString())
            is UpdateState.Ready -> stringResource(R.string.update_ready, current.version.toString())
            UpdateState.Installing -> stringResource(R.string.update_installing)
            is UpdateState.Failed -> stringResource(R.string.update_failed, current.reason)
        }?.let { Text(it) }
        if (!isAllowed) {
            Text(stringResource(R.string.update_not_allowed))
            Button(onClick = {
                val page = Uri.fromParts("package", context.packageName, null)
                context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, page))
            }) { Text(stringResource(R.string.update_allow)) }
        } else if (current is UpdateState.Ready) {
            Button(onClick = { updater.install(isAdultAsking = true) }) { Text(stringResource(R.string.update_install)) }
        }
        OutlinedButton(onClick = updater::check, enabled = current !is UpdateState.Installing) {
            Text(stringResource(R.string.update_check))
        }
    }
}

@Composable
private fun SecurityCard(onChangePin: (String) -> Unit) {
    var isChanging by remember { mutableStateOf(false) }
    var isChanged by remember { mutableStateOf(false) }
    SectionCard(stringResource(R.string.manage_security)) {
        if (isChanging) {
            NewPinForm(onSave = { onChangePin(it); isChanging = false; isChanged = true })
        } else {
            if (isChanged) Text(stringResource(R.string.pin_changed))
            OutlinedButton(onClick = { isChanging = true; isChanged = false }) {
                Text(stringResource(R.string.pin_change))
            }
        }
        Text(stringResource(R.string.pinning_title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.pinning_body), style = MaterialTheme.typography.bodyMedium)
    }
}
