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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.i18n.LocalAppStrings
import com.example.integrations.ExternalServiceHooks
import com.example.model.AccountType
import com.example.model.CreatorAnalyticsSummary
import com.example.model.PrivateUserAccount
import com.example.model.PromoteCampaignRecord
import com.example.model.PromoteGoal
import com.example.model.PromoteRegion
import com.example.model.PublicProfile
import com.example.model.VideoPrivacy
import com.example.model.VideoRecord
import com.example.model.WalletSummaryRecord
import com.example.ui.components.formatCompactCount
import com.example.ui.theme.PulseAmber
import com.example.ui.theme.PulseCoral
import com.example.ui.theme.PulseCyan
import com.example.ui.theme.PulseSuccess
import com.example.ui.theme.PulseSurfaceElevated
import com.example.ui.theme.PulseVoidBlack

@Composable
fun StudioScreen(
    myProfile: PublicProfile,
    myAccount: PrivateUserAccount?,
    myVideos: List<VideoRecord>,
    analytics: CreatorAnalyticsSummary,
    campaigns: List<PromoteCampaignRecord>,
    wallet: WalletSummaryRecord?,
    onBack: () -> Unit,
    onOpenVideo: (VideoRecord) -> Unit,
    onLaunchFreePromote: (VideoRecord, PromoteGoal, PromoteRegion, Long) -> Unit,
    onToggleCampaignStatus: (PromoteCampaignRecord) -> Unit,
    onSaveBusinessSettings: (AccountType, String, String) -> Unit,
    onSavePayoutSettings: (String, String) -> Unit
) {
    BackHandler(onBack = onBack)
    val strings = LocalAppStrings.current
    var selectedTab by remember { mutableIntStateOf(0) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PulseVoidBlack)
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("studio_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.back)
                }
                Text(
                    text = strings.studioTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            PrimaryTabRow(selectedTabIndex = selectedTab, containerColor = Color.Transparent) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text(strings.analyticsTab) }, modifier = Modifier.testTag("studio_tab_analytics"))
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text(strings.promoteTab) }, modifier = Modifier.testTag("studio_tab_promote"))
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text(strings.businessTab) }, modifier = Modifier.testTag("studio_tab_business"))
                Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text(strings.payoutTab) }, modifier = Modifier.testTag("studio_tab_payout"))
            }

            Spacer(Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (selectedTab) {
                    0 -> AnalyticsTabContent(analytics = analytics, onOpenVideo = onOpenVideo)
                    1 -> FreePromoteTabContent(
                        myVideos = myVideos,
                        campaigns = campaigns,
                        onLaunch = onLaunchFreePromote,
                        onToggleCampaignStatus = onToggleCampaignStatus
                    )
                    2 -> BusinessTabContent(
                        myProfile = myProfile,
                        onSave = onSaveBusinessSettings
                    )
                    3 -> MonetizeAndHooksTabContent(
                        myAccount = myAccount,
                        wallet = wallet,
                        onSavePayout = onSavePayoutSettings
                    )
                }
                Spacer(Modifier.height(80.dp))
            }
        }
    }
}

