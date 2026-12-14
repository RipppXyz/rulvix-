package com.rulvix.ui.util

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.util.Date

/**
 * Saves the stack trace of an uncaught crash to a private file (nothing is sent anywhere) so the next
 * launch can show it and let the maintainer copy it. The normal crash behaviour is kept afterwards.
 */
object CrashReporter {
    private const val FILE_NAME = "last_crash.txt"
    private const val MAX_CHARS = 24_000

    fun install(app: Application) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                val version = try {
                    app.packageManager.getPackageInfo(app.packageName, 0).versionName
                } catch (_: Throwable) {
                    "?"
                }
                val text = "Rulvix crash log\nTime: ${Date()}\nVersion: $version\nThread: ${thread.name}\n\n$sw"
                File(app.filesDir, FILE_NAME).writeText(text.take(MAX_CHARS))
            } catch (_: Throwable) {
                // Never let the reporter itself hide the real crash.
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun readPending(context: Context): String? = try {
        val f = File(context.filesDir, FILE_NAME)
        if (f.exists()) f.readText().takeIf { it.isNotBlank() } else null
    } catch (_: Throwable) {
        null
    }

    fun clear(context: Context) {
        try {
            File(context.filesDir, FILE_NAME).delete()
        } catch (_: Throwable) {
        }
    }
}

/** Shows the previous crash (if any) once, with a Copy button. */
@Composable
fun CrashReportDialogHost() {
    val context = LocalContext.current
    var report by remember { mutableStateOf(CrashReporter.readPending(context)) }
    val text = report ?: return
    AlertDialog(
        onDismissRequest = {
            CrashReporter.clear(context)
            report = null
        },
        containerColor = Color(0xFF1C1C1C),
        title = { Text("The app crashed last time", color = Color.White) },
        text = {
            Text(
                text = text,
                color = Color(0xFFD0D0D0),
                fontSize = 11.sp,
                modifier = Modifier
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState())
            )
        },
        confirmButton = {
            TextButton(onClick = {
                try {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("Rulvix crash log", text))
                } catch (_: Throwable) {
                }
            }) { Text("Copy log", color = Color(0xFFE50914)) }
        },
        dismissButton = {
            TextButton(onClick = {
                CrashReporter.clear(context)
                report = null
            }) { Text("Close", color = Color.White) }
        },
    )
}
