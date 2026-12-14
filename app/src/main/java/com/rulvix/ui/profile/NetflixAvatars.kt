package com.rulvix.ui.profile

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate

/**
 * Original square "smiley" profile icons drawn in code (no image files, no downloads).
 * The style is inspired by the flat, colourful avatar tiles used by streaming apps; every face,
 * colour and accessory below is our own artwork.
 */
enum class NfFace { SMILE, GRIN, WINK, TONGUE, SURPRISED, HAPPY, SLEEPY, CHEEKY, SMIRK, DEADPAN, LAUGH, SHY }

enum class NfGear { NONE, GLASSES, SUNGLASSES, CAT_EARS, MUSTACHE, BEANIE }

data class NfAvatarSpec(
    val id: String,
    val label: String,
    val bg: Color,
    val face: NfFace,
    val gear: NfGear = NfGear.NONE,
)

object NetflixAvatarCatalog {
    val all: List<NfAvatarSpec> = listOf(
        NfAvatarSpec("nf01", "Crimson", Color(0xFFE50914), NfFace.SMILE),
        NfAvatarSpec("nf02", "Sky", Color(0xFF29B6F6), NfFace.GRIN),
        NfAvatarSpec("nf03", "Sun", Color(0xFFFFC400), NfFace.WINK),
        NfAvatarSpec("nf04", "Mint", Color(0xFF26C281), NfFace.TONGUE),
        NfAvatarSpec("nf05", "Grape", Color(0xFF8E44AD), NfFace.HAPPY, NfGear.CAT_EARS),
        NfAvatarSpec("nf06", "Coral", Color(0xFFFF6B57), NfFace.CHEEKY),
        NfAvatarSpec("nf07", "Ocean", Color(0xFF1E6FD9), NfFace.SMILE, NfGear.SUNGLASSES),
        NfAvatarSpec("nf08", "Bubblegum", Color(0xFFFF5FA2), NfFace.SHY),
        NfAvatarSpec("nf09", "Tangerine", Color(0xFFFF8F00), NfFace.LAUGH),
        NfAvatarSpec("nf10", "Teal", Color(0xFF009688), NfFace.SMIRK),
        NfAvatarSpec("nf11", "Slate", Color(0xFF546E7A), NfFace.DEADPAN, NfGear.GLASSES),
        NfAvatarSpec("nf12", "Lime", Color(0xFF9CCC24), NfFace.GRIN, NfGear.BEANIE),
        NfAvatarSpec("nf13", "Wine", Color(0xFF8E1B3A), NfFace.SMILE, NfGear.MUSTACHE),
        NfAvatarSpec("nf14", "Indigo", Color(0xFF3F51B5), NfFace.SURPRISED),
        NfAvatarSpec("nf15", "Gold", Color(0xFFF4B400), NfFace.HAPPY, NfGear.SUNGLASSES),
        NfAvatarSpec("nf16", "Rose", Color(0xFFE91E63), NfFace.WINK, NfGear.CAT_EARS),
        NfAvatarSpec("nf17", "Cyan", Color(0xFF00BCD4), NfFace.SLEEPY, NfGear.BEANIE),
        NfAvatarSpec("nf18", "Emerald", Color(0xFF2E9E5B), NfFace.CHEEKY, NfGear.GLASSES),
        NfAvatarSpec("nf19", "Violet", Color(0xFF7C4DFF), NfFace.TONGUE),
        NfAvatarSpec("nf20", "Brick", Color(0xFFB5442C), NfFace.SMIRK, NfGear.MUSTACHE),
        NfAvatarSpec("nf21", "Navy", Color(0xFF24407A), NfFace.SMILE, NfGear.GLASSES),
        NfAvatarSpec("nf22", "Peach", Color(0xFFFFA27A), NfFace.LAUGH),
        NfAvatarSpec("nf23", "Charcoal", Color(0xFF3A3A3A), NfFace.GRIN, NfGear.SUNGLASSES),
        NfAvatarSpec("nf24", "Magenta", Color(0xFFC2185B), NfFace.SURPRISED, NfGear.CAT_EARS),
    )

    private val byId: Map<String, NfAvatarSpec> = all.associateBy { it.id }

    fun find(id: String?): NfAvatarSpec? = if (id == null) null else byId[id]

    fun isNf(id: String?): Boolean = id != null && byId.containsKey(id)
}

private val Ink = Color(0xFF161616)
private val Blush = Color(0x66FF4D6D)
private val TonguePink = Color(0xFFFF6F91)

