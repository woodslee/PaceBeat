package com.wl.pacebeat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wl.pacebeat.data.PlanConfig
import com.wl.pacebeat.data.PlanPresets
import com.wl.pacebeat.data.PlanType
import com.wl.pacebeat.data.defaultConfig
import com.wl.pacebeat.data.formatClock
import com.wl.pacebeat.ui.theme.Background
import com.wl.pacebeat.ui.theme.CardWhite
import com.wl.pacebeat.ui.theme.Divider
import com.wl.pacebeat.ui.theme.Ink
import com.wl.pacebeat.ui.theme.InkFaint
import com.wl.pacebeat.ui.theme.InkSoft
import com.wl.pacebeat.ui.theme.Orange
import com.wl.pacebeat.ui.theme.OrangeSoft
import com.wl.pacebeat.ui.theme.Track
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanTypeChooserSheet(
    includeBlank: Boolean,
    onPick: (PlanType) -> Unit,
    onDismiss: () -> Unit
) {
    val types = remember(includeBlank) {
        PlanType.entries.filter { includeBlank || it != PlanType.BLANK }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Background,
        contentColor = Ink,
        dragHandle = { androidx.compose.material3.BottomSheetDefaults.DragHandle(color = Track) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 18.dp)
        ) {
            Text("选择训练类型", style = MaterialTheme.typography.headlineMedium, color = Ink)
            Text(
                "从模板快速开始，或创建自己的空白计划",
                style = MaterialTheme.typography.bodyMedium,
                color = InkSoft,
                modifier = Modifier.padding(top = 4.dp, bottom = 18.dp)
            )
            types.chunked(2).forEach { rowTypes ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    rowTypes.forEach { type ->
                        TypeTile(type = type, modifier = Modifier.weight(1f)) { onPick(type) }
                    }
                    if (rowTypes.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(2.dp))
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("取消", color = InkSoft, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun TypeTile(type: PlanType, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(CardWhite)
            .border(1.dp, Divider, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(type.tint().copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(type.icon(), null, tint = type.tint(), modifier = Modifier.size(23.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(type.label, style = MaterialTheme.typography.titleMedium, color = Ink)
        Text(type.subtitle, style = MaterialTheme.typography.bodyMedium, color = InkFaint)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanConfigSheet(
    type: PlanType,
    creating: Boolean,
    onApply: (PlanConfig, String?) -> Unit,
    onDismiss: () -> Unit
) {
    var config by remember(type) { mutableStateOf(defaultConfig(type)) }
    var name by remember(type, creating) { mutableStateOf("") }
    val validName = !creating || name.isNotBlank()
    val total = PlanPresets.totalSeconds(type, config)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Background,
        contentColor = Ink,
        dragHandle = { androidx.compose.material3.BottomSheetDefaults.DragHandle(color = Track) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 22.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(type.tint().copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(type.icon(), null, tint = type.tint(), modifier = Modifier.size(24.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(type.label, style = MaterialTheme.typography.headlineMedium, color = Ink)
                    Text(type.subtitle, style = MaterialTheme.typography.bodyMedium, color = InkSoft)
                }
            }

            Spacer(Modifier.height(20.dp))

            if (creating) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(24) },
                    label = { Text("计划名称") },
                    placeholder = { Text("例如：周末${type.label}", color = InkFaint) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Orange,
                        unfocusedBorderColor = Divider,
                        focusedTextColor = Ink,
                        unfocusedTextColor = Ink,
                        cursorColor = Orange
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(20.dp))
            }

            PaceCard(padding = PaddingValues(16.dp)) {
                if (type == PlanType.INTERVALS) {
                    NumberSetting("重复组数", config.repeats, 2, 10, 1, " 组") {
                        config = config.copy(repeats = it)
                    }
                    Spacer(Modifier.height(14.dp))
                    NumberSetting("冲刺时长", config.fastSeconds, 20, 300, 10, " 秒") {
                        config = config.copy(fastSeconds = it)
                    }
                    Spacer(Modifier.height(14.dp))
                    NumberSetting("恢复时长", config.recoverySeconds, 20, 300, 10, " 秒") {
                        config = config.copy(recoverySeconds = it)
                    }
                } else {
                    NumberSetting("主训练时长", config.mainMinutes, 5, 60, 1, " 分钟") {
                        config = config.copy(mainMinutes = it)
                    }
                }
                Spacer(Modifier.height(18.dp))
                SettingSliderRow(
                    title = if (type == PlanType.INTERVALS) "恢复步频" else "目标步频",
                    value = config.spm,
                    range = 100..240,
                    onChange = { config = config.copy(spm = it, peakSpm = maxOf(it, config.peakSpm)) }
                )
                if (type == PlanType.INTERVALS || type == PlanType.PROGRESSIVE ||
                    type == PlanType.PYRAMID || type == PlanType.FARTLEK
                ) {
                    Spacer(Modifier.height(14.dp))
                    SettingSliderRow(
                        title = if (type == PlanType.INTERVALS) "冲刺步频" else "最高步频",
                        value = config.peakSpm,
                        range = maxOf(100, config.spm)..240,
                        onChange = { config = config.copy(peakSpm = it) }
                    )
                }
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CheckLine("热身 5 分钟", config.warmup, Modifier.weight(1f)) {
                        config = config.copy(warmup = it)
                    }
                    CheckLine("冷身 5 分钟", config.cooldown, Modifier.weight(1f)) {
                        config = config.copy(cooldown = it)
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            PaceCard(color = OrangeSoft, padding = PaddingValues(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "训练总时长",
                        style = MaterialTheme.typography.labelLarge,
                        color = InkSoft,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        formatClock(total),
                        style = MaterialTheme.typography.titleLarge,
                        color = Orange
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    PlanPresets.summary(type, config),
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSoft
                )
            }

            Spacer(Modifier.height(18.dp))
            PrimaryPillButton(
                text = if (creating) "创建计划" else "应用计划",
                modifier = Modifier.fillMaxWidth(),
                enabled = validName,
                icon = Icons.Rounded.Add
            ) {
                if (validName) onApply(config, if (creating) name.trim() else null)
            }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("取消", color = InkSoft, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun NumberSetting(
    title: String,
    value: Int,
    min: Int,
    max: Int,
    step: Int,
    suffix: String,
    onChange: (Int) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            title,
            style = MaterialTheme.typography.labelLarge,
            color = InkSoft,
            modifier = Modifier.weight(1f)
        )
        NumberStepper(value, min, max, step, suffix, onChange)
    }
}

@Composable
fun NumberStepper(
    value: Int,
    min: Int,
    max: Int,
    step: Int,
    suffix: String,
    onChange: (Int) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StepCircle("+", value < max) { onChange((value + step).coerceAtMost(max)) }
        Text(
            "$value$suffix",
            style = MaterialTheme.typography.titleMedium,
            color = Ink,
            modifier = Modifier.width(74.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        StepCircle("−", value > min) { onChange((value - step).coerceAtLeast(min)) }
    }
}

@Composable
private fun StepCircle(label: String, enabled: Boolean, onClick: () -> Unit) {
    val scope = rememberCoroutineScope()
    val latestOnClick by rememberUpdatedState(onClick)
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .border(1.dp, if (enabled) Divider else Track, CircleShape)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = {
                        latestOnClick()
                        val repeat = scope.launch {
                            delay(420)
                            while (true) {
                                latestOnClick()
                                delay(85)
                            }
                        }
                        tryAwaitRelease()
                        repeat.cancel()
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = 20.sp, color = if (enabled) InkSoft else InkFaint)
    }
}

@Composable
private fun SettingSliderRow(
    title: String,
    value: Int,
    range: IntRange,
    onChange: (Int) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = InkSoft)
        Spacer(Modifier.weight(1f))
        Text(
            "$value SPM",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = Orange
        )
    }
    PaceSlider(
        value = value.toFloat(),
        onValueChange = { onChange(it.toInt()) },
        valueRange = range.first.toFloat()..range.last.toFloat(),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp)
    )
}

@Composable
private fun CheckLine(label: String, checked: Boolean, modifier: Modifier = Modifier, onChange: (Boolean) -> Unit) {
    Row(
        modifier = modifier.clickable { onChange(!checked) },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Orange,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = Track,
                uncheckedBorderColor = Color.Transparent
            ),
            modifier = Modifier.size(width = 44.dp, height = 28.dp)
        )
        Spacer(Modifier.width(7.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = InkSoft)
    }
}

@Composable
fun BlankNameDialog(
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    initialName: String = "",
    title: String = "新建计划",
    confirmLabel: String = "创建",
    description: String? = "先给计划起个名字，然后自由添加训练分段。"
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardWhite,
        shape = MaterialTheme.shapes.large,
        title = {
            Text(title, style = MaterialTheme.typography.headlineMedium, color = Ink)
        },
        text = {
            Column {
                if (description != null) {
                    Text(description, style = MaterialTheme.typography.bodyMedium, color = InkSoft)
                    Spacer(Modifier.height(14.dp))
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(24) },
                    placeholder = { Text("例如：周末 LSD", color = InkFaint) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Orange,
                        unfocusedBorderColor = Divider,
                        focusedTextColor = Ink,
                        unfocusedTextColor = Ink,
                        cursorColor = Orange
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (name.isNotBlank()) onConfirm(name.trim()) },
                enabled = name.isNotBlank()
            ) {
                Text(confirmLabel, color = if (name.isNotBlank()) Orange else InkFaint, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = InkSoft) }
        }
    )
}
