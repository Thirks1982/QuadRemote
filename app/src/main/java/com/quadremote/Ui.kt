package com.quadremote

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer

private val Yellow = Color(0xFFFFDB42)
private val Mint = Color(0xFF61EBC1)
private val Surface = Color(0xFF282B30)
private val palette = listOf(
    Color(0xFFFF6069), Color(0xFFFF9746), Yellow, Color(0xFFA4DB48),
    Mint, Color(0xFF48BDFB), Color(0xFFAC8CFF), Color(0xFFFF77BC)
)
private val names = listOf("Red", "Orange", "Yellow", "Lime", "Mint", "Blue", "Violet", "Pink")
private val Gap = staticCompositionLocalOf { 5.dp }

@Composable
fun App(midi: MidiController, onScan: () -> Unit) {
    val state = remember(midi.connectedName, midi.channel) { QcState() }
    var tab by remember { mutableIntStateOf(0) }
    var showConnect by remember { mutableStateOf(false) }
    val prefs = LocalContext.current.getSharedPreferences("pads", 0)
    val colors = remember {
        List(16) { prefs.getInt("color$it", it % 8) }.toMutableStateList()
    }
    MaterialTheme(colorScheme = darkColorScheme(primary = Mint, surface = Color(0xFF17191C),
        background = Color(0xFF101114))) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            BoxWithConstraints(Modifier.safeDrawingPadding()) {
                val gap = (minOf(maxHeight, maxWidth) / 70).coerceIn(3.dp, 9.dp)
                val compact = maxWidth > maxHeight || maxHeight < 410.dp
                CompositionLocalProvider(Gap provides gap) {
                    Column(Modifier.fillMaxSize().padding(gap), Arrangement.spacedBy(gap)) {
                        Row(Modifier.fillMaxWidth().height((this@BoxWithConstraints.maxHeight / 6).coerceIn(34.dp, 48.dp)),
                            verticalAlignment = Alignment.CenterVertically) {
                            listOf("Perform", "Presets", "Looper", "Settings").forEachIndexed { i, name ->
                                Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(7.dp))
                                    .background(if (tab == i) Surface else Color.Transparent)
                                    .clickable { tab = i }.padding(3.dp), Alignment.Center) {
                                    Fit(name, 14, if (tab == i) Mint else Color.White)
                                }
                            }
                            BluetoothIcon(midi) {
                                showConnect = true
                                if (!midi.connected && !midi.connecting) onScan()
                            }
                        }
                        Row(Modifier.fillMaxWidth().height(if (compact) 15.dp else 20.dp)) {
                            Box(Modifier.weight(1f), Alignment.CenterStart) {
                                Fit(if (state.mode == 2 && tab == 0) "Local taps • no feedback" else "Local selections", 12)
                            }
                            Box(Modifier.weight(1.3f), Alignment.CenterEnd) {
                                Fit(midi.log.firstOrNull()?.let { "Sent  $it" } ?: "Channel ${midi.channel + 1}", 12, Mint)
                            }
                        }
                        when (tab) {
                            0, 1 -> Performance(midi, state, colors, tab == 1, compact)
                            2 -> LooperScreen(midi, state, compact)
                            else -> Settings(midi, colors) { index, color ->
                                colors[index] = color
                                prefs.edit().putInt("color$index", color).apply()
                            }
                        }
                    }
                }
            }
        }
        if (showConnect) ConnectDialog(midi, onScan) { showConnect = false }
    }
}

@Composable
private fun BluetoothIcon(midi: MidiController, open: () -> Unit) {
    val tint = when {
        midi.connected -> Color(0xFF5AE886)
        midi.connecting -> Color(0xFFFFB830)
        else -> Color(0xFFA0A5AD)
    }
    IconButton(onClick = open, modifier = Modifier.semantics {
        contentDescription = "Bluetooth, ${midi.status}"
    }) {
        Canvas(Modifier.size(24.dp)) {
            val u = size.width / 24
            fun line(x: Int, y: Int, a: Int, b: Int) =
                drawLine(tint, Offset(x*u, y*u), Offset(a*u, b*u), 2*u)
            line(6,6,17,17)
            line(17,17,12,22)
            line(12,22,12,2)
            line(12,2,17,7)
            line(17,7,6,18)
        }
    }
}

