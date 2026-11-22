package app.wordladder.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri

fun Context.isOnline(): Boolean {
    val cm = getSystemService(ConnectivityManager::class.java) ?: return false
    val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}

/** Smaller photos are faster on-device and in the cloud. */
fun Bitmap.shrink(maxSide: Int = 768, rotate: Int = 0): Bitmap {
    val scale = minOf(1f, maxSide.toFloat() / maxOf(width, height))
    if (scale >= 1f && rotate == 0) return this
    val m = Matrix().apply { postScale(scale, scale); if (rotate != 0) postRotate(rotate.toFloat()) }
    return Bitmap.createBitmap(this, 0, 0, width, height, m, true)
}

fun Context.decodeUri(uri: Uri, maxSide: Int = 768): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
    return contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
    }?.shrink(maxSide)
}
