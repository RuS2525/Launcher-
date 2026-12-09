
package dev.directexe.launcher

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

data class Game(
    val uri: Uri,
    val name: String,
    val favorite: Boolean = false
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            DirectEXEApp()
        }
    }
}

@Composable
fun DirectEXEApp() {
    val games = remember { mutableStateListOf<Game>() }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && games.none { it.uri == uri }) {
            val name = uri.lastPathSegment
                ?.substringAfterLast('/')
                ?: "Windows program"

            games.add(Game(uri, name))
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme()
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background
        ) { padding ->

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(20.dp)
            ) {
                Text(
                    text = "DirectEXE",
                    style = MaterialTheme.typography.headlineLarge
                )

                Text(
                    text = "Windows games & programs",
                    color = MaterialTheme.colorScheme.secondary
                )

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = {
                        filePicker.launch(arrayOf("*/*"))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("＋ Добавить EXE")
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "Моя библиотека",
                    style = MaterialTheme.typography.titleLarge
                )

                Spacer(modifier = Modifier.height(12.dp))

                if (games.isEmpty()) {
                    Text(
                        text = "Здесь появятся твои игры и программы.",
                        color = MaterialTheme.colorScheme.secondary
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(games) { game ->
                            Card(
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp)
                                ) {
                                    Text(
                                        text = game.name,
                                        style = MaterialTheme.typography.titleMedium
                                    )

                                    Text(
                                        text = "Windows EXE",
                                        color = MaterialTheme.colorScheme.secondary
                                    )

                                    Spacer(modifier = Modifier.height(8.dp))

                                    Row {
                                        OutlinedButton(
                                            onClick = {
                                                val index = games.indexOf(game)
                                                if (index >= 0) {
                                                    games[index] = game.copy(
                                                        favorite = !game.favorite
                                                    )
                                                }
                                            }
                                        ) {
                                            Text(
                                                if (game.favorite) "★ Избранное"
                                                else "☆ В избранное"
                                            )
                                        }

                                        Spacer(modifier = Modifier.width(8.dp))

                                        OutlinedButton(
                                            onClick = {
                                                games.remove(game)
                                            }
                                        ) {
                                            Text("Удалить")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                HorizontalDivider()

                Spacer(modifier = Modifier.height(12.dp))

                Text("Статистика")
                Text("Добавлено игр: ${games.size}")
                Text("Время игры: появится после подключения запуска EXE")

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Управление и ярлыки появятся в следующих версиях.",
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}