// Measure the actual glyphs at the preferred size, shrinking only when space is tight.
@Composable
private fun Fit(text: String, preferred: Int, tint: Color = Color.White) {
    BoxWithConstraints {
        val measure = rememberTextMeasurer()
        val style = TextStyle(fontSize = preferred.sp, fontWeight = FontWeight.Bold)
        val size = measure.measure(text, style, softWrap = false).size
        val scale = minOf(1f, constraints.maxWidth.toFloat() / (size.width + 1),
            constraints.maxHeight.toFloat() / (size.height + 1))
        val font = with(LocalDensity.current) { (preferred.sp.toPx() * scale).toSp() }
        Text(text, color = tint, style = style.copy(fontSize = font), softWrap = false)
    }
}

@Composable
private fun PadButton(label: String, modifier: Modifier, sub: String = "", color: Color = Surface,
    active: Boolean = false, large: Boolean = false, dim: Boolean = false, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(8.dp)
    val fg = if (!dim && color.luminance() > .25f) Color.Black else Color.White
    Column(modifier.clip(shape).background(Surface).background(if (dim) color.copy(alpha = .21f) else color)
        .then(if (active) Modifier.border(3.dp, Color.White, shape) else Modifier)
        .semantics { selected = active }
        .clickable { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onClick() }
        .padding(horizontal = 4.dp, vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.weight(if (large) 2f else 1.35f, fill = false)) {
            Fit(label, if (large) 46 else 19, fg)
        }
        if (sub.isNotEmpty()) Box(Modifier.weight(1f, fill = false)) { Fit(sub, 13, fg) }
    }
}

@Composable
private fun PadRow(modifier: Modifier, content: @Composable RowScope.() -> Unit) =
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Gap.current), content = content)

private fun RowScope.cell() = Modifier.weight(1f).fillMaxHeight()

@Composable
private fun ColumnScope.Performance(midi: MidiController, s: QcState, colors: List<Int>,
    presets: Boolean, compact: Boolean) {
    val controls = Modifier.weight(1f)
    if (presets) {
        PadRow(controls) {
            Stepper(cell(), "${Qc.setlistName(s.setlist)}\nCC32·${s.setlist}",
                { s.setlist = (s.setlist - 1).coerceAtLeast(0) },
                { s.setlist = (s.setlist + 1).coerceAtMost(12) })
            Stepper(cell(), "Bank ${s.bank}\nCC0·${(s.bank - 1) / 16}",
                { s.bank = (s.bank - 1).coerceAtLeast(1) },
                { s.bank = (s.bank + 1).coerceAtMost(32) })
        }
    } else {
        if (!compact) PadRow(controls) { Utilities(midi, s) }
        PadRow(controls) {
            if (compact) Utilities(midi, s)
            listOf("Preset", "Scene", "Stomp").forEachIndexed { i, n ->
                PadButton(n, cell(), "CC47 · $i", if (s.mode == i) Mint else Surface, s.mode == i) {
                    s.mode = i
                    midi.cc(Qc.MODE, i)
                }
            }
        }
    }

    val scenes = !presets && (s.mode == -1 || s.mode == 1)
    val stomps = !presets && s.mode == 2
    for (row in 0..1) PadRow(Modifier.weight(if (compact) 1.45f else 1.9f)) {
        repeat(4) { col ->
            val i = row * 4 + col
            val letter = ('A' + i).toString()
            val index = (s.bank - 1) * 8 + i
            val active = when {
                presets -> s.activeSetlist == s.setlist && s.activeIndex == index
                scenes -> s.scene == i
                stomps -> s.stomps[i]
                else -> s.presetSwitch == i
            }
            val color = when {
                scenes -> palette[colors[i]]
                stomps -> palette[colors[8 + i]]
                active -> Yellow
                else -> Surface
            }
            val command = when {
                presets -> "PC ${index % 128}"
                scenes -> "CC${Qc.SCENE} · $i"
                else -> "CC${Qc.STOMP_A + i} · 127"
            }
            PadButton(if (presets) "${s.bank}$letter" else letter, cell(), command, color,
                active, large = true, dim = stomps && !active) {
                when {
                    presets -> {
                        midi.recallPreset(s.setlist, index)
                        if (midi.connected) {
                            s.clearSelection()
                            s.activeSetlist = s.setlist
                            s.activeIndex = index
                        }
                    }
                    scenes -> {
                        midi.cc(Qc.SCENE, i)
                        if (midi.connected) {
                            s.scene = i
                            s.stomps.fill(false)
                        }
                    }
                    else -> {
                        midi.cc(Qc.STOMP_A + i, Qc.ON)
                        if (midi.connected) {
                            if (stomps) s.stomps[i] = !s.stomps[i]
                            else {
                                s.clearSelection()
                                s.presetSwitch = i
                            }
                        }
                    }
                }
            }
        }
    }
    PadRow(controls) {
        listOf("‹ Previous", "Next ›").forEachIndexed { i, label ->
            PadButton(label, cell(), "CC63 · $i") {
                midi.cc(Qc.PRESET_STEP, i)
                s.clearSelection()
            }
        }
    }
}

