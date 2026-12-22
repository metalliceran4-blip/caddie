package fr.exemple.courses

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import androidx.core.graphics.ColorUtils

private fun c(s: String) = Color.parseColor(s)
private val PB = listOf("#FFD6CC", "#C9F0DE", "#CFE3FF", "#FFE9B8", "#F9D0DC", "#E3DAFF", "#CDEFF2", "#E6E4E0").map { c(it) }
private val PF = listOf("#B5412A", "#1D7A55", "#2A5CA8", "#9A6A00", "#A33A5B", "#5B48A8", "#1F7C86", "#5E5C58").map { c(it) }
private val VB = listOf("#FF6B4A", "#1FC98A", "#3D8BFD", "#FFB020", "#E8456B", "#8E5BFF", "#19B5C4", "#8A8F9C").map { c(it) }

class Palette(
    val dark: Boolean, val mode: Int,
    bg: String, text: String, sub: String, card: String, accent: String, onAccent: String,
    g1: String, g2: String, head: String
) {
    val bg = c(bg); val text = c(text); val sub = c(sub); val card = c(card)
    val accent = c(accent); val onAccent = c(onAccent); val g1 = c(g1); val g2 = c(g2); val head = c(head)

    fun tileBg(r: Int, done: Boolean): Int = when (mode) {
        0 -> if (!dark) { if (done) ColorUtils.blendARGB(PB[r], Color.WHITE, 0.55f) else PB[r] }
             else ColorUtils.blendARGB(card, PB[r], if (done) 0.10f else 0.28f)
        1 -> if (!dark) { if (done) ColorUtils.blendARGB(bg, VB[r], 0.25f) else VB[r] }
             else ColorUtils.blendARGB(card, VB[r], if (done) 0.12f else 0.45f)
        else -> card
    }

    fun label(r: Int, done: Boolean): Int = when (mode) {
        0 -> if (dark) PB[r] else PF[r]
        1 -> if (!dark && !done) Color.WHITE else VB[r]
        else -> VB[r]
    }

    fun nameColor(done: Boolean): Int =
        if (done) sub else if (mode == 1 && !dark) Color.WHITE else text
}

val THEMES = listOf("Auto (suit le téléphone)", "Pastel clair", "Pastel sombre", "Vif clair", "Vif sombre", "Minimal")

private fun pastelLight() = Palette(false, 0, "#FBF8F4", "#2B2B3A", "#8B8C9A", "#FFFFFF", "#F8C9DD", "#5A2342", "#D9CCFF", "#FFD3E2", "#3B2F73")
private fun pastelDark() = Palette(true, 0, "#171821", "#F1F1F6", "#A2A4B5", "#22232F", "#F4B6D2", "#5A2342", "#4B3F86", "#7A4A6E", "#FFFFFF")
private fun vifLight() = Palette(false, 1, "#F7F3EE", "#16171C", "#7C7F8A", "#FFFFFF", "#FF4F8B", "#FFFFFF", "#6C3BFF", "#FF4F8B", "#FFFFFF")
private fun vifDark() = Palette(true, 1, "#101218", "#F4F5F8", "#9399A8", "#1B1E27", "#FF4F8B", "#FFFFFF", "#6C3BFF", "#FF4F8B", "#FFFFFF")
private fun minimal() = Palette(false, 2, "#F2F2F7", "#111111", "#8E8E93", "#FFFFFF", "#007AFF", "#FFFFFF", "#007AFF", "#5AC8FA", "#FFFFFF")

fun paletteFor(ctx: Context, name: String): Palette = when (name) {
    "Pastel clair" -> pastelLight()
    "Pastel sombre" -> pastelDark()
    "Vif clair" -> vifLight()
    "Vif sombre" -> vifDark()
    "Minimal" -> minimal()
    else -> {
        val night = (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        if (night) pastelDark() else pastelLight()
    }
}
