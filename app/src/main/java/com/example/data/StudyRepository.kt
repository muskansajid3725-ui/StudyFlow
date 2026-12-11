package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AppLanguage
import com.example.model.SessionStatus
import com.example.model.StudySchedule
import com.example.model.StudySession
import com.example.model.Subject
import com.example.model.SubjectPriority
import com.example.model.ThemeMode
import com.example.model.UserSettings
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
import org.json.JSONArray
import org.json.JSONObject

class StudyRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    fun observeSubjects(userId: String): Flow<List<Subject>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid/subjects"
        emitAll(
            userDoc(uid).collection("subjects")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Subject::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSchedules(userId: String): Flow<List<StudySchedule>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid/schedules"
        emitAll(
            userDoc(uid).collection("schedules")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StudySchedule::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.startMinuteOfDay }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSessions(userId: String): Flow<List<StudySession>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid/sessions"
        emitAll(
            userDoc(uid).collection("sessions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StudySession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.completedAtMillis.coerceAtLeast(it.startedAtMillis) }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSettings(userId: String): Flow<UserSettings> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid/settings/preferences"
        emitAll(
            userDoc(uid).collection("settings").document("preferences")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        UserSettings::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: UserSettings(userId = uid)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserInitialized(
        userId: String,
        displayName: String?,
        email: String?
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val userRef = userDoc(uid)
            val userSnap = userRef.get().await()
            val prefsRef = userRef.collection("settings").document("preferences")
            val prefsSnap = prefsRef.get().await()

            val batch = db.batch()
            if (!userSnap.exists()) {
                val profilePayload = buildMap<String, Any> {
                    put("userId", uid)
                    if (!displayName.isNullOrBlank()) put("displayName", displayName.take(80))
                    if (!email.isNullOrBlank()) put("email", email.take(120))
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                batch.set(userRef, profilePayload)
            }

            if (!prefsSnap.exists()) {
                val cleanName = (displayName ?: "").trim().take(60)
                val settingsPayload = mapOf(
                    "userId" to uid,
                    "userName" to cleanName,
                    "language" to AppLanguage.BN.name,
                    "themeMode" to ThemeMode.SYSTEM.name,
                    "notificationsEnabled" to true,
                    "defaultReminderOffsetMinutes" to 5L,
                    "soundEnabled" to true,
                    "pomodoroStudyMinutes" to 25L,
                    "pomodoroShortBreakMinutes" to 5L,
                    "pomodoroLongBreakMinutes" to 15L,
                    "weekStartDay" to 6L,
                    "defaultsSeeded" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(prefsRef, settingsPayload)

                val existingSubjects = userRef.collection("subjects").limit(1).get().await()
                if (existingSubjects.isEmpty) {
                    DefaultSeedData.defaultSubjects(uid).forEach { seed ->
                        val subRef = userRef.collection("subjects").document(seed.docId)
                        batch.set(
                            subRef,
                            mapOf(
                                "userId" to uid,
                                "name" to seed.subject.name,
                                "iconName" to seed.subject.iconName,
                                "colorHex" to seed.subject.colorHex,
                                "description" to seed.subject.description,
                                "weeklyGoalHours" to seed.subject.weeklyGoalHours,
                                "priority" to seed.subject.priority,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveSubject(subject: Subject): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val isCreate = subject.id.isBlank()
        val colRef = userDoc(uid).collection("subjects")
        val docRef = if (isCreate) colRef.document() else colRef.document(subject.id)
        return try {
            requireUserId()
            val cleanName = subject.name.trim().take(60)
            require(cleanName.isNotEmpty()) { "Subject name cannot be empty" }
            val cleanDesc = subject.description.trim().take(300)
            val cleanIcon = subject.iconName.trim().ifEmpty { "menu_book" }.take(40)
            val cleanColor = subject.colorHex.trim().ifEmpty { "#4F46E5" }.take(9)
            val cleanGoal = subject.weeklyGoalHours.coerceIn(0.0, 100.0)
            val cleanPriority = SubjectPriority.fromRaw(subject.priority).name

            if (isCreate) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to cleanName,
                        "iconName" to cleanIcon,
                        "colorHex" to cleanColor,
                        "description" to cleanDesc,
                        "weeklyGoalHours" to cleanGoal,
                        "priority" to cleanPriority,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "name" to cleanName,
                        "iconName" to cleanIcon,
                        "colorHex" to cleanColor,
                        "description" to cleanDesc,
                        "weeklyGoalHours" to cleanGoal,
                        "priority" to cleanPriority,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isCreate) OperationType.CREATE else OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteSubject(subjectId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docPath = "users/$uid/subjects/$subjectId"
        return try {
            requireUserId()
            require(subjectId.isNotBlank()) { "Subject ID required" }
            userDoc(uid).collection("subjects").document(subjectId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveSchedule(schedule: StudySchedule): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val isCreate = schedule.id.isBlank()
        val colRef = userDoc(uid).collection("schedules")
        val docRef = if (isCreate) colRef.document() else colRef.document(schedule.id)
        return try {
            requireUserId()
            require(schedule.subjectId.isNotBlank()) { "Subject ID required" }
            val start = schedule.startMinuteOfDay.coerceIn(0L, 1438L)
            val end = schedule.endMinuteOfDay.coerceIn(start + 1L, 1440L)
            val offset = if (schedule.reminderOffsetMinutes in listOf(0L, 5L, 10L, 15L)) {
                schedule.reminderOffsetMinutes
            } else {
                5L
            }
            val cleanWeekdays = schedule.weekdays.distinct().filter { it in 1L..7L }.take(7)
            val cleanSubjectName = schedule.subjectName.trim().ifEmpty { "Subject" }.take(60)
            val cleanColor = schedule.subjectColorHex.trim().ifEmpty { "#4F46E5" }.take(9)
            val cleanDate = schedule.dateString.trim().take(10)
            val cleanNotes = schedule.notes.trim().take(500)

            if (isCreate) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "subjectId" to schedule.subjectId,
                        "subjectName" to cleanSubjectName,
                        "subjectColorHex" to cleanColor,
                        "dateString" to cleanDate,
                        "weekdays" to cleanWeekdays,
                        "startMinuteOfDay" to start,
                        "endMinuteOfDay" to end,
                        "reminderEnabled" to schedule.reminderEnabled,
                        "reminderOffsetMinutes" to offset,
                        "recurring" to schedule.recurring,
                        "notes" to cleanNotes,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "subjectId" to schedule.subjectId,
                        "subjectName" to cleanSubjectName,
                        "subjectColorHex" to cleanColor,
                        "dateString" to cleanDate,
                        "weekdays" to cleanWeekdays,
                        "startMinuteOfDay" to start,
                        "endMinuteOfDay" to end,
                        "reminderEnabled" to schedule.reminderEnabled,
                        "reminderOffsetMinutes" to offset,
                        "recurring" to schedule.recurring,
                        "notes" to cleanNotes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isCreate) OperationType.CREATE else OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteSchedule(scheduleId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docPath = "users/$uid/schedules/$scheduleId"
        return try {
            requireUserId()
            require(scheduleId.isNotBlank()) { "Schedule ID required" }
            userDoc(uid).collection("schedules").document(scheduleId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun copyDayRoutine(
        schedulesToCopy: List<StudySchedule>,
        targetDateString: String,
        targetWeekdayIso: Int
    ): Result<Int> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/schedules"
        return try {
            requireUserId()
            if (schedulesToCopy.isEmpty()) return Result.success(0)
            val batch = db.batch()
            schedulesToCopy.forEach { source ->
                val newRef = userDoc(uid).collection("schedules").document()
                batch.set(
                    newRef,
                    mapOf(
                        "userId" to uid,
                        "subjectId" to source.subjectId,
                        "subjectName" to source.subjectName.trim().ifEmpty { "Subject" }.take(60),
                        "subjectColorHex" to source.subjectColorHex.trim().ifEmpty { "#4F46E5" }.take(9),
                        "dateString" to targetDateString.take(10),
                        "weekdays" to listOf(targetWeekdayIso.toLong()),
                        "startMinuteOfDay" to source.startMinuteOfDay,
                        "endMinuteOfDay" to source.endMinuteOfDay,
                        "reminderEnabled" to source.reminderEnabled,
                        "reminderOffsetMinutes" to source.reminderOffsetMinutes,
                        "recurring" to true,
                        "notes" to source.notes.trim().take(500),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(schedulesToCopy.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun logSession(session: StudySession): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val colRef = userDoc(uid).collection("sessions")
        val docRef = colRef.document()
        return try {
            requireUserId()
            require(session.subjectId.isNotBlank()) { "Subject ID required" }
            require(session.dateString.length == 10) { "ISO date required" }
            val planned = session.plannedMinutes.coerceIn(1L, 720L)
            val actual = session.actualMinutes.coerceIn(0L, 720L)
            val status = SessionStatus.fromRaw(session.status).name
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "scheduleId" to session.scheduleId.take(128),
                    "subjectId" to session.subjectId.take(128),
                    "subjectName" to session.subjectName.trim().ifEmpty { "Subject" }.take(60),
                    "subjectColorHex" to session.subjectColorHex.trim().ifEmpty { "#4F46E5" }.take(9),
                    "dateString" to session.dateString,
                    "plannedMinutes" to planned,
                    "actualMinutes" to actual,
                    "status" to status,
                    "startedAtMillis" to session.startedAtMillis.coerceAtLeast(0L),
                    "completedAtMillis" to session.completedAtMillis.coerceAtLeast(0L),
                    "notes" to session.notes.trim().take(500),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateSettings(settings: UserSettings): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = userDoc(uid).collection("settings").document("preferences")
        return try {
            requireUserId()
            val offset = if (settings.defaultReminderOffsetMinutes in listOf(0L, 5L, 10L, 15L)) {
                settings.defaultReminderOffsetMinutes
            } else 5L
            val payload = mapOf(
                "userName" to settings.userName.trim().take(60),
                "language" to AppLanguage.fromRaw(settings.language).name,
                "themeMode" to ThemeMode.fromRaw(settings.themeMode).name,
                "notificationsEnabled" to settings.notificationsEnabled,
                "defaultReminderOffsetMinutes" to offset,
                "soundEnabled" to settings.soundEnabled,
                "pomodoroStudyMinutes" to settings.pomodoroStudyMinutes.coerceIn(5L, 120L),
                "pomodoroShortBreakMinutes" to settings.pomodoroShortBreakMinutes.coerceIn(1L, 30L),
                "pomodoroLongBreakMinutes" to settings.pomodoroLongBreakMinutes.coerceIn(5L, 60L),
                "weekStartDay" to settings.weekStartDay.coerceIn(1L, 7L),
                "defaultsSeeded" to settings.defaultsSeeded,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(payload).await()
            } else {
                docRef.set(
                    payload + mapOf(
                        "userId" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    fun buildBackupJson(
        subjects: List<Subject>,
        schedules: List<StudySchedule>,
        sessions: List<StudySession>,
        settings: UserSettings
    ): String {
        val root = JSONObject()
        root.put("version", 1)
        root.put("exportedAtMillis", System.currentTimeMillis())

        val subjectsArr = JSONArray()
        subjects.forEach { s ->
            subjectsArr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("name", s.name)
                    put("iconName", s.iconName)
                    put("colorHex", s.colorHex)
                    put("description", s.description)
                    put("weeklyGoalHours", s.weeklyGoalHours)
                    put("priority", s.priority)
                }
            )
        }
        root.put("subjects", subjectsArr)

        val schedulesArr = JSONArray()
        schedules.forEach { sc ->
            schedulesArr.put(
                JSONObject().apply {
                    put("id", sc.id)
                    put("subjectId", sc.subjectId)
                    put("subjectName", sc.subjectName)
                    put("subjectColorHex", sc.subjectColorHex)
                    put("dateString", sc.dateString)
                    put("weekdays", JSONArray(sc.weekdays))
                    put("startMinuteOfDay", sc.startMinuteOfDay)
                    put("endMinuteOfDay", sc.endMinuteOfDay)
                    put("reminderEnabled", sc.reminderEnabled)
                    put("reminderOffsetMinutes", sc.reminderOffsetMinutes)
                    put("recurring", sc.recurring)
                    put("notes", sc.notes)
                }
            )
        }
        root.put("schedules", schedulesArr)

        val sessionsArr = JSONArray()
        sessions.forEach { ss ->
            sessionsArr.put(
                JSONObject().apply {
                    put("scheduleId", ss.scheduleId)
                    put("subjectId", ss.subjectId)
                    put("subjectName", ss.subjectName)
                    put("subjectColorHex", ss.subjectColorHex)
                    put("dateString", ss.dateString)
                    put("plannedMinutes", ss.plannedMinutes)
                    put("actualMinutes", ss.actualMinutes)
                    put("status", ss.status)
                    put("startedAtMillis", ss.startedAtMillis)
                    put("completedAtMillis", ss.completedAtMillis)
                    put("notes", ss.notes)
                }
            )
        }
        root.put("sessions", sessionsArr)

        root.put(
            "settings",
            JSONObject().apply {
                put("userName", settings.userName)
                put("language", settings.language)
                put("themeMode", settings.themeMode)
                put("notificationsEnabled", settings.notificationsEnabled)
                put("defaultReminderOffsetMinutes", settings.defaultReminderOffsetMinutes)
                put("soundEnabled", settings.soundEnabled)
                put("pomodoroStudyMinutes", settings.pomodoroStudyMinutes)
                put("pomodoroShortBreakMinutes", settings.pomodoroShortBreakMinutes)
                put("pomodoroLongBreakMinutes", settings.pomodoroLongBreakMinutes)
                put("weekStartDay", settings.weekStartDay)
            }
        )
        return root.toString(2)
    }

    suspend fun importBackupJson(jsonText: String): Result<Int> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val basePath = "users/$uid"
        return try {
            requireUserId()
            val root = JSONObject(jsonText)
            var importedCount = 0
            val subjectIdMap = mutableMapOf<String, String>()
            val batch = db.batch()

            val subjectsArr = root.optJSONArray("subjects") ?: JSONArray()
            for (i in 0 until subjectsArr.length().coerceAtMost(50)) {
                val obj = subjectsArr.getJSONObject(i)
                val oldId = obj.optString("id")
                val ref = userDoc(uid).collection("subjects").document()
                if (oldId.isNotBlank()) subjectIdMap[oldId] = ref.id
                batch.set(
                    ref,
                    mapOf(
                        "userId" to uid,
                        "name" to obj.optString("name", "Subject").take(60).ifBlank { "Subject" },
                        "iconName" to obj.optString("iconName", "menu_book").take(40),
                        "colorHex" to obj.optString("colorHex", "#4F46E5").take(9),
                        "description" to obj.optString("description", "").take(300),
                        "weeklyGoalHours" to obj.optDouble("weeklyGoalHours", 4.0).coerceIn(0.0, 100.0),
                        "priority" to SubjectPriority.fromRaw(obj.optString("priority")).name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                importedCount++
            }

            val schedulesArr = root.optJSONArray("schedules") ?: JSONArray()
            for (i in 0 until schedulesArr.length().coerceAtMost(100)) {
                val obj = schedulesArr.getJSONObject(i)
                val oldSubId = obj.optString("subjectId")
                val newSubId = subjectIdMap[oldSubId] ?: oldSubId.ifBlank { "default_math" }
                val weekdaysJson = obj.optJSONArray("weekdays") ?: JSONArray()
                val weekdays = (0 until weekdaysJson.length().coerceAtMost(7))
                    .mapNotNull { idx -> weekdaysJson.optLong(idx).takeIf { it in 1L..7L } }
                val start = obj.optLong("startMinuteOfDay", 960L).coerceIn(0L, 1438L)
                val end = obj.optLong("endMinuteOfDay", 1020L).coerceIn(start + 1L, 1440L)
                val offset = obj.optLong("reminderOffsetMinutes", 5L).let {
                    if (it in listOf(0L, 5L, 10L, 15L)) it else 5L
                }
                val ref = userDoc(uid).collection("schedules").document()
                batch.set(
                    ref,
                    mapOf(
                        "userId" to uid,
                        "subjectId" to newSubId,
                        "subjectName" to obj.optString("subjectName", "Subject").take(60).ifBlank { "Subject" },
                        "subjectColorHex" to obj.optString("subjectColorHex", "#4F46E5").take(9),
                        "dateString" to obj.optString("dateString", "").take(10),
                        "weekdays" to weekdays,
                        "startMinuteOfDay" to start,
                        "endMinuteOfDay" to end,
                        "reminderEnabled" to obj.optBoolean("reminderEnabled", true),
                        "reminderOffsetMinutes" to offset,
                        "recurring" to obj.optBoolean("recurring", false),
                        "notes" to obj.optString("notes", "").take(500),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                importedCount++
            }

            val sessionsArr = root.optJSONArray("sessions") ?: JSONArray()
            for (i in 0 until sessionsArr.length().coerceAtMost(200)) {
                val obj = sessionsArr.getJSONObject(i)
                val oldSubId = obj.optString("subjectId")
                val newSubId = subjectIdMap[oldSubId] ?: oldSubId.ifBlank { "default_math" }
                val dateStr = obj.optString("dateString", "").take(10)
                if (dateStr.length != 10) continue
                val ref = userDoc(uid).collection("sessions").document()
                batch.set(
                    ref,
                    mapOf(
                        "userId" to uid,
                        "scheduleId" to "",
                        "subjectId" to newSubId,
                        "subjectName" to obj.optString("subjectName", "Subject").take(60).ifBlank { "Subject" },
                        "subjectColorHex" to obj.optString("subjectColorHex", "#4F46E5").take(9),
                        "dateString" to dateStr,
                        "plannedMinutes" to obj.optLong("plannedMinutes", 25L).coerceIn(1L, 720L),
                        "actualMinutes" to obj.optLong("actualMinutes", 25L).coerceIn(0L, 720L),
                        "status" to SessionStatus.fromRaw(obj.optString("status")).name,
                        "startedAtMillis" to obj.optLong("startedAtMillis", 0L).coerceAtLeast(0L),
                        "completedAtMillis" to obj.optLong("completedAtMillis", 0L).coerceAtLeast(0L),
                        "notes" to obj.optString("notes", "").take(500),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                importedCount++
            }

            batch.commit().await()
            Result.success(importedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, basePath)
            Result.failure(e)
        }
    }

    suspend fun resetAllUserData(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val basePath = "users/$uid"
        return try {
            requireUserId()
            val userRef = userDoc(uid)
            val subjects = userRef.collection("subjects").get().await()
            val schedules = userRef.collection("schedules").get().await()
            val sessions = userRef.collection("sessions").get().await()

            val allRefs = subjects.documents.map { it.reference } +
                schedules.documents.map { it.reference } +
                sessions.documents.map { it.reference }

            // Firestore batch supports up to 500 writes
            allRefs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, basePath)
            Result.failure(e)
        }
    }
}
