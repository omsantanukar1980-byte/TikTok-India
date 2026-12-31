package com.example.core

import android.content.Context
import com.example.R
import com.example.ai.TikTokAiService
import com.example.data.InboxRepository
import com.example.data.LiveAndPromoteRepository
import com.example.data.UserRepository
import com.example.data.VideoEngagementRepository
import com.example.data.VideoRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.storage

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val databaseId: String = appContext.getString(R.string.firestore_database_id)
    val db: FirebaseFirestore = FirebaseFirestore.getInstance(databaseId)
    val auth: FirebaseAuth = Firebase.auth
    val storage: FirebaseStorage = Firebase.storage

    val preferencesStore = PreferencesStore(appContext)
    val userRepository = UserRepository(db, auth)
    val videoRepository = VideoRepository(db, auth, storage)
    val engagementRepository = VideoEngagementRepository(db, auth)
    val inboxRepository = InboxRepository(db, auth)
    val liveAndPromoteRepository = LiveAndPromoteRepository(db, auth)
    val tikTokAiService = TikTokAiService()
}
