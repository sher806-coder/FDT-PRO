package com.example.firebase

import android.content.Context
import com.example.R
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.persistentCacheSettings

object FirestoreProvider {
    private const val OFFLINE_CACHE_SIZE_BYTES = 100L * 1024L * 1024L // 100 MB disk cache

    @Volatile
    private var configured = false

    fun getInstance(context: Context): FirebaseFirestore {
        val dbId = context.applicationContext.getString(R.string.firestore_database_id)
        val db = FirebaseFirestore.getInstance(dbId)
        if (!configured) {
            synchronized(this) {
                if (!configured) {
                    runCatching {
                        val settings = firestoreSettings {
                            setLocalCacheSettings(
                                persistentCacheSettings {
                                    setSizeBytes(OFFLINE_CACHE_SIZE_BYTES)
                                }
                            )
                        }
                        db.firestoreSettings = settings
                    }
                    configured = true
                }
            }
        }
        return db
    }
}
