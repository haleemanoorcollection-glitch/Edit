package com.example.minieditor

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.Drawable
import androidx.core.graphics.PathParser

/**
 * Programmatically generated minimalist icons for Aura Edit.
 * All icons use a 24dp viewport and draw with white (#FFFFFF) by default.
 * No XML drawables, no emojis.
 */
object AppIcons {

    private const val VIEWPORT = 24f

    // ---- Path data (24x24 viewport, Material-style minimalist) ----

    private const val PATH_ADD = "M19,13h-6v6h-2v-6H5v-2h6V5h2v6h6v2z"
    private const val PATH_SAVE = "M17,3H5c-1.11,0 -2,0.9 -2,2v14c0,1.1 0.89,2 2,2h14c1.1,0 2,-0.9 2,-2V7l-4,-4zM12,19c-1.66,0 -3,-1.34 -3,-3s1.34,-3 3,-3 3,1.34 3,3 -1.34,3 -3,3zM15,9H5V5h10v4z"
    private const val PATH_PLAY = "M8,5v14l11,-7z"
    private const val PATH_PAUSE = "M6,19h4V5H6v14zM14,5v14h4V5h-4z"
    private const val PATH_UNDO = "M12.5,8c-2.65,0 -5.05,0.99 -6.9,2.6L2,7v9h9l-3.62,-3.62c1.39,-1.16 3.16,-1.88 5.12,-1.88 3.54,0 6.55,2.31 7.6,5.5l2.37,-0.78C21.08,11.03 17.15,8 12.5,8z"
    private const val PATH_REDO = "M18.4,10.6C16.55,8.99 14.15,8 11.5,8c-4.65,0 -8.58,3.03 -9.96,7.22L3.9,16c1.05,-3.19 4.05,-5.5 7.6,-5.5 1.95,0 3.73,0.72 5.12,1.88L13,16h9V7l-3.6,3.6z"
    private const val PATH_BACK = "M20,11H7.83l5.59,-5.59L12,4l-8,8 8,8 1.41,-1.41L7.83,13H20v-2z"
    private const val PATH_EDIT = "M10,6L8,4 2,10l6,6 2,-2 -4,-4 4,-4zM14,6l2,-2 6,6 -6,6 -2,-2 4,-4 -4,-4z"
    private const val PATH_AUDIO = "M12,3v10.55c-0.59,-0.34 -1.27,-0.55 -2,-0.55 -2.21,0 -4,1.79 -4,4s1.79,4 4,4 4,-1.79 4,-4V7h4V3h-6z"
    private const val PATH_TEXT = "M5,4v3h5.5v12h3V7H19V4z"
    private const val PATH_FILTER = "M9,3L5,7h4V3zM19,3h-4v4h4V3zM9,17H5v4h4v-4zM19,17h-4v4h4v-4zM12,7c-2.76,0 -5,2.24 -5,5s2.24,5 5,5 5,-2.24 5,-5 -2.24,-5 -5,-5z"
    private const val PATH_RATIO = "M19,5H5c-1.1,0 -2,0.9 -2,2v10c0,1.1 0.9,2 2,2h14c1.1,0 2,-0.9 2,-2V7c0,-1.1 -0.9,-2 -2,-2zM19,17H5V7h14v10z"
    private const val PATH_SPLIT = "M14,4h-2v16h2V4zM8,8H4v8h4V8zM20,8h-4v8h4V8z"
    private const val PATH_MUTE = "M16.5,12c0,-1.77 -1.02,-3.29 -2.5,-4.03v2.21l2.45,2.45c0.03,-0.2 0.05,-0.41 0.05,-0.63zM19,12c0,0.94 -0.2,1.82 -0.54,2.64l1.51,1.51C20.63,14.91 21,13.5 21,12c0,-4.28 -2.99,-7.86 -7,-8.77v2.06c2.89,0.86 5,3.54 5,6.71zM4.27,3L3,4.27 7.73,9H3v6h4l5,5v-6.73l4.25,4.25c-0.67,0.52 -1.42,0.93 -2.25,1.18v2.06c1.38,-0.31 2.63,-0.95 3.69,-1.81L19.73,21 21,19.73l-9,-9L4.27,3zM12,4L9.91,6.09 12,8.18V4z"
    private const val PATH_UNMUTE = "M3,9v6h4l5,5V4L7,9H3zM16.5,12c0,-1.77 -1.02,-3.29 -2.5,-4.03v8.05c1.48,-0.73 2.5,-2.25 2.5,-4.02zM14,3.23v2.06c2.89,0.86 5,3.54 5,6.71s-2.11,5.85 -5,6.71v2.06c4.01,-0.91 7,-4.49 7,-8.77s-2.99,-7.86 -7,-8.77z"
    private const val PATH_SPEED = "M15,1H9v2h6V1zM11,14h2V8h-2v6zM19.03,7.39l1.42,-1.42c-0.43,-0.51 -0.9,-0.99 -1.41,-1.41l-1.42,1.42C16.07,4.74 14.12,4 12,4c-4.97,0 -9,4.03 -9,9s4.02,9 9,9 9,-4.03 9,-9c0,-2.12 -0.74,-4.07 -1.97,-5.61zM12,20c-3.87,0 -7,-3.13 -7,-7s3.13,-7 7,-7 7,3.13 7,7 -3.13,7 -7,7z"
    private const val PATH_ROTATE = "M15.55,5.55L11,1v3.07C7.06,4.56 4,7.92 4,12s3.05,7.44 7,7.93v-2.02c-2.84,-0.48 -5,-2.94 -5,-5.91s2.16,-5.43 5,-5.91V10l4.55,-4.45zM19.93,12c-0.17,-1.39 -0.72,-2.73 -1.62,-3.89l-1.42,1.42c0.54,0.75 0.88,1.63 1.01,2.47h2.03zM13,17.9v2.02c1.39,-0.17 2.74,-0.71 3.9,-1.61l-1.44,-1.44c-0.75,0.54 -1.62,0.87 -2.46,1.03zM16.89,15.48l1.42,1.41c0.9,-1.16 1.45,-2.5 1.62,-3.89h-2.02c-0.14,0.85 -0.48,1.72 -1.02,2.48z"
    private const val PATH_FLIP = "M15,21h2v-2h-2v2zM19,9h2V7h-2v2zM3,5v14c0,1.1 0.9,2 2,2h4v-2H5V5h4V3H5c-1.1,0 -2,0.9 -2,2zM19,3v2h2c0,-1.1 -0.9,-2 -2,-2zM11,23h2V1h-2v22zM19,17h2v-2h-2v2zM15,5h2V3h-2v2zM19,13h2v-2h-2v2zM19,21c1.1,0 2,-0.9 2,-2h-2v2z"

