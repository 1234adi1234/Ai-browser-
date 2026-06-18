package com.example.data.repository

import com.example.data.database.RunDao
import com.example.data.database.StepDao
import com.example.domain.models.WorkflowRun
import com.example.domain.models.AgentStep
import kotlinx.coroutines.flow.Flow

class WorkflowRepository(
    private val runDao: RunDao,
    private val stepDao: StepDao
) {
    val allRuns: Flow<List<WorkflowRun>> = runDao.getAllRuns()

    suspend fun getRunById(id: Long): WorkflowRun? = runDao.getRunById(id)

    suspend fun insertRun(run: WorkflowRun): Long = runDao.insertRun(run)

    suspend fun updateRun(run: WorkflowRun) = runDao.updateRun(run)

    suspend fun deleteRun(runId: Long) {
        runDao.deleteRunById(runId)
        stepDao.deleteStepsByRunId(runId)
    }

    suspend fun clearAllRuns() {
        runDao.clearRuns()
    }

    fun getStepsForRun(runId: Long): Flow<List<AgentStep>> = stepDao.getStepsForRun(runId)

    suspend fun insertStep(step: AgentStep): Long = stepDao.insertStep(step)
}
