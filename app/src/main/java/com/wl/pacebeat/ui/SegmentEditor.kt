package com.wl.pacebeat.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wl.pacebeat.audio.LocalAudioStore
import com.wl.pacebeat.data.*
import com.wl.pacebeat.ui.theme.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException

@Composable
fun SegmentEditorDialog(
    initial: Segment?,
    settings: PlayerSettings,
    onSave: (Segment) -> Unit,
    onDismiss: () -> Unit,
    onPreviewActivity: (Boolean, Int) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(initial?.name ?: "") }
    val originalDuration = initial?.durationSec ?: 300
    val initialMinutes = ((originalDuration + 59) / 60).coerceIn(1, 90)
    var minutes by remember { mutableIntStateOf(initialMinutes) }
    var spm by remember { mutableIntStateOf(initial?.spm ?: 165) }
    var soundId by remember { mutableStateOf(initial?.soundId) }
    var beats by remember { mutableStateOf(initial?.beatsPerBar) }
    var countdown by remember { mutableStateOf(initial?.countdown ?: CountdownConfig()) }
    var showSoundPicker by remember { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }
    val importedFiles = remember { mutableListOf<String>() }
    var retainedAudio by remember { mutableStateOf<String?>(null) }
    val preview = rememberAudioPreview(onPreviewActivity)
    val followsGlobal = soundId == null && beats == null
    val effectiveSound = SoundProfile.fromId(soundId ?: settings.soundId)
    val effectiveBeats = beats ?: settings.beatsPerBar
    val hasFile = countdown.sound != CountdownSound.FILE || countdown.audioFile != null
    val valid = name.isNotBlank() && (!countdown.enabled || hasFile) && !importing
    val switchColors = SwitchDefaults.colors(
        checkedThumbColor = Color.White, checkedTrackColor = Orange,
        uncheckedThumbColor = Color.White, uncheckedTrackColor = Track,
        uncheckedBorderColor = Color.Transparent
    )

    DisposableEffect(Unit) {
        onDispose { importedFiles.filterNot { it == retainedAudio }.forEach { LocalAudioStore.delete(context, it) } }
    }
    val chooseAudio = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            importing = true
            scope.launch {
                try {
                    val result = LocalAudioStore.import(context, uri)
                    importedFiles += result.fileName
                    val selected = countdown.copy(sound = CountdownSound.FILE,
                        audioFile = result.fileName, audioName = result.displayName)
                    countdown = selected
                    preview.countdown(selected, settings.volume)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    Toast.makeText(context, error.message ?: "无法导入音频", Toast.LENGTH_LONG).show()
                } finally {
                    importing = false
                }
            }
        }
    }

    if (showSoundPicker) {
        SoundPickerSheet(
            selected = effectiveSound,
            beatsPerBar = effectiveBeats,
            previewBpm = spm,
            previewVolume = settings.volume,
            previewBoost = settings.multiplier,
            onPreviewActivity = onPreviewActivity,
            onConfirm = { sound, count -> soundId = sound.id; beats = count; showSoundPicker = false },
            onDismiss = { showSoundPicker = false }
        )
    } else {
        AlertDialog(
            onDismissRequest = { if (!importing) onDismiss() },
            containerColor = CardWhite,
            shape = MaterialTheme.shapes.large,
            title = { Text(if (initial == null) "添加分段" else "编辑分段", color = Ink) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(
                        value = name, onValueChange = { name = it.take(28) },
                        label = { Text("分段名称") }, placeholder = { Text("例如：有氧巡航") },
                        singleLine = true, shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Orange,
                            unfocusedBorderColor = Divider, focusedTextColor = Ink,
                            unfocusedTextColor = Ink, cursorColor = Orange),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(16.dp))
                    Text("时长（分钟）", style = MaterialTheme.typography.labelLarge, color = InkSoft)
                    Spacer(Modifier.height(8.dp))
                    NumberStepper(minutes, 1, 90, 1, " 分钟") { minutes = it }
                    Spacer(Modifier.height(18.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("目标步频", color = InkSoft, modifier = Modifier.weight(1f))
                        Text("$spm SPM", color = Orange, style = MaterialTheme.typography.titleMedium)
                    }
                    PaceSlider(spm.toFloat(), { spm = it.toInt() }, Modifier.fillMaxWidth(), 100f..240f)

                    HorizontalDivider(color = Divider, modifier = Modifier.padding(vertical = 12.dp))
                    Text("节拍声音", style = MaterialTheme.typography.titleMedium, color = Ink)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("跟随全局", color = InkSoft, modifier = Modifier.weight(1f))
                        Switch(checked = followsGlobal, colors = switchColors, onCheckedChange = { follow ->
                            preview.stop()
                            soundId = if (follow) null else settings.soundId
                            beats = if (follow) null else settings.beatsPerBar
                        })
                    }
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Panel)
                        .clickable { preview.stop(); showSoundPicker = true }
                        .padding(horizontal = 12.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("1/$effectiveBeats · ${effectiveSound.title}", color = Ink,
                            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text("›", color = InkSoft)
                    }

                    HorizontalDivider(color = Divider, modifier = Modifier.padding(vertical = 12.dp))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("结束倒数", style = MaterialTheme.typography.titleMedium, color = Ink,
                            modifier = Modifier.weight(1f))
                        Switch(checked = countdown.enabled, colors = switchColors, onCheckedChange = {
                            preview.stop(); countdown = countdown.copy(enabled = it)
                        })
                    }
                    if (countdown.enabled) {
                        Spacer(Modifier.height(8.dp))
                        SegmentedNumbers(listOf(3, 5, 10), countdown.seconds, Modifier.fillMaxWidth(), " 秒") {
                            preview.stop(); countdown = countdown.copy(seconds = it)
                        }
                        Spacer(Modifier.height(14.dp))
                        Text("倒数声音", color = InkSoft)
                        Spacer(Modifier.height(8.dp))
                        CountdownSound.entries.chunked(2).forEach { row ->
                            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { sound ->
                                    val selected = countdown.sound == sound
                                    Box(Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(12.dp))
                                        .background(if (selected) OrangeSoft else Panel)
                                        .border(1.dp, if (selected) Orange else Divider, RoundedCornerShape(12.dp))
                                        .clickable(enabled = !importing) {
                                            if (countdown.sound != sound) {
                                                val selected = countdown.copy(sound = sound)
                                                countdown = selected
                                                if (sound == CountdownSound.FILE && selected.audioFile == null) {
                                                    preview.stop()
                                                    chooseAudio.launch(arrayOf("audio/*"))
                                                } else {
                                                    preview.countdown(selected, settings.volume)
                                                }
                                            }
                                        },
                                        contentAlignment = Alignment.Center) {
                                        Text(sound.label, color = if (selected) Orange else InkSoft)
                                    }
                                }
                            }
                        }
                        if (countdown.sound == CountdownSound.FILE) {
                            Text(countdown.audioName ?: "未选择音频", color = InkSoft, maxLines = 2,
                                overflow = TextOverflow.Ellipsis)
                            TextButton(onClick = {
                                preview.stop()
                                chooseAudio.launch(arrayOf("audio/*"))
                            }, enabled = !importing) {
                                Text(if (importing) "导入中…" else if (countdown.audioFile == null) "选择音频" else "更换音频")
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (valid) {
                        preview.stop()
                        retainedAudio = countdown.audioFile
                        onSave(Segment(id = initial?.id ?: java.util.UUID.randomUUID().toString(),
                            name = name.trim(),
                            durationSec = if (minutes == initialMinutes) originalDuration else minutes * 60,
                            spm = spm, soundId = soundId, beatsPerBar = beats, countdown = countdown))
                    }
                }, enabled = valid) { Text("保存", color = if (valid) Orange else InkFaint) }
            },
            dismissButton = { TextButton(onClick = onDismiss, enabled = !importing) { Text("取消", color = InkSoft) } }
        )
    }
}
