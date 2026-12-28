package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface VirtualMachineDao {
    @Query("SELECT * FROM virtual_machines ORDER BY lastLaunchedAt DESC, createdAt DESC")
    fun observeAll(): Flow<List<VirtualMachineEntity>>

    @Query("SELECT * FROM virtual_machines WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<VirtualMachineEntity?>

    @Query("SELECT * FROM virtual_machines WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): VirtualMachineEntity?

    @Query("SELECT COUNT(*) FROM virtual_machines")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: VirtualMachineEntity): Long

    @Update
    suspend fun update(entity: VirtualMachineEntity)

    @Delete
    suspend fun delete(entity: VirtualMachineEntity)

    @Query("UPDATE virtual_machines SET statusKey = :statusKey, lastLaunchedAt = :lastLaunchedAt WHERE id = :id")
    suspend fun updateStatus(id: Long, statusKey: String, lastLaunchedAt: Long?)

    @Query("UPDATE virtual_machines SET totalUptimeSeconds = totalUptimeSeconds + :deltaSeconds WHERE id = :id")
    suspend fun addUptime(id: Long, deltaSeconds: Long)
}

@Dao
interface VmSnapshotDao {
    @Query("SELECT * FROM vm_snapshots ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<VmSnapshotEntity>>

    @Query("SELECT * FROM vm_snapshots WHERE vmId = :vmId ORDER BY createdAt DESC")
    fun observeForVm(vmId: Long): Flow<List<VmSnapshotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(snapshot: VmSnapshotEntity): Long

    @Delete
    suspend fun delete(snapshot: VmSnapshotEntity)
}

@Dao
interface VmLogDao {
    @Query("SELECT * FROM vm_logs ORDER BY createdAt DESC LIMIT 80")
    fun observeRecent(): Flow<List<VmLogEntity>>

    @Insert
    suspend fun insert(log: VmLogEntity)

    @Query("DELETE FROM vm_logs")
    suspend fun clearAll()
}