/** Square avatar tile; the caller clips it to the shape it wants. */
@Composable
fun NetflixStyleAvatar(
    avatarId: String,
    modifier: Modifier = Modifier,
) {
    val spec = remember(avatarId) {
        NetflixAvatarCatalog.find(avatarId) ?: NetflixAvatarCatalog.all.first()
    }
    Canvas(modifier = modifier) {
        drawNfAvatar(spec)
    }
}

private fun DrawScope.drawNfAvatar(spec: NfAvatarSpec) {
    val s = size.minDimension
    val bg = spec.bg
    val dark = Color(bg.red * 0.68f, bg.green * 0.68f, bg.blue * 0.68f, 1f)

    drawRect(color = bg)
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color.White.copy(alpha = 0.16f), Color.Transparent, Color.Black.copy(alpha = 0.14f))
        )
    )

    // Gear that sits behind the face
    when (spec.gear) {
        NfGear.CAT_EARS -> {
            val left = Path().apply {
                moveTo(0.06f * s, 0.34f * s)
                lineTo(0.12f * s, 0.02f * s)
                lineTo(0.40f * s, 0.16f * s)
                close()
            }
            val right = Path().apply {
                moveTo(0.94f * s, 0.34f * s)
                lineTo(0.88f * s, 0.02f * s)
                lineTo(0.60f * s, 0.16f * s)
                close()
            }
            drawPath(left, color = dark)
            drawPath(right, color = dark)
        }
        NfGear.BEANIE -> {
            drawRect(color = dark, topLeft = Offset(0f, 0f), size = Size(s, 0.17f * s))
            drawRect(
                color = Color.White.copy(alpha = 0.30f),
                topLeft = Offset(0f, 0.12f * s),
                size = Size(s, 0.035f * s)
            )
        }
        else -> Unit
    }

    val eyeY = 0.43f * s
    val leftX = 0.32f * s
    val rightX = 0.68f * s
    val stroke = 0.045f * s
    val hasShades = spec.gear == NfGear.SUNGLASSES

    // Eyes
    if (!hasShades) {
        when (spec.face) {
            NfFace.WINK -> {
                archEye(leftX, eyeY, 0.15f * s, up = true, stroke = stroke)
                dotEye(rightX, eyeY, 0.055f * s)
            }
            NfFace.TONGUE, NfFace.HAPPY, NfFace.LAUGH -> {
                archEye(leftX, eyeY, 0.15f * s, up = true, stroke = stroke)
                archEye(rightX, eyeY, 0.15f * s, up = true, stroke = stroke)
            }
            NfFace.SLEEPY -> {
                archEye(leftX, eyeY - 0.03f * s, 0.15f * s, up = false, stroke = stroke)
                archEye(rightX, eyeY - 0.03f * s, 0.15f * s, up = false, stroke = stroke)
            }
            NfFace.SURPRISED -> {
                dotEye(leftX, eyeY, 0.072f * s)
                dotEye(rightX, eyeY, 0.072f * s)
            }
            else -> {
                dotEye(leftX, eyeY, 0.055f * s)
                dotEye(rightX, eyeY, 0.055f * s)
            }
        }
    }

    // Gear that sits over the eyes
    when (spec.gear) {
        NfGear.GLASSES -> {
            val r = 0.115f * s
            val st = Stroke(width = 0.028f * s)
            drawCircle(color = Ink, radius = r, center = Offset(leftX, eyeY), style = st)
            drawCircle(color = Ink, radius = r, center = Offset(rightX, eyeY), style = st)
            drawLine(
                color = Ink,
                start = Offset(leftX + r, eyeY),
                end = Offset(rightX - r, eyeY),
                strokeWidth = 0.028f * s
            )
        }
        NfGear.SUNGLASSES -> {
            val w = 0.26f * s
            val h = 0.17f * s
            val corner = CornerRadius(0.05f * s, 0.05f * s)
            drawRoundRect(color = Ink, topLeft = Offset(leftX - w / 2f, eyeY - h / 2f), size = Size(w, h), cornerRadius = corner)
            drawRoundRect(color = Ink, topLeft = Offset(rightX - w / 2f, eyeY - h / 2f), size = Size(w, h), cornerRadius = corner)
            drawLine(
                color = Ink,
                start = Offset(leftX + w / 2f, eyeY - 0.03f * s),
                end = Offset(rightX - w / 2f, eyeY - 0.03f * s),
                strokeWidth = 0.03f * s
            )
            drawLine(
                color = Color.White.copy(alpha = 0.35f),
                start = Offset(leftX - w / 2f + 0.04f * s, eyeY - h / 2f + 0.04f * s),
                end = Offset(leftX - 0.02f * s, eyeY - h / 2f + 0.04f * s),
                strokeWidth = 0.02f * s,
                cap = StrokeCap.Round
            )
        }
        else -> Unit
    }

    // Cheeks
    if (spec.face == NfFace.CHEEKY || spec.face == NfFace.SHY) {
        drawCircle(color = Blush, radius = 0.075f * s, center = Offset(0.20f * s, 0.58f * s))
        drawCircle(color = Blush, radius = 0.075f * s, center = Offset(0.80f * s, 0.58f * s))
    }

    // Mouth (shifted down when a moustache is worn)
    val cx = 0.5f * s
    val mouthShift = if (spec.gear == NfGear.MUSTACHE) 0.08f * s else 0f
    translate(left = 0f, top = mouthShift) {
    when (spec.face) {
        NfFace.SMILE, NfFace.WINK, NfFace.CHEEKY -> smileMouth(cx, 0.60f * s, 0.34f * s, stroke)
        NfFace.SLEEPY -> smileMouth(cx, 0.64f * s, 0.20f * s, stroke)
        NfFace.SHY -> smileMouth(cx, 0.66f * s, 0.16f * s, stroke)
        NfFace.GRIN, NfFace.HAPPY -> openMouth(cx, 0.60f * s, 0.20f * s, tongue = false)
        NfFace.LAUGH -> openMouth(cx, 0.58f * s, 0.25f * s, tongue = false)
        NfFace.TONGUE -> openMouth(cx, 0.60f * s, 0.20f * s, tongue = true)
        NfFace.SURPRISED -> drawCircle(color = Ink, radius = 0.075f * s, center = Offset(cx, 0.70f * s))
        NfFace.SMIRK -> {
            drawLine(color = Ink, start = Offset(0.36f * s, 0.69f * s), end = Offset(0.62f * s, 0.69f * s), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(color = Ink, start = Offset(0.62f * s, 0.69f * s), end = Offset(0.71f * s, 0.62f * s), strokeWidth = stroke, cap = StrokeCap.Round)
        }
        NfFace.DEADPAN -> drawLine(color = Ink, start = Offset(0.38f * s, 0.68f * s), end = Offset(0.62f * s, 0.68f * s), strokeWidth = stroke, cap = StrokeCap.Round)
    }
    }

    // Gear that sits over the mouth
    if (spec.gear == NfGear.MUSTACHE) {
        val w = 0.24f * s
        val h = 0.13f * s
        drawArc(color = Ink, startAngle = 0f, sweepAngle = 180f, useCenter = true, topLeft = Offset(0.5f * s - w, 0.42f * s), size = Size(w, h * 2f))
        drawArc(color = Ink, startAngle = 0f, sweepAngle = 180f, useCenter = true, topLeft = Offset(0.5f * s, 0.42f * s), size = Size(w, h * 2f))
    }
}

