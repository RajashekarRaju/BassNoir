package com.developersbreach.bassnoir.feasibility.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.developersbreach.bassnoir.audio.session.SpectrumTarget
import com.developersbreach.bassnoir.feasibility.diagnostics.BassAverages
import com.developersbreach.bassnoir.feasibility.visualization.BASS_HIGH_HZ
import com.developersbreach.bassnoir.feasibility.visualization.BASS_LOW_HZ
import com.developersbreach.bassnoir.feasibility.visualization.ProbeSpectrum
import com.developersbreach.bassnoir.feasibility.visualization.SpectrumReading
import com.developersbreach.bassnoir.feasibility.visualization.relativeDb
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.ln
import kotlinx.coroutines.flow.StateFlow

private const val MAX_FREQUENCY_HZ = 20_000.0
private const val MIN_DB = -80f
private val DB_TICKS = listOf(0, -20, -40, -60, -80)
private val FREQUENCY_TICKS = listOf(
    20.0 to "20",
    100.0 to "100",
    250.0 to "250",
    1000.0 to "1k",
    4000.0 to "4k",
    16000.0 to "16k",
)

@Composable
internal fun LiveSpectrum(
    readings: StateFlow<SpectrumReading>,
    target: SpectrumTarget?,
    measurementRevision: Long,
) {
    val reading by readings.collectAsState()
    val matched = reading.takeIf { it.target == target }
    val individual = matched?.individual
    val global = matched?.global
    val averages = matched?.bassAverages?.takeIf { it.revision == measurementRevision }
    val live = global ?: individual
    val violet = MaterialTheme.colorScheme.primary
    val gray = MaterialTheme.colorScheme.onSurfaceVariant
    val axes = MaterialTheme.colorScheme.outlineVariant
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = gray)
    val measurer = rememberTextMeasurer()

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Audio spectrum", style = MaterialTheme.typography.titleMedium)
        if (live == null) {
            Text(
                if (target == null) {
                    "Select a session or play the test tone."
                } else {
                    matched?.message ?: reading.message.takeIf { reading.target == null } ?: "Waiting for live audio…"
                },
            )
            if (averages != null) {
                BassAverageReadout(averages = averages)
            }
            return@Column
        }

        if (individual != null) {
            Text(
                "┄ Individual session ${target?.sessionId}",
                color = gray,
                style = MaterialTheme.typography.labelMedium,
            )
        }
        if (global != null) {
            Text("━ Global output mix", color = violet, style = MaterialTheme.typography.labelMedium)
        }
        matched?.message?.let {
            Text(it, style = MaterialTheme.typography.labelMedium)
        }
        Text("Relative dB · Frequency (Hz)", style = MaterialTheme.typography.labelSmall)

        Canvas(
            Modifier
                .fillMaxWidth()
                .height(208.dp)
                .semantics {
                    contentDescription = "Relative audio spectrum from 20 hertz to 20 kilohertz"
                },
        ) {
            val left = 35.dp.toPx()
            val right = size.width - 10.dp.toPx()
            val top = 12.dp.toPx()
            val bottom = size.height - 22.dp.toPx()
            if (right <= left || bottom <= top) return@Canvas
            val plot = SpectrumPlot(left = left, right = right, top = top, bottom = bottom)
            drawRect(
                color = violet.copy(alpha = 0.08f),
                topLeft = Offset(left, top),
                size = Size(plot.x(BASS_HIGH_HZ) - left, bottom - top),
            )
            DB_TICKS.forEach { tick ->
                val y = plot.y(tick.toFloat())
                drawLine(axes, Offset(left, y), Offset(right, y))
                val label = measurer.measure(tick.toString(), style = labelStyle)
                drawText(label, topLeft = Offset(left - label.size.width - 5.dp.toPx(), y - label.size.height / 2f))
            }
            FREQUENCY_TICKS.forEach { (hz, tick) ->
                val x = plot.x(hz)
                drawLine(axes, Offset(x, top), Offset(x, bottom))
                val label = measurer.measure(tick, style = labelStyle)
                drawText(label, topLeft = Offset(x - label.size.width / 2f, bottom + 4.dp.toPx()))
            }
            global?.let {
                drawSpectrum(it, plot, violet, dashed = false)
            }
            individual?.let {
                drawSpectrum(it, plot, gray, dashed = true)
            }
        }

        val bins = live.bassBins
        if (averages != null || !bins.isEmpty()) {
            BassAverageReadout(averages = averages)
        }
        if (!live.hasSignal) {
            Text("No signal in the current FFT.", style = MaterialTheme.typography.labelMedium)
        }
        if (individual != null && global != null) {
            Text(
                "Tap order and timing are unverified. The global mix can include other audio.",
                style = MaterialTheme.typography.labelMedium,
            )
        }
        val bassCoverage = when {
            bins.isEmpty() -> "No resolved bass bins"

            bins.first == bins.last -> "Bass bin at ${hzLabel(hz = bins.first * live.binSpacingHz)} Hz"

            else -> "Bass bins at ${hzLabel(hz = bins.first * live.binSpacingHz)}–${hzLabel(
                hz = bins.last * live.binSpacingHz,
            )} Hz"
        }
        Text(
            "FFT spacing ${hzLabel(hz = live.binSpacingHz)} Hz · $bassCoverage",
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

@Composable
private fun BassAverageReadout(
    averages: BassAverages?,
) {
    Text("3-second bass averages · dB rel.", style = MaterialTheme.typography.titleSmall)
    if (averages == null) {
        Text("Collecting a new measurement window…", style = MaterialTheme.typography.labelMedium)
        return
    }
    if (averages.individual == null && averages.global == null) {
        Text("No bass measurements in the last three seconds.", style = MaterialTheme.typography.labelMedium)
        return
    }
    val individualBins = remember(averages.individual) {
        averages.individual
            ?.bins
            .orEmpty()
            .associateBy { it.frequencyHz }
    }
    val globalBins = remember(averages.global) {
        averages.global
            ?.bins
            .orEmpty()
            .associateBy { it.frequencyHz }
    }
    val frequencies = remember(individualBins, globalBins) { (individualBins.keys + globalBins.keys).sorted() }
    BassAverageRow(label = "Measurement", individual = "Individual", global = "Global mix")
    BassAverageRow(
        label = "Bass level",
        individual = dbValue(db = averages.individual?.levelDb),
        global = dbValue(db = averages.global?.levelDb),
    )
    frequencies.forEach { hz ->
        BassAverageRow(
            label = "${hzLabel(hz = hz)} Hz",
            individual = dbValue(db = individualBins[hz]?.levelDb),
            global = dbValue(db = globalBins[hz]?.levelDb),
        )
    }
}

@Composable
private fun BassAverageRow(
    label: String,
    individual: String,
    global: String,
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        val style = MaterialTheme.typography.labelMedium
        Text(label, modifier = Modifier.weight(1.2f), style = style)
        Text(individual, modifier = Modifier.weight(1f), style = style)
        Text(global, modifier = Modifier.weight(1f), style = style)
    }
}

