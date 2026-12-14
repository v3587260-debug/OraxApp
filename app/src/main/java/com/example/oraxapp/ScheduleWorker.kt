package com.example.oraxapp

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.google.firebase.database.FirebaseDatabase

class ScheduleWorker(
    context: Context,
    workerParams: WorkerParameters
) : Worker(context, workerParams) {

    override fun doWork(): Result {
        val dbRef = FirebaseDatabase.getInstance().getReference("scheduled_runs")
        val log = mapOf(
            "status" to "triggered",
            "timestamp" to System.currentTimeMillis()
        )
        dbRef.push().setValue(log)
        return Result.success()
    }
}
