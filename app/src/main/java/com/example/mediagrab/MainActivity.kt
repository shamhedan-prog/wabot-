package com.example.mediagrab

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.os.Environment
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    MediaGrabScreen()
                }
            }
        }
    }
}

@Composable
fun MediaGrabScreen() {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<SearchResult>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

    // الفيديو اللي اخترته وخياراته
    var chosen by remember { mutableStateOf<SearchResult?>(null) }
    var options by remember { mutableStateOf<List<MediaOption>>(emptyList()) }
    var progress by remember { mutableStateOf<Int?>(null) }

    val musicDir = File(
        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
        "MediaGrab"
    )

    fun runSearch() {
        if (query.isBlank()) return
        loading = true
        status = null
        scope.launch {
            try {
                results = withContext(Dispatchers.IO) { YoutubeRepo.search(query.trim()) }
                if (results.isEmpty()) status = "مفيش نتايج"
            } catch (e: Exception) {
                status = "خطأ في البحث: ${e.message}"
            } finally {
                loading = false
            }
        }
    }

    fun openOptions(item: SearchResult) {
        chosen = item
        options = emptyList()
        scope.launch {
            try {
                val (_, list) = withContext(Dispatchers.IO) { YoutubeRepo.mediaOptions(item.url) }
                options = list
                if (list.isEmpty()) status = "مفيش ملفات متاحة لهذا الفيديو"
            } catch (e: Exception) {
                status = "تعذر جلب التحميل: ${e.message}"
                chosen = null
            }
        }
    }

    fun download(option: MediaOption) {
        val item = chosen ?: return
        progress = 0
        scope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    YoutubeRepo.download(option, item.title, musicDir) { p ->
                        progress = p
                    }
                }
                status = "اتحفظ: ${file.absolutePath}"
            } catch (e: Exception) {
                status = "فشل التحميل: ${e.message}"
            } finally {
                progress = null
                chosen = null
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("MediaGrab", style = MaterialTheme.typography.headlineMedium)
        Spacer(12)

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("ابحث عن أغنية أو فيديو") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(8)
        Button(onClick = { runSearch() }, modifier = Modifier.fillMaxWidth()) {
            Text("بحث")
        }

        status?.let {
            Spacer(8)
            Text(it, style = MaterialTheme.typography.bodySmall)
        }

        if (loading) {
            Spacer(12)
            CircularProgressIndicator()
        }

        Spacer(8)
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(results) { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .then(Modifier),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AsyncImage(
                        model = item.thumbnail,
                        contentDescription = null,
                        modifier = Modifier.size(96.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 2)
                        Text(item.uploader, style = MaterialTheme.typography.bodySmall)
                    }
                    OutlinedButton(onClick = { openOptions(item) }) { Text("تحميل") }
                }
            }
        }
    }

    // نافذة اختيار الجودة / الصيغة
    chosen?.let { item ->
        AlertDialog(
            onDismissRequest = { if (progress == null) chosen = null },
            title = { Text(item.title, maxLines = 2) },
            text = {
                Column {
                    if (options.isEmpty()) {
                        CircularProgressIndicator()
                    }
                    options.forEach { opt ->
                        TextButton(
                            onClick = { download(opt) },
                            enabled = progress == null,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(opt.label) }
                    }
                    progress?.let { p ->
                        Spacer(8)
                        Text("جاري التحميل: $p%")
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { if (progress == null) chosen = null }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun Spacer(dp: Int) {
    androidx.compose.foundation.layout.Spacer(Modifier.padding(dp.dp))
}