private class SpectrumPlot(
    val left: Float,
    val right: Float,
    val top: Float,
    val bottom: Float,
) {

    private val logSpan = ln(MAX_FREQUENCY_HZ / BASS_LOW_HZ)

    fun x(
        hz: Double,
    ): Float {
        return left + (right - left) * (
            ln(hz / BASS_LOW_HZ) / logSpan
        ).toFloat()
    }

    fun y(
        db: Float,
    ): Float {
        return top + (bottom - top) * (
            db.coerceIn(MIN_DB, 0f) / MIN_DB
        )
    }
}

private fun DrawScope.drawSpectrum(
    spectrum: ProbeSpectrum,
    plot: SpectrumPlot,
    color: Color,
    dashed: Boolean,
) {
    val spacing = spectrum.binSpacingHz
    val first = ceil(BASS_LOW_HZ / spacing).toInt().coerceAtLeast(1)
    val last = (MAX_FREQUENCY_HZ / spacing).toInt().coerceAtMost(spectrum.power.lastIndex)
    if (first > last) return
    val path = Path()
    for (bin in first..last) {
        val x = plot.x(bin * spacing)
        val y = plot.y(relativeDb(power = spectrum.power[bin]))
        if (bin == first) {
            path.moveTo(x, y)
        } else {
            path.lineTo(x, y)
        }
    }
    if (first == last) {
        drawCircle(
            color,
            radius = 2.dp.toPx(),
            center = Offset(plot.x(first * spacing), plot.y(relativeDb(power = spectrum.power[first]))),
        )
        return
    }
    val dash = if (dashed) {
        PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))
    } else {
        null
    }
    drawPath(path, color, style = Stroke(width = 2.dp.toPx(), pathEffect = dash))
}

private fun dbValue(
    db: Float?,
): String {
    return db?.let {
        String.format(Locale.getDefault(), "%.1f", it)
    } ?: "—"
}

private fun hzLabel(
    hz: Double,
): String {
    return String.format(Locale.getDefault(), "%.1f", hz)
}
