package com.example.data

import android.content.Context
import com.example.R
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
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class WakiliRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        run {
            val dbId = context.applicationContext.getString(R.string.firestore_database_id).trim()
            if (dbId.isBlank() || dbId == "(default)") {
                FirebaseFirestore.getInstance()
            } else {
                FirebaseFirestore.getInstance(dbId)
            }
        }
    )

    private val auth = Firebase.auth
    private val random = SecureRandom()

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("يجب تسجيل الدخول أولاً للوصول إلى البيانات.")
    }

    private fun generateInviteCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) {
            repeat(6) { append(chars[random.nextInt(chars.length)]) }
        }
    }

    private fun formatDateKey(millis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date(millis))
    }

    // --- User Profile ---

    fun observeUserProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveUserProfile(
        displayName: String,
        role: UserRole,
        city: WeatherCity,
        preferredCurrency: CurrencyOption,
        activeWorkspaceId: String,
        isCreate: Boolean
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().take(60)
            require(cleanName.length >= 2) { "الاسم يجب أن يكون حرفين على الأقل" }
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path

            val cleanCity = city.name.trim().take(60)
            val cleanWsId = activeWorkspaceId.trim().take(128)

            if (isCreate) {
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", cleanName)
                    put("roleLabel", role.name)
                    if (cleanWsId.isNotEmpty()) put("activeWorkspaceId", cleanWsId)
                    if (cleanCity.isNotEmpty()) put("cityName", cleanCity)
                    put("cityLat", city.lat)
                    put("cityLon", city.lon)
                    put("preferredCurrency", preferredCurrency.code)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            } else {
                val payload = buildMap<String, Any> {
                    put("displayName", cleanName)
                    put("roleLabel", role.name)
                    if (cleanWsId.isNotEmpty()) put("activeWorkspaceId", cleanWsId)
                    if (cleanCity.isNotEmpty()) put("cityName", cleanCity)
                    put("cityLat", city.lat)
                    put("cityLon", city.lon)
                    put("preferredCurrency", preferredCurrency.code)
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isCreate) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setActiveWorkspace(workspaceId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            require(workspaceId.isNotBlank()) { "معرف السجل غير صالح" }
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "activeWorkspaceId" to workspaceId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateCity(city: WeatherCity): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "cityName" to city.name.trim().take(60),
                    "cityLat" to city.lat.coerceIn(-90.0, 90.0),
                    "cityLon" to city.lon.coerceIn(-180.0, 180.0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- Workspaces ---

    fun observeWorkspaces(): Flow<List<Workspace>> = flow {
        val uid = requireUserId()
        val path = "workspaces"
        emitAll(
            db.collection("workspaces")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Workspace::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createWorkspace(
        name: String,
        ownerName: String,
        defaultCurrency: CurrencyOption
    ): Result<Workspace> {
        var docPath = "workspaces"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(80)
            require(cleanName.length >= 2) { "اسم السجل يجب أن يكون حرفين على الأقل" }
            val cleanOwnerName = ownerName.trim().take(60).ifEmpty { "وكيل الأعمال" }

            // Ensure invite code is fresh
            val inviteCode = generateInviteCode()
            val wsRef = db.collection("workspaces").document()
            docPath = wsRef.path

            val wsPayload = mapOf(
                "name" to cleanName,
                "ownerId" to uid,
                "ownerName" to cleanOwnerName,
                "inviteCode" to inviteCode,
                "memberUids" to listOf(uid),
                "defaultCurrency" to defaultCurrency.code,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val inviteRef = db.collection("workspaceInvites").document(inviteCode)
            val invitePayload = mapOf(
                "workspaceId" to wsRef.id,
                "workspaceName" to cleanName,
                "ownerId" to uid,
                "createdAt" to FieldValue.serverTimestamp()
            )

            // Write workspace first so invite rule's exists()/get() succeeds immediately
            wsRef.set(wsPayload).await()
            inviteRef.set(invitePayload).await()

            Result.success(
                Workspace(
                    id = wsRef.id,
                    name = cleanName,
                    ownerId = uid,
                    ownerName = cleanOwnerName,
                    inviteCode = inviteCode,
                    memberUids = listOf(uid),
                    defaultCurrency = defaultCurrency.code
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinWorkspaceByCode(rawCode: String): Result<String> {
        val code = rawCode.trim().uppercase(Locale.US).replace(Regex("[^A-Z0-9]"), "")
        var docPath = "workspaceInvites/$code"
        return try {
            val uid = requireUserId()
            require(code.length in 6..12) { "كود الدعوة غير صحيح (يجب أن يكون 6 أحرف أو أرقام)" }

            val inviteSnap = db.collection("workspaceInvites").document(code).get().await()
            if (!inviteSnap.exists()) {
                return Result.failure(IllegalArgumentException("لم يتم العثور على سجل بهذا الكود"))
            }

            val workspaceId = inviteSnap.getString("workspaceId")
                ?: return Result.failure(IllegalStateException("بيانات الدعوة غير مكتملة"))

            // If user is already a member, returning success avoids hitting the +1 join rule
            val alreadyMember = runCatching {
                val existing = db.collection("workspaces").document(workspaceId).get().await()
                val members = existing.get("memberUids") as? List<*>
                members?.contains(uid) == true
            }.getOrDefault(false)

            if (alreadyMember) {
                return Result.success(workspaceId)
            }

            val wsRef = db.collection("workspaces").document(workspaceId)
            docPath = wsRef.path
            wsRef.update(
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(workspaceId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- Expenses ---

    fun observeExpenses(workspaceId: String): Flow<List<Expense>> = flow {
        val uid = requireUserId()
        require(workspaceId.isNotBlank()) { "Workspace ID must not be blank" }
        val path = "workspaces/$workspaceId/expenses"
        emitAll(
            db.collection("workspaces")
                .document(workspaceId)
                .collection("expenses")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Expense::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<Expense> { it.executionDateMillis }
                            .thenByDescending { it.createdAt?.toDate()?.time ?: 0L }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addExpense(
        workspace: Workspace,
        authorName: String,
        title: String,
        amount: Double,
        currency: CurrencyOption,
        category: ExpenseCategory,
        projectName: String,
        beneficiary: String,
        notes: String,
        paymentMethod: PaymentMethod,
        executionDateMillis: Long
    ): Result<Unit> {
        var docPath = "workspaces/${workspace.id}/expenses"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "يرجى إدخال بيان المصروف" }
            require(amount > 0.0 && amount <= 1_000_000_000.0) { "المبلغ يجب أن يكون أكبر من صفر" }

            val docRef = db.collection("workspaces")
                .document(workspace.id)
                .collection("expenses")
                .document()
            docPath = docRef.path

            val safeMembers = (listOf(workspace.ownerId, uid) + workspace.memberUids).distinct().take(25)
            val safeDateMillis = executionDateMillis.coerceIn(946684800000L, 4102444800000L)
            val cleanAuthor = authorName.trim().take(60).ifEmpty { "وكيل الأعمال" }
            val cleanProject = projectName.trim().take(100)
            val cleanBeneficiary = beneficiary.trim().take(100)
            val cleanNotes = notes.trim().take(1000)

            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("authorName", cleanAuthor)
                put("workspaceId", workspace.id)
                put("workspaceOwnerId", workspace.ownerId)
                put("memberUids", safeMembers)
                put("title", cleanTitle)
                put("amount", amount)
                put("currency", currency.code)
                put("category", category.name)
                if (cleanProject.isNotEmpty()) put("projectName", cleanProject)
                if (cleanBeneficiary.isNotEmpty()) put("beneficiary", cleanBeneficiary)
                if (cleanNotes.isNotEmpty()) put("notes", cleanNotes)
                put("paymentMethod", paymentMethod.name)
                put("executionDateMillis", safeDateMillis)
                put("executionDateKey", formatDateKey(safeDateMillis))
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateExpense(
        workspace: Workspace,
        expenseId: String,
        authorName: String,
        title: String,
        amount: Double,
        currency: CurrencyOption,
        category: ExpenseCategory,
        projectName: String,
        beneficiary: String,
        notes: String,
        paymentMethod: PaymentMethod,
        executionDateMillis: Long
    ): Result<Unit> {
        var docPath = "workspaces/${workspace.id}/expenses/$expenseId"
        return try {
            val uid = requireUserId()
            require(expenseId.isNotBlank()) { "معرف المصروف غير صالح" }
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "يرجى إدخال بيان المصروف" }
            require(amount > 0.0 && amount <= 1_000_000_000.0) { "المبلغ يجب أن يكون أكبر من صفر" }

            val docRef = db.collection("workspaces")
                .document(workspace.id)
                .collection("expenses")
                .document(expenseId)
            docPath = docRef.path

            val safeMembers = (listOf(workspace.ownerId, uid) + workspace.memberUids).distinct().take(25)
            val safeDateMillis = executionDateMillis.coerceIn(946684800000L, 4102444800000L)

            val payload = mapOf<String, Any>(
                "title" to cleanTitle,
                "amount" to amount,
                "currency" to currency.code,
                "category" to category.name,
                "projectName" to projectName.trim().take(100),
                "beneficiary" to beneficiary.trim().take(100),
                "notes" to notes.trim().take(1000),
                "paymentMethod" to paymentMethod.name,
                "executionDateMillis" to safeDateMillis,
                "executionDateKey" to formatDateKey(safeDateMillis),
                "authorName" to authorName.trim().take(60).ifEmpty { "وكيل الأعمال" },
                "memberUids" to safeMembers,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteExpense(workspaceId: String, expenseId: String): Result<Unit> {
        var docPath = "workspaces/$workspaceId/expenses/$expenseId"
        return try {
            requireUserId()
            require(expenseId.isNotBlank()) { "معرف المصروف غير صالح" }
            val docRef = db.collection("workspaces")
                .document(workspaceId)
                .collection("expenses")
                .document(expenseId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    /**
     * When the workspace owner sees a new member has joined via invite code,
     * propagate workspace.memberUids onto any existing expenses missing that member
     * so shared agents/clients see all historical records immediately.
     */
    suspend fun syncMemberUidsToExpenses(
        workspace: Workspace,
        expenses: List<Expense>
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (workspace.ownerId != uid) return Result.success(Unit)

        val targetMembers = (listOf(workspace.ownerId) + workspace.memberUids).distinct().take(25)
        val targetSet = targetMembers.toSet()
        val outdated = expenses.filter { !it.memberUids.toSet().containsAll(targetSet) }
        if (outdated.isEmpty()) return Result.success(Unit)

        return try {
            outdated.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { expense ->
                    val ref = db.collection("workspaces")
                        .document(workspace.id)
                        .collection("expenses")
                        .document(expense.id)
                    batch.update(
                        ref,
                        mapOf(
                            "memberUids" to targetMembers,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "workspaces/${workspace.id}/expenses")
            Result.failure(e)
        }
    }
}
