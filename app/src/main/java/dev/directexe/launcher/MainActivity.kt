
package dev.directexe.launcher

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class Game(
    val uri: Uri,
    val name: String,
    val favorite: Boolean = false,
    val architecture: String = "Не проверено",
    val analysis: String = "Файл ещё не проверен"
)

private const val PREFS_NAME = "directexe_library"
private const val GAMES_KEY = "saved_games"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            DirectEXEApp()
        }
    }
}

private fun getFileName(context: Context, uri: Uri): String {
    var name: String? = null

    try {
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(
                    OpenableColumns.DISPLAY_NAME
                )
                if (index >= 0) {
                    name = cursor.getString(index)
                }
            }
        }
    } catch (_: Exception) {
    }

    return name?.takeIf { it.isNotBlank() }
        ?: uri.lastPathSegment
        ?: "Windows program"
}

private fun saveGames(context: Context, games: List<Game>) {
    val jsonArray = JSONArray()

    games.forEach { game ->
        val item = JSONObject().apply {
            put("uri", game.uri.toString())
            put("name", game.name)
            put("favorite", game.favorite)
            put("architecture", game.architecture)
            put("analysis", game.analysis)
        }
        jsonArray.put(item)
    }

    context.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    ).edit()
        .putString(GAMES_KEY, jsonArray.toString())
        .apply()
}

private fun loadGames(context: Context): List<Game> {
    val preferences = context.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    val savedData = preferences.getString(GAMES_KEY, null)
        ?: return emptyList()

    return try {
        val jsonArray = JSONArray(savedData)
        val result = mutableListOf<Game>()

        for (i in 0 until jsonArray.length()) {
            val item = jsonArray.optJSONObject(i) ?: continue
            val uriString = item.optString("uri")

            if (uriString.isBlank()) continue

            result.add(
                Game(
                    uri = Uri.parse(uriString),
                    name = item.optString(
                        "name",
                        "Windows program"
                    ),
                    favorite = item.optBoolean("favorite", false),
                    architecture = item.optString(
                        "architecture",
                        "Не проверено"
                    ),
                    analysis = item.optString(
                        "analysis",
                        "Файл ещё не проверен"
                    )
                )
            )
        }

        result
    } catch (_: Exception) {
        emptyList()
    }
}

@Composable
fun DirectEXEApp() {
    val context = LocalContext.current

    val deviceInfo = remember {
        DeviceAnalyzer.analyze(context)
    }

    val engineStatus = remember {
        NativeEngine.getStatus()
    }

    val games = remember {
        mutableStateListOf<Game>().apply {
            addAll(loadGames(context))
        }
    }

    var searchQuery by remember {
        mutableStateOf("")
    }

    var showFavoritesOnly by remember {
        mutableStateOf(false)
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->

        if (uri != null && games.none { it.uri == uri }) {

            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
            }

            val name = getFileName(context, uri)
            val exeInfo = ExeAnalyzer.analyze(context, uri)

            games.add(
                Game(
                    uri = uri,
                    name = name,
                    architecture = exeInfo.description,
                    analysis = if (exeInfo.isValidExe) {
                        "PE-файл распознан"
                    } else {
                        exeInfo.error ?: "Не удалось проверить файл"
                    }
                )
            )

            saveGames(context, games)
        }
    }

    val filteredGames = games.filter { game ->
        val matchesSearch = game.name.contains(
            searchQuery,
            ignoreCase = true
        )

        val matchesFavorite =
            !showFavoritesOnly || game.favorite

        matchesSearch && matchesFavorite
    }

    MaterialTheme(colorScheme = darkColorScheme()) {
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
                    "DirectEXE",
                    style = MaterialTheme.typography.headlineLarge
                )

                Text(
                    "Local Windows Games & Programs",
                    color = MaterialTheme.colorScheme.secondary
                )

                Spacer(Modifier.height(16.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            "Характеристики устройства",
                            style = MaterialTheme.typography.titleMedium
                        )

                        Spacer(Modifier.height(8.dp))

                        Text(
                            "Модель: ${deviceInfo.manufacturer} ${deviceInfo.model}"
                        )
                        Text("Android: ${deviceInfo.androidVersion}")
                        Text(
                            "Архитектура: ${
                                deviceInfo.cpuArchitecture.joinToString()
                            }"
                        )
                        Text("Ядер CPU: ${deviceInfo.cpuCores}")

                        Text(
                            "Оперативная память: ${
                                "%.1f".format(
                                    Locale.US,
                                    deviceInfo.totalRamGb
                                )
                            } ГБ"
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Поиск игр и программ") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )

                Spacer(Modifier.height(12.dp))

                Button(
                    onClick = {
                        filePicker.launch(arrayOf("*/*"))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("＋ Добавить EXE")
                }

                Spacer(Modifier.height(10.dp))

                OutlinedButton(
                    onClick = {
                        showFavoritesOnly = !showFavoritesOnly
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (showFavoritesOnly) {
                            "★ Показать все"
                        } else {
                            "☆ Только избранное"
                        }
                    )
                }

                Spacer(Modifier.height(20.dp))

                Text(
                    "Моя библиотека (${games.size})",
                    style = MaterialTheme.typography.titleLarge
                )

                Spacer(Modifier.height(12.dp))

                if (filteredGames.isEmpty()) {
                    Text(
                        if (games.isEmpty()) {
                            "Здесь появятся твои игры и программы."
                        } else {
                            "Ничего не найдено."
                        },
                        color = MaterialTheme.colorScheme.secondary
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(
                            filteredGames,
                            key = { it.uri.toString() }
                        ) { game ->

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Column(
                                    Modifier.padding(16.dp)
                                ) {
                                    Text(
                                        game.name,
                                        style = MaterialTheme.typography.titleMedium
                                    )

                                    Text(
                                        "Windows EXE",
                                        color = MaterialTheme.colorScheme.secondary
                                    )

                                    Spacer(Modifier.height(6.dp))

                                    Text("Архитектура: ${game.architecture}")

                                    Text(
                                        game.analysis,
                                        color = MaterialTheme.colorScheme.secondary
                                    )

                                    Spacer(Modifier.height(8.dp))

                                    Row(
                                        horizontalArrangement =
                                            Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                val index = games.indexOf(game)

                                                if (index >= 0) {
                                                    games[index] = game.copy(
                                                        favorite = !game.favorite
                                                    )
                                                    saveGames(context, games)
                                                }
                                            }
                                        ) {
                                            Text(
                                                if (game.favorite) {
                                                    "★ Избранное"
                                                } else {
                                                    "☆ В избранное"
                                                }
                                            )
                                        }

                                        OutlinedButton(
                                            onClick = {
                                                games.remove(game)
                                                saveGames(context, games)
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

                Spacer(Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(Modifier.height(12.dp))

                Text(
                    "Статистика",
                    style = MaterialTheme.typography.titleMedium
                )

                Text("Всего игр: ${games.size}")
                Text("Избранное: ${games.count { it.favorite }}")

                Text(
                    "Нативный движок: $engineStatus",
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}
