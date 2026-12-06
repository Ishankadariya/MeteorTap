package com.avinaya.meteortap

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.widget.ImageView
import java.io.File

/** Saves the camera avatar to app storage so every screen (and rotation) can show it. */
object AvatarStore {
    private const val FILE_NAME = "avatar.png"

    fun save(context: Context, bitmap: Bitmap) {
        File(context.filesDir, FILE_NAME).outputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
    }

    fun load(context: Context): Bitmap? {
        val file = File(context.filesDir, FILE_NAME)
        return if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
    }

    fun applyTo(imageView: ImageView) {
        val bitmap = load(imageView.context)
        if (bitmap != null) {
            imageView.setImageBitmap(bitmap)
        } else {
            imageView.setImageResource(R.drawable.ic_avatar_default)
        }
        imageView.clipToOutline = true
    }
}
