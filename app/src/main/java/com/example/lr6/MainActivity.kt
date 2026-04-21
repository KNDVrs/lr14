package com.example.lr6

import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.lr6.ui.theme.LR6Theme
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Home
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import android.content.Intent
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.navArgument
import androidx.navigation.NavType
import androidx.navigation.navDeepLink
import androidx.compose.ui.platform.LocalContext
import data.local.entity.NoteEntity
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import data.repository.NoteRepository


enum class ThemeMode {
    Light, Dark, System
}

object Routes {
    const val NOTES_LIST = "notes"
    const val NOTE_DETAIL = "note/{noteId}?title={title}"
    fun noteDetail(noteId: String, title: String = "") = "note/$noteId?title=$title"
}

class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val windowSizeClass = calculateWindowSizeClass(this)
            var themeMode by remember { mutableStateOf(ThemeMode.System) }
            val navController = rememberNavController()

            //DIP: получаем абстракцию (репозиторий), а не конкретный DAO
            val repository = (application as NotesApp).noteRepository
            val notes = remember { mutableStateListOf<NoteEntity>() }

            //DIP: подписываемся на Flow через репозиторий
            LaunchedEffect(repository) {
                repository.getAll().collectLatest { entities ->
                    notes.clear()
                    notes.addAll(entities)
                }
            }
            val scope = rememberCoroutineScope()

            LR6Theme(themeMode = themeMode) {
                NavHost(navController = navController, startDestination = Routes.NOTES_LIST) {
                    composable(Routes.NOTES_LIST) {
                        NotesListScreen(
                            notes = notes,
                            themeMode = themeMode,
                            onThemeModeChange = { themeMode = it },
                            windowSizeClass = windowSizeClass,
                            onNoteClick = { note ->
                                navController.navigate(Routes.noteDetail(note.id.toString(), note.title))
                            },
                            onDeleteNote = { note ->
                                //DIP + SRP: удаление через репозиторий
                                scope.launch {
                                    repository.delete(note)
                                }
                            }
                        )
                    }
                    composable(
                        route = Routes.NOTE_DETAIL,
                        arguments = listOf(
                            navArgument("noteId") { type = NavType.StringType },
                            navArgument("title") {
                                type = NavType.StringType
                                defaultValue = ""
                                nullable = true
                            }
                        ),
                        deepLinks = listOf(
                            navDeepLink {
                                uriPattern = "notesapp://note/{noteId}"
                                action = Intent.ACTION_VIEW
                            }
                        )
                    ) { backStackEntry ->
                        val noteId = backStackEntry.arguments?.getString("noteId") ?: ""
                        val title = backStackEntry.arguments?.getString("title") ?: ""
                        NoteDetailScreen(
                            noteId = noteId,
                            title = title,
                            onBack = { navController.popBackStack() },
                            onNavigateHome = {
                                navController.navigate(Routes.NOTES_LIST) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        inclusive = false
                                    }
                                    launchSingleTop = true
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NotesListScreen(
    notes: MutableList<NoteEntity>,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    windowSizeClass: WindowSizeClass,
    onNoteClick: (NoteEntity) -> Unit,
    onDeleteNote: ((NoteEntity) -> Unit)? = null
) {
    var showDialog by remember { mutableStateOf(false) }

    //DIP: получаем репозиторий из Application
    val context = LocalContext.current
    val repository = remember {
        (context.applicationContext as NotesApp).noteRepository
    }
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBarMain(
                themeMode = themeMode,
                onThemeModeChange = onThemeModeChange,
                windowSizeClass = windowSizeClass
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showDialog = true },
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            ) {
                Icon(Icons.Default.Add, stringResource(R.string.fab_add))
            }
        }
    ) { innerPadding ->
        if (notes.isEmpty()) {
            Box(
                Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    stringResource(R.string.empty_notes),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            NotesList(notes, windowSizeClass, innerPadding, onNoteClick, onDeleteNote)
        }
    }
    if (showDialog) {
        var title by remember { mutableStateOf("") }
        var content by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(stringResource(R.string.note_new_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(stringResource(R.string.note_title)) },
                        placeholder = { Text(stringResource(R.string.note_hint)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { Text(stringResource(R.string.note_description)) },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2
                    )
                }
            },
            confirmButton = {
                TextButton({
                    if (title.isNotBlank()) {
                        //DIP + SRP: сохранение через репозиторий, а не напрямую в DAO
                        scope.launch {
                            repository.insert(
                                NoteEntity(
                                    title = title.trim(),
                                    content = content.trim()
                                )
                            )
                        }
                        title = ""
                        content = ""
                        showDialog = false
                    }
                }) {
                    Text(stringResource(R.string.note_save))
                }
            },
            dismissButton = {
                TextButton({ showDialog = false }) {
                    Text(stringResource(R.string.note_cancel))
                }
            }
        )
    }
}

@Composable
fun NoteDetailScreen(
    noteId: String,
    title: String,
    onBack: () -> Unit,
    onNavigateHome: () -> Unit
) {
    val displayedTitle = if (title.isNotBlank()) title else stringResource(R.string.note_no_title)
    Scaffold(
        topBar = {
            TopAppBarDetail(displayedTitle, onBack, onNavigateHome)
        }
    ) { innerPadding ->
        Box(
            Modifier.fillMaxSize().padding(innerPadding),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    stringResource(R.string.detail_note_id, noteId),
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    stringResource(R.string.detail_note_title, displayedTitle),
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopAppBarMain(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    windowSizeClass: WindowSizeClass
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val titleStyle = when {
        isLandscape && windowSizeClass.widthSizeClass == WindowWidthSizeClass.Expanded ->
            MaterialTheme.typography.headlineLarge
        windowSizeClass.widthSizeClass == WindowWidthSizeClass.Expanded ->
            MaterialTheme.typography.headlineMedium
        windowSizeClass.widthSizeClass == WindowWidthSizeClass.Medium ->
            MaterialTheme.typography.titleLarge
        else -> MaterialTheme.typography.titleMedium
    }
    TopAppBar(
        title = { Text(stringResource(R.string.notes_title), style = titleStyle) },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ),
        actions = {
            IconButton({}) {
                Icon(Icons.Default.Search, stringResource(R.string.action_search))
            }
            IconButton({
                val newMode = when (themeMode) {
                    ThemeMode.System -> ThemeMode.Light
                    ThemeMode.Light -> ThemeMode.Dark
                    ThemeMode.Dark -> ThemeMode.System
                }
                onThemeModeChange(newMode)
            }) {
                Icon(
                    Icons.Default.Settings,
                    stringResource(R.string.action_switch_theme)
                )
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopAppBarDetail(
    title: String,
    onBack: () -> Unit,
    onNavigateHome: () -> Unit
) {
    TopAppBar(
        title = { Text(title) },
        navigationIcon = {
            IconButton(onBack) {
                Icon(Icons.Default.ArrowBack, stringResource(R.string.action_back))
            }
        },
        actions = {
            IconButton(onNavigateHome) {
                Icon(Icons.Default.Home, stringResource(R.string.action_home))
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    )
}

@Composable
fun NotesList(
    notes: List<NoteEntity>,
    windowSizeClass: WindowSizeClass,
    innerPadding: PaddingValues,
    onItemClick: (NoteEntity) -> Unit,
    onDeleteNote: ((NoteEntity) -> Unit)? = null
) {
    val HorizontalPadding = when (windowSizeClass.widthSizeClass) {
        WindowWidthSizeClass.Compact -> 8.dp
        WindowWidthSizeClass.Medium -> 16.dp
        WindowWidthSizeClass.Expanded -> 24.dp
        else -> 8.dp
    }
    val CardSpacing = when (windowSizeClass.widthSizeClass) {
        WindowWidthSizeClass.Compact -> 8.dp
        WindowWidthSizeClass.Medium -> 12.dp
        WindowWidthSizeClass.Expanded -> 16.dp
        else -> 8.dp
    }
    val ContentPadding = when (windowSizeClass.widthSizeClass) {
        WindowWidthSizeClass.Compact -> 16.dp
        WindowWidthSizeClass.Medium -> 20.dp
        WindowWidthSizeClass.Expanded -> 24.dp
        else -> 16.dp
    }

    val FinalPadding = PaddingValues(
        start = HorizontalPadding + innerPadding.calculateStartPadding(LayoutDirection.Ltr),
        top = CardSpacing + innerPadding.calculateTopPadding(),
        end = HorizontalPadding + innerPadding.calculateEndPadding(LayoutDirection.Ltr),
        bottom = CardSpacing + innerPadding.calculateBottomPadding()
    )

    when (windowSizeClass.widthSizeClass) {
        WindowWidthSizeClass.Expanded -> {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = FinalPadding,
                horizontalArrangement = Arrangement.spacedBy(CardSpacing),
                verticalArrangement = Arrangement.spacedBy(CardSpacing)
            ) {
                items(
                    items = notes,
                    key = { note -> note.id }
                ) { note ->
                    NoteCard(
                        note = note,
                        ContentPadding = ContentPadding,
                        onClick = { onItemClick(note) },
                        onDelete = onDeleteNote
                    )
                }
            }
        }
        WindowWidthSizeClass.Medium -> {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = FinalPadding,
                horizontalArrangement = Arrangement.spacedBy(CardSpacing),
                verticalArrangement = Arrangement.spacedBy(CardSpacing)
            ) {
                items(
                    items = notes,
                    key = { note -> note.id }
                ) { note ->
                    NoteCard(
                        note = note,
                        ContentPadding = ContentPadding,
                        onClick = { onItemClick(note) },
                        onDelete = onDeleteNote
                    )
                }
            }
        }
        else -> {
            LazyColumn(
                contentPadding = FinalPadding,
                verticalArrangement = Arrangement.spacedBy(CardSpacing)
            ) {
                items(
                    items = notes,
                    key = { note -> note.id }
                ) { note ->
                    NoteCard(
                        note = note,
                        ContentPadding = ContentPadding,
                        onClick = { onItemClick(note) },
                        onDelete = onDeleteNote
                    )
                }
            }
        }
    }
}

@Composable
fun NoteCard(
    note: NoteEntity,
    ContentPadding: Dp,
    onClick: () -> Unit,
    onDelete: ((NoteEntity) -> Unit)? = null
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(Modifier.padding(ContentPadding)) {
            Text(note.title, style = MaterialTheme.typography.titleMedium)
            Text(note.content, style = MaterialTheme.typography.bodyMedium)
            onDelete?.let {
                TextButton(
                    onClick = { it(note) },
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Удалить", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}