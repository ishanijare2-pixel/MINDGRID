package com.mindgrid.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Workspaces
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Night = Color(0xFF090B14)
private val Panel = Color(0xFF141827)
private val Panel2 = Color(0xFF1B2033)
private val Violet = Color(0xFF8B7CFF)
private val Cyan = Color(0xFF4DD9E8)
private val Muted = Color(0xFF929AB2)
private val White = Color(0xFFF4F5FC)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MindgridApp() }
    }
}

@Composable
fun MindgridApp() {
    var selected by remember { mutableStateOf("Universe") }
    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Night,
            surface = Panel,
            primary = Violet,
            secondary = Cyan,
            onBackground = White,
            onSurface = White
        )
    ) {
        Scaffold(
            containerColor = Night,
            bottomBar = {
                NavigationBar(containerColor = Panel) {
                    val items = listOf("Universe", "Vault", "Projects", "Search")
                    val icons = listOf(Icons.Default.AccountTree, Icons.Default.Workspaces, Icons.Default.Settings, Icons.Default.Search)
                    items.forEachIndexed { index, item ->
                        NavigationBarItem(
                            selected = selected == item,
                            onClick = { selected = item },
                            icon = { Icon(icons[index], contentDescription = item) },
                            label = { Text(item, fontSize = 10.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Cyan,
                                selectedTextColor = Cyan,
                                indicatorColor = Panel2,
                                unselectedIconColor = Muted,
                                unselectedTextColor = Muted
                            )
                        )
                    }
                }
            },
            floatingActionButton = {
                FloatingActionButton(
                    onClick = { selected = "Create" },
                    containerColor = Violet,
                    contentColor = Color.White
                ) { Icon(Icons.Default.Add, contentDescription = "Create idea") }
            }
        ) { padding ->
            when (selected) {
                "Universe" -> UniverseScreen(Modifier.padding(padding))
                "Vault" -> SimpleScreen("Knowledge Vault", "Your saved ideas and notes will live here.")
                "Projects" -> SimpleScreen("Project Spaces", "Keep different areas of your life and work organised.")
                "Search" -> SimpleScreen("Find a connection", "Search across your ideas, notes and projects.")
                else -> SimpleScreen("Create an idea", "Your idea editor is coming in the next build.")
            }
        }
    }
}

@Composable
fun UniverseScreen(modifier: Modifier = Modifier) {
    LazyColumn(
        modifier = modifier.fillMaxSize().background(Night).padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 28.dp, bottom = 28.dp)
    ) {
        item {
            Text("MINDGRID", color = Cyan, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
            Spacer(Modifier.height(10.dp))
            Text("Your Personal\nKnowledge Universe.", color = White, fontSize = 29.sp, lineHeight = 35.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text("A space where your ideas connect.", color = Muted, fontSize = 14.sp)
            Spacer(Modifier.height(24.dp))
            UniverseGraph()
            Spacer(Modifier.height(22.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Your workspace", color = White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Text("OVERVIEW", color = Violet, fontSize = 10.sp, letterSpacing = 1.5.sp)
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("IDEAS", "0", Modifier.weight(1f))
                StatCard("CONNECTIONS", "0", Modifier.weight(1f))
                StatCard("PROJECTS", "0", Modifier.weight(1f))
            }
            Spacer(Modifier.height(20.dp))
            Text("Start building your universe", color = White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text("Capture one idea, then connect it to another. Your knowledge map grows from there.", color = Muted, fontSize = 13.sp, lineHeight = 20.sp)
            Spacer(Modifier.height(16.dp))
            Surface(
                color = Panel,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().clickable { }
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(42.dp).background(Panel2, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = Cyan)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Create your first idea", color = White, fontWeight = FontWeight.SemiBold)
                        Text("Give a thought a place in your universe", color = Muted, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun UniverseGraph() {
    Surface(color = Panel, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth().height(210.dp)) {
        Box(Modifier.fillMaxSize()) {
            Canvas(Modifier.fillMaxSize()) {
                val c = Offset(size.width * .5f, size.height * .48f)
                val a = Offset(size.width * .23f, size.height * .28f)
                val b = Offset(size.width * .77f, size.height * .26f)
                val d = Offset(size.width * .28f, size.height * .76f)
                val e = Offset(size.width * .75f, size.height * .72f)
                listOf(a, b, d, e).forEach { drawLine(Violet.copy(alpha = .55f), c, it, strokeWidth = 2.dp.toPx()) }
                drawCircle(Cyan.copy(alpha = .10f), 42.dp.toPx(), c)
                drawCircle(Cyan, 7.dp.toPx(), c)
                drawCircle(Violet, 5.dp.toPx(), a)
                drawCircle(Cyan, 5.dp.toPx(), b)
                drawCircle(Violet, 5.dp.toPx(), d)
                drawCircle(Cyan, 5.dp.toPx(), e)
            }
            Text("YOUR UNIVERSE", Modifier.align(Alignment.TopStart).padding(16.dp), color = Muted, fontSize = 10.sp, letterSpacing = 1.5.sp)
            Text("No ideas yet", Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp), color = Muted, fontSize = 12.sp)
        }
    }
}

@Composable
fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = modifier) {
        Column(Modifier.padding(13.dp)) {
            Text(value, color = White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(label, color = Muted, fontSize = 9.sp, letterSpacing = 1.sp)
        }
    }
}

@Composable
fun SimpleScreen(title: String, subtitle: String) {
    Column(
        Modifier.fillMaxSize().background(Night).padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text("MINDGRID", color = Cyan, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
        Spacer(Modifier.height(16.dp))
        Text(title, color = White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(subtitle, color = Muted, fontSize = 14.sp, lineHeight = 21.sp)
    }
}
