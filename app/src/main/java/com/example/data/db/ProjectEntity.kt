package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "daw_projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val genre: String,
    val bpm: Int,
    val jsonData: String,
    val updatedAt: Long,
    val isAutosave: Boolean = false
)
