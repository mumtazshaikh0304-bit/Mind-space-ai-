package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AiModelMode
import com.example.data.FileShareUtils
import com.example.data.MEMORY_CATEGORIES
import com.example.data.ReleaseCheckResult
import com.example.data.SUPPORTED_LANGUAGES
import com.example.data.UserMemory
import com.example.data.UserProfile
import com.example.ui.components.CreatorIdentityCard
import com.example.ui.components.VerifiedBlueTick
import com.example.ui.theme.BrandTeal
import com.example.ui.theme.MindSpaceTokens
import kotlinx.coroutines.launch

@Composable
fun MemoryScreen(
    memories: List<UserMemory>,
    onAddMemory: (String, String) -> Unit,
    onDeleteMemory: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var content by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Preference") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        StudioScaffoldHeader("Personal AI Memory", "Facts Mind Space Ai always remembers", onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StudioChipRow(
                items = MEMORY_CATEGORIES,
                selected = category,
                onSelect = { category = it }
            )
            OutlinedTextField(
                value = content,
                onValueChange = { content = it },
                label = { Text("Add something to remember") },
                placeholder = { Text("e.g. I prefer concise answers in Roman Urdu") },
                minLines = 2,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("memory_input_field")
            )
            Button(
                onClick = {
                    if (content.isNotBlank()) {
                        onAddMemory(content, category)
                        content = ""
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_memory_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Save to Memory")
            }

            if (memories.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Psychology,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                        Text("No memories saved yet", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Save preferences, study goals, or language style so your assistant personalizes every answer.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                memories.forEach { memory ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MindSpaceTokens.colors.subtleBorder, RoundedCornerShape(18.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = memory.category,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = memory.content,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            IconButton(onClick = { onDeleteMemory(memory.id) }) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete memory",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileScreen(
    profile: UserProfile,
    darkTheme: Boolean,
    onSaveProfile: (String, String, String, String, AiModelMode, Boolean, String) -> Unit,
    onToggleTheme: (Boolean) -> Unit,
    onExportBackup: (() -> String)? = null,
    onImportBackup: ((String) -> Result<String>)? = null,
    onTestConnection: (suspend () -> String)? = null,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var displayName by remember(profile.displayName) { mutableStateOf(profile.displayName) }
    var email by remember(profile.email) { mutableStateOf(profile.email) }
    var bio by remember(profile.bio) { mutableStateOf(profile.bio) }
    var customInstructions by remember(profile.customInstructions) { mutableStateOf(profile.customInstructions) }
    var language by remember(profile.preferredLanguage) { mutableStateOf(profile.preferredLanguage) }
    var model by remember(profile.preferredModel) { mutableStateOf(AiModelMode.fromId(profile.preferredModel)) }

    var checkingUpdate by remember { mutableStateOf(false) }
    var latestRelease by remember { mutableStateOf<ReleaseCheckResult?>(null) }
    var updateError by remember { mutableStateOf<String?>(null) }
    var testingConnection by remember { mutableStateOf(false) }
    var connectionReport by remember { mutableStateOf<String?>(null) }

    val restorePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && onImportBackup != null) {
            scope.launch {
                val read = FileShareUtils.readTextFromUri(context, uri)
                val msg = read.fold(
                    onSuccess = { json -> onImportBackup(json).getOrElse { it.localizedMessage ?: "Restore failed" } },
                    onFailure = { it.localizedMessage ?: "Could not read file" }
                )
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        StudioScaffoldHeader("Verified Profile", "Official Blue Tick • All Features Free", onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Verified Profile Card with Canva-style Blue Tick next to name & email
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        MindSpaceTokens.colors.verifiedBadge.copy(alpha = 0.35f),
                        RoundedCornerShape(24.dp)
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(CircleShape)
                            .background(BrandTeal)
                            .border(3.dp, MindSpaceTokens.colors.verifiedBadge, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = displayName.firstOrNull()?.uppercase() ?: "M",
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = displayName.ifBlank { "Mind Space Member" },
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        VerifiedBlueTick(size = 21.dp)
                    }
                    if (email.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = email,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            VerifiedBlueTick(size = 15.dp)
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MindSpaceTokens.colors.verifiedBadge.copy(alpha = 0.14f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            VerifiedBlueTick(size = 14.dp)
                            Text(
                                text = "Official Verified Profile • Free Forever",
                                style = MaterialTheme.typography.labelSmall,
                                color = MindSpaceTokens.colors.verifiedBadge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Edit Profile Form
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MindSpaceTokens.colors.subtleBorder, RoundedCornerShape(22.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Profile & Preferences", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("Your Name") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email (optional, gets blue tick)") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = bio,
                        onValueChange = { bio = it },
                        label = { Text("Bio") },
                        maxLines = 2,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = customInstructions,
                        onValueChange = { customInstructions = it },
                        label = { Text("Custom AI Instructions (applies to every chat)") },
                        placeholder = { Text("e.g. Always reply concisely with bullet points & practical examples.") },
                        minLines = 3,
                        maxLines = 5,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_instructions_field")
                    )
                    Text("Preferred Language", style = MaterialTheme.typography.labelLarge)
                    StudioChipRow(
                        items = SUPPORTED_LANGUAGES,
                        selected = language,
                        onSelect = { language = it }
                    )
                    Text("Default AI Model", style = MaterialTheme.typography.labelLarge)
                    StudioChipRow(
                        items = AiModelMode.entries.map { it.label },
                        selected = model.label,
                        onSelect = { lbl -> model = AiModelMode.entries.first { it.label == lbl } }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.DarkMode, contentDescription = null)
                            Text("Dark Theme", style = MaterialTheme.typography.bodyLarge)
                        }
                        Switch(checked = darkTheme, onCheckedChange = onToggleTheme)
                    }
                    Button(
                        onClick = { onSaveProfile(displayName, email, bio, language, model, darkTheme, customInstructions) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_profile_button")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save Verified Profile")
                    }
                }
            }

            // Portable Backup & Restore (no login required!)
            if (onExportBackup != null && onImportBackup != null) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MindSpaceTokens.colors.subtleBorder, RoundedCornerShape(22.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Backup & Restore (No Login Needed)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Save all chats, memories, and profile as a JSON file in Downloads so you can restore them on any phone or after reinstalling.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        val json = onExportBackup()
                                        val res = FileShareUtils.saveTextToDownloads(
                                            context = context,
                                            fileName = "MindSpaceAi_Backup_${System.currentTimeMillis()}.json",
                                            mimeType = "application/json",
                                            content = json
                                        )
                                        Toast.makeText(
                                            context,
                                            res.map { "Saved: $it" }.getOrElse { "Backup failed: ${it.localizedMessage}" },
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                },
                                modifier = Modifier.weight(1f).testTag("export_backup_button")
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Export")
                            }
                            OutlinedButton(
                                onClick = { restorePicker.launch(arrayOf("application/json", "text/plain", "*/*")) },
                                modifier = Modifier.weight(1f).testTag("import_backup_button")
                            ) {
                                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Restore")
                            }
                        }
                    }
                }
            }

            // Live AI & App Check Token Diagnostics
            if (onTestConnection != null) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MindSpaceTokens.colors.subtleBorder, RoundedCornerShape(22.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("AI & Token Health Check", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Test Firebase App Check token refresh and live Gemini response directly on this phone.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    testingConnection = true
                                    connectionReport = null
                                    connectionReport = onTestConnection()
                                    testingConnection = false
                                }
                            },
                            enabled = !testingConnection,
                            modifier = Modifier.fillMaxWidth().testTag("test_connection_button")
                        ) {
                            if (testingConnection) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Testing token & AI...")
                            } else {
                                Text("Test AI & Refresh Token")
                            }
                        }
                        connectionReport?.let { report ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (report.startsWith("Connected OK")) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                } else {
                                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = report,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (report.startsWith("Connected OK")) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    },
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }
            }

            // In-App GitHub Release Update Checker
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MindSpaceTokens.colors.subtleBorder, RoundedCornerShape(22.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("App Updates", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Check GitHub Releases for the newest Mind Space Ai APK.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                checkingUpdate = true
                                updateError = null
                                val res = FileShareUtils.fetchLatestReleaseInfo()
                                res.onSuccess { latestRelease = it }
                                    .onFailure { updateError = it.localizedMessage ?: "Unable to check updates." }
                                checkingUpdate = false
                            }
                        },
                        enabled = !checkingUpdate,
                        modifier = Modifier.fillMaxWidth().testTag("check_updates_button")
                    ) {
                        if (checkingUpdate) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (checkingUpdate) "Checking..." else "Check for Latest APK")
                    }
                    latestRelease?.let { rel ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Latest Release: ${rel.tagName}" + if (rel.publishedAt.isNotBlank()) " • ${rel.publishedAt}" else "",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Button(
                                    onClick = { FileShareUtils.openUrl(context, rel.downloadUrl) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Download Latest APK")
                                }
                            }
                        }
                    }
                    updateError?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            // Official Creator Showcase
            Text(
                text = "About Mind Space Ai Creator",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp)
            )
            CreatorIdentityCard()
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
