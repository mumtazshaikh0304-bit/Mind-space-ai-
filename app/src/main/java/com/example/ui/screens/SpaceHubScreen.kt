package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.APP_BRAND_NAME
import com.example.data.UserProfile
import com.example.ui.StudioModule
import com.example.ui.components.VerifiedBlueTick
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentIndigo
import com.example.ui.theme.AccentOrange
import com.example.ui.theme.AccentRose
import com.example.ui.theme.AccentSky
import com.example.ui.theme.AccentTeal
import com.example.ui.theme.AccentViolet
import com.example.ui.theme.MindSpaceTokens
import com.example.ui.theme.VoiceEmeraldGlow

private data class ModuleTile(
    val module: StudioModule,
    val icon: ImageVector,
    val tint: Color
)

/**
 * Clean 2-column Space Hub matching Screen 3 of the user's layout reference.
 */
@Composable
fun SpaceHubScreen(
    profile: UserProfile?,
    onOpenDrawer: () -> Unit,
    onSelectModule: (StudioModule) -> Unit
) {
    val modules = listOf(
        ModuleTile(StudioModule.LIVE_CAMERA, Icons.Rounded.PhotoCamera, VoiceEmeraldGlow),
        ModuleTile(StudioModule.PERSONAS, Icons.Rounded.SmartToy, AccentViolet),
        ModuleTile(StudioModule.IMAGE, Icons.Rounded.Image, AccentCyan),
        ModuleTile(StudioModule.CODING, Icons.Rounded.Code, AccentIndigo),
        ModuleTile(StudioModule.VIDEO, Icons.Rounded.VideoLibrary, AccentRose),
        ModuleTile(StudioModule.STUDY, Icons.Rounded.School, AccentViolet),
        ModuleTile(StudioModule.WRITING, Icons.Rounded.EditNote, AccentOrange),
        ModuleTile(StudioModule.RESEARCH, Icons.Rounded.Public, AccentTeal),
        ModuleTile(StudioModule.DOCS, Icons.Rounded.Description, AccentAmber),
        ModuleTile(StudioModule.TOOLS, Icons.Rounded.Calculate, AccentEmerald),
        ModuleTile(StudioModule.MEMORY, Icons.Rounded.Psychology, AccentSky),
        ModuleTile(StudioModule.PROFILE, Icons.Rounded.Person, MindSpaceTokens.colors.verifiedBadge)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Minimal header matching Screen 3 reference
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.border(1.dp, MindSpaceTokens.colors.subtleBorder, CircleShape)
            ) {
                IconButton(onClick = onOpenDrawer) {
                    Icon(Icons.Rounded.Menu, contentDescription = "Open menu")
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = APP_BRAND_NAME,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.width(6.dp))
                VerifiedBlueTick(size = 18.dp)
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.border(1.dp, MindSpaceTokens.colors.subtleBorder, CircleShape)
            ) {
                IconButton(
                    onClick = { onSelectModule(StudioModule.PROFILE) },
                    modifier = Modifier.testTag("space_profile_button")
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Open Profile & Settings")
                }
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item(span = { GridItemSpan(2) }) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "Tap any AI studio module to launch instantly — all tools included free.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (profile != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = profile.displayName.ifBlank { "Verified Member" },
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            if (profile.verifiedBadge) {
                                Spacer(modifier = Modifier.width(4.dp))
                                VerifiedBlueTick(size = 14.dp)
                            }
                        }
                    }
                }
            }

            items(modules, key = { it.module.name }) { tile ->
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(116.dp)
                        .border(
                            1.dp,
                            MindSpaceTokens.colors.subtleBorder,
                            RoundedCornerShape(22.dp)
                        )
                        .clickable { onSelectModule(tile.module) }
                        .testTag("studio_card_${tile.module.name.lowercase()}")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = tile.module.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(tile.tint.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = tile.icon,
                                    contentDescription = tile.module.title,
                                    tint = tile.tint,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Text(
                                text = "Open",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
