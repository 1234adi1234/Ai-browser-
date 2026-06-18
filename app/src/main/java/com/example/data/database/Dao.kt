package com.example.data.database

import androidx.room.*
import com.example.domain.models.WorkflowRun
import com.example.domain.models.AgentStep
import kotlinx.coroutines.flow.Flow

@Dao
interface RunDao {
    @Query("SELECT * FROM workflow_runs ORDER BY timestamp DESC")
    fun getAllRuns(): Flow<List<WorkflowRun>>

    @Query("SELECT * FROM workflow_runs WHERE id = :id")
    suspend fun getRunById(id: Long): WorkflowRun?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRun(run: WorkflowRun): Long

    @Update
    suspend fun updateRun(run: WorkflowRun)

    @Query("DELETE FROM workflow_runs WHERE id = :id")
    suspend fun deleteRunById(id: Long)

    @Query("DELETE FROM workflow_runs")
    suspend fun clearRuns()
}

@Dao
interface StepDao {
    @Query("SELECT * FROM agent_steps WHERE runId = :runId ORDER BY timestamp ASC")
    fun getStepsForRun(runId: Long): Flow<List<AgentStep>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStep(step: AgentStep): Long

    @Query("DELETE FROM agent_steps WHERE runId = :runId")
    suspend fun deleteStepsByRunId(runId: Long)
}
