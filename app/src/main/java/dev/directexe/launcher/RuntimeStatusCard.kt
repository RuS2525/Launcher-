
package dev.directexe.launcher

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun RuntimeStatusCard() {
    val context = LocalContext.current

    val runtimeInfo = remember {
        RuntimeManager.checkRuntime(context)
    }

    val statusText = when (runtimeInfo.status.name) {
        "READY" -> "Статус: готов"
        "NOT_INSTALLED" -> "Статус: не установлен"
        "ERROR" -> "Статус: ошибка"
        else -> "Статус: неизвестен"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                text = "Локальный Windows-движок",
                style = MaterialTheme.typography.titleMedium
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Проверка локального Windows-движка выполнена"
            )

            Text(text = statusText)
        }
    }
}
