package com.wl.pacebeat.ui

import android.widget.Toast
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wl.pacebeat.audio.AudioPreview
import com.wl.pacebeat.data.SoundCategory
import com.wl.pacebeat.data.SoundProfile
import com.wl.pacebeat.service.PlaybackBus
import com.wl.pacebeat.ui.theme.*
import kotlin.math.PI
import kotlin.math.sin

@Composable
internal fun rememberAudioPreview(
    onActivity: (Boolean, Int) -> Unit,
    onPlaying: (String?) -> Unit = {}
): AudioPreview {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val latestActivity by rememberUpdatedState(onActivity)
    val latestPlaying by rememberUpdatedState(onPlaying)
    val preview = remember(context) {
        AudioPreview(context,
            onPlaying = { latestPlaying(it) },
            onActivity = { active, duration -> latestActivity(active, duration) },
            onError = { Toast.makeText(context, it, Toast.LENGTH_LONG).show() })
    }
    val playback by PlaybackBus.state.collectAsStateWithLifecycle()
    LaunchedEffect(playback.index, playback.completed, playback.paused) { preview.stop() }
    DisposableEffect(preview, owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) preview.stop()
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            preview.close()
        }
    }
    return preview
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SoundPickerSheet(
    selected: SoundProfile,
    beatsPerBar: Int,
    onConfirm: (SoundProfile, Int) -> Unit,
    onDismiss: () -> Unit,
    previewBpm: Int = 160,
    previewVolume: Float = 0.78f,
    previewBoost: Int = 1,
    onPreviewActivity: (Boolean, Int) -> Unit = { _, _ -> }
) {
    var draftSound by remember { mutableStateOf(selected) }
    var draftBeats by remember { mutableIntStateOf(beatsPerBar) }
    var playingSoundId by remember { mutableStateOf<String?>(null) }
    val preview = rememberAudioPreview(onPreviewActivity, onPlaying = { playingSoundId = it })
    fun dismiss() { preview.stop(); onDismiss() }
    ModalBottomSheet(
        onDismissRequest = ::dismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Background,
        contentColor = Ink,
        dragHandle = { BottomSheetDefaults.DragHandle(color = Track) }
    ) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.92f).navigationBarsPadding()
            .padding(horizontal = 20.dp).padding(bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("节拍音乐", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = ::dismiss) { Text("取消", color = InkSoft) }
            }
            Spacer(Modifier.height(12.dp))
            LazyColumn(modifier = Modifier.weight(1f), contentPadding = PaddingValues(bottom = 12.dp)) {
                item {
                    PaceCard(modifier = Modifier.fillMaxWidth(), padding = PaddingValues(14.dp)) {
                        Text("节拍数", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            (2..4).forEach { beats ->
                                val active = beats == draftBeats
                                Box(Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(12.dp))
                                    .background(if (active) Orange else Panel)
                                    .semantics { this.selected = active }
                                    .clickable(role = Role.RadioButton) {
                                        if (draftBeats != beats) {
                                            draftBeats = beats
                                            preview.sound(draftSound, previewBpm, beats, previewVolume, previewBoost)
                                        }
                                    },
                                    contentAlignment = Alignment.Center) {
                                    Text("1/$beats", color = if (active) Color.White else InkSoft)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    Text("节拍音色", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(10.dp))
                }
                SoundCategory.entries.forEach { category ->
                    item(key = category.name) {
                        Text(category.label, style = MaterialTheme.typography.titleMedium, color = InkSoft,
                            modifier = Modifier.padding(top = 6.dp, bottom = 8.dp))
                    }
                    SoundProfile.entries.filter { it.category == category }.forEach { profile ->
                        item(key = profile.id) {
                            val active = profile == draftSound
                            val playing = active && playingSoundId == profile.id
                            Row(Modifier.fillMaxWidth().padding(bottom = 10.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (active) OrangeSoft else CardWhite)
                                .border(1.dp, if (active) Orange else Divider, RoundedCornerShape(18.dp))
                                .semantics {
                                    this.selected = active
                                    if (playing) stateDescription = "试听中"
                                }
                                .clickable(role = Role.RadioButton) {
                                    if (draftSound != profile) {
                                        draftSound = profile
                                        preview.sound(profile, previewBpm, draftBeats, previewVolume, previewBoost)
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(36.dp).clip(CircleShape)
                                    .background(if (active) Orange else Panel), contentAlignment = Alignment.Center) {
                                    SoundPreviewIcon(playing = playing, tint = if (active) Color.White else InkSoft,
                                        modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(profile.title, style = MaterialTheme.typography.titleMedium,
                                        color = if (active) Orange else Ink)
                                    Text(profile.detail, style = MaterialTheme.typography.bodyMedium, color = InkFaint)
                                }
                                if (active) Icon(Icons.Rounded.Check, "已选中", tint = Orange, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
            PrimaryPillButton("完成", modifier = Modifier.fillMaxWidth()) {
                preview.stop()
                onConfirm(draftSound, draftBeats)
            }
        }
    }
}

@Composable
private fun SoundPreviewIcon(playing: Boolean, tint: Color, modifier: Modifier = Modifier) {
    if (!playing) {
        Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = tint, modifier = modifier)
        return
    }
    val transition = rememberInfiniteTransition(label = "音色试听均衡器")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "均衡器音柱"
    )
    Canvas(modifier) {
        val barWidth = size.width / 9f
        repeat(5) { index ->
            val height = size.height * (0.25f + 0.75f * (sin(phase + index * 1.3f) + 1f) / 2f)
            val x = barWidth / 2f + index * (size.width - barWidth) / 4f
            drawLine(
                color = tint,
                start = Offset(x, (size.height - height + barWidth) / 2f),
                end = Offset(x, (size.height + height - barWidth) / 2f),
                strokeWidth = barWidth,
                cap = StrokeCap.Round
            )
        }
    }
}
