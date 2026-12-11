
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class Game(
    val uri: Uri,
    val name: String,
    val favorite: Boolean = false,
    val architecture: String = "Не проверено",
    val analysis: String = "Файл ещё не проверен",
    val gameDirectory: String? = null,
    val exePaths: List<String> = emptyList()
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
        val exeArray = JSONArray()
        game.exePaths.forEach { exeArray.put(it) }

        val item = JSONObject().apply {
            put("uri", game.uri.toString())
            put("name", game.name)
            put("favorite", game.favorite)
            put("architecture", game.architecture)
            put("analysis", game.analysis)
            put("gameDirectory", game.gameDirectory ?: "")
            put("exePaths", exeArray)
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

            val exeArray = item.optJSONArray("exePaths")
            val exePaths = mutableListOf<String>()

            if (exeArray != null) {
                for (j in 0 until exeArray.length()) {
                    exePaths.add(exeArray.optString(j))
                }
            }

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
                    ),
                    gameDirectory = item.optString(
                        "gameDirectory",
                        ""
                    ).ifBlank { null },
                    exePaths = exePaths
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
    val scope = rememberCoroutineScope()

    val deviceInfo = remember {
        DeviceAnalyzer.analyze(context)
    }

    val engineStatus = remember {
        NativeEngine.getStatus()
    }

    var arm64TestResult by remember {
        mutableStateOf("Тест ещё не запускался")
    }
var jitTestResult by remember {
    mutableStateOf("Тест Rust JIT ещё не запускался")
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

    var isImporting by remember {
        mutableStateOf(false)
    }

    var importMessage by remember {
        mutableStateOf("")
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

    val zipPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->

        if (uri != null) {
            val archiveName = getFileName(context, uri)

            if (!archiveName.endsWith(".zip", ignoreCase = true)) {
                importMessage = "Выбери ZIP-архив."
            } else if (games.any { it.uri == uri }) {
                importMessage = "Этот архив уже добавлен."
            } else {
                try {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (_: Exception) {
                }

                isImporting = true
                importMessage = "Распаковка игры..."

                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        ZipGameImporter.importZip(context, uri)
                    }

                    isImporting = false

                    if (result.success && result.gameDirectory != null) {
                        val exeNames = result.exeFiles.map {
                            it.name
                        }

                        val game = Game(
                            uri = uri,
                            name = archiveName.removeSuffix(".zip"),
                            architecture = "ZIP-архив",
                            analysis = if (exeNames.isEmpty()) {
                                "Архив распакован. EXE-файлы не найдены."
                            } else {
                                "Архив распакован. Найдено EXE: ${exeNames.size}"
                            },
                            gameDirectory = result.gameDirectory.absolutePath,
                            exePaths = result.exeFiles.map {
                                it.absolutePath
                            }
                        )

                        games.add(game)
                        saveGames(context, games)

                        importMessage =
                            "Игра добавлена. EXE-файлов: ${exeNames.size}"
                    } else {
                        importMessage =
                            result.error ?: "Не удалось распаковать архив"
                    }
                }
            }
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

                RuntimeStatusCard()

                Spacer(Modifier.height(12.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            "DirectEXE ARM64 Executor",
                            style = MaterialTheme.typography.titleMedium
                        )

                        Spacer(Modifier.height(8.dp))

                        Button(
                            onClick = {
                                arm64TestResult =
                                    NativeEngine.runArm64Test()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Запустить тест ARM64")
                        }

                        Spacer(Modifier.height(8.dp))

                        Text(
                            arm64TestResult,
                            color = MaterialTheme.colorScheme.secondary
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

                Spacer(Modifier.height(8.dp))

                OutlinedButton(
                    onClick = {
                        zipPicker.launch(arrayOf("*/*"))
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isImporting
                ) {
                    Text(
                        if (isImporting) {
                            "Распаковка..."
                        } else {
                            "＋ Импортировать ZIP-игру"
                        }
                    )
                }

                if (importMessage.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        importMessage,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }

                Spacer(Modifier.height(12.dp))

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
                                        if (game.gameDirectory != null) {
                                            "Импортированная игра"
                                        } else {
                                            "Windows EXE"
                                        },
                                        color = MaterialTheme.colorScheme.secondary
                                    )

                                    Spacer(Modifier.height(6.dp))

                                    Text("Тип: ${game.architecture}")
                                    Text(game.analysis)

                                    if (game.exePaths.isNotEmpty()) {
                                        Spacer(Modifier.height(6.dp))
                                        Text("Исполняемые файлы:")
                                        game.exePaths.take(5).forEach { path ->
                                            Text(
                                                path.substringAfterLast("/"),
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }

                                        if (game.exePaths.size > 5) {
                                            Text(
                                                "И ещё ${game.exePaths.size - 5} файлов",
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                    }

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
                Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp)
) {
    Column(
        modifier = Modifier.padding(16.dp)
    ) {
        Text(
            "DirectEXE Rust JIT",
            style = MaterialTheme.typography.titleMedium
        )

        Spacer(Modifier.height(8.dp))

        Text(
            "Тест перевода x86-64 в ARM64",
            color = MaterialTheme.colorScheme.secondary
        )

        Spacer(Modifier.height(8.dp))

        Button(
            onClick = {
                val x64Code = byteArrayOf(
                    0xB8.toByte(),
                    0x2A,
                    0x00,
                    0x00,
                    0x00,
                    0xC3.toByte()
                )

                jitTestResult =
                    NativeEngine.translateX64(x64Code)
                        .fold(
                            onSuccess = { instructions ->
                                "Перевод успешен!\n" +
                                    instructions.joinToString("\n") {
                                        "0x%08X".format(
                                            Locale.US,
                                            it
                                        )
                                    }
                            },
                            onFailure = { error ->
                                "Ошибка: ${error.message}"
                            }
                        )
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Запустить тест Rust JIT")
        }

        Spacer(Modifier.height(8.dp))

        Text(
            jitTestResult,
            color = MaterialTheme.colorScheme.secondary
        )
    }
                }
                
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
