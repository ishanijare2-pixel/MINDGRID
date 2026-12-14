package com.mindgrid.app

import android.content.Context
import android.os.Bundle
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import java.text.DateFormat
import java.util.Date
import java.time.LocalDate
import java.time.format.DateTimeParseException
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject

private val Night = Color(0xFF080A12)
private val Panel = Color(0xFF131727)
private val PanelRaised = Color(0xFF1B2033)
private val Violet = Color(0xFF927BFF)
private val Cyan = Color(0xFF53DCEB)
private val Muted = Color(0xFF929BB4)
private val White = Color(0xFFF5F6FC)
private val Pink = Color(0xFFFF8AB7)

data class Idea(val id: Long, val title: String, val note: String, val project: String = "General", val favorite: Boolean = false, val isTask: Boolean = false, val completed: Boolean = false, val dueDate: String = "", val attachmentUri: String = "", val attachmentName: String = "")

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MindgridApp(this) }
    }
}

@Composable
fun MindgridApp(context: Context) {
    val ideas = remember { mutableStateListOf<Idea>().apply { addAll(loadIdeas(context)) } }
    var selected by remember { mutableStateOf("Universe") }
    var editing by remember { mutableStateOf<Idea?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<Idea?>(null) }
    var focusTarget by remember { mutableStateOf<Idea?>(null) }
    fun persist() = saveIdeas(context, ideas)
    var attachmentTarget by remember { mutableStateOf<Idea?>(null) }
    val attachmentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val target = attachmentTarget
        if (uri != null && target != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            val index = ideas.indexOfFirst { it.id == target.id }
            if (index >= 0) {
                val name = runCatching { context.contentResolver.query(uri, null, null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(c.getColumnIndexOrThrow(android.provider.OpenableColumns.DISPLAY_NAME)) else "Attachment" } }.getOrNull() ?: "Attachment"
                ideas[index] = ideas[index].copy(attachmentUri = uri.toString(), attachmentName = name)
                persist()
            }
        }
        attachmentTarget = null
    }
    val backupExport = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) runCatching {
            context.contentResolver.openOutputStream(uri)?.use { it.write(JSONArray().also { array -> ideas.forEach { idea -> array.put(idea.toJson()) } }.toString(2).toByteArray()) }
        }
    }
    var restoreCandidate by remember { mutableStateOf<List<Idea>?>(null) }
    var backupMessage by remember { mutableStateOf("") }
    val backupImport = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val result = runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: error("Could not read backup")
                val array = JSONArray(raw)
                (0 until array.length()).map { array.getJSONObject(it).toIdea() }
            }
            result.onSuccess { restored ->
                restoreCandidate = restored
                backupMessage = ""
            }.onFailure {
                backupMessage = "That file could not be read as a MINDGRID backup. Your current ideas are unchanged."
            }
        }
    }
    fun toggleFavorite(idea: Idea) {
        val index = ideas.indexOfFirst { it.id == idea.id }
        if (index >= 0) { ideas[index] = ideas[index].copy(favorite = !ideas[index].favorite); persist() }
    }
    fun toggleTask(idea: Idea) {
        val index = ideas.indexOfFirst { it.id == idea.id }
        if (index >= 0) { ideas[index] = ideas[index].copy(completed = !ideas[index].completed); persist() }
    }
    fun shareIdea(idea: Idea) {
        val date = DateFormat.getDateTimeInstance().format(Date(idea.id))
        val shareText = idea.title + "\n\n" + idea.note + "\n\nProject: " + idea.project + "\nCreated: " + date + "\n\nMade with MINDGRID"
        val intent = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_SUBJECT, idea.title); putExtra(Intent.EXTRA_TEXT, shareText) }
        context.startActivity(Intent.createChooser(intent, "Share idea"))
    }

    MaterialTheme(colorScheme = darkColorScheme(
        background = Night, surface = Panel, primary = Violet, secondary = Cyan,
        onBackground = White, onSurface = White
    )) {
        Scaffold(
            containerColor = Night,
            bottomBar = { FloatingNavigation(selected = selected, onSelect = { selected = it }) },
            floatingActionButton = {
                FloatingActionButton(
                    onClick = { editing = null; showEditor = true },
                    containerColor = Violet, contentColor = White, shape = CircleShape,
                    elevation = FloatingActionButtonDefaults.elevation(10.dp)
                ) { Icon(Icons.Default.Add, contentDescription = "Create idea", modifier = Modifier.size(27.dp)) }
            },
            floatingActionButtonPosition = FabPosition.End
        ) { padding ->
            when (selected) {
                "Universe" -> UniverseScreen(Modifier.padding(padding), ideas, { editing = null; showEditor = true }, { editing = it; showEditor = true }, { deleteTarget = it }, { toggleFavorite(it) }, { focusTarget = it })
                "Vault" -> VaultScreen(Modifier.padding(padding), ideas, { editing = it; showEditor = true }, { deleteTarget = it }, { toggleFavorite(it) }, { focusTarget = it })
                "Projects" -> ProjectsScreen(Modifier.padding(padding), ideas, { editing = it; showEditor = true }, { deleteTarget = it }, { toggleFavorite(it) }, { focusTarget = it })
                "Timeline" -> TimelineScreen(Modifier.padding(padding), ideas, { focusTarget = it }, { toggleFavorite(it) })
                 "Tasks" -> TasksScreen(Modifier.padding(padding), ideas.filter { it.isTask }, { toggleTask(it) }, { focusTarget = it })
                "Calendar" -> CalendarScreen(Modifier.padding(padding), ideas.filter { it.dueDate.isNotBlank() }, { focusTarget = it })
                "Insights" -> InsightsScreen(Modifier.padding(padding), ideas)
                "Backup" -> BackupScreen(Modifier.padding(padding), { backupExport.launch("mindgrid-backup.json") }, { backupImport.launch(arrayOf("application/json", "text/*")) }, backupMessage)
                else -> SearchScreen(Modifier.padding(padding), ideas, { editing = it; showEditor = true }, { toggleFavorite(it) }, { focusTarget = it })
            }
        }

        if (showEditor) {
            IdeaEditorDialog(editing, { showEditor = false }) { title, note, project, isTask, dueDate ->
                if (editing == null) ideas.add(0, Idea(System.currentTimeMillis(), title, note, project, isTask = isTask, dueDate = dueDate))
                else {
                    val index = ideas.indexOfFirst { it.id == editing!!.id }
                    if (index >= 0) ideas[index] = editing!!.copy(title = title, note = note, project = project, isTask = isTask, dueDate = dueDate)
                }
                persist()
                showEditor = false
            }
        }

        focusTarget?.let { idea ->
            AlertDialog(onDismissRequest = { focusTarget = null }, containerColor = PanelRaised,
                title = { Text(idea.title, color = White, fontWeight = FontWeight.Bold) },
                text = { Column {
                    Text(if (idea.note.isBlank()) "No notes added yet." else idea.note, color = Muted)
                    Spacer(Modifier.height(12.dp))
                    Text("PROJECT  ·  " + idea.project, color = Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text("CREATED  ·  " + DateFormat.getDateTimeInstance().format(Date(idea.id)), color = Muted, fontSize = 10.sp)
                    Spacer(Modifier.height(12.dp))
                    Text(if (idea.attachmentUri.isBlank()) "No attachment" else "ATTACHED  ·  " + idea.attachmentName, color = if (idea.attachmentUri.isBlank()) Muted else Cyan, fontSize = 11.sp)
                } },
                confirmButton = {
                    Row {
                        TextButton(onClick = { attachmentTarget = idea; attachmentPicker.launch(arrayOf("*/*")) }) { Text("Attach file", color = Violet) }
                        if (idea.attachmentUri.isNotBlank()) TextButton(onClick = {
                            runCatching {
                                val view = Intent(Intent.ACTION_VIEW).apply { setDataAndType(Uri.parse(idea.attachmentUri), "*/*"); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                                context.startActivity(view)
                            }
                        }) { Text("Open", color = Cyan) }
                        TextButton(onClick = { shareIdea(idea) }) { Text("Share", color = Cyan) }
                    }
                },
                dismissButton = { TextButton(onClick = { focusTarget = null }) { Text("Close", color = Muted) } }
            )
        }

        restoreCandidate?.let { restored ->
            AlertDialog(
                onDismissRequest = { restoreCandidate = null },
                containerColor = PanelRaised,
                title = { Text("Restore this backup?", color = White, fontWeight = FontWeight.Bold) },
                text = {
                    Text("This backup contains ${restored.size} saved items. Restoring will replace all ideas currently on this device. Export a backup first if you want to keep the current data.", color = Muted)
                },
                confirmButton = {
                    TextButton(onClick = {
                        ideas.clear()
                        ideas.addAll(restored)
                        persist()
                        restoreCandidate = null
                        backupMessage = "Backup restored successfully."
                        selected = "Backup"
                    }) { Text("Restore", color = Cyan) }
                },
                dismissButton = {
                    TextButton(onClick = { restoreCandidate = null }) { Text("Cancel", color = Muted) }
                }
            )
        }

        deleteTarget?.let { target ->
            AlertDialog(
                onDismissRequest = { deleteTarget = null }, containerColor = PanelRaised,
                title = { Text("Delete this idea?", color = White, fontWeight = FontWeight.Bold) },
                text = { Text("This idea will be removed from your universe.", color = Muted) },
                confirmButton = {
                    TextButton(onClick = {
                        ideas.removeAll { it.id == target.id }
                        persist()
                        deleteTarget = null
                    }) { Text("Delete", color = Pink) }
                },
                dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel", color = Muted) } }
            )
        }
    }
}

@Composable
fun FloatingNavigation(selected: String, onSelect: (String) -> Unit) {
    val items = listOf("Universe", "Vault", "Projects", "Tasks", "Calendar", "Insights", "Timeline", "Search", "Backup")
    val icons = listOf(Icons.Default.AccountTree, Icons.Default.Lightbulb, Icons.Default.FolderOpen, Icons.Default.Lightbulb, Icons.Default.AccountTree, Icons.Default.AccountTree, Icons.Default.AccountTree, Icons.Default.Search, Icons.Default.FolderOpen)
    Box(
        Modifier.fillMaxWidth().background(Night).navigationBarsPadding()
            .padding(start = 18.dp, end = 18.dp, bottom = 12.dp, top = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(color = PanelRaised, shape = RoundedCornerShape(32.dp), tonalElevation = 8.dp,
            shadowElevation = 12.dp, modifier = Modifier.fillMaxWidth().height(66.dp)) {
            Row(Modifier.fillMaxSize().horizontalScroll(rememberScrollState()).padding(horizontal = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                items.forEachIndexed { index, item ->
                    val active = selected == item
                    val tint by animateColorAsState(if (active) Cyan else Muted, label = "navTint")
                    Column(
                        Modifier.width(66.dp).fillMaxHeight().clip(RoundedCornerShape(24.dp)).clickable { onSelect(item) },
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
                    ) {
                        Icon(icons[index], contentDescription = item, tint = tint, modifier = Modifier.size(21.dp))
                        Spacer(Modifier.height(4.dp))
                        Text(item, color = tint, fontSize = 9.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@Composable
fun UniverseScreen(
    modifier: Modifier, ideas: List<Idea>, onCreate: () -> Unit,
    onEdit: (Idea) -> Unit, onDelete: (Idea) -> Unit, onFavorite: (Idea) -> Unit, onFocus: (Idea) -> Unit
) {
    LazyColumn(
        modifier = modifier.fillMaxSize().background(Night).padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 27.dp, bottom = 30.dp)
    ) {
        item {
            Text("M I N D G R I D", color = Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Spacer(Modifier.height(12.dp))
            Text("Think beyond\nboundaries.", color = White, fontSize = 32.sp, lineHeight = 37.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text("Your ideas, connected in one universe.", color = Muted, fontSize = 13.sp)
            Spacer(Modifier.height(24.dp))
            UniverseGraph(ideas, onFocus)
            Spacer(Modifier.height(22.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("IDEAS", ideas.size.toString(), Modifier.weight(1f))
                StatCard("LINKS", "0", Modifier.weight(1f))
                StatCard("SPACES", "0", Modifier.weight(1f))
            }
            Spacer(Modifier.height(26.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Your ideas", color = White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Text("RECENT", color = Violet, fontSize = 9.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(12.dp))
            if (ideas.isEmpty()) {
                Surface(color = Panel, shape = RoundedCornerShape(26.dp),
                    modifier = Modifier.fillMaxWidth().clickable { onCreate() }) {
                    Column(Modifier.padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(54.dp).background(PanelRaised, CircleShape), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = Cyan, modifier = Modifier.size(25.dp))
                        }
                        Spacer(Modifier.height(12.dp))
                        Text("Start with one thought", color = White, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(5.dp))
                        Text("Tap here to add your first idea.", color = Muted, fontSize = 12.sp)
                    }
                }
            }
        }
        items(ideas, key = { it.id }) { idea ->
            IdeaCard(idea, { onEdit(idea) }, { onDelete(idea) }, { onFavorite(idea) }, { onFocus(idea) })
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
fun UniverseGraph(ideas: List<Idea>, onOpen: (Idea) -> Unit) {
    val pulse = rememberInfiniteTransition(label = "graphPulse")
    val glow by pulse.animateFloat(initialValue = 0.72f, targetValue = 1f, animationSpec = infiniteRepeatable(tween(1500), repeatMode = RepeatMode.Reverse), label = "nodeGlow")
    val nodes = ideas.take(6)
    val positions = listOf(Offset(.17f,.30f), Offset(.82f,.27f), Offset(.22f,.75f), Offset(.79f,.73f), Offset(.50f,.12f), Offset(.50f,.88f))
    Surface(color = Panel, shape = RoundedCornerShape(30.dp), modifier = Modifier.fillMaxWidth().height(218.dp)) {
        Box(Modifier.fillMaxSize()) {
            Canvas(Modifier.fillMaxSize().pointerInput(nodes) {
                detectTapGestures { tap ->
                    if (nodes.isNotEmpty()) {
                        val nearest = positions.take(nodes.size).mapIndexed { index, p ->
                            index to ((tap.x - p.x * size.width) * (tap.x - p.x * size.width) + (tap.y - p.y * size.height) * (tap.y - p.y * size.height))
                        }.minByOrNull { it.second }
                        if (nearest != null && nearest.second < 48.dp.toPx() * 48.dp.toPx()) onOpen(nodes[nearest.first])
                    }
                }
            }) {
                val center = Offset(size.width * .5f, size.height * .48f)
                positions.take(if (nodes.isEmpty()) 4 else nodes.size).forEachIndexed { index, p ->
                    val point = Offset(size.width * p.x, size.height * p.y)
                    drawLine(if (index % 2 == 0) Violet.copy(alpha = .52f) else Cyan.copy(alpha = .48f), center, point, strokeWidth = 1.6.dp.toPx())
                    drawCircle(if (index % 2 == 0) Violet.copy(alpha = glow) else Cyan.copy(alpha = glow), 7.dp.toPx(), point)
                    drawCircle(if (index % 2 == 0) Violet.copy(alpha = .12f) else Cyan.copy(alpha = .12f), 16.dp.toPx(), point)
                }
                drawCircle(Violet.copy(alpha = .10f), 53.dp.toPx(), center)
                drawCircle(Cyan.copy(alpha = .15f), 35.dp.toPx(), center)
                drawCircle(Cyan.copy(alpha = glow), 8.dp.toPx(), center)
            }
            Row(Modifier.align(Alignment.TopStart).padding(17.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(7.dp).background(Cyan, CircleShape))
                Spacer(Modifier.width(8.dp))
                Text("TAP A NODE TO OPEN AN IDEA", color = Muted, fontSize = 9.sp, letterSpacing = 1.2.sp)
            }
            Surface(color = PanelRaised.copy(alpha = .92f), shape = RoundedCornerShape(18.dp), modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp)) {
                Text(if (ideas.isEmpty()) "Your universe is waiting" else "${ideas.size} ideas · tap a node", Modifier.padding(horizontal = 14.dp, vertical = 7.dp), color = White, fontSize = 10.sp)
            }
        }
    }
}

@Composable
fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(color = Panel, shape = RoundedCornerShape(20.dp), modifier = modifier) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 15.dp)) {
            Text(value, color = White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(label, color = Muted, fontSize = 8.sp, letterSpacing = 1.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun IdeaCard(idea: Idea, onEdit: () -> Unit, onDelete: () -> Unit, onFavorite: () -> Unit = {}, onFocus: () -> Unit = {}) {
    Surface(color = Panel, shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).background(PanelRaised, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Lightbulb, contentDescription = null, tint = Cyan)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(idea.title, color = White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.clickable { onFocus() })
                if (idea.note.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(idea.note, color = Muted, fontSize = 11.sp, maxLines = 2)
                }
            }
            TextButton(onClick = onFavorite, contentPadding = PaddingValues(horizontal = 2.dp, vertical = 0.dp)) { Text(if (idea.favorite) "★" else "☆", color = if (idea.favorite) Cyan else Muted, fontSize = 18.sp) }
            IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, contentDescription = "Edit idea", tint = Violet, modifier = Modifier.size(18.dp)) }
            IconButton(onClick = onDelete) { Icon(Icons.Default.DeleteOutline, contentDescription = "Delete idea", tint = Muted, modifier = Modifier.size(19.dp)) }
        }
    }
}

@Composable
fun VaultScreen(modifier: Modifier, ideas: List<Idea>, onEdit: (Idea) -> Unit, onDelete: (Idea) -> Unit, onFavorite: (Idea) -> Unit, onFocus: (Idea) -> Unit) {
    Column(modifier.fillMaxSize().background(Night).padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(28.dp))
        Text("YOUR LIBRARY", color = Cyan, fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Text("Knowledge Vault", color = White, fontSize = 29.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text("Every thought, safely in one place.", color = Muted, fontSize = 13.sp)
        Spacer(Modifier.height(20.dp))
        if (ideas.isEmpty()) Text("Your saved ideas will appear here.", color = Muted, fontSize = 13.sp)
        else LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
            items(ideas, key = { it.id }) { IdeaCard(it, { onEdit(it) }, { onDelete(it) }, { onFavorite(it) }, { onFocus(it) }) }
        }
    }
}


@Composable
fun ProjectsScreen(
    modifier: Modifier, ideas: List<Idea>,
    onEdit: (Idea) -> Unit, onDelete: (Idea) -> Unit, onFavorite: (Idea) -> Unit, onFocus: (Idea) -> Unit
) {
    val groups = ideas.groupBy { it.project.ifBlank { "General" } }.toSortedMap()
    LazyColumn(
        modifier = modifier.fillMaxSize().background(Night).padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 28.dp, bottom = 28.dp)
    ) {
        item {
            Text("WORKSPACES", color = Cyan, fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Text("Project Spaces", color = White, fontSize = 29.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text("Your ideas, organised by what you're building.", color = Muted, fontSize = 13.sp)
            Spacer(Modifier.height(22.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("SPACES", groups.size.toString(), Modifier.weight(1f))
                StatCard("IDEAS", ideas.size.toString(), Modifier.weight(1f))
            }
            Spacer(Modifier.height(22.dp))
            if (ideas.isEmpty()) {
                Surface(color = Panel, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                    Text("Create an idea and give it a project name to start your first space.",
                        Modifier.padding(20.dp), color = Muted, fontSize = 13.sp)
                }
            }
        }
        groups.forEach { (name, entries) ->
            item(key = "project-\$name") {
                Row(Modifier.padding(top = 8.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(34.dp).background(PanelRaised, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, tint = Violet, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(name, color = White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    Text("\${entries.size} ideas", color = Muted, fontSize = 10.sp)
                }
            }
            items(entries, key = { "idea-\${it.id}" }) { idea ->
                IdeaCard(idea, { onEdit(idea) }, { onDelete(idea) }, { onFavorite(idea) }, { onFocus(idea) })
                Spacer(Modifier.height(9.dp))
            }
        }
    }
}

@Composable
fun SearchScreen(modifier: Modifier, ideas: List<Idea>, onEdit: (Idea) -> Unit, onFavorite: (Idea) -> Unit, onFocus: (Idea) -> Unit) {
    var query by remember { mutableStateOf("") }
    val results = remember(query, ideas.toList()) {
        if (query.isBlank()) emptyList()
        else ideas.filter {
            it.title.contains(query, ignoreCase = true) ||
                it.note.contains(query, ignoreCase = true) ||
                it.project.contains(query, ignoreCase = true)
        }
    }
    Column(modifier.fillMaxSize().background(Night).padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(28.dp))
        Text("FIND ANYTHING", color = Cyan, fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Text("Search your universe", color = White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(18.dp))
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search ideas, notes, projects…", color = Muted) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Cyan) },
            singleLine = true, shape = RoundedCornerShape(22.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Violet, unfocusedBorderColor = PanelRaised,
                focusedTextColor = White, unfocusedTextColor = White, cursorColor = Cyan
            )
        )
        Spacer(Modifier.height(16.dp))
        if (query.isBlank()) {
            Text("Search across idea titles, notes and project spaces.", color = Muted, fontSize = 13.sp)
        } else if (results.isEmpty()) {
            Text("No matches found. Try another word.", color = Muted, fontSize = 13.sp)
        } else {
            Text("\${results.size} MATCHES", color = Violet, fontSize = 10.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                items(results, key = { it.id }) { idea -> IdeaCard(idea, { onEdit(idea) }, {}, { onFavorite(idea) }, { onFocus(idea) }) }
            }
        }
    }
}


@Composable
fun TimelineScreen(modifier: Modifier, ideas: List<Idea>, onFocus: (Idea) -> Unit, onFavorite: (Idea) -> Unit) {
    val ordered = ideas.sortedByDescending { it.id }
    LazyColumn(modifier = modifier.fillMaxSize().background(Night).padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 28.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("YOUR JOURNEY", color = Cyan, fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Text("Idea Timeline", color = White, fontSize = 29.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text("Follow how your thinking evolves.", color = Muted, fontSize = 13.sp)
            Spacer(Modifier.height(14.dp))
            Text(ordered.size.toString() + " MOMENTS", color = Violet, fontSize = 10.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
        }
        if (ordered.isEmpty()) item { Text("Your timeline will appear here as you add ideas.", color = Muted, fontSize = 13.sp) }
        items(ordered, key = { "timeline-" + it.id }) { idea ->
            Row(verticalAlignment = Alignment.Top) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(22.dp)) {
                    Box(Modifier.padding(top = 7.dp).size(9.dp).background(Cyan, CircleShape))
                    Box(Modifier.width(1.dp).height(86.dp).background(Violet.copy(alpha = .35f)))
                }
                Surface(color = Panel, shape = RoundedCornerShape(20.dp), modifier = Modifier.weight(1f).clickable { onFocus(idea) }) {
                    Column(Modifier.padding(15.dp)) {
                        Text(DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(idea.id)), color = Cyan, fontSize = 10.sp)
                        Spacer(Modifier.height(6.dp))
                        Text(idea.title, color = White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        if (idea.note.isNotBlank()) { Spacer(Modifier.height(4.dp)); Text(idea.note, color = Muted, fontSize = 11.sp, maxLines = 2) }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(idea.project, color = Violet, fontSize = 10.sp)
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = { onFavorite(idea) }) { Text(if (idea.favorite) "★ Saved" else "☆ Save", color = if (idea.favorite) Cyan else Muted) }
                        }
                    }
                }
            }
        }
    }
}


@Composable
fun TasksScreen(modifier: Modifier, tasks: List<Idea>, onToggle: (Idea) -> Unit, onOpen: (Idea) -> Unit) {
    val ordered = tasks.sortedBy { it.completed }
    val done = tasks.count { it.completed }
    LazyColumn(modifier = modifier.fillMaxSize().background(Night).padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 28.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("MAKE IDEAS HAPPEN", color = Cyan, fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Text("Tasks & Actions", color = White, fontSize = 29.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text("Turn thoughts into progress.", color = Muted, fontSize = 13.sp)
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("TOTAL", tasks.size.toString(), Modifier.weight(1f))
                StatCard("COMPLETED", done.toString(), Modifier.weight(1f))
                StatCard("LEFT", (tasks.size - done).toString(), Modifier.weight(1f))
            }
            Spacer(Modifier.height(14.dp))
            if (tasks.isEmpty()) {
                Surface(color = Panel, shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
                    Text("No tasks yet. Create an idea and select “Add to Tasks”.", color = Muted, modifier = Modifier.padding(18.dp), fontSize = 13.sp)
                }
            }
        }
        items(ordered, key = { "task-" + it.id }) { task ->
            Surface(color = Panel, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth().clickable { onOpen(task) }) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = task.completed, onCheckedChange = { onToggle(task) }, colors = CheckboxDefaults.colors(checkedColor = Cyan))
                    Column(Modifier.weight(1f)) {
                        Text(task.title, color = if (task.completed) Muted else White, fontWeight = FontWeight.SemiBold,
                            textDecoration = if (task.completed) androidx.compose.ui.text.style.TextDecoration.LineThrough else null)
                        if (task.note.isNotBlank()) Text(task.note, color = Muted, fontSize = 11.sp, maxLines = 2)
                        Text(task.project, color = Violet, fontSize = 10.sp)
                    }
                }
            }
        }
    }
}


@Composable
fun CalendarScreen(modifier: Modifier, dated: List<Idea>, onOpen: (Idea) -> Unit) {
    val today = LocalDate.now()
    val ordered = dated.sortedBy { it.dueDate }
    val overdue = ordered.count { !it.completed && runCatching { LocalDate.parse(it.dueDate).isBefore(today) }.getOrDefault(false) }
    LazyColumn(modifier = modifier.fillMaxSize().background(Night).padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 28.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("PLAN YOUR NEXT MOVE", color = Cyan, fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Text("Calendar & Deadlines", color = White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text("A simple agenda for ideas with a due date.", color = Muted, fontSize = 13.sp)
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("DATED", ordered.size.toString(), Modifier.weight(1f))
                StatCard("OVERDUE", overdue.toString(), Modifier.weight(1f))
            }
            Spacer(Modifier.height(18.dp))
            if (ordered.isEmpty()) Text("No deadlines yet. Add a date while creating or editing an idea.", color = Muted, fontSize = 13.sp)
        }
        items(ordered, key = { "date-" + it.id }) { idea ->
            val due = runCatching { LocalDate.parse(idea.dueDate) }.getOrNull()
            val isLate = !idea.completed && due?.isBefore(today) == true
            Surface(color = Panel, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth().clickable { onOpen(idea) }) {
                Column(Modifier.padding(16.dp)) {
                    Text(idea.dueDate, color = if (isLate) Pink else Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(5.dp))
                    Text(idea.title, color = if (idea.completed) Muted else White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(idea.project + if (idea.completed) " · Completed" else if (isLate) " · Overdue" else " · Upcoming",
                        color = if (isLate) Pink else Muted, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
fun InsightsScreen(modifier: Modifier, ideas: List<Idea>) {
    val total = ideas.size
    val tasks = ideas.filter { it.isTask }
    val completed = tasks.count { it.completed }
    val favorites = ideas.count { it.favorite }
    val projects = ideas.map { it.project.ifBlank { "General" } }.distinct().size
    val completion = if (tasks.isEmpty()) 0f else completed.toFloat() / tasks.size
    LazyColumn(modifier = modifier.fillMaxSize().background(Night).padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 28.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("YOUR THINKING, AT A GLANCE", color = Cyan, fontSize = 10.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Text("Knowledge Insights", color = White, fontSize = 29.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text("A snapshot of your personal knowledge space.", color = Muted, fontSize = 13.sp)
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("IDEAS", total.toString(), Modifier.weight(1f))
                StatCard("PROJECTS", projects.toString(), Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("FAVORITES", favorites.toString(), Modifier.weight(1f))
                StatCard("TASKS", tasks.size.toString(), Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Surface(color = Panel, shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    Text("TASK COMPLETION", color = Muted, fontSize = 10.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    Text("$completed of ${tasks.size} tasks completed", color = White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(progress = { completion }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                        color = Cyan, trackColor = PanelRaised)
                    Spacer(Modifier.height(8.dp))
                    Text("${(completion * 100).toInt()}% complete", color = Cyan, fontSize = 11.sp)
                }
            }
            Spacer(Modifier.height(4.dp))
            Text("Insights are calculated on this device from your saved ideas and tasks.", color = Muted, fontSize = 11.sp)
        }
    }
}


@Composable
fun BackupScreen(modifier: Modifier, onExport: () -> Unit, onImport: () -> Unit, backupMessage: String) {
    Column(modifier.fillMaxSize().background(Night).padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Spacer(Modifier.height(12.dp))
        Text("YOUR DATA, YOUR CONTROL", color = Cyan, fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
        Text("Backup & Restore", color = White, fontSize = 29.sp, fontWeight = FontWeight.Bold)
        Text("Save a portable copy of your MINDGRID ideas, tasks, deadlines, favorites and attachment references.", color = Muted, fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        Surface(color = Panel, shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("EXPORT BACKUP", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                Text("Create a JSON backup file that you can keep somewhere safe.", color = Muted, fontSize = 12.sp)
                Button(onClick = onExport, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) { Text("Export backup") }
            }
        }
        Surface(color = Panel, shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("RESTORE BACKUP", color = Violet, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                Text("Choose a MINDGRID JSON backup. Restoring replaces the ideas currently stored on this device.", color = Muted, fontSize = 12.sp)
                OutlinedButton(onClick = onImport, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) { Text("Choose backup file") }
            }
        }
        Text("Attachments remain in their original file locations. Keep those files available separately when moving to another device.", color = Muted, fontSize = 11.sp)
        if (backupMessage.isNotBlank()) {
            Text(backupMessage, color = Cyan, fontSize = 12.sp)
        }
    }
}

private fun Idea.toJson(): JSONObject = JSONObject()
    .put("id", id).put("title", title).put("note", note).put("project", project)
    .put("favorite", favorite).put("isTask", isTask).put("completed", completed)
    .put("dueDate", dueDate).put("attachmentUri", attachmentUri).put("attachmentName", attachmentName)

private fun JSONObject.toIdea(): Idea = Idea(
    getLong("id"), getString("title"), optString("note"), optString("project", "General"),
    optBoolean("favorite", false), optBoolean("isTask", false), optBoolean("completed", false),
    optString("dueDate", ""), optString("attachmentUri", ""), optString("attachmentName", "")
)

@Composable
fun ComingSoonScreen(modifier: Modifier, title: String, subtitle: String) {
    Column(modifier.fillMaxSize().background(Night).padding(24.dp), verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(58.dp).background(PanelRaised, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.AccountTree, contentDescription = null, tint = Cyan, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.height(20.dp))
        Text("MINDGRID", color = Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        Spacer(Modifier.height(12.dp))
        Text(title, color = White, fontSize = 29.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(subtitle, color = Muted, fontSize = 14.sp, lineHeight = 22.sp)
    }
}

@Composable
fun IdeaEditorDialog(existing: Idea?, onDismiss: () -> Unit, onSave: (String, String, String, Boolean, String) -> Unit) {
    var title by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }
    var note by remember(existing) { mutableStateOf(existing?.note.orEmpty()) }
    var project by remember(existing) { mutableStateOf(existing?.project ?: "General") }
    var isTask by remember(existing) { mutableStateOf(existing?.isTask ?: false) }
    var dueDate by remember(existing) { mutableStateOf(existing?.dueDate.orEmpty()) }
    var dateError by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = PanelRaised, shape = RoundedCornerShape(28.dp),
        title = { Text(if (existing == null) "New idea" else "Edit idea", color = White, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Idea title") },
                    singleLine = true, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Violet, unfocusedBorderColor = Muted.copy(alpha = .35f),
                        focusedLabelColor = Violet, unfocusedLabelColor = Muted, focusedTextColor = White,
                        unfocusedTextColor = White, cursorColor = Cyan))
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("A little more detail (optional)") },
                    minLines = 3, shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Violet, unfocusedBorderColor = Muted.copy(alpha = .35f),
                        focusedLabelColor = Violet, unfocusedLabelColor = Muted, focusedTextColor = White,
                        unfocusedTextColor = White, cursorColor = Cyan))
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isTask, onCheckedChange = { isTask = it }, colors = CheckboxDefaults.colors(checkedColor = Cyan))
                    Text("Add to Tasks", color = White, fontSize = 13.sp)
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(value = dueDate, onValueChange = { dueDate = it; dateError = false }, label = { Text("Deadline (YYYY-MM-DD, optional)") },
                    singleLine = true, placeholder = { Text("2026-12-31") }, shape = RoundedCornerShape(16.dp),
                    isError = dateError,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Violet, unfocusedBorderColor = Muted.copy(alpha = .35f),
                        focusedLabelColor = Violet, unfocusedLabelColor = Muted, focusedTextColor = White,
                        unfocusedTextColor = White, cursorColor = Cyan))
                if (dateError) Text("Use a valid date such as 2026-12-31.", color = Pink, fontSize = 11.sp)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(value = project, onValueChange = { project = it }, label = { Text("Project space") },
                    singleLine = true, placeholder = { Text("e.g. App design, Studies, Research") },
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Violet, unfocusedBorderColor = Muted.copy(alpha = .35f),
                        focusedLabelColor = Violet, unfocusedLabelColor = Muted, focusedTextColor = White,
                        unfocusedTextColor = White, cursorColor = Cyan))
            }
        },
        confirmButton = {
            Button(onClick = {
                val valid = dueDate.isBlank() || try { LocalDate.parse(dueDate.trim()); true } catch (_: DateTimeParseException) { false }
                dateError = !valid
                if (title.trim().isNotEmpty() && valid) onSave(title.trim(), note.trim(), project.trim().ifBlank { "General" }, isTask, dueDate.trim())
            },
                enabled = title.trim().isNotEmpty(), shape = RoundedCornerShape(18.dp)) { Text("Save idea") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = Muted) } }
    )
}

private fun loadIdeas(context: Context): List<Idea> {
    return try {
        val raw = context.getSharedPreferences("mindgrid_store", Context.MODE_PRIVATE).getString("ideas", "[]") ?: "[]"
        val array = JSONArray(raw)
        (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            item.toIdea()
        }
    } catch (_: Exception) { emptyList() }
}

private fun saveIdeas(context: Context, ideas: List<Idea>) {
    val array = JSONArray()
    ideas.forEach { idea -> array.put(idea.toJson()) }
    context.getSharedPreferences("mindgrid_store", Context.MODE_PRIVATE).edit().putString("ideas", array.toString()).apply()
}
