package com.example

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.example.data.security.ExternalNetworkPolicy
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings

class TaraqqubApplication : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        if (FirebaseApp.getApps(this).any { it.name == FirebaseApp.DEFAULT_APP_NAME }) {
            installAppCheckProvider()
            com.google.firebase.auth.FirebaseAuth.getInstance().addAuthStateListener { auth ->
                com.example.background.LiveSessionHolder.reconcile(auth.currentUser?.uid)
            }
            val db = FirebaseFirestore.getInstance(getString(R.string.firestore_database_id))
            db.firestoreSettings = FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
                .build()
        }
    }
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .okHttpClient { ExternalNetworkPolicy.clientBuilder().build() }
        .build()
}
