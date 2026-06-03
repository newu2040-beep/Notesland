package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "notes")
data class Note(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val content: String,
    val category: String = "All", // E.g., All, Personal, Work, Ideas, Trash
    val lastModified: Long = System.currentTimeMillis(),
    val isLocked: Boolean = false, // Secured with local biometric lock
    val isSynced: Boolean = false, // Synced to cloud
    val imageUri: String? = null, // Uploaded image path
    val voiceUri: String? = null, // Voice attachment
    val videoUri: String? = null, // Video attachment
    val checklistJson: String? = null // Serialized JSON of task checkpoints [checked, title]
)