private fun DrawScope.dotEye(cx: Float, cy: Float, r: Float) {
    drawCircle(color = Ink, radius = r, center = Offset(cx, cy))
}

private fun DrawScope.archEye(cx: Float, cy: Float, w: Float, up: Boolean, stroke: Float) {
    drawArc(
        color = Ink,
        startAngle = if (up) 180f else 0f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(cx - w / 2f, cy - w / 4f),
        size = Size(w, w),
        style = Stroke(width = stroke, cap = StrokeCap.Round)
    )
}

private fun DrawScope.smileMouth(cx: Float, topY: Float, width: Float, stroke: Float) {
    drawArc(
        color = Ink,
        startAngle = 10f,
        sweepAngle = 160f,
        useCenter = false,
        topLeft = Offset(cx - width / 2f, topY - width * 0.35f),
        size = Size(width, width * 0.7f),
        style = Stroke(width = stroke, cap = StrokeCap.Round)
    )
}

private fun DrawScope.openMouth(cx: Float, topY: Float, radius: Float, tongue: Boolean) {
    drawArc(
        color = Ink,
        startAngle = 0f,
        sweepAngle = 180f,
        useCenter = true,
        topLeft = Offset(cx - radius, topY - radius),
        size = Size(radius * 2f, radius * 2f)
    )
    if (tongue) {
        val tr = radius * 0.5f
        drawArc(
            color = TonguePink,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = true,
            topLeft = Offset(cx - tr, topY + radius * 0.5f - tr),
            size = Size(tr * 2f, tr * 2f)
        )
    }
}
