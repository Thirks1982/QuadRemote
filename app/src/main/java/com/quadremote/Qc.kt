package com.quadremote

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Quad Cortex incoming MIDI map (CorOS manual, "Incoming MIDI CC List").
 */
object Qc {
    const val BANK_MSB = 0
    const val BANK_LSB_SETLIST = 32
    const val STOMP_A = 35        // 35..42 = footswitch A..H press (acts per current mode)
    const val SCENE = 43          // 0..7 = scene A..H
    const val TAP = 44
    const val TUNER = 45          // >=64 open, <64 close
    const val GIG_VIEW = 46       // >=64 open, <64 close
    const val MODE = 47           // 0,1,2 = mode slot 1..3
    const val LOOPER_UI = 48      // >=64 open, <64 close
    const val LOOP_DUPLICATE = 49
    const val LOOP_ONE_SHOT = 50
    const val LOOP_HALF = 51
    const val LOOP_PUNCH = 52
    const val LOOP_REC_OD = 53
    const val LOOP_PLAY_STOP = 54
    const val LOOP_REVERSE = 55
    const val LOOP_UNDO_REDO = 56
    const val PRESET_STEP = 63    // 0 = previous, 1 = next

    const val ON = 127
    const val OFF = 0

    fun setlistName(i: Int) = when (i) { 0 -> "Factory"; 1 -> "My Presets"; else -> "Setlist $i" }
}

/** Local UI state. The QC can't report state back, so toggles are best-guess. */
class QcState {
    var tuner by mutableStateOf(false)
    var gig by mutableStateOf(false)
    var looperOpen by mutableStateOf(false)
    var mode by mutableIntStateOf(-1)
    var scene by mutableIntStateOf(-1)
    val stomps = mutableStateListOf(*Array(8) { false })
    var presetSwitch by mutableIntStateOf(-1)

    fun clearSelection() {
        scene = -1
        stomps.fill(false)
        presetSwitch = -1
        activeIndex = -1
    }

    var setlist by mutableIntStateOf(1)
    var bank by mutableIntStateOf(1)              // 1..32 (8 presets per bank)
    var activeSetlist by mutableIntStateOf(-1)
    var activeIndex by mutableIntStateOf(-1)
}

/** Recall preset by absolute index (0..255) inside a setlist. */
fun MidiController.recallPreset(setlist: Int, index: Int) {
    cc(Qc.BANK_MSB, index / 128)
    cc(Qc.BANK_LSB_SETLIST, setlist)
    pc(index % 128)
}
