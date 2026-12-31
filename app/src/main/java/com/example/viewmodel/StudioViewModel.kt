package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.unwrapFirestoreThrowable
import com.example.data.LiveAndPromoteRepository
import com.example.data.UserRepository
import com.example.data.VideoRepository
import com.example.engine.RecommendationEngine
import com.example.model.AccountType
import com.example.model.CreatorAnalyticsSummary
import com.example.model.PromoteCampaignRecord
import com.example.model.PromoteGoal
import com.example.model.PromoteRegion
import com.example.model.PublicProfile
import com.example.model.VideoRecord
import com.example.model.WalletSummaryRecord
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class StudioViewModel(
    private val userRepository: UserRepository,
    private val videoRepository: VideoRepository,
    private val liveAndPromoteRepository: LiveAndPromoteRepository,
    private val currentUserId: String
) : ViewModel() {

    val myVideos: StateFlow<List<VideoRecord>> =
        videoRepository.observeMyLibraryVideos(currentUserId)
            .catch { unwrapFirestoreThrowable(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val myCampaigns: StateFlow<List<PromoteCampaignRecord>> =
        liveAndPromoteRepository.observeMyPromoteCampaigns(currentUserId)
            .catch { unwrapFirestoreThrowable(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val walletSummary: StateFlow<WalletSummaryRecord?> =
        liveAndPromoteRepository.observeWallet(currentUserId)
            .catch { unwrapFirestoreThrowable(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val analyticsSummary: StateFlow<CreatorAnalyticsSummary> =
        combine(myVideos, myCampaigns) { videos, campaigns ->
            RecommendationEngine.computeAnalytics(
                videos = videos,
                activeCampaignCount = campaigns.count { it.status == "active" }
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CreatorAnalyticsSummary())

    fun launchFreePromote(
        owner: PublicProfile,
        video: VideoRecord,
        goal: PromoteGoal,
        region: PromoteRegion,
        durationDays: Long,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            onResult(liveAndPromoteRepository.launchFreePromoteCampaign(owner, video, goal, region, durationDays))
        }
    }

    fun toggleCampaignStatus(campaign: PromoteCampaignRecord, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            onResult(liveAndPromoteRepository.toggleCampaignStatus(campaign))
        }
    }

    fun updateBusinessSettings(
        accountType: AccountType,
        category: String,
        website: String,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            onResult(userRepository.updateBusinessProfile(accountType, category, website))
        }
    }

    fun updatePayoutSettings(provider: String, handle: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            onResult(userRepository.updatePayoutHook(provider, handle))
        }
    }
}
