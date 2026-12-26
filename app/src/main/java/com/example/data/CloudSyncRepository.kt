package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CloudSyncRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "User must be signed in with Google for cloud sync." }
        return uid
    }

    fun currentUserIdOrNull(): String? = auth.currentUser?.uid?.takeIf { it.isNotBlank() }

    fun observeRemoteTasks(): Flow<List<FirestoreTask>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/tasks"
        emitAll(
            db.collection("users").document(uid).collection("tasks")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        FirestoreTask::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeRemoteRoutines(): Flow<List<FirestoreRoutine>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/routines"
        emitAll(
            db.collection("users").document(uid).collection("routines")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        FirestoreRoutine::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun upsertTask(task: TaskEntity): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tasks/${task.id}"
        return try {
            val uid = requireUserId()
            val safeId = task.id.filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(128)
            require(safeId.isNotBlank()) { "Invalid task ID" }
            val docRef = db.collection("users").document(uid).collection("tasks").document(safeId)
            docPath = docRef.path
            val existing = docRef.get().await()
            val safeTitle = task.title.trim().take(160).ifEmpty { "Untitled" }
            val safeDesc = task.description.take(1000)

            if (existing.exists()) {
                val remoteMs = existing.getLong("clientUpdatedAtMs") ?: 0L
                if (remoteMs > task.clientUpdatedAtMs) {
                    // Remote wins LWW conflict resolution
                    return Result.success(Unit)
                }
                docRef.update(
                    mapOf(
                        "title" to safeTitle,
                        "description" to safeDesc,
                        "category" to TaskCategory.safeParse(task.category).name,
                        "priority" to TaskPriority.safeParse(task.priority).name,
                        "scheduledEpochMs" to task.scheduledEpochMs.coerceAtLeast(0L),
                        "durationMinutes" to task.durationMinutes.coerceIn(5, 1440),
                        "completed" to task.completed,
                        "reminderType" to ReminderType.safeParse(task.reminderType).name,
                        "repeatRule" to RepeatRule.safeParse(task.repeatRule).name,
                        "clientUpdatedAtMs" to task.clientUpdatedAtMs.coerceAtLeast(0L),
                        "deleted" to task.deleted,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                // Never include "id" key when @DocumentId is used on DTO
                val payload = mapOf(
                    "userId" to uid,
                    "title" to safeTitle,
                    "description" to safeDesc,
                    "category" to TaskCategory.safeParse(task.category).name,
                    "priority" to TaskPriority.safeParse(task.priority).name,
                    "scheduledEpochMs" to task.scheduledEpochMs.coerceAtLeast(0L),
                    "durationMinutes" to task.durationMinutes.coerceIn(5, 1440),
                    "completed" to task.completed,
                    "reminderType" to ReminderType.safeParse(task.reminderType).name,
                    "repeatRule" to RepeatRule.safeParse(task.repeatRule).name,
                    "clientUpdatedAtMs" to task.clientUpdatedAtMs.coerceAtLeast(0L),
                    "deleted" to task.deleted,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertRoutine(routine: RoutineEntity): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/routines/${routine.id}"
        return try {
            val uid = requireUserId()
            val safeId = routine.id.filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(128)
            require(safeId.isNotBlank()) { "Invalid routine ID" }
            val docRef = db.collection("users").document(uid).collection("routines").document(safeId)
            docPath = docRef.path
            val existing = docRef.get().await()
            val safeTitle = routine.title.trim().take(160).ifEmpty { "Routine" }

            if (existing.exists()) {
                val remoteMs = existing.getLong("clientUpdatedAtMs") ?: 0L
                if (remoteMs > routine.clientUpdatedAtMs) {
                    return Result.success(Unit)
                }
                docRef.update(
                    mapOf(
                        "title" to safeTitle,
                        "cadence" to RoutineCadence.safeParse(routine.cadence).name,
                        "hour" to routine.hour.coerceIn(0, 23),
                        "minute" to routine.minute.coerceIn(0, 59),
                        "daysMask" to routine.daysMask.coerceIn(0, 127),
                        "category" to TaskCategory.safeParse(routine.category).name,
                        "active" to routine.active,
                        "reminderType" to ReminderType.safeParse(routine.reminderType).name,
                        "clientUpdatedAtMs" to routine.clientUpdatedAtMs.coerceAtLeast(0L),
                        "deleted" to routine.deleted,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to safeTitle,
                        "cadence" to RoutineCadence.safeParse(routine.cadence).name,
                        "hour" to routine.hour.coerceIn(0, 23),
                        "minute" to routine.minute.coerceIn(0, 59),
                        "daysMask" to routine.daysMask.coerceIn(0, 127),
                        "category" to TaskCategory.safeParse(routine.category).name,
                        "active" to routine.active,
                        "reminderType" to ReminderType.safeParse(routine.reminderType).name,
                        "clientUpdatedAtMs" to routine.clientUpdatedAtMs.coerceAtLeast(0L),
                        "deleted" to routine.deleted,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertPreferences(prefs: PreferencesEntity): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/preferences/settings"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("preferences").document("settings")
            docPath = docRef.path
            val existing = docRef.get().await()

            if (existing.exists()) {
                val remoteMs = existing.getLong("clientUpdatedAtMs") ?: 0L
                if (remoteMs > prefs.clientUpdatedAtMs) {
                    return Result.success(Unit)
                }
                docRef.update(
                    mapOf(
                        "displayName" to prefs.displayName.take(80),
                        "languageCode" to AppLanguage.safeParse(prefs.languageCode).code,
                        "themeMode" to ThemeMode.safeParse(prefs.themeMode).name,
                        "voiceGender" to VoiceGender.safeParse(prefs.voiceGender).name,
                        "voiceEnabled" to prefs.voiceEnabled,
                        "notificationsEnabled" to prefs.notificationsEnabled,
                        "callRemindersEnabled" to prefs.callRemindersEnabled,
                        "syncEnabled" to prefs.syncEnabled,
                        "clientUpdatedAtMs" to prefs.clientUpdatedAtMs.coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to prefs.displayName.take(80),
                        "languageCode" to AppLanguage.safeParse(prefs.languageCode).code,
                        "themeMode" to ThemeMode.safeParse(prefs.themeMode).name,
                        "voiceGender" to VoiceGender.safeParse(prefs.voiceGender).name,
                        "voiceEnabled" to prefs.voiceEnabled,
                        "notificationsEnabled" to prefs.notificationsEnabled,
                        "callRemindersEnabled" to prefs.callRemindersEnabled,
                        "syncEnabled" to prefs.syncEnabled,
                        "clientUpdatedAtMs" to prefs.clientUpdatedAtMs.coerceAtLeast(0L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun fetchAllRemote(): Result<Triple<List<FirestoreTask>, List<FirestoreRoutine>, FirestorePreferences?>> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val userDoc = db.collection("users").document(uid)
            path = "${userDoc.path}/tasks"
            val tasksSnap = userDoc.collection("tasks").get().await()
            val tasks = tasksSnap.toObjects(
                FirestoreTask::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            path = "${userDoc.path}/routines"
            val routinesSnap = userDoc.collection("routines").get().await()
            val routines = routinesSnap.toObjects(
                FirestoreRoutine::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            path = "${userDoc.path}/preferences/settings"
            val prefSnap = userDoc.collection("preferences").document("settings").get().await()
            val pref = if (prefSnap.exists()) {
                prefSnap.toObject(
                    FirestorePreferences::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            } else null

            Result.success(Triple(tasks, routines, pref))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }
}
