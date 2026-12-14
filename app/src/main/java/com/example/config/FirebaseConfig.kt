package com.example.config

import android.content.Context
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings

object FirebaseConfig {
    const val ADMIN_EMAIL = "jeetmusic225@gmail.com"
    const val APP_VERSION = "1.1.0"
    const val APP_NAME = "Sakinah"
    const val APP_SUBTITLE = "Quran, Ambient Focus & Reflections"

    fun getFirestoreInstance(context: Context): FirebaseFirestore {
        val appCtx = context.applicationContext
        try {
            if (FirebaseApp.getApps(appCtx).isEmpty()) {
                FirebaseApp.initializeApp(appCtx)
            }
        } catch (_: Throwable) {
        }
        val databaseId = appCtx.getString(R.string.firestore_database_id)
        val db = FirebaseFirestore.getInstance(databaseId)
        try {
            val settings = FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(
                    PersistentCacheSettings.newBuilder().build()
                )
                .build()
            db.firestoreSettings = settings
        } catch (_: Exception) {
            // Firestore instance already started with settings; safe to ignore
        }
        return db
    }
}
