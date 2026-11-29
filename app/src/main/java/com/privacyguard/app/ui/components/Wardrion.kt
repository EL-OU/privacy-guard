package com.privacyguard.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.privacyguard.app.R
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** Wardrion's moods. Each screen picks one from the real state of the device. */
enum class WardrionMood { CALM, GUARDING, ALERT, SCANNING, CHEER, SLEEPING }

object WardrionPalette {
    val Cloak = Color(0xFF4F8C96)
    val CloakShade = Color(0xFF34636C)
    val Line = Color(0xFFEDE6DA)
    val Face = Color(0xFF0C1A1F)
    val Eye = Color(0xFFA6F5DC)
    val Shield = Color(0xFFD9D2C7)
    val ShieldLine = Color(0xFF1A3036)
    val Gem = Color(0xFF8FE3CB)
    val Warn = Color(0xFFF0B85A)
}

/**
 * Wardrion, guardian of the digital realm: a small hooded spirit with antlers, glowing eyes and a
 * keyhole shield. Original character drawn on a 200×200 canvas and animated (floating, blinking,
 * twinkling) so it feels alive without any image assets.
 */
@Composable
fun Wardrion(mood: WardrionMood, modifier: Modifier = Modifier, size: Dp = 140.dp) {
    val t = rememberInfiniteTransition(label = "wardrion")
    val bob by t.animateFloat(
        -3f, 3f, infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bob",
    )
    val blink by t.animateFloat(
        1f, 1f,
        infiniteRepeatable(
            keyframes {
                durationMillis = 4200
                1f at 3850
                0.08f at 3950
                1f at 4080
            },
        ),
        label = "blink",
    )
    val pulse by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1300), RepeatMode.Reverse), label = "pulse")
    val twinkle by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "twinkle")
    val name = stringResource(R.string.app_name)

    Canvas(modifier.size(size).semantics { contentDescription = name }) {
        val s = this.size.minDimension / 200f
        scale(s, s, pivot = Offset.Zero) {
            val shadow = 1f - (bob + 3f) / 24f
            drawOval(Color.Black.copy(alpha = 0.22f * shadow), Offset(100f - 46f * shadow, 183f), Size(92f * shadow, 11f))
            translate(0f, bob) { drawWardrion(mood, blink, pulse, twinkle) }
        }
    }
}

private val CloakPath = Path().apply {
    moveTo(100f, 36f)
    cubicTo(132f, 36f, 150f, 62f, 150f, 96f)
    cubicTo(150f, 124f, 158f, 152f, 166f, 176f)
    quadraticTo(150f, 188f, 133f, 178f)
    quadraticTo(116f, 190f, 100f, 178f)
    quadraticTo(84f, 190f, 67f, 178f)
    quadraticTo(50f, 188f, 34f, 176f)
    cubicTo(42f, 152f, 50f, 124f, 50f, 96f)
    cubicTo(50f, 62f, 68f, 36f, 100f, 36f)
    close()
}

private val FoldsPath = Path().apply {
    moveTo(82f, 122f); quadraticTo(74f, 148f, 72f, 172f)
    moveTo(118f, 122f); quadraticTo(126f, 148f, 128f, 172f)
}

private val AntlersPath = Path().apply {
    // left antler
    moveTo(80f, 46f); quadraticTo(72f, 30f, 66f, 14f)
    moveTo(71f, 31f); quadraticTo(60f, 29f, 53f, 21f)
    moveTo(68f, 22f); quadraticTo(74f, 16f, 77f, 9f)
    // right antler (mirrored)
    moveTo(120f, 46f); quadraticTo(128f, 30f, 134f, 14f)
    moveTo(129f, 31f); quadraticTo(140f, 29f, 147f, 21f)
    moveTo(132f, 22f); quadraticTo(126f, 16f, 123f, 9f)
}

private val GemPath = Path().apply {
    moveTo(100f, 45f); lineTo(106f, 53f); lineTo(100f, 61f); lineTo(94f, 53f); close()
}

