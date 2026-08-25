package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.DarkSurfaceVariant
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

data class StepInfo(val number: Int, val title: String, val shortTitle: String)

@Composable
fun StepIndicator(
    currentStep: Int,
    onStepClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val steps = listOf(
        StepInfo(1, "Upload Image", "Image"),
        StepInfo(2, "Instructions", "Motion"),
        StepInfo(3, "Prompt", "Prompt"),
        StepInfo(4, "Generate", "Render"),
        StepInfo(5, "Result", "Video")
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            steps.forEachIndexed { index, step ->
                val isCompleted = currentStep > step.number
                val isCurrent = currentStep == step.number
                val isAccessible = step.number <= currentStep

                val circleBg by animateColorAsState(
                    targetValue = when {
                        isCurrent -> CyanPrimary
                        isCompleted -> CyanPrimary.copy(alpha = 0.35f)
                        else -> DarkSurfaceVariant
                    },
                    animationSpec = tween(300), label = "circleBg"
                )

                val contentColor by animateColorAsState(
                    targetValue = when {
                        isCurrent -> Color.Black
                        isCompleted -> CyanPrimary
                        else -> TextMuted
                    },
                    animationSpec = tween(300), label = "contentColor"
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .testTag("step_indicator_${step.number}")
                        .clickable(enabled = isAccessible) { onStepClick(step.number) }
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(circleBg)
                            .border(
                                width = if (isCurrent) 2.dp else 1.dp,
                                color = if (isCurrent) CyanPrimary else CardBorder,
                                shape = CircleShape
                            )
                    ) {
                        if (isCompleted) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Completed step ${step.number}",
                                tint = CyanPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Text(
                                text = "${step.number}",
                                color = contentColor,
                                fontSize = 13.sp,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = step.shortTitle,
                        color = if (isCurrent) TextPrimary else if (isCompleted) TextSecondary else TextMuted,
                        fontSize = 10.sp,
                        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal
                    )
                }

                // Connector line between steps
                if (index < steps.size - 1) {
                    val lineProgress = when {
                        currentStep > step.number -> 1f
                        currentStep == step.number -> 0.5f
                        else -> 0f
                    }
                    val animatedProgress by animateFloatAsState(targetValue = lineProgress, label = "lineProgress")

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(2.dp)
                            .padding(horizontal = 4.dp)
                            .clip(RoundedCornerShape(1.dp))
                            .background(DarkSurfaceVariant)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animatedProgress)
                                .height(2.dp)
                                .background(CyanPrimary)
                        )
                    }
                }
            }
        }
    }
}
