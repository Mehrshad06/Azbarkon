package com.arsalandalvand.azbarkon

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class Entry(val poet: String, val poem: Beyt) {
    val key = poem.key()
    val search = poet.searchKey() + key
}

private fun Beyt.key() = beyt1.searchKey() + "|" + beyt2.searchKey()

private fun anthology() = listOf(
    Triple("حافظ", "دوش دیدم که ملائک در میخانه زدند", "گل آدم بسرشتند و به پیمانه زدند"),
    Triple("حافظ", "درخت دوستی بنشان که کام دل به بار آرد", "نهال دشمنی برکن که رنج بی‌شمار آرد"),
    Triple("مولوی", "بشنو از نی چون حکایت می‌کند", "از جدایی‌ها شکایت می‌کند"),
    Triple("مولوی", "هر کسی کو دور ماند از اصل خویش", "باز جوید روزگار وصل خویش"),
    Triple("فردوسی", "به نام خداوند جان و خرد", "کزین برتر اندیشه برنگذرد"),
    Triple("فردوسی", "توانا بود هر که دانا بود", "ز دانش دل پیر برنا بود")
).map { (name, first, second) ->
    Entry(name, Beyt(beyt1 = first, beyt2 = second, startT = "08:00", endT = "22:00",
        startD = "", endD = "", weekDays = "1111111", repeat = "1", sh = "1", kind = 1))
}

@Composable
fun SuggestionScreen(saved: List<Beyt>, onAddPoem: (Beyt) -> Unit) {
    val context = LocalContext.current
    val entries by produceState<List<Entry>?>(null) {
        value = withContext(Dispatchers.IO) {
            (PoemImporter.loadFromAssets(context).filter { it.beyt1.isNotBlank() && it.beyt2.isNotBlank() }
                .map { Entry("سعدی", it) } + anthology()).distinctBy { it.key }
        }
    }
    val list = entries ?: run { CircularProgressIndicator(Modifier.padding(24.dp)); return }
    var query by rememberSaveable { mutableStateOf("") }
    var poet by rememberSaveable { mutableStateOf("همه") }
    val day = rememberDay()
    val keys = remember(saved) { saved.mapTo(hashSetOf()) { it.key() } }
    val filtered = remember(list, query, poet, day) {
        val words = query.split(' ').map { it.searchKey() }
        val matches = list.filter { e -> (poet == "همه" || e.poet == poet) && words.all { it in e.search } }
        if (matches.isNotEmpty() && query.isBlank() && SettingsManager(context).showRandomSuggestion) {
            val index = (day % matches.size).toInt()
            matches.drop(index) + matches.take(index)
        } else matches
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("کشف شعر", Modifier.padding(top = 16.dp), style = MaterialTheme.typography.headlineMedium)
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text("نام شاعر یا بخشی از بیت") })
        androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(listOf("همه", "سعدی", "حافظ", "مولوی", "فردوسی")) { name ->
                FilterChip(selected = poet == name, onClick = { poet = name }, label = { Text(name) })
            }
        }
        if (filtered.isEmpty()) Text("بیتی با این مشخصات پیدا نشد.")
        key(query, poet) {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
                items(filtered, key = { it.key }) { entry ->
                    OutlinedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(entry.poet, color = MaterialTheme.colorScheme.primary)
                            Text(entry.poem.beyt1, style = MaterialTheme.typography.titleMedium)
                            Text(entry.poem.beyt2, style = MaterialTheme.typography.titleMedium)
                            val added = entry.key in keys
                            TextButton(enabled = !added, onClick = { onAddPoem(entry.poem) }) {
                                Text(if (added) "در گنجینه است" else "افزودن به گنجینه و تمرین")
                            }
                        }
                    }
                }
            }
        }
    }
}
