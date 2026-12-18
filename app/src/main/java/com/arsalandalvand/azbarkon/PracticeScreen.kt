package com.arsalandalvand.azbarkon

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun rememberDay(): Long {
    val day by produceState(localDay()) {
        while (true) {
            delay(60_000)
            value = localDay()
        }
    }
    return day
}

@Composable
fun PracticeScreen(poems: List<Beyt>, reviews: Map<Int, Review>, dao: ReviewDao, discover: () -> Unit) {
    val today = rememberDay()
    val queue = remember(poems, reviews, today) {
        poems.filter { it.id != null && (reviews[it.id]?.due ?: 0L) <= today }
            .sortedWith(compareBy<Beyt> { reviews[it.id]?.due ?: Long.MAX_VALUE }
                .thenByDescending { it.kind == 5 }.thenBy { it.id })
    }
    var mode by rememberSaveable { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("تمرین امروز", style = MaterialTheme.typography.headlineMedium)
        if (queue.isEmpty()) {
            if (poems.isEmpty()) {
                Text("برای شروع تمرین، یک بیت به گنجینه اضافه کن.")
                Button(onClick = discover) { Text("انتخاب از شعرها") }
            } else {
                val days = (reviews.values.minOfOrNull { it.due } ?: today) - today
                Text("مرور امروز تمام شد. مرور بعدی تا $days روز دیگر.".toPersianDigits())
            }
            return@Column
        }
        Text("${queue.size} بیت برای مرور".toPersianDigits(), color = MaterialTheme.colorScheme.primary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("مصراع", "بیت", "معنی").forEachIndexed { i, name ->
                FilterChip(selected = i == mode, onClick = { mode = i }, label = { Text(name) })
            }
        }
        val poem = queue.first()
        val id = requireNotNull(poem.id)
        val review = reviews[id] ?: Review(id)
        key(id, mode) {
            var revealed by rememberSaveable { mutableStateOf(false) }
            var busy by remember { mutableStateOf(false) }
            var meaning by rememberSaveable(review.meaning) { mutableStateOf(review.meaning) }
            var error by remember { mutableStateOf(false) }
            fun submit(action: suspend () -> Unit) {
                if (busy) return
                busy = true
                error = false
                scope.launch {
                    try { action() }
                    catch (e: android.database.SQLException) { error = true }
                    finally { busy = false }
                }
            }
            val question = when (mode) {
                0 -> poem.beyt1
                1 -> poem.beyt1.substringBefore(' ') + " …"
                else -> poem.beyt1 + "\n" + poem.beyt2
            }
            val answer = when (mode) {
                0 -> poem.beyt2
                1 -> poem.beyt1 + "\n" + poem.beyt2
                else -> review.meaning
            }
            Text(listOf("مصراع دوم را بگو", "هر دو مصراع را از بر بخوان", "معنی بیت را به یاد بیاور")[mode])
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(question, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleLarge)
                    if (revealed) {
                        HorizontalDivider()
                        Text(answer, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            if (mode == 2 && (review.meaning.isBlank() || revealed)) {
                OutlinedTextField(meaning, { meaning = it }, Modifier.fillMaxWidth(),
                    label = { Text("معنی به زبان خودت") }, minLines = 2)
                TextButton(enabled = !busy && meaning.isNotBlank() && meaning.trim() != review.meaning,
                    onClick = { submit { dao.annotate(id, meaning) } }) { Text("ذخیرهٔ معنی") }
            }
            if (error) Text("ذخیره نشد. دوباره تلاش کن.", color = MaterialTheme.colorScheme.error)
            if (!revealed && answer.isNotBlank()) {
                Button(onClick = { revealed = true }, modifier = Modifier.fillMaxWidth()) { Text("دیدن پاسخ") }
            } else if (revealed) {
                Text("مرور بعدی با پاسخ درست، ${advance(review.box, true, today).due - today} روز دیگر است.".toPersianDigits())
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(enabled = !busy, onClick = { submit { dao.grade(id, false, today) } },
                        modifier = Modifier.weight(1f)) { Text("دوباره فردا") }
                    Button(enabled = !busy, onClick = { submit { dao.grade(id, true, today) } },
                        modifier = Modifier.weight(1f)) { Text("بلد بودم") }
                }
            }
        }
    }
}