    // ---- Public factory methods ----

    fun add(context: Context, tint: Int = Color.WHITE): Drawable = pathDrawable(context, PATH_ADD, tint)
    fun save(context: Context, tint: Int = Color.WHITE): Drawable = pathDrawable(context, PATH_SAVE, tint)
    fun play(context: Context, tint: Int = Color.WHITE): Drawable = pathDrawable(context, PATH_PLAY, tint)
    fun pause(context: Context, tint: Int = Color.WHITE): Drawable = pathDrawable(context, PATH_PAUSE, tint)
    fun undo(context: Context, tint: Int = Color.WHITE): Drawable = pathDrawable(context, PATH_UNDO, tint)
    fun redo(context: Context, tint: Int = Color.WHITE): Drawable = pathDrawable(context, PATH_REDO, tint)
    fun back(context: Context, tint: Int = Color.WHITE): Drawable = pathDrawable(context, PATH_BACK, tint)
    fun edit(context: Context, tint: Int = Color.WHITE): Drawable = pathDrawable(context, PATH_EDIT, tint)
    fun audio(context: Context, tint: Int = Color.WHITE): Drawable = pathDrawable(context, PATH_AUDIO, tint)
    fun text(context: Context, tint: Int = Color.WHITE): Drawable = pathDrawable(context, PATH_TEXT, tint)
    fun filter(context: Context, tint: Int = Color.WHITE): Drawable = pathDrawable(context, PATH_FILTER, tint)
    fun ratio(context: Context, tint: Int = Color.WHITE): Drawable = pathDrawable(context, PATH_RATIO, tint)
    fun split(context: Context, tint: Int = Color.WHITE): Drawable = pathDrawable(context, PATH_SPLIT, tint)
    fun mute(context: Context, tint: Int = Color.WHITE): Drawable = pathDrawable(context, PATH_MUTE, tint)
    fun unmute(context: Context, tint: Int = Color.WHITE): Drawable = pathDrawable(context, PATH_UNMUTE, tint)
    fun speed(context: Context, tint: Int = Color.WHITE): Drawable = pathDrawable(context, PATH_SPEED, tint)
    fun rotate(context: Context, tint: Int = Color.WHITE): Drawable = pathDrawable(context, PATH_ROTATE, tint)
    fun flip(context: Context, tint: Int = Color.WHITE): Drawable = pathDrawable(context, PATH_FLIP, tint)

    // ---- Core drawable generation ----

    private fun pathDrawable(context: Context, pathData: String, tint: Int): Drawable {
        val path = PathParser.createPathFromPathData(pathData)
        return object : Drawable() {
            private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = tint
                style = Paint.Style.FILL
            }
            private var boundsRect = Rect()

            override fun draw(canvas: Canvas) {
                val scale = minOf(
                    boundsRect.width() / VIEWPORT,
                    boundsRect.height() / VIEWPORT
                )
                val dx = (boundsRect.width() - VIEWPORT * scale) / 2f
                val dy = (boundsRect.height() - VIEWPORT * scale) / 2f
                canvas.save()
                canvas.translate(boundsRect.left + dx, boundsRect.top + dy)
                canvas.scale(scale, scale)
                canvas.drawPath(path, paint)
                canvas.restore()
            }

            override fun setAlpha(alpha: Int) {
                paint.alpha = alpha
            }

            override fun setColorFilter(colorFilter: ColorFilter?) {
                paint.colorFilter = colorFilter
            }

            @Deprecated("Deprecated in Java")
            override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

            override fun onBoundsChange(bounds: Rect) {
                super.onBoundsChange(bounds)
                boundsRect = bounds
            }
        }
    }
}
