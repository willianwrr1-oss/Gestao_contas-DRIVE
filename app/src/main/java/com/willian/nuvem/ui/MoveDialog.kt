package com.willian.nuvem.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.willian.nuvem.Nuvem
import com.willian.nuvem.data.Account
import com.willian.nuvem.data.CloudFile
import com.willian.nuvem.data.FileKind
import com.willian.nuvem.data.History
import com.willian.nuvem.data.Provider
import kotlinx.coroutines.CancellationException

/** Item escolhido no menu "Mover para…"; a janela é aberta por cima de qualquer tela. */
object MoveTarget {
    var current by mutableStateOf<Pair<Account, CloudFile>?>(null)
}

@Composable
fun MoveMenuItem(account: Account, f: CloudFile, onDone: () -> Unit) {
    if (account.provider == Provider.LOCAL) return
    DropdownMenuItem(
        text = { Text("Mover para…") },
        leadingIcon = { Icon(Icons.AutoMirrored.Filled.DriveFileMove, null) },
        onClick = { onDone(); MoveTarget.current = account to f }
    )
}

/** Escolha da pasta de destino: navega só pelas pastas da própria conta. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoveDialog(account: Account, file: CloudFile, onMove: (String?, String) -> Unit, onClose: () -> Unit) {
    var path by remember { mutableStateOf(listOf<CloudFile>()) }
    var folders by remember { mutableStateOf<List<CloudFile>?>(null) }
    var alreadyHere by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableStateOf(0) }
    val here = path.lastOrNull()
    val rootName = "Início"

    LaunchedEffect(here?.id, attempt) {
        folders = null
        error = null
        try {
            val all = Nuvem.provider(account).list(here?.id)
            alreadyHere = all.any { it.id == file.id }
            // A própria pasta que está sendo movida não aparece: não dá para colocá-la dentro dela mesma.
            folders = all.filter { it.isFolder && it.id != file.id }
                .sortedWith { x, y -> naturalCompare(x.name, y.name) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = History.reason(e)
        }
    }

    fun back() {
        if (path.isEmpty()) onClose() else {
            folders = null
            path = path.dropLast(1)
        }
    }

    Dialog(onDismissRequest = { back() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = {
                            Column {
                                Text(here?.name ?: rootName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "Mover “${file.name}”",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        navigationIcon = {
                            IconButton(onClick = { back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") }
                        },
                        actions = { IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Cancelar") } }
                    )
                },
                bottomBar = {
                    Button(
                        onClick = { onMove(here?.id, here?.name ?: rootName) },
                        enabled = folders != null && !alreadyHere,
                        modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp)
                    ) { Text(if (alreadyHere) "O item já está aqui" else "Mover para cá") }
                }
            ) { pad ->
                Box(Modifier.padding(pad).fillMaxSize()) {
                    val list = folders
                    val err = error
                    when {
                        err != null -> Column(
                            Modifier.align(Alignment.Center).padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(err, color = MaterialTheme.colorScheme.error)
                            TextButton(onClick = { attempt++ }) { Text("Tentar de novo") }
                        }
                        list == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                        list.isEmpty() -> Text(
                            "Nenhuma pasta aqui dentro",
                            Modifier.align(Alignment.Center),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        else -> LazyColumn(Modifier.fillMaxSize()) {
                            items(list, key = { it.id }) { f ->
                                ListItem(
                                    modifier = Modifier.clickable { path = path + f; folders = null },
                                    leadingContent = {
                                        Icon(kindIcon(FileKind.FOLDER), null, tint = kindColor(FileKind.FOLDER))
                                    },
                                    headlineContent = { Text(f.name, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