@Composable
private fun AnalyticsTabContent(
    analytics: CreatorAnalyticsSummary,
    onOpenVideo: (VideoRecord) -> Unit
) {
    val strings = LocalAppStrings.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MetricCard(strings.totalViewsStat, formatCompactCount(analytics.totalViews), PulseCyan, Modifier.weight(1f))
        MetricCard(strings.avgCompletionStat, "${analytics.averageCompletionPct}%", PulseCoral, Modifier.weight(1f))
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        val watchMinutes = (analytics.totalWatchTimeMs / 60_000L)
        MetricCard(strings.totalWatchTimeStat, "${watchMinutes}m", PulseSuccess, Modifier.weight(1f))
        MetricCard(strings.totalReplaysStat, formatCompactCount(analytics.totalReplays), PulseAmber, Modifier.weight(1f))
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = PulseSurfaceElevated),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Posts: ${analytics.totalPosts} • Likes: ${formatCompactCount(analytics.totalLikes)} • Comments: ${formatCompactCount(analytics.totalComments)} • Saves: ${formatCompactCount(analytics.totalSaves)}",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = "Active Free ₹0 Promote Campaigns: ${analytics.activePromotedPosts}",
                style = MaterialTheme.typography.labelLarge,
                color = PulseSuccess
            )
        }
    }
    analytics.topPost?.let { top ->
        Card(
            onClick = { onOpenVideo(top) },
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Top Performing Post", style = MaterialTheme.typography.labelMedium, color = PulseCyan)
                Text(top.caption.ifBlank { top.soundTitle }, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                Text(
                    "${formatCompactCount(top.viewsCount)} views • ${formatCompactCount(top.likesCount)} likes • ${top.avgCompletionPct}% retention",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun FreePromoteTabContent(
    myVideos: List<VideoRecord>,
    campaigns: List<PromoteCampaignRecord>,
    onLaunch: (VideoRecord, PromoteGoal, PromoteRegion, Long) -> Unit,
    onToggleCampaignStatus: (PromoteCampaignRecord) -> Unit
) {
    val strings = LocalAppStrings.current
    val publicPosts = remember(myVideos) { myVideos.filter { it.privacy == VideoPrivacy.PUBLIC.wireValue } }
    var selectedVideo by remember(publicPosts) { mutableStateOf(publicPosts.firstOrNull()) }
    var goal by remember { mutableStateOf(PromoteGoal.MORE_VIEWS) }
    var region by remember { mutableStateOf(PromoteRegion.INDIA) }
    var durationSlider by remember { mutableFloatStateOf(7f) }

    Card(
        colors = CardDefaults.cardColors(containerColor = PulseSuccess.copy(alpha = 0.14f)),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Campaign, contentDescription = null, tint = PulseSuccess)
                Text(strings.launchFreePromoteTitle, style = MaterialTheme.typography.titleMedium, color = PulseSuccess, fontWeight = FontWeight.Bold)
            }
            Text(strings.promoteFreeGuarantee, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
        }
    }

    if (publicPosts.isEmpty()) {
        Text("Publish at least one Public post to promote it for ₹0.", color = MaterialTheme.colorScheme.onSurfaceVariant)
    } else {
        Text("Select Public Post", style = MaterialTheme.typography.titleSmall)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(publicPosts, key = { it.id }) { post ->
                FilterChip(
                    selected = selectedVideo?.id == post.id,
                    onClick = { selectedVideo = post },
                    label = { Text(post.caption.ifBlank { post.id }.take(22), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }
        }

        Text("Goal & Region", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PromoteGoal.entries.forEach { g ->
                FilterChip(
                    selected = goal == g,
                    onClick = { goal = g },
                    label = { Text(g.wireValue.replace('_', ' ')) }
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PromoteRegion.entries.forEach { r ->
                FilterChip(
                    selected = region == r,
                    onClick = { region = r },
                    label = { Text(r.name) }
                )
            }
        }
        Text("Duration: ${durationSlider.toInt()} days (Cost: ₹0 INR)", style = MaterialTheme.typography.labelLarge, color = PulseCyan)
        Slider(
            value = durationSlider,
            onValueChange = { durationSlider = it },
            valueRange = 1f..30f
        )

        Button(
            onClick = {
                selectedVideo?.let { target ->
                    onLaunch(target, goal, region, durationSlider.toLong().coerceIn(1L, 30L))
                }
            },
            enabled = selectedVideo != null,
            colors = ButtonDefaults.buttonColors(containerColor = PulseCoral),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("launch_free_promote_button")
        ) {
            Text(strings.launchFreePromoteCta)
        }
    }

    if (campaigns.isNotEmpty()) {
        Text("Your ₹0 Promote Campaigns", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        campaigns.forEach { camp ->
            Card(
                colors = CardDefaults.cardColors(containerColor = PulseSurfaceElevated),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(camp.videoCaption?.ifBlank { camp.videoId } ?: camp.videoId, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                        Text("${camp.goal} • ${camp.audienceRegion.uppercase()} • ₹${camp.budgetInr} (${camp.status})", style = MaterialTheme.typography.bodySmall, color = PulseCyan)
                    }
                    OutlinedButton(onClick = { onToggleCampaignStatus(camp) }) {
                        Text(if (camp.status == "active") "Pause" else "Resume")
                    }
                }
            }
        }
    }
}

@Composable
private fun BusinessTabContent(
    myProfile: PublicProfile,
    onSave: (AccountType, String, String) -> Unit
) {
    val strings = LocalAppStrings.current
    var isBusiness by remember(myProfile) { mutableStateOf(myProfile.isBusinessAccount) }
    var category by remember(myProfile) { mutableStateOf(myProfile.businessCategory.orEmpty()) }
    var website by remember(myProfile) { mutableStateOf(myProfile.businessWebsite.orEmpty()) }

    Card(
        colors = CardDefaults.cardColors(containerColor = PulseSurfaceElevated),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(strings.businessAccountToggle, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Switch(
                    checked = isBusiness,
                    onCheckedChange = { isBusiness = it },
                    modifier = Modifier.testTag("business_account_switch")
                )
            }
            OutlinedTextField(
                value = category,
                onValueChange = { if (it.length <= 48) category = it },
                label = { Text(strings.businessCategoryLabel) },
                placeholder = { Text("D2C Brand, Cafe, EdTech, Creator Agency") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = website,
                onValueChange = { if (it.length <= 300) website = it },
                label = { Text(strings.businessWebsiteLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    onSave(
                        if (isBusiness) AccountType.BUSINESS else AccountType.CREATOR,
                        category,
                        website
                    )
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Text(strings.saveBusinessSettings)
            }
        }
    }
}

@Composable
private fun MonetizeAndHooksTabContent(
    myAccount: PrivateUserAccount?,
    wallet: WalletSummaryRecord?,
    onSavePayout: (String, String) -> Unit
) {
    val strings = LocalAppStrings.current
    var provider by remember(myAccount) { mutableStateOf(myAccount?.payoutProvider ?: "none") }
    var handle by remember(myAccount) { mutableStateOf(myAccount?.payoutHandle.orEmpty()) }
    val hooks = remember { ExternalServiceHooks.inspectAll() }

    Card(
        colors = CardDefaults.cardColors(containerColor = PulseSurfaceElevated),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(strings.payoutSetupTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                text = "Coins Balance: ${wallet?.coinsBalance ?: 500L} • Earned from LIVE Gifts: ${wallet?.totalCoinsEarned ?: 0L}",
                style = MaterialTheme.typography.bodySmall,
                color = PulseAmber
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("none", "razorpay", "stripe").forEach { p ->
                    FilterChip(
                        selected = provider == p,
                        onClick = { provider = p },
                        label = { Text(p.uppercase()) }
                    )
                }
            }
            OutlinedTextField(
                value = handle,
                onValueChange = { if (it.length <= 120) handle = it },
                label = { Text(strings.payoutHandleHint) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = { onSavePayout(provider, handle) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Text(strings.savePayoutSettings)
            }
        }
    }

    Text("Platform Infrastructure & External Hooks", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    hooks.forEach { item ->
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = if (item.isConfigured) Icons.Default.CheckCircle else Icons.Default.Info,
                    contentDescription = null,
                    tint = if (item.isConfigured) PulseSuccess else PulseAmber,
                    modifier = Modifier.size(20.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(item.title, style = MaterialTheme.typography.titleSmall)
                    Text(item.fallbackBehavior, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun MetricCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = PulseSurfaceElevated),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = accent)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
