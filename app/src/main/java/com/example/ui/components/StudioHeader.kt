package com.example.ui.components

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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkSurfaceVariant
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletSecondary
import com.example.ui.viewmodel.AppScreen

@Composable
fun StudioHeader(
    currentScreen: AppScreen,
    savedProjectCount: Int,
    onScreenChange: (AppScreen) -> Unit,
    onResetFlow: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(DarkSurface)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // App Branding
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(CyanPrimary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.MovieCreation,
                        contentDescription = "AI Animation Studio Logo",
                        tint = Color.Black,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "AI Animation Studio",
                            color = TextPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(CyanContainer)
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "PRO",
                                color = CyanPrimary,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        text = "Image to Cinematic Video",
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                }
            }

            // Right Actions
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Reset / New Flow
                if (currentScreen == AppScreen.STUDIO_FLOW) {
                    IconButton(
                        onClick = onResetFlow,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("header_reset_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.RestartAlt,
                            contentDescription = "Reset flow",
                            tint = TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Gallery Button with Badge
                IconButton(
                    onClick = {
                        onScreenChange(
                            if (currentScreen == AppScreen.STUDIO_FLOW) AppScreen.PROJECTS_GALLERY else AppScreen.STUDIO_FLOW
                        )
                    },
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("header_gallery_button")
                ) {
                    if (savedProjectCount > 0) {
                        BadgedBox(
                            badge = {
                                Badge(containerColor = CyanPrimary, contentColor = Color.Black) {
                                    Text(text = "$savedProjectCount", fontSize = 10.sp)
                                }
                            }
                        ) {
                            Icon(
                                imageVector = if (currentScreen == AppScreen.STUDIO_FLOW) Icons.Default.FolderSpecial else Icons.Default.AutoAwesome,
                                contentDescription = "Toggle Gallery",
                                tint = if (currentScreen == AppScreen.PROJECTS_GALLERY) CyanPrimary else TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else {
                        Icon(
                            imageVector = if (currentScreen == AppScreen.STUDIO_FLOW) Icons.Default.FolderSpecial else Icons.Default.AutoAwesome,
                            contentDescription = "Toggle Gallery",
                            tint = if (currentScreen == AppScreen.PROJECTS_GALLERY) CyanPrimary else TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