private val ShieldPath = Path().apply {
    moveTo(74f, 124f); lineTo(126f, 124f); lineTo(126f, 146f)
    quadraticTo(126f, 170f, 100f, 182f)
    quadraticTo(74f, 170f, 74f, 146f)
    close()
}

private val KeyholePath = Path().apply {
    addOval(androidx.compose.ui.geometry.Rect(Offset(100f, 143f), 6f))
    moveTo(97f, 146f); lineTo(103f, 146f); lineTo(104.5f, 161f); lineTo(95.5f, 161f); close()
}

private fun sparklePath(cx: Float, cy: Float, r: Float) = Path().apply {
    moveTo(cx, cy - r)
    quadraticTo(cx, cy, cx + r, cy)
    quadraticTo(cx, cy, cx, cy + r)
    quadraticTo(cx, cy, cx - r, cy)
    quadraticTo(cx, cy, cx, cy - r)
    close()
}

private class Spark(val x: Float, val y: Float, val r: Float, val phase: Float)

private val Sparks = listOf(
    Spark(28f, 62f, 7f, 0f), Spark(172f, 70f, 6f, 0.33f), Spark(22f, 128f, 5f, 0.66f),
    Spark(178f, 132f, 5f, 0.5f), Spark(44f, 26f, 4f, 0.2f),
)

private fun DrawScope.drawWardrion(mood: WardrionMood, blink: Float, pulse: Float, twinkle: Float) {
    val p = WardrionPalette
    val line = Stroke(width = 3f, cap = StrokeCap.Round, join = StrokeJoin.Round)

    // Sparkles behind the character.
    val sparkCount = when (mood) {
        WardrionMood.SLEEPING -> 1
        WardrionMood.CHEER -> Sparks.size
        else -> 3
    }
    Sparks.take(sparkCount).forEach { sp ->
        val a = 0.25f + 0.75f * abs(sin(2 * PI * (twinkle + sp.phase))).toFloat()
        val color = if (mood == WardrionMood.CHEER) p.Gem else p.Line
        drawPath(sparklePath(sp.x, sp.y, sp.r * (0.8f + 0.3f * a)), color.copy(alpha = a))
    }

    // Protective glow while guarding.
    if (mood == WardrionMood.GUARDING) {
        drawCircle(p.Gem.copy(alpha = 0.12f + 0.18f * pulse), 70f, Offset(100f, 130f))
    }

    // Antlers, cloak and folds.
    drawPath(AntlersPath, p.Line, style = Stroke(3.2f, cap = StrokeCap.Round))
    drawPath(CloakPath, p.Cloak)
    drawPath(FoldsPath, p.CloakShade, style = Stroke(3f, cap = StrokeCap.Round))
    drawPath(CloakPath, p.Line, style = line)

    // Forehead gem.
    drawPath(GemPath, if (mood == WardrionMood.ALERT) p.Warn else p.Gem)
    drawPath(GemPath, p.Line, style = Stroke(2f, join = StrokeJoin.Round))

    // Face inside the hood.
    drawOval(p.Face, Offset(68f, 68f), Size(64f, 50f))
    drawOval(p.Line, Offset(68f, 68f), Size(64f, 50f), style = Stroke(2.5f))

    drawEyes(mood, blink, pulse)
    drawMouth(mood)

    // Accessories.
    when (mood) {
        WardrionMood.GUARDING -> {
            drawShield(pulse)
            drawCircle(p.Line, 7f, Offset(76f, 152f)); drawCircle(p.Line, 7f, Offset(124f, 152f))
        }
        WardrionMood.SCANNING -> {
            drawCircle(p.Line, 7f, Offset(140f, 152f))
            drawLantern(pulse)
        }
        WardrionMood.SLEEPING -> {
            withTransform({
                translate(44f, 14f); rotate(70f, Offset(100f, 150f)); scale(0.55f, 0.55f, Offset(100f, 150f))
            }) { drawShield(0f) }
            drawZs(twinkle)
        }
        else -> {
            // Shield resting at Wardrion's side.
            withTransform({ translate(46f, 4f); scale(0.6f, 0.6f, Offset(100f, 150f)) }) { drawShield(0f) }
            drawCircle(p.Line, 7f, Offset(58f, 152f))
            drawCircle(p.Line, 7f, Offset(136f, 150f))
            if (mood != WardrionMood.ALERT) {
                drawCircle(p.Gem, 4.5f, Offset(100f, 130f))
                drawCircle(p.Line, 5.5f, Offset(100f, 130f), style = Stroke(2f))
            }
        }
    }

    if (mood == WardrionMood.ALERT) drawAlertBadge(pulse)
}

