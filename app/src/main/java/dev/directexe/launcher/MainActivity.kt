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
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject

data class Game(
    val uri: Uri,
    val name: String,
    val favorite: Boolean = false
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

// Получение настоящего имени файла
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

    return name
        ?.takeIf { it.isNotBlank() }
        ?: uri.lastPathSegment
        ?: "Windows program"
}

// Сохранение библиотеки
private fun saveGames(context: Context, games: List<Game>) {
    val jsonArray = JSONArray()

    games.forEach { game ->
        val item = JSONObject().apply {
            put("uri", game.uri.toString())
            put("name", game.name)
            put("favorite", game.favorite)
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

// Загрузка библиотеки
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
                    favorite = item.optBoolean("favorite", false)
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
    val context = androidx.compose.ui.platform.LocalContext.current
        val deviceInfo = remember {
        DeviceAnalyzer.analyze(context)
        }
    // Загружаем библиотеку при открытии приложения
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

    // Выбор EXE-файлов
    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->

        if (uri != null && games.none { it.uri == uri }) {

            // Сохраняем разрешение на повторный доступ
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
                // Некоторые файловые провайдеры
                // не поддерживают постоянные разрешения
            }

            val name = getFileName(context, uri)

            games.add(
                Game(
                    uri = uri,
                    name = name
                )
            )

            saveGames(context, games)
        }
    }

    // Поиск и фильтрация
    val filteredGames = games.filter { game ->
        val matchesSearch = game.name.contains(
            searchQuery,
            ignoreCase = true
        )

        val matchesFavorite =
            !showFavoritesOnly || game.favorite

        matchesSearch && matchesFavorite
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
Spacer(modifier = Modifier.height(16.dp))

Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp)
) {
    Column(
        modifier = Modifier.padding(16.dp)
    ) {
        Text(
            "Характеристики устройства",
            style = MaterialTheme.typography.titleMedium
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text("Производитель: ${deviceInfo.manufacturer}")
        Text("Модель: ${deviceInfo.model}")
        Text("Android: ${deviceInfo.androidVersion}")
        Text("Архитектура: ${deviceInfo.cpuArchitecture.joinToString()}")
        Text("Ядер процессора: ${deviceInfo.cpuCores}")
        Text("Оперативная память: ${"%.1f".format(deviceInfo.totalRamGb)} ГБ")
    }
}

                Spacer(modifier = Modifier.height(20.dp))

                // Поиск
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = {
                        searchQuery = it
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = {
                        Text("Поиск игр")
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Добавление игры
                Button(
                    onClick = {
                        filePicker.launch(arrayOf("*/*"))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("＋ Добавить EXE")
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Избранное
                OutlinedButton(
                    onClick = {
                        showFavoritesOnly = !showFavoritesOnly
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (showFavoritesOnly)
                            "★ Показать все игры"
                        else
                            "☆ Только избранное"
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "Моя библиотека (${games.size})",
                    style = MaterialTheme.typography.titleLarge
                )

                Spacer(modifier = Modifier.height(12.dp))

                if (filteredGames.isEmpty()) {
                    Text(
                        text = if (games.isEmpty())
                            "Здесь появятся твои игры и программы."
                        else
                            "Ничего не найдено.",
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

                                    Spacer(
                                        modifier = Modifier.height(8.dp)
                                    )

                                    Row(
                                        horizontalArrangement =
                                            Arrangement.spacedBy(8.dp)
                                    ) {

                                        OutlinedButton(
                                            onClick = {
                                                val index =
                                                    games.indexOf(game)

                                                if (index >= 0) {
                                                    games[index] =
                                                        game.copy(
                                                            favorite =
                                                                !game.favorite
                                                        )

                                                    saveGames(context, games)
                                                }
                                            }
                                        ) {
                                            Text(
                                                if (game.favorite)
                                                    "★ Избранное"
                                                else
                                                    "☆ В избранное"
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

                Spacer(modifier = Modifier.height(12.dp))

                HorizontalDivider()

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Статистика",
                    style = MaterialTheme.typography.titleMedium
                )

                Text("Всего игр: ${games.size}")

                Text(
                    "Избранное: ${games.count { it.favorite }}"
                )

                Text(
                    "Время игры: появится после подключения запуска EXE",
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}
