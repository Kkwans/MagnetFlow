package com.magnetflow.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.magnetflow.core.database.entity.VfsNodeEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface VfsNodeDao {
    @Query(
        "SELECT * FROM vfs_nodes " +
            "WHERE (:parentId IS NULL AND parentId IS NULL) OR parentId = :parentId " +
            "ORDER BY isFolder DESC, name COLLATE NOCASE ASC",
    )
    fun observeChildren(parentId: Long?): Flow<List<VfsNodeEntity>>

    @Query("SELECT * FROM vfs_nodes ORDER BY isFolder DESC, name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<VfsNodeEntity>>

    @Query("SELECT * FROM vfs_nodes WHERE isFolder = 1 ORDER BY name COLLATE NOCASE ASC")
    fun observeAllFolders(): Flow<List<VfsNodeEntity>>

    @Query("SELECT * FROM vfs_nodes WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): VfsNodeEntity?

    @Query("SELECT COUNT(*) FROM vfs_nodes")
    suspend fun countAll(): Int

    @Query("SELECT COUNT(*) FROM vfs_nodes WHERE parentId = :folderId")
    suspend fun countChildren(folderId: Long): Int

    @Query(
        "SELECT * FROM vfs_nodes " +
            "WHERE isFolder = 1 AND ((:parentId IS NULL AND parentId IS NULL) OR parentId = :parentId) " +
            "AND name = :name LIMIT 1",
    )
    suspend fun findFolderByName(parentId: Long?, name: String): VfsNodeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(node: VfsNodeEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(nodes: List<VfsNodeEntity>): List<Long>

    @Query("UPDATE vfs_nodes SET name = :newName, updatedAt = :updatedAt WHERE id = :id")
    suspend fun rename(id: Long, newName: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE vfs_nodes SET parentId = :newParentId, updatedAt = :updatedAt WHERE id = :id")
    suspend fun move(id: Long, newParentId: Long?, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM vfs_nodes WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM vfs_nodes WHERE parentId = :parentId")
    suspend fun deleteByParent(parentId: Long)

    @Query("SELECT * FROM vfs_nodes WHERE parentId = :parentId")
    suspend fun getChildrenSync(parentId: Long): List<VfsNodeEntity>

    @Query("DELETE FROM vfs_nodes WHERE infoHash = :infoHash")
    suspend fun deleteByInfoHash(infoHash: String)
}
