package com.example.noteflow.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.noteflow.synth.Waveform
import kotlinx.coroutines.isActive

@OptIn(ExperimentalTextApi::class, ExperimentalLayoutApi::class)
@Composable
fun NoteFlowScreen(
    viewModel: PianoViewModel,
    modifier: Modifier = Modifier
) {
    var isSettingsOpen by remember { mutableStateOf(false) }
    var containerWidthPx by remember { mutableStateOf(1f) }
    var containerHeightPx by remember { mutableStateOf(100f) }

    val density = LocalDensity.current
    
    // Pixel configurations
    val keyWidthPx = with(density) { viewModel.keyWidth.value.dp.toPx() }
    val keyHeightPx = with(density) { viewModel.keyHeight.value.dp.toPx() }
    
    // Total 50 white keys
    val totalWhiteKeys = 50
    val totalKeyboardWidthPx = totalWhiteKeys * keyWidthPx
    val maxScrollOffsetPx = (totalKeyboardWidthPx - containerWidthPx).coerceAtLeast(0f)
    val currentScrollOffsetPx = maxScrollOffsetPx * viewModel.scrollPercent.value

    // Animation game-loop tick for falling/rising particles
    LaunchedEffect(containerWidthPx, containerHeightPx) {
        while (isActive) {
            viewModel.updateParticles(containerWidthPx, containerHeightPx, currentScrollOffsetPx)
            withFrameMillis { } // synchronous VSync tick for maximum smooth rendering
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color(0xFF070709)
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .onGloballyPositioned { coordinates ->
                    containerWidthPx = coordinates.size.width.toFloat()
                    containerHeightPx = coordinates.size.height.toFloat()
                }
        ) {
            // 1. Sleek Modern App Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Glowing music logo
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(Color(0xFF00E5FF), Color(0xFF0288D1))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Logo",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    
                    Spacer(modifier = Modifier.width(12.dp))
                    
                    Column {
                        Text(
                            text = "NoteFlow",
                            style = TextStyle(
                                color = Color.White,
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.SansSerif
                            )
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF00E5FF))
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "POLY SYNTH • ${viewModel.waveform.value}",
                                style = TextStyle(
                                    color = Color(0xFF90A4AE),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                            )
                        }
                    }
                }

                // Control Toggles Ribbon
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Active Fingers counter
                    val activeFingersCount = viewModel.activeNotesMap.size
                    if (activeFingersCount > 0) {
                        Surface(
                            color = Color(0xFF00E5FF).copy(alpha = 0.15f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.padding(end = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Active",
                                    tint = Color(0xFF00E5FF),
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "$activeFingersCount Voices",
                                    color = Color(0xFF00E5FF),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Collapsible setting toggle button
                    IconButton(
                        onClick = { isSettingsOpen = !isSettingsOpen },
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = if (isSettingsOpen) Color(0xFF263238) else Color(0xFF15181E),
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            imageVector = if (isSettingsOpen) Icons.Default.Close else Icons.Default.Settings,
                            contentDescription = "Tune Settings"
                        )
                    }
                }
            }

            // 2. Collapsible Settings Console Panel
            AnimatedVisibility(
                visible = isSettingsOpen,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFF12141C)
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Text(
                            text = "SYNTHESIZER CONTROLS",
                            color = Color(0xFF90A4AE),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )

                        // Sound waveform selector
                        Text(
                            text = "WAVE OSCILLATOR",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Waveform.values().forEach { wave ->
                                val isSelected = viewModel.waveform.value == wave
                                val colorAccent = when (wave) {
                                    Waveform.SINE -> Color(0xFF4CAF50)
                                    Waveform.TRIANGLE -> Color(0xFFFFEB3B)
                                    Waveform.SQUARE -> Color(0xFFFF5722)
                                    Waveform.SAWTOOTH -> Color(0xFFE040FB)
                                    Waveform.ORGAN -> Color(0xFF00E5FF)
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 2.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            if (isSelected) colorAccent.copy(alpha = 0.2f)
                                            else Color(0xFF1E212A)
                                        )
                                        .border(
                                            width = 1.5.dp,
                                            color = if (isSelected) colorAccent else Color.Transparent,
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .clickable { viewModel.setWaveform(wave) }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = wave.name,
                                        color = if (isSelected) Color.White else Color(0xFF90A4AE),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Sliders: Sizing, volume & Decay Envelope
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "KEY WIDTH (${viewModel.keyWidth.value.toInt()} DP)",
                                    color = Color.White,
                                    fontSize = 11.sp
                                )
                                Slider(
                                    value = viewModel.keyWidth.value,
                                    onValueChange = { viewModel.setKeyWidth(it) },
                                    valueRange = 36f..130f,
                                    colors = SliderDefaults.colors(
                                        activeTrackColor = Color(0xFF00E5FF),
                                        thumbColor = Color(0xFF00E5FF)
                                    )
                                )
                            }
                            Column(modifier = Modifier.weight(1f).padding(start = 8.dp)) {
                                Text(
                                    text = "KEY HEIGHT (${viewModel.keyHeight.value.toInt()} DP)",
                                    color = Color.White,
                                    fontSize = 11.sp
                                )
                                Slider(
                                    value = viewModel.keyHeight.value,
                                    onValueChange = { viewModel.setKeyHeight(it) },
                                    valueRange = 160f..320f,
                                    colors = SliderDefaults.colors(
                                        activeTrackColor = Color(0xFF00E5FF),
                                        thumbColor = Color(0xFF00E5FF)
                                    )
                                )
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "DECAY RELEASE (${"%.2f".format(viewModel.releaseTime.value)}s)",
                                    color = Color.White,
                                    fontSize = 11.sp
                                )
                                Slider(
                                    value = viewModel.releaseTime.value,
                                    onValueChange = { viewModel.setReleaseTime(it) },
                                    valueRange = 0.1f..1.2f,
                                    colors = SliderDefaults.colors(
                                        activeTrackColor = Color(0xFF00E5FF),
                                        thumbColor = Color(0xFF00E5FF)
                                    )
                                )
                            }
                            Column(modifier = Modifier.weight(1f).padding(start = 8.dp)) {
                                Text(
                                    text = "VOLUME MASTER (${(viewModel.masterVolume.value * 100).toInt()}%)",
                                    color = Color.White,
                                    fontSize = 11.sp
                                )
                                Slider(
                                    value = viewModel.masterVolume.value,
                                    onValueChange = { viewModel.setMasterVolume(it) },
                                    valueRange = 0f..1f,
                                    colors = SliderDefaults.colors(
                                        activeTrackColor = Color(0xFF00E5FF),
                                        thumbColor = Color(0xFF00E5FF)
                                    )
                                )
                            }
                        }

                        // Advanced toggle switches
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(text = "Show Labels: ", color = Color(0xFF90A4AE), fontSize = 12.sp)
                                Switch(
                                    checked = viewModel.showNoteLabels.value,
                                    onCheckedChange = { viewModel.setShowNoteLabels(it) },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color(0xFF00E5FF),
                                        checkedTrackColor = Color(0xFF00E5FF).copy(alpha = 0.4f)
                                    )
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(text = "Play Lock: ", color = Color(0xFF90A4AE), fontSize = 12.sp)
                                Switch(
                                    checked = viewModel.scrollLockEnabled.value,
                                    onCheckedChange = { viewModel.setScrollLock(it) },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color(0xFFFF4081),
                                        checkedTrackColor = Color(0xFFFF4081).copy(alpha = 0.4f)
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // Real-time Chord Detector & Interactive Match Box
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFF10121A)
                ),
                border = BorderStroke(1.dp, Color(0xFF1F2230))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                ) {
                    // Title Header and Real-time Readout
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = "Chord Detector",
                                tint = Color(0xFFFFD700),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "LIVE CHORD ANALYZER",
                                color = Color(0xFFB0BEC5),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }

                        // Glow indicator showing detecting status
                        val currentDetected = viewModel.getDetectedChordName()
                        Surface(
                            color = if (currentDetected != "None") Color(0xFF00E5FF).copy(alpha = 0.15f) else Color(0x11FFFFFF),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = currentDetected,
                                color = if (currentDetected != "None") Color(0xFF00E5FF) else Color(0xFF78909C),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Match Trainer Section
                    Text(
                        text = "CHORD MATCH PRACTICE CHALLENGES",
                        color = Color(0xFF90A4AE),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )

                    // Horizontal Trainer Carousel Choice list
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        viewModel.chordTemplates.forEach { chord ->
                            val isSelected = viewModel.selectedTrainerChord.value?.id == chord.id
                            val isMatched = isSelected && viewModel.isChordMatched.value

                            Surface(
                                modifier = Modifier
                                    .clickable {
                                        if (isSelected) {
                                            viewModel.selectTrainerChord(null) // deselect
                                        } else {
                                            viewModel.selectTrainerChord(chord)
                                        }
                                    },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isMatched) {
                                    Color(0xFF00FA9A).copy(alpha = 0.15f)
                                } else if (isSelected) {
                                    Color(0xFFFF4081).copy(alpha = 0.15f)
                                } else {
                                    Color(0xFF161922)
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isMatched) Color(0xFF00FA9A)
                                    else if (isSelected) Color(0xFFFF4081)
                                    else Color(0xFF262C3D)
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = chord.name,
                                        color = if (isMatched) Color(0xFF00FA9A) else Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = chord.noteNames,
                                        color = Color(0xFF78909C),
                                        fontSize = 9.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                        }
                    }

                    // Display details of currently active trainer goal
                    val activeGoal = viewModel.selectedTrainerChord.value
                    if (activeGoal != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (viewModel.isChordMatched.value) Color(0x3300FA9A) else Color(0x11FF4081),
                                    RoundedCornerShape(8.dp)
                                )
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .background(
                                                if (viewModel.isChordMatched.value) Color(0xFF00FA9A) else Color(0xFFFF4081),
                                                CircleShape
                                            )
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Target: Play ${activeGoal.name}",
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "Notes: ${activeGoal.noteNames} (${activeGoal.description})",
                                    color = Color(0xFFB0BEC5),
                                    fontSize = 10.sp
                                )
                            }

                            Text(
                                text = if (viewModel.isChordMatched.value) "🎉 MATCHED!" else "PLAY KEYS",
                                color = if (viewModel.isChordMatched.value) Color(0xFF00FA9A) else Color(0xFFFF4081),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }

            // 3. Octave Minimap Navigation Ribbon (Full 7-octave horizontal slider)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "OCTAVE NAVIGATOR MAP",
                        color = Color(0xFF607D8B),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    
                    Text(
                        text = "C1 – C8 RANGE",
                        color = Color(0xFF00E5FF),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Interactive Mini Ribbon View
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(30.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF101216))
                        .border(1.dp, Color(0xFF1F222B), RoundedCornerShape(6.dp))
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                val pct = (offset.x / size.width).coerceIn(0f, 1f)
                                viewModel.setScrollPercent(pct)
                            }
                        }
                ) {
                    // Render miniature representation of White and Black keys
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val keyWidthMini = size.width / 50f
                        val blackKeyWidthMini = keyWidthMini * 0.6f
                        val blackKeyHeightMini = size.height * 0.6f

                        // Draw white keys
                        for (i in 0 until 50) {
                            val isVisible = i >= (currentScrollOffsetPx / keyWidthPx) - 0.5f && 
                                            i <= ((currentScrollOffsetPx + size.width) / keyWidthPx) + 0.5f
                            
                            val left = i * keyWidthMini
                            drawRect(
                                color = if (isVisible) Color(0x3300E5FF) else Color(0x11FFFFFF),
                                topLeft = Offset(left + 0.5f, 0f),
                                size = Size(keyWidthMini - 1f, size.height)
                            )
                        }

                        // Draw black keys
                        for (octaveIdx in 0..6) {
                            val baseWhite = octaveIdx * 7
                            val miniBlackIndices = listOf(1, 2, 4, 5, 6)
                            for (step in miniBlackIndices) {
                                val centerX = (baseWhite + step) * keyWidthMini
                                drawRect(
                                    color = Color(0xFF000000),
                                    topLeft = Offset(centerX - blackKeyWidthMini / 2f, 0f),
                                    size = Size(blackKeyWidthMini, blackKeyHeightMini)
                                )
                            }
                        }

                        // Drawing outline frame reflecting exactly the visible region viewport
                        val viewportFraction = (containerWidthPx / totalKeyboardWidthPx).coerceAtMost(1f)
                        val viewportWidth = size.width * viewportFraction
                        val viewportLeft = (size.width - viewportWidth) * viewModel.scrollPercent.value

                        drawRoundRect(
                            color = Color(0xFF00E5FF),
                            topLeft = Offset(viewportLeft, 1f),
                            size = Size(viewportWidth, size.height - 2f),
                            cornerRadius = CornerRadius(4f, 4f),
                            style = Stroke(width = 1.5.dp.toPx())
                        )
                    }
                }
            }

            // Quick Register / Jump Buttons
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Label to describe quick snaps
                Text(
                    text = "Snap Octave:",
                    color = Color(0xFF90A4AE),
                    fontSize = 11.sp,
                    modifier = Modifier.padding(end = 4.dp)
                )

                val quickJumps = listOf(
                    Triple("C1-C3", 0.00f, "Bass Registers"),
                    Triple("C3-C5", 0.32f, "Acoustic Mid"),
                    Triple("C4-C6", 0.50f, "Middle Register"),
                    Triple("C5-C7", 0.68f, "Melodic High"),
                    Triple("C6-C8", 1.00f, "Soprano Ends")
                )

                quickJumps.forEach { (label, pct, description) ->
                    val isSelected = Math.abs(viewModel.scrollPercent.value - pct) < 0.08f
                    Surface(
                        modifier = Modifier
                            .clickable { viewModel.setScrollPercent(pct) }
                            .padding(vertical = 2.dp),
                        shape = RoundedCornerShape(8.dp),
                        color = if (isSelected) Color(0xFFFF4081).copy(alpha = 0.2f) else Color(0xFF15181E),
                        border = BorderStroke(
                            1.dp, 
                            if (isSelected) Color(0xFFFF4081) else Color(0xFF263238)
                        )
                    ) {
                        Text(
                            text = label,
                            color = if (isSelected) Color.White else Color(0xFFB0BEC5),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 4. NoteFlow Animation Space (Renders particles flowing up from playing keys)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF000000), Color(0xFF08090E))
                        )
                    )
            ) {
                // Background visual note streams and key sparks
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Draw particle visualizer trails
                    viewModel.particles.forEach { p ->
                        // Correct current visual coordinate with the live keyboard scroll offset index.
                        // Coordinates on particles are generated in "world scale" dp size.
                        val px = with(density) { p.x.dp.toPx() } - currentScrollOffsetPx
                        
                        // We draw beautifully blur styled particle rings
                        drawCircle(
                            color = Color(p.colorHex).copy(alpha = p.alpha * 0.7f),
                            radius = p.size,
                            center = Offset(px, p.y)
                        )
                        // Core flare
                        drawCircle(
                            color = Color.White.copy(alpha = p.alpha * 0.9f),
                            radius = p.size * 0.4f,
                            center = Offset(px, p.y)
                        )
                    }
                }

                // Decorative user hints
                if (viewModel.activeNotesMap.isEmpty() && viewModel.particles.isEmpty()) {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "Piano Tip",
                            tint = Color(0x33FFFFFF),
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (viewModel.scrollLockEnabled.value) 
                                "Tap or hold keys below to slide and play NoteFlow!" 
                            else 
                                "Swipe horizontally on keys to scroll registers!",
                            color = Color(0x40FFFFFF),
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(horizontal = 24.dp)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Icon(
                                imageVector = if (viewModel.scrollLockEnabled.value) Icons.Default.Lock else Icons.Default.Check,
                                contentDescription = "Lock State",
                                tint = Color(0x22FFFFFF),
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (viewModel.scrollLockEnabled.value) "Play Lock Active" else "Pan Scrolling Active",
                                color = Color(0x22FFFFFF),
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }

            // 5. The Tactile Interactive Multi-Touch Piano Keyboard Space!
            val textMeasurer = rememberTextMeasurer()
            val activeTouches = remember { mutableStateMapOf<Int, Offset>() }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(viewModel.keyHeight.value.dp)
                    .background(Color(0xFF0F1115))
                    .pointerInput(keyWidthPx, keyHeightPx, currentScrollOffsetPx, viewModel.scrollLockEnabled.value) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                val changes = event.changes

                                if (viewModel.scrollLockEnabled.value) {
                                    // Touch play mode: sync live touch offsets
                                    activeTouches.clear()
                                    changes.forEach { change ->
                                        if (change.pressed) {
                                            activeTouches[change.id.value.toInt()] = change.position
                                        }
                                    }

                                    // Compute exactly which notes are hit
                                    val activeNotes = calculateActiveNotesForTouches(
                                        activeTouches.values,
                                        currentScrollOffsetPx,
                                        keyWidthPx,
                                        keyHeightPx,
                                        viewModel.keys
                                    )
                                    viewModel.updatePressedNotes(activeNotes)
                                } else {
                                    // Scrolling mode:
                                    val mainChange = changes.firstOrNull()
                                    if (mainChange != null && mainChange.pressed) {
                                        val dragDistance = mainChange.previousPosition.x - mainChange.position.x
                                        if (maxScrollOffsetPx > 0f && dragDistance != 0f) {
                                            val currentScrollPx = maxScrollOffsetPx * viewModel.scrollPercent.value
                                            val nextScrollPx = (currentScrollPx + dragDistance).coerceIn(0f, maxScrollOffsetPx)
                                            viewModel.setScrollPercent(nextScrollPx / maxScrollOffsetPx)
                                        }
                                    } else {
                                        viewModel.updatePressedNotes(emptySet())
                                    }
                                }
                            }
                        }
                    }
            ) {
                // Render the gorgeous custom physical keys
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val blackKeyWidthPx = keyWidthPx * 0.60f
                    val blackKeyHeightPx = keyHeightPx * 0.65f

                    // 1. Draw White Keys First
                    viewModel.keys.filter { !it.isBlack }.forEach { key ->
                        val left = key.whiteIndex * keyWidthPx
                        val right = (key.whiteIndex + 1) * keyWidthPx
                        
                        val isPressed = viewModel.activeNotesMap[key.midiNote] == true

                        val whiteBrush = if (isPressed) {
                            // Bright Bioluminescent teal gradient on active touch
                            Brush.verticalGradient(
                                colors = listOf(Color(0xFF00E5FF), Color(0xFF00B0FF), Color(0xFF01579B))
                            )
                        } else {
                            // Glossy premium key grading
                            Brush.verticalGradient(
                                colors = listOf(Color(0xFFFFFFFF), Color(0xFFF5F7FA), Color(0xFFE2E6EF))
                            )
                        }

                        // Draw white key physical plate
                        drawRoundRect(
                            brush = whiteBrush,
                            topLeft = Offset(left - currentScrollOffsetPx + 1.5f, 2f),
                            size = Size(keyWidthPx - 3f, size.height - 4f),
                            cornerRadius = CornerRadius(10f, 10f)
                        )

                        // 3D Bevel divider
                        drawLine(
                            color = Color(0x33000000),
                            start = Offset(right - currentScrollOffsetPx, 0f),
                            end = Offset(right - currentScrollOffsetPx, size.height),
                            strokeWidth = 2.5f
                        )

                        // If key is C or G (or if width is wide enough), draw labels at key bottom
                        if (viewModel.showNoteLabels.value && (key.semitone == 0 || key.semitone == 5 || keyWidthPx > 66f)) {
                            val labelText = key.name
                            val textLayoutResult = textMeasurer.measure(
                                text = labelText,
                                style = TextStyle(
                                    color = if (isPressed) Color.White else Color(0xFF455A64),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                            )
                            drawText(
                                textLayoutResult = textLayoutResult,
                                topLeft = Offset(
                                    x = (left + right) / 2f - currentScrollOffsetPx - textLayoutResult.size.width / 2f,
                                    y = size.height - textLayoutResult.size.height - 24f
                                )
                            )
                        }

                        // If selected trainer chord requires this key, draw a glowing target hint dot on it
                        val activeGoalKey = viewModel.selectedTrainerChord.value
                        val isTargetKey = activeGoalKey?.targetMidiNotes?.contains(key.midiNote) == true
                        if (isTargetKey) {
                            val dotY = size.height - 42.dp.toPx()
                            drawCircle(
                                color = Color(0xFFFF4081),
                                radius = 7.dp.toPx(),
                                center = Offset(
                                    x = (left + right) / 2f - currentScrollOffsetPx,
                                    y = dotY
                                )
                            )
                            drawCircle(
                                color = Color.White,
                                radius = 3.dp.toPx(),
                                center = Offset(
                                    x = (left + right) / 2f - currentScrollOffsetPx,
                                    y = dotY
                                )
                            )
                        }
                    }

                    // 2. Draw Black Keys overlapping on top
                    viewModel.keys.filter { it.isBlack }.forEach { key ->
                        val octaveBase = (key.octave - 1) * 7
                        val centerStepOffset = when (key.semitone) {
                            1 -> octaveBase + 1
                            3 -> octaveBase + 2
                            6 -> octaveBase + 4
                            8 -> octaveBase + 5
                            10 -> octaveBase + 6
                            else -> octaveBase + 1
                        }

                        val centerX = centerStepOffset * keyWidthPx
                        val left = centerX - blackKeyWidthPx / 2f
                        val right = centerX + blackKeyWidthPx / 2f

                        val isPressed = viewModel.activeNotesMap[key.midiNote] == true

                        val blackBrush = if (isPressed) {
                            // High intense neon pink glow on black key pressed
                            Brush.verticalGradient(
                                colors = listOf(Color(0xFFFF4081), Color(0xFFF50057), Color(0xFFC51162))
                            )
                        } else {
                            // Dark metallic plate
                            Brush.verticalGradient(
                                colors = listOf(Color(0xFF2E313D), Color(0xFF1B1E26), Color(0xFF0F1014))
                            )
                        }

                        // Draw black key core
                        drawRoundRect(
                            brush = blackBrush,
                            topLeft = Offset(left - currentScrollOffsetPx, 0f),
                            size = Size(blackKeyWidthPx, blackKeyHeightPx),
                            cornerRadius = CornerRadius(6f, 6f)
                        )

                        // Visual tactile ridge highlight
                        drawRoundRect(
                            color = if (isPressed) Color(0x80FFFFFF) else Color(0x33FFFFFF),
                            topLeft = Offset(left + 2f - currentScrollOffsetPx, 2f),
                            size = Size(blackKeyWidthPx - 4f, 8f),
                            cornerRadius = CornerRadius(2f, 2f),
                            style = Stroke(width = 1f)
                        )

                        // Render optional name labels on black keys if wide enough
                        if (viewModel.showNoteLabels.value && keyWidthPx > 66f) {
                            val labelText = key.name
                            val textLayoutResult = textMeasurer.measure(
                                text = labelText.substring(0, 2), // e.g. C#
                                style = TextStyle(
                                    color = if (isPressed) Color.White else Color(0x99FFFFFF),
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                            )
                            drawText(
                                textLayoutResult = textLayoutResult,
                                topLeft = Offset(
                                    x = centerX - currentScrollOffsetPx - textLayoutResult.size.width / 2f,
                                    y = blackKeyHeightPx - textLayoutResult.size.height - 12f
                                )
                            )
                        }

                        // Target indicator for black key
                        val activeGoalKey = viewModel.selectedTrainerChord.value
                        val isTargetKey = activeGoalKey?.targetMidiNotes?.contains(key.midiNote) == true
                        if (isTargetKey) {
                            val dotY = blackKeyHeightPx - 26.dp.toPx()
                            drawCircle(
                                color = Color(0xFF00E5FF),
                                radius = 5.5.dp.toPx(),
                                center = Offset(
                                    x = centerX - currentScrollOffsetPx,
                                    y = dotY
                                )
                            )
                            drawCircle(
                                color = Color.White,
                                radius = 2.5.dp.toPx(),
                                center = Offset(
                                    x = centerX - currentScrollOffsetPx,
                                    y = dotY
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Calculates exactly which notes are hit by active touches.
 */
private fun calculateActiveNotesForTouches(
    touches: Collection<Offset>,
    scrollOffsetPx: Float,
    keyWidthPx: Float,
    keyHeightPx: Float,
    keys: List<PianoKey>
): Set<Int> {
    val result = mutableSetOf<Int>()

    val blackKeyWidthPx = keyWidthPx * 0.60f
    val blackKeyHeightPx = keyHeightPx * 0.65f

    for (touch in touches) {
        val x = touch.x + scrollOffsetPx
        val y = touch.y

        if (y in 0f..keyHeightPx) {
            var hitNote: Int? = null

            // 1. Check black keys (layered on top)
            for (key in keys.filter { it.isBlack }) {
                val octaveBase = (key.octave - 1) * 7
                val centerStepOffset = when (key.semitone) {
                    1 -> octaveBase + 1
                    3 -> octaveBase + 2
                    6 -> octaveBase + 4
                    8 -> octaveBase + 5
                    10 -> octaveBase + 6
                    else -> octaveBase + 1
                }
                val centerX = centerStepOffset * keyWidthPx
                val left = centerX - blackKeyWidthPx / 2f
                val right = centerX + blackKeyWidthPx / 2f

                if (x in left..right && y in 0f..blackKeyHeightPx) {
                    hitNote = key.midiNote
                    break
                }
            }

            // 2. If no black key hit, check white keys
            if (hitNote == null) {
                for (key in keys.filter { !it.isBlack }) {
                    val left = key.whiteIndex * keyWidthPx
                    val right = (key.whiteIndex + 1) * keyWidthPx

                    if (x in left..right && y in 0f..keyHeightPx) {
                        hitNote = key.midiNote
                        break
                    }
                }
            }

            if (hitNote != null) {
                result.add(hitNote)
            }
        }
    }
    return result
}
