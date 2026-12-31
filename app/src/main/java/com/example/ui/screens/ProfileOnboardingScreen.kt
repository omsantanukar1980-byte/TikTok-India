package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.i18n.AppLanguage
import com.example.i18n.LocalAppStrings
import com.example.model.AccountType
import com.example.model.PrivacyMode
import com.example.model.PublicProfile
import com.example.ui.components.CreatorAvatar
import com.example.ui.components.LanguageSelectorChip
import com.example.ui.theme.PulseVoidBlack

@Composable
fun ProfileEditorScreen(
    initialProfile: PublicProfile?,
    suggestedDisplayName: String,
    suggestedAvatarUrl: String?,
    currentLanguage: AppLanguage,
    reducedMotion: Boolean,
    isLoading: Boolean,
    errorMessage: String?,
    isOnboarding: Boolean,
    onLanguageSelected: (AppLanguage) -> Unit,
    onReducedMotionChanged: (Boolean) -> Unit,
    onSave: (
        username: String,
        displayName: String,
        bio: String,
        avatarUrl: String?,
        privacyMode: PrivacyMode,
        accountType: AccountType,
        businessCategory: String?,
        businessWebsite: String?
    ) -> Unit,
    onCancel: (() -> Unit)? = null,
    onSignOut: (() -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    if (!isOnboarding && onCancel != null) {
        BackHandler(onBack = onCancel)
    }
    var username by remember(initialProfile) {
        mutableStateOf(
            initialProfile?.username ?: suggestedDisplayName
                .lowercase()
                .replace(Regex("[^a-z0-9_]"), "")
                .take(18)
                .ifBlank { "creator_${(1000..9999).random()}" }
        )
    }
    var displayName by remember(initialProfile) {
        mutableStateOf(initialProfile?.displayName ?: suggestedDisplayName.ifBlank { "Creator" })
    }
    var bio by remember(initialProfile) { mutableStateOf(initialProfile?.bio.orEmpty()) }
    var avatarUrl by remember(initialProfile) {
        mutableStateOf(initialProfile?.avatarUrl ?: suggestedAvatarUrl.orEmpty())
    }
    var isPrivateAccount by remember(initialProfile) {
        mutableStateOf(initialProfile?.privacyMode == PrivacyMode.PRIVATE.wireValue)
    }
    var isBusinessAccount by remember(initialProfile) {
        mutableStateOf(initialProfile?.isBusinessAccount == true)
    }
    var businessCategory by remember(initialProfile) {
        mutableStateOf(initialProfile?.businessCategory.orEmpty())
    }
    var businessWebsite by remember(initialProfile) {
        mutableStateOf(initialProfile?.businessWebsite.orEmpty())
    }

    val usernameValid = username.trim().lowercase().matches(Regex("^[a-z0-9_]{3,24}$"))
    val displayValid = displayName.trim().length in 1..50

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PulseVoidBlack)
            .safeDrawingPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isOnboarding) strings.completeProfileTitle else strings.editProfile,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                    LanguageSelectorChip(currentLanguage = currentLanguage, onLanguageSelected = onLanguageSelected)
                }

                if (isOnboarding) {
                    Text(strings.completeProfileSubtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    CreatorAvatar(displayName = displayName.ifBlank { "T" }, avatarUrl = avatarUrl.takeIf { it.isNotBlank() }, size = 64.dp)
                    OutlinedTextField(
                        value = avatarUrl,
                        onValueChange = { if (it.length <= 500) avatarUrl = it },
                        label = { Text(strings.avatarUrlLabel) },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("profile_avatar_input")
                    )
                }

                OutlinedTextField(
                    value = username,
                    onValueChange = { next ->
                        val cleaned = next.lowercase().filter { it in 'a'..'z' || it in '0'..'9' || it == '_' }
                        if (cleaned.length <= 24) username = cleaned
                    },
                    label = { Text(strings.usernameLabel) },
                    supportingText = { Text(strings.usernameRuleHint) },
                    isError = username.isNotEmpty() && !usernameValid,
                    prefix = { Text("@") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("profile_username_input")
                )

                OutlinedTextField(
                    value = displayName,
                    onValueChange = { if (it.length <= 50) displayName = it },
                    label = { Text(strings.displayNameLabel) },
                    isError = displayName.isNotEmpty() && !displayValid,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("profile_display_name_input")
                )

                OutlinedTextField(
                    value = bio,
                    onValueChange = { if (it.length <= 200) bio = it },
                    label = { Text(strings.bioLabel) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("profile_bio_input")
                )

                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(16.dp)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(strings.privateAccountLabel, style = MaterialTheme.typography.titleSmall)
                                Text(strings.privateAccountDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = isPrivateAccount, onCheckedChange = { isPrivateAccount = it }, modifier = Modifier.testTag("profile_privacy_switch"))
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(strings.businessAccountToggle, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            Switch(checked = isBusinessAccount, onCheckedChange = { isBusinessAccount = it }, modifier = Modifier.testTag("profile_business_switch"))
                        }

                        if (isBusinessAccount) {
                            OutlinedTextField(
                                value = businessCategory,
                                onValueChange = { if (it.length <= 48) businessCategory = it },
                                label = { Text(strings.businessCategoryLabel) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = businessWebsite,
                                onValueChange = { if (it.length <= 300) businessWebsite = it },
                                label = { Text(strings.businessWebsiteLabel) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(strings.reducedMotionLabel, style = MaterialTheme.typography.titleSmall)
                                Text(strings.reducedMotionDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = reducedMotion, onCheckedChange = onReducedMotionChanged, modifier = Modifier.testTag("reduced_motion_switch"))
                        }
                    }
                }

                if (errorMessage != null) {
                    val displayError = if (errorMessage == "USERNAME_TAKEN") strings.usernameTaken else errorMessage
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer), shape = RoundedCornerShape(12.dp)) {
                        Text(displayError, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(12.dp))
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (onCancel != null) {
                        OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f).heightIn(min = 50.dp)) {
                            Text(strings.cancel)
                        }
                    }
                    Button(
                        onClick = {
                            onSave(
                                username,
                                displayName,
                                bio,
                                avatarUrl.takeIf { it.isNotBlank() },
                                if (isPrivateAccount) PrivacyMode.PRIVATE else PrivacyMode.PUBLIC,
                                if (isBusinessAccount) AccountType.BUSINESS else AccountType.CREATOR,
                                businessCategory.takeIf { isBusinessAccount && it.isNotBlank() },
                                businessWebsite.takeIf { isBusinessAccount && it.isNotBlank() }
                            )
                        },
                        enabled = !isLoading && usernameValid && displayValid,
                        modifier = Modifier.weight(1f).heightIn(min = 50.dp).testTag("save_profile_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Text(strings.saveProfile)
                        }
                    }
                }

                if (onSignOut != null) {
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("onboarding_sign_out_button")) {
                        Text(strings.signOut)
                    }
                }
            }
        }
    }
}
