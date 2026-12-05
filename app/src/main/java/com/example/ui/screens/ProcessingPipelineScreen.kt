package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.example.model.AnalysisProgress
import com.example.ui.components.GlassCard
import com.example.ui.theme.ClipGenBrushes
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun ProcessingPipelineScreen(
    progress: AnalysisProgress?,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onCancel)

    val currentStep = progress?.stepIndex ?: 1
    val animatedFraction by animateFloatAsState(
        targetValue = (progress?.fraction ?: 0.08f).coerceIn(0f, 1f),
        animationSpec = tween(250),
        label = "pipeline_progress"
    )
    val infiniteTransition = rememberInfiniteTransition(label = "ring_spin")
    val spinAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spin_angle"
    )

    val stages = listOf(
        1 to "Inspecting Video Container, Keyframes & Audio Waveform",
        2 to "Detecting Scenes, Emotions & Peak Highlight Beats",
        3 to "Generating Word-Synchronized Auto Captions",
        4 to "Placing Context-Aware Sound Effects in Dialogue Gaps",
        5 to "Syncing Adaptive Background Music & Ducking Curve",
        6 to "Applying Cinematic Color Grade & Skin-Tone Balance"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ClipGenBrushes.studioAmbientBackdrop)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 540.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Box(
                modifier = Modifier.size(118.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        color = Color(0x667DD3FC),
                        style = Stroke(width = 6.dp.toPx())
                    )
                    rotate(spinAngle) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                listOf(ElectricPurple, ElectricBlue, CyanGlow, Color.Transparent)
                            ),
                            startAngle = 0f,
                            sweepAngle = 270f,
                            useCenter = false,
                            style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = CyanGlow,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${(animatedFraction * 100).toInt()}%",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = progress?.stepTitle ?: "Preparing ClipGen Engine",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = progress?.detail ?: "Decoding local video tracks asynchronously...",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            LinearProgressIndicator(
                progress = { animatedFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(50)),
                color = CyanGlow,
                trackColor = ObsidianElevated
            )

            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    stages.forEach { (stepNum, label) ->
                        val isDone = stepNum < currentStep
                        val isActive = stepNum == currentStep
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            when {
                                isDone -> Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Completed",
                                    tint = StudioEmerald,
                                    modifier = Modifier.size(18.dp)
                                )
                                isActive -> Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(CyanGlow.copy(alpha = 0.25f))
                                        .border(2.dp, CyanGlow, CircleShape)
                                )
                                else -> Icon(
                                    imageVector = Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = "Pending",
                                    tint = TextSecondary.copy(alpha = 0.4f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Step $stepNum: $label",
                                style = MaterialTheme.typography.bodySmall,
                                color = when {
                                    isActive -> TextPrimary
                                    isDone -> StudioEmerald.copy(alpha = 0.9f)
                                    else -> TextSecondary.copy(alpha = 0.65f)
                                }
                            )
                        }
                    }
                }
            }

            TextButton(onClick = onCancel) {
                Text(
                    text = "Cancel & Return Home",
                    color = NeonViolet,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}
