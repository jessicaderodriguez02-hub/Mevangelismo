package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.persistentCacheSettings

/**
 * Proveedor centralizado de la instancia nombrada de Cloud Firestore con persistencia offline.
 * Nunca utiliza la base `(default)` sin parámetro.
 */
object FirestoreProvider {
    @Volatile
    private var configured = false

    fun getDatabase(context: Context): FirebaseFirestore {
        val databaseId = context.applicationContext.getString(R.string.firestore_database_id)
        val db = FirebaseFirestore.getInstance(databaseId)
        if (!configured) {
            synchronized(this) {
                if (!configured) {
                    runCatching {
                        db.firestoreSettings = firestoreSettings {
                            setLocalCacheSettings(
                                persistentCacheSettings {
                                    // Caché local de 100 MB para soportar eventos con baja o nula señal
                                    setSizeBytes(100L * 1024L * 1024L)
                                }
                            )
                        }
                    }
                    configured = true
                }
            }
        }
        return db
    }
}
