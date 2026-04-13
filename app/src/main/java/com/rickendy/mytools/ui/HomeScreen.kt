package com.rickendy.mytools.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material3.Card
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController

data class ToolItem(
    val name: String,
    val route: String
)

@Composable
fun HomeScreen(nav: NavController) {
    val tools = listOf(
        ToolItem("Socket Tester", "socket"),
        ToolItem("JSON Viewer", "json"),
        ToolItem("Base64", "base64"),
        ToolItem("UUID Gen", "uuid"),
    )

    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = Modifier.fillMaxSize()
    ) {
        items(tools.size) { index ->
            val tool = tools[index]

            Card(
                modifier = Modifier
                    .padding(8.dp)
                    .clickable { nav.navigate(tool.route) }
            ) {
                Box(
                    modifier = Modifier
                        .aspectRatio(1f)
                        .fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(tool.name)
                }
            }
        }
    }
}