private fun DrawScope.drawEyes(mood: WardrionMood, blink: Float, pulse: Float) {
    val p = WardrionPalette
    val look = when (mood) {
        WardrionMood.SCANNING -> -5f + 10f * pulse
        else -> 0f
    }
    val eyeStroke = Stroke(3.5f, cap = StrokeCap.Round)
    for (cx in floatArrayOf(86f, 114f)) {
        val x = cx + look
        when (mood) {
            WardrionMood.CHEER -> drawPath(Path().apply { moveTo(x - 7f, 96f); quadraticTo(x, 84f, x + 7f, 96f) }, p.Eye, style = eyeStroke)
            WardrionMood.SLEEPING -> drawPath(Path().apply { moveTo(x - 7f, 92f); quadraticTo(x, 99f, x + 7f, 92f) }, p.Eye, style = eyeStroke)
            else -> {
                val r = if (mood == WardrionMood.ALERT) 8.5f else 7f
                drawCircle(p.Eye.copy(alpha = 0.18f), r * 1.9f, Offset(x, 92f))
                drawOval(p.Eye, Offset(x - r, 92f - r * blink), Size(r * 2, r * 2 * blink))
                if (blink > 0.5f) drawCircle(Color.White, 1.9f, Offset(x - 2.2f, 89f))
            }
        }
    }
    if (mood == WardrionMood.ALERT) {
        val brow = Stroke(2.5f, cap = StrokeCap.Round)
        drawPath(Path().apply { moveTo(77f, 80f); quadraticTo(86f, 74f, 94f, 78f) }, p.Line, style = brow)
        drawPath(Path().apply { moveTo(106f, 78f); quadraticTo(114f, 74f, 123f, 80f) }, p.Line, style = brow)
    }
}

private fun DrawScope.drawMouth(mood: WardrionMood) {
    val p = WardrionPalette
    val s = Stroke(2.2f, cap = StrokeCap.Round)
    when (mood) {
        WardrionMood.CALM, WardrionMood.GUARDING ->
            drawPath(Path().apply { moveTo(95f, 106f); quadraticTo(100f, 110.5f, 105f, 106f) }, p.Line, style = s)
        WardrionMood.CHEER ->
            drawPath(Path().apply { moveTo(93f, 104f); quadraticTo(100f, 115f, 107f, 104f); close() }, p.Eye)
        WardrionMood.ALERT -> drawCircle(p.Line, 3f, Offset(100f, 108f), style = s)
        WardrionMood.SCANNING -> drawLine(p.Line, Offset(96f, 107f), Offset(104f, 107f), 2.2f, StrokeCap.Round)
        WardrionMood.SLEEPING -> Unit
    }
}

private fun DrawScope.drawShield(pulse: Float) {
    val p = WardrionPalette
    drawPath(ShieldPath, p.Shield)
    drawPath(ShieldPath, p.ShieldLine, style = Stroke(3f, join = StrokeJoin.Round))
    drawPath(KeyholePath, p.Cloak.copy(alpha = 0.75f + 0.25f * pulse))
}

private fun DrawScope.drawLantern(pulse: Float) {
    val p = WardrionPalette
    drawCircle(p.Warn.copy(alpha = 0.18f + 0.3f * pulse), 26f, Offset(50f, 164f))
    drawLine(p.Line, Offset(60f, 140f), Offset(52f, 152f), 2.2f, StrokeCap.Round)
    drawRoundRect(p.Shield, Offset(41f, 152f), Size(20f, 23f), androidx.compose.ui.geometry.CornerRadius(5f))
    drawRoundRect(p.ShieldLine, Offset(41f, 152f), Size(20f, 23f), androidx.compose.ui.geometry.CornerRadius(5f), style = Stroke(2f))
    drawCircle(p.Warn, 4.5f + 1.2f * pulse, Offset(51f, 164f))
    drawCircle(p.Line, 7f, Offset(60f, 140f))
}

private fun DrawScope.drawZs(twinkle: Float) {
    val p = WardrionPalette
    fun z(x: Float, y: Float, s: Float, a: Float) {
        drawPath(
            Path().apply { moveTo(x, y); lineTo(x + s, y); lineTo(x, y + s); lineTo(x + s, y + s) },
            p.Line.copy(alpha = a), style = Stroke(2.5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
    val rise = 10f * twinkle
    z(146f, 56f - rise, 11f, 1f - twinkle)
    z(162f, 36f - rise, 8f, 0.4f + 0.6f * (1f - twinkle))
}

private fun DrawScope.drawAlertBadge(pulse: Float) {
    val p = WardrionPalette
    val c = Offset(166f, 42f)
    drawCircle(p.Warn.copy(alpha = 0.25f), 17f + 4f * pulse, c)
    drawCircle(p.Warn, 14f, c)
    drawLine(p.Face, Offset(166f, 33f), Offset(166f, 45f), 4f, StrokeCap.Round)
    drawCircle(p.Face, 2.4f, Offset(166f, 51.5f))
}

/** Speech bubble for Wardrion's messages. The tail corner follows the layout direction (RTL-safe). */
@Composable
fun SpeechBubble(
    text: String,
    modifier: Modifier = Modifier,
    container: Color = WardrionPalette.Shield,
    content: Color = WardrionPalette.Face,
) {
    Surface(
        color = container,
        shape = RoundedCornerShape(topStart = 4.dp, topEnd = 20.dp, bottomEnd = 20.dp, bottomStart = 20.dp),
        modifier = modifier,
    ) {
        Text(text, color = content, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp))
    }
}

/** Wardrion plus a speech bubble, used as the header of feature screens. */
@Composable
fun WardrionSays(mood: WardrionMood, message: String, modifier: Modifier = Modifier, size: Dp = 96.dp) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Wardrion(mood, size = size)
        SpeechBubble(message, Modifier.weight(1f))
    }
}

/** Faint hand-drawn stars and rune circles behind hero cards. */
fun Modifier.realmDoodles(color: Color = WardrionPalette.Line): Modifier = drawBehind {
    val w = size.width
    val h = size.height
    val c = color.copy(alpha = 0.10f)
    drawCircle(c, h * 0.55f, Offset(w * 0.92f, h * 0.15f), style = Stroke(2f))
    drawCircle(c, h * 0.38f, Offset(w * 0.92f, h * 0.15f), style = Stroke(1.5f))
    listOf(Offset(w * 0.08f, h * 0.18f) to 9f, Offset(w * 0.55f, h * 0.08f) to 6f, Offset(w * 0.7f, h * 0.9f) to 7f).forEach { (o, r) ->
        drawPath(sparklePath(o.x, o.y, r), color.copy(alpha = 0.22f))
    }
    drawPath(
        Path().apply {
            moveTo(w * 0.02f, h * 0.82f)
            cubicTo(w * 0.15f, h * 0.70f, w * 0.25f, h * 0.95f, w * 0.38f, h * 0.84f)
        },
        c, style = Stroke(2f, cap = StrokeCap.Round),
    )
}
