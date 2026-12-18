package com.arsalandalvand.azbarkon

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.json.JSONObject

@Composable
fun ProfileScreen(db: AppDatabase, poems: List<Beyt>, reviews: Map<Int, Review>, navigate: (String) -> Unit) {
    val day = rememberDay()
    val due = poems.count { (reviews[it.id]?.due ?: 0) <= day }
    val attempts = reviews.values.sumOf { it.attempts.toLong() }
    val correct = reviews.values.sumOf { it.correct.toLong() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("مسیر یادگیری من", style = MaterialTheme.typography.headlineMedium)
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${poems.size} بیت در گنجینه  ·  $due برای مرور".toPersianDigits())
                Text(if (attempts == 0L) "هنوز تمرینی ثبت نشده" else
                    "$correct پاسخ درست از $attempts تمرین  ·  ${100 * correct / attempts}٪".toPersianDigits())
                Text("${poems.count { it.kind == 5 }} بیت حفظ‌شده".toPersianDigits())
                Button(onClick = { navigate("practice") }) { Text("تمرین امروز") }
            }
        }
        listOf("tags" to "دسته‌بندی‌ها", "notes_list" to "نوشتارها", "settings" to "تنظیمات").forEach { (route, label) ->
            OutlinedButton(onClick = { navigate(route) }, modifier = Modifier.fillMaxWidth()) { Text(label) }
        }
        HorizontalDivider()
        Text("پشتیبان‌گیری و انتقال", style = MaterialTheme.typography.titleLarge)
        Text("شعرها، معنی‌ها، پیشرفت، یادداشت‌ها و دسته‌ها را در یک فایل ذخیره کن. برای انتقال بین دستگاه‌ها، همان فایل را در دستگاه دیگر باز کن.")
        BackupActions(db)
    }
}

@Composable
private fun BackupActions(db: AppDatabase) {
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<JSONObject?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    fun perform(action: suspend () -> String) {
        busy = true
        message = ""
        scope.launch {
            try { message = withContext(Dispatchers.IO) { action() } }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { message = "عملیات انجام نشد. فایل و دسترسی به آن را بررسی کن." }
            finally { busy = false }
        }
    }
    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) perform {
            val bytes = Backup.export(db)
            requireNotNull(resolver.openOutputStream(uri, "wt")).use { it.write(bytes) }
            "نسخهٔ پشتیبان ذخیره شد."
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) perform {
            val data = requireNotNull(resolver.openInputStream(uri)).use { Backup.read(it) }
            withContext(Dispatchers.Main) { pending = data }
            ""
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(enabled = !busy, onClick = { create.launch("azbarkon-${System.currentTimeMillis()}.json") }) { Text("ذخیرهٔ فایل") }
        OutlinedButton(enabled = !busy, onClick = { open.launch(arrayOf("*/*")) }) { Text("بازیابی") }
    }
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    if (message.isNotEmpty()) Text(message)
    pending?.let { doc ->
        val poems = doc.getJSONArray("beyts").length()
        val notes = doc.getJSONArray("notes").length()
        AlertDialog(onDismissRequest = { pending = null }, title = { Text("جایگزینی همهٔ داده‌ها؟") },
            text = { Text("این فایل $poems بیت و $notes یادداشت دارد. گنجینه، پیشرفت و نوشته‌های فعلی پاک و با محتوای فایل جایگزین می‌شوند.".toPersianDigits()) },
            confirmButton = {
                TextButton(onClick = {
                    pending = null
                    perform { Backup.restore(db, doc); "بازیابی انجام شد." }
                }) { Text("جایگزینی", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("انصراف") } })
    }
}
