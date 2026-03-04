package com.proptit.baseapp.ultis

import android.os.Environment
import timber.log.Timber
import java.io.File

fun String.deleteFileIfExist() {
    try {
        val file = File(this)
        if (file.exists()) file.delete()
    } catch (e: Exception) {
        Timber.tag("FileException").e(e)
    }
}
fun getDownloadDir(childDir: String? = null): File {
    val downloadDir =
        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
    return if (childDir != null) File(downloadDir, childDir) else downloadDir
}