@Composable
private fun RowScope.Utilities(midi: MidiController, s: QcState) {
    PadButton("Tuner", cell(), "CC45 · 0/127", if (s.tuner) Mint else Surface, s.tuner) {
        s.tuner = !s.tuner
        midi.cc(Qc.TUNER, if (s.tuner) Qc.ON else Qc.OFF)
    }
    PadButton("Gig View", cell(), "CC46 · 0/127", if (s.gig) palette[6] else Surface, s.gig) {
        s.gig = !s.gig
        midi.cc(Qc.GIG_VIEW, if (s.gig) Qc.ON else Qc.OFF)
    }
    PadButton("Tap", cell(), "CC44 · 127") { midi.cc(Qc.TAP, Qc.ON) }
}

@Composable
private fun Stepper(modifier: Modifier, label: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(modifier.clip(RoundedCornerShape(8.dp)).background(Surface),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).fillMaxHeight().clickable(onClick = onMinus), Alignment.Center) { Fit("−", 22, Mint) }
        Column(Modifier.weight(2f).fillMaxHeight(), Arrangement.Center, Alignment.CenterHorizontally) {
            label.lines().forEach { Box(Modifier.weight(1f, false)) { Fit(it, 15) } }
        }
        Box(Modifier.weight(1f).fillMaxHeight().clickable(onClick = onPlus), Alignment.Center) { Fit("+", 22, Mint) }
    }
}

private val loopPads = listOf(
    "Rec / Overdub" to Qc.LOOP_REC_OD, "Play / Stop" to Qc.LOOP_PLAY_STOP,
    "Undo / Redo" to Qc.LOOP_UNDO_REDO, "Duplicate" to Qc.LOOP_DUPLICATE,
    "Reverse" to Qc.LOOP_REVERSE, "Half Speed" to Qc.LOOP_HALF,
    "One Shot" to Qc.LOOP_ONE_SHOT, "Punch In/Out" to Qc.LOOP_PUNCH
)

@Composable
private fun ColumnScope.LooperScreen(midi: MidiController, s: QcState, compact: Boolean) {
    PadButton("Looper screen", Modifier.weight(1f).fillMaxWidth(), "CC48 · 0/127",
        if (s.looperOpen) Mint else Surface, s.looperOpen) {
        s.looperOpen = !s.looperOpen
        midi.cc(Qc.LOOPER_UI, if (s.looperOpen) Qc.ON else Qc.OFF)
    }
    loopPads.chunked(if (compact) 4 else 2).forEach { row ->
        PadRow(Modifier.weight(1.5f)) {
            row.forEach { (label, cc) ->
                PadButton(label, cell(), "CC$cc · 127", when (cc) {
                    Qc.LOOP_REC_OD -> palette[0]
                    Qc.LOOP_PLAY_STOP -> Mint
                    else -> Surface
                }) { midi.cc(cc, Qc.ON) }
            }
        }
    }
}

