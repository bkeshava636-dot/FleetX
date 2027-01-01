package com.college.bustracker.data.repository

import com.college.bustracker.data.model.StudentFeedback
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class FeedbackRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private val recentIdempotencyKeys = ConcurrentHashMap<String, Long>()
    private val inFlightSignatures = ConcurrentHashMap.newKeySet<String>()

    suspend fun submitFeedback(feedback: StudentFeedback): Result<Unit> {
        val signature = "${feedback.feedbackType}|${feedback.busId}|${feedback.subject.trim()}|${feedback.description.trim()}"
        val now = System.currentTimeMillis()
        val lastSuccess = recentIdempotencyKeys[signature]
        if (lastSuccess != null && (now - lastSuccess) < 30_000L) {
            return Result.success(Unit)
        }
        if (!inFlightSignatures.add(signature)) {
            return Result.failure(IllegalStateException("Submission already in progress"))
        }
        return try {
            val id = if (feedback.feedbackId.isNotBlank()) feedback.feedbackId else UUID.randomUUID().toString()
            val finalFeedback = feedback.copy(feedbackId = id, timestamp = now)
            firestore.collection("student_feedback")
                .document(id)
                .set(finalFeedback.toMap())
                .await()
            recentIdempotencyKeys[signature] = System.currentTimeMillis()
            Result.success(Unit)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            inFlightSignatures.remove(signature)
        }
    }
}
