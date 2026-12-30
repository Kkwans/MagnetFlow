package com.magnetflow.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "vfs_nodes",
    indices = [
        Index(value = ["parentId", "isFolder", "name"]),
        Index(value = ["infoHash"]),
    ],
)
data class VfsNodeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val parentId: Long? = null,
    val name: String,
    val isFolder: Boolean,
    val infoHash: String = "",
    val magnetUri: String = "",
    val fileIndex: Int = -1,
    val filePath: String = "",
    val sizeBytes: Long = 0L,
    val mediaCategory: String = "OTHER",
    val thumbnailUrl: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)