@Composable
private fun ConnectDialog(midi: MidiController, onScan: () -> Unit, onDismiss: () -> Unit) {
    val close = { midi.stopScan(); onDismiss() }
    val busy = midi.connected || midi.connecting
    AlertDialog(onDismissRequest = close,
        confirmButton = { TextButton(onClick = close) { Text("Close") } },
        dismissButton = {
            if (busy) TextButton(onClick = { midi.close(); close() }) {
                Text(if (midi.connected) "Disconnect" else "Cancel connection")
            } else TextButton(enabled = !midi.scanning, onClick = onScan) {
                Text(if (midi.scanning) "Scanning…" else "Rescan")
            }
        },
        title = { Text("BLE MIDI") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(midi.status)
                if (!busy) {
                    if (midi.found.isEmpty())
                        Text("Power on your M-VAVE adapter in BLE MIDI mode and tap Rescan.", fontSize = 13.sp)
                    midi.found.forEach { t ->
                        Row(Modifier.fillMaxWidth().clickable { midi.connect(t); onDismiss() }.padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(t.name, Modifier.weight(1f))
                            Text(if (t.remembered) "Last used" else t.ble.address, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        HorizontalDivider()
                    }
                }
            }
        })
}

@Composable
private fun Section(title: String) = Text(title, color = Mint, fontWeight = FontWeight.Bold)

@Composable
private fun Settings(midi: MidiController, colors: List<Int>, update: (Int, Int) -> Unit) {
    var edit by remember { mutableIntStateOf(-1) }
    var cc by remember { mutableStateOf("43") }
    var value by remember { mutableStateOf("0") }
    var program by remember { mutableStateOf("0") }
    Column(Modifier.verticalScroll(rememberScrollState()).imePadding(),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(midi.status)
        Stepper(Modifier.fillMaxWidth().height(48.dp), "Channel ${midi.channel + 1}",
            { midi.channel = (midi.channel + 15) % 16 },
            { midi.channel = (midi.channel + 1) % 16 })
        Section("Pad colours")
        Text("Tap a letter to edit. Stomp highlights track local taps only. Hardware state is unknown.",
            fontSize = 14.sp)
        listOf("Scenes", "Stomps").forEachIndexed { group, label ->
            Text(label)
            repeat(2) { row ->
                PadRow(Modifier.height(48.dp)) {
                    repeat(4) { col ->
                        val i = row * 4 + col
                        val key = group * 8 + i
                        PadButton(('A' + i).toString(), cell(), color = palette[colors[key]]) { edit = key }
                    }
                }
            }
        }
        if (edit >= 0) AlertDialog(
            onDismissRequest = { edit = -1 },
            title = { Text((if (edit < 8) "Scene " else "Stomp ") + ('A' + edit % 8)) },
            confirmButton = { TextButton(onClick = { edit = -1 }) { Text("Cancel") } },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(4.dp)) {
                    repeat(4) { row ->
                        PadRow(Modifier.height(48.dp)) {
                            repeat(2) { col ->
                                val i = row * 2 + col
                                PadButton(names[i], cell(), color = palette[i], active = colors[edit] == i) {
                                    update(edit, i)
                                    edit = -1
                                }
                            }
                        }
                    }
                }
            })
        Section("Control Change · 0–127")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MidiField("CC", cc) { cc = it }
            MidiField("Value", value) { value = it }
        }
        Button(enabled = midi.connected && cc.isNotEmpty() && value.isNotEmpty(),
            onClick = { midi.cc(cc.toInt(), value.toInt()) }) { Text("Send CC") }
        Section("Program Change · 0–127")
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MidiField("Program", program) { program = it }
            Button(enabled = midi.connected && program.isNotEmpty(),
                onClick = { midi.pc(program.toInt()) }) { Text("Send PC") }
        }
        Section("Sent MIDI · newest first")
        if (midi.log.isEmpty()) Text("No messages sent")
        midi.log.forEach { Text(it) }
    }
}

@Composable
private fun RowScope.MidiField(label: String, value: String, update: (String) -> Unit) {
    OutlinedTextField(value, { input ->
        if (input.isEmpty() || (input.length <= 3 && input.all { it in '0'..'9' } &&
                input.toInt() <= 127)) update(input)
    }, Modifier.weight(1f), label = { Text(label) }, singleLine = true,
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
            keyboardType = androidx.compose.ui.text.input.KeyboardType.Number))
}
