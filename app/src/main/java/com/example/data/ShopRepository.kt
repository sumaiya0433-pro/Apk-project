package com.example.data

import android.util.Log
import com.example.firebase.FirestoreErrorHandler
import com.example.firebase.FirestoreOperationType
import com.example.model.ActivityLogEntry
import com.example.model.CashEntry
import com.example.model.ClockPrefs
import com.example.model.DateUtils
import com.example.model.ExpenseItem
import com.example.model.FirestoreMappers
import com.example.model.IdGen
import com.example.model.InvestmentItem
import com.example.model.JobTicket
import com.example.model.KhataParty
import com.example.model.LoanItem
import com.example.model.NoteItem
import com.example.model.OrderItem
import com.example.model.PhoneDeal
import com.example.model.RecycleBinItem
import com.example.model.ShopSettings
import com.example.model.StaffMember
import com.example.model.StaffPermissions
import com.example.model.StockItem
import com.example.model.UpiPrefs
import com.example.model.UserRoleContext
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.tasks.await

data class ShopMetaSnapshot(
    val settings: ShopSettings = ShopSettings(),
    val notes: List<NoteItem> = emptyList(),
    val loans: List<LoanItem> = emptyList(),
    val investments: List<InvestmentItem> = emptyList(),
    val expenses: List<ExpenseItem> = emptyList()
)

class ShopRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    companion object {
        private const val TAG = "ShopRepository"
        private const val SHOPS = "sumaiya_telecom_shops"
        private const val STAFF_LINKS = "sumaiya_telecom_staff_links"
        private const val USER_UPI = "sumaiya_telecom_user_upi"
        private const val SECURE_PIN = "sumaiya_telecom_secure"
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Please sign in with Google to access shop records.")

    private fun shopDoc(ownerUid: String) = db.collection(SHOPS).document(ownerUid)
    private fun dataDoc(ownerUid: String, key: String) = shopDoc(ownerUid).collection("data").document(key)
    private fun cashCollection(ownerUid: String) = shopDoc(ownerUid).collection("cash_entries")
    private fun photoDoc(ownerUid: String, photoId: String) = shopDoc(ownerUid).collection("photos").document(photoId)
    private fun activityCollection(ownerUid: String) = shopDoc(ownerUid).collection("activity_logs")

    suspend fun resolveRoleContext(): Result<UserRoleContext> {
        return try {
            val user = auth.currentUser
                ?: return Result.failure(IllegalStateException("Not signed in"))
            val email = user.email?.trim()?.lowercase().orEmpty()
            val displayName = user.displayName?.takeIf { it.isNotBlank() }
                ?: email.substringBefore("@").ifBlank { "Owner" }

            if (email.isNotBlank() && user.isEmailVerified) {
                try {
                    val linkSnap = db.collection(STAFF_LINKS).document(email).get().await()
                    if (linkSnap.exists()) {
                        val linkedOwner = linkSnap.getString("ownerUid").orEmpty()
                        if (linkedOwner.isNotBlank() && linkedOwner != user.uid) {
                            val accessMode = linkSnap.getString("accessMode") ?: "LIMITED"
                            @Suppress("UNCHECKED_CAST")
                            val permMap = linkSnap.get("permissions") as? Map<String, Any?>
                            val perms = if (accessMode == "FULL") StaffPermissions.full()
                            else StaffPermissions.fromMap(permMap)
                            val staffName = linkSnap.getString("staffName")?.takeIf { it.isNotBlank() } ?: displayName
                            return Result.success(
                                UserRoleContext(
                                    currentUid = user.uid,
                                    ownerUid = linkedOwner,
                                    actorEmail = email,
                                    actorName = staffName,
                                    staffMode = true,
                                    accessMode = accessMode,
                                    permissions = perms
                                )
                            )
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Staff link lookup skipped/denied for $email: ${e.message}")
                }
            }

            Result.success(
                UserRoleContext(
                    currentUid = user.uid,
                    ownerUid = user.uid,
                    actorEmail = email,
                    actorName = displayName,
                    staffMode = false,
                    accessMode = "FULL",
                    permissions = StaffPermissions.full()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(FirestoreErrorHandler.handleFirestoreError(e, FirestoreOperationType.GET, STAFF_LINKS))
        }
    }

    fun observeShopMeta(ownerUid: String): Flow<ShopMetaSnapshot> = callbackFlow {
        val reg = shopDoc(ownerUid).addSnapshotListener { snap, err ->
            if (err != null) {
                close(FirestoreErrorHandler.handleFirestoreError(err, FirestoreOperationType.GET, "$SHOPS/$ownerUid"))
                return@addSnapshotListener
            }
            if (snap == null || !snap.exists()) {
                trySend(ShopMetaSnapshot())
            } else {
                trySend(parseShopMeta(snap.data))
            }
        }
        awaitClose { reg.remove() }
    }.catch { err ->
        if (err is CancellationException) throw err
        val ffe = err.cause as? FirebaseFirestoreException
        if (ffe?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) throw err
        Log.e(TAG, "observeShopMeta error", err)
    }

    @Suppress("UNCHECKED_CAST")
    private fun parseShopMeta(raw: Map<String, Any?>?): ShopMetaSnapshot {
        if (raw == null) return ShopMetaSnapshot()
        val notesData = raw["notesData"] as? Map<String, Any?> ?: emptyMap()
        val upiMap = raw["upiPrefs"] as? Map<String, Any?> ?: emptyMap()
        val clockMap = raw["clockPrefs"] as? Map<String, Any?> ?: emptyMap()

        val notes = (notesData["notes"] as? List<*>)
            ?.mapNotNull { it as? Map<String, Any?> }
            ?.map { FirestoreMappers.mapToNote(it) } ?: emptyList()
        val loans = (notesData["loans"] as? List<*>)
            ?.mapNotNull { it as? Map<String, Any?> }
            ?.map { FirestoreMappers.mapToLoan(it) } ?: emptyList()
        val investments = (notesData["investments"] as? List<*>)
            ?.mapNotNull { it as? Map<String, Any?> }
            ?.map { FirestoreMappers.mapToInv(it) } ?: emptyList()
        val expenses = (notesData["expenses"] as? List<*>)
            ?.mapNotNull { it as? Map<String, Any?> }
            ?.map { FirestoreMappers.mapToExp(it) } ?: emptyList()

        val stockCats = (notesData["stockCategories"] as? List<*>)
            ?.mapNotNull { it?.toString() }?.takeIf { it.isNotEmpty() }
            ?: ShopSettings().stockCategories
        val orderCats = (notesData["orderCategories"] as? List<*>)
            ?.mapNotNull { it?.toString() }?.takeIf { it.isNotEmpty() }
            ?: ShopSettings().orderCategories
        val visibleTabs = (notesData["visibleTabs"] as? List<*>)
            ?.mapNotNull { it?.toString() }?.takeIf { it.isNotEmpty() }
            ?: ShopSettings().visibleTabs

        val settings = ShopSettings(
            shopName = (raw["shopName"] as? String)?.takeIf { it.isNotBlank() } ?: "Sumaiya Telecom",
            shopTagline = (raw["shopTagline"] as? String) ?: ShopSettings().shopTagline,
            themeId = (raw["shopTheme"] as? String) ?: "amber",
            useDynamicColor = (notesData["useDynamicColor"] as? Boolean) ?: false,
            fontScale = (notesData["fontScale"] as? Number)?.toFloat() ?: 1.0f,
            upiPrefs = UpiPrefs(
                upiId = (upiMap["upiId"] as? String) ?: "sumaiyatelecom@upi",
                upiName = (upiMap["upiName"] as? String) ?: "Sumaiya Telecom",
                paySoundEnabled = (upiMap["paySoundEnabled"] as? Boolean) ?: true
            ),
            clockPrefs = ClockPrefs(
                showAnalog = (clockMap["showAnalog"] as? Boolean) ?: true,
                showDigital = (clockMap["showDigital"] as? Boolean) ?: true,
                use24Hour = (clockMap["use24Hour"] as? Boolean) ?: false,
                showSeconds = (clockMap["showSeconds"] as? Boolean) ?: true,
                style = (clockMap["style"] as? String) ?: "GLASS",
                customLabel = (clockMap["customLabel"] as? String) ?: "NANDIGRAM • LIVE",
                hideClock = (clockMap["hideClock"] as? Boolean) ?: false
            ),
            defaultTab = (notesData["defaultTab"] as? String) ?: "home",
            visibleTabs = visibleTabs,
            stockCategories = stockCats,
            orderCategories = orderCats,
            pinLockEnabled = (notesData["pinLockEnabled"] as? Boolean) ?: false
        )
        return ShopMetaSnapshot(settings, notes, loans, investments, expenses)
    }

    suspend fun saveShopMeta(ownerUid: String, snapshot: ShopMetaSnapshot): Result<Unit> {
        return try {
            requireUserId()
            val s = snapshot.settings
            val payload = hashMapOf<String, Any?>(
                "shopName" to s.shopName.take(100),
                "shopTagline" to s.shopTagline.take(200),
                "shopTheme" to s.themeId.take(40),
                "upiPrefs" to mapOf(
                    "upiId" to s.upiPrefs.upiId.take(120),
                    "upiName" to s.upiPrefs.upiName.take(120),
                    "paySoundEnabled" to s.upiPrefs.paySoundEnabled
                ),
                "clockPrefs" to mapOf(
                    "showAnalog" to s.clockPrefs.showAnalog,
                    "showDigital" to s.clockPrefs.showDigital,
                    "use24Hour" to s.clockPrefs.use24Hour,
                    "showSeconds" to s.clockPrefs.showSeconds,
                    "style" to s.clockPrefs.style,
                    "customLabel" to s.clockPrefs.customLabel,
                    "hideClock" to s.clockPrefs.hideClock
                ),
                "notesData" to mapOf(
                    "notes" to snapshot.notes.map { FirestoreMappers.noteToMap(it) },
                    "loans" to snapshot.loans.map { FirestoreMappers.loanToMap(it) },
                    "investments" to snapshot.investments.map { FirestoreMappers.invToMap(it) },
                    "expenses" to snapshot.expenses.map { FirestoreMappers.expToMap(it) },
                    "stockCategories" to s.stockCategories,
                    "orderCategories" to s.orderCategories,
                    "visibleTabs" to s.visibleTabs,
                    "defaultTab" to s.defaultTab,
                    "useDynamicColor" to s.useDynamicColor,
                    "fontScale" to s.fontScale,
                    "pinLockEnabled" to s.pinLockEnabled
                ),
                "updatedAt" to DateUtils.nowIso()
            )
            shopDoc(ownerUid).set(payload, SetOptions.merge()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(FirestoreErrorHandler.handleFirestoreError(e, FirestoreOperationType.WRITE, "$SHOPS/$ownerUid"))
        }
    }

    fun <T> observeModuleList(
        ownerUid: String,
        key: String,
        mapper: (Map<String, Any?>) -> T
    ): Flow<Pair<List<T>, List<String>>> = callbackFlow {
        val reg: ListenerRegistration = dataDoc(ownerUid, key).addSnapshotListener { snap, err ->
            if (err != null) {
                close(FirestoreErrorHandler.handleFirestoreError(err, FirestoreOperationType.GET, "$SHOPS/$ownerUid/data/$key"))
                return@addSnapshotListener
            }
            if (snap == null || !snap.exists()) {
                trySend(emptyList<T>() to emptyList())
                return@addSnapshotListener
            }
            @Suppress("UNCHECKED_CAST")
            val rawItems = (snap.get("items") as? List<*>)?.mapNotNull { it as? Map<String, Any?> } ?: emptyList()
            val itemIds = (snap.get("itemIds") as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
            trySend(rawItems.map(mapper) to itemIds)
        }
        awaitClose { reg.remove() }
    }.catch { err ->
        if (err is CancellationException) throw err
        val ffe = err.cause as? FirebaseFirestoreException
        if (ffe?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) throw err
        Log.e(TAG, "observeModuleList($key) error", err)
    }

    suspend fun saveModuleList(
        ownerUid: String,
        key: String,
        itemsMaps: List<Map<String, Any?>>,
        ids: List<String>,
        existingRemoteIds: List<String>,
        isStaff: Boolean,
        purgedIds: List<String>? = null
    ): Result<Unit> {
        return try {
            requireUserId()
            val finalIds = if (isStaff) {
                (existingRemoteIds + ids).distinct()
            } else {
                ids.distinct()
            }
            val payload = hashMapOf<String, Any?>(
                "items" to itemsMaps,
                "itemIds" to finalIds,
                "updatedAt" to DateUtils.nowIso()
            )
            if (purgedIds != null) {
                payload["purgedIds"] = purgedIds.distinct()
            }
            dataDoc(ownerUid, key).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(FirestoreErrorHandler.handleFirestoreError(e, FirestoreOperationType.WRITE, "$SHOPS/$ownerUid/data/$key"))
        }
    }

    fun observeCashEntries(ownerUid: String): Flow<List<CashEntry>> = callbackFlow {
        val reg = cashCollection(ownerUid)
            .orderBy("date", Query.Direction.DESCENDING)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(FirestoreErrorHandler.handleFirestoreError(err, FirestoreOperationType.LIST, "$SHOPS/$ownerUid/cash_entries"))
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    doc.data?.let { FirestoreMappers.mapToCash(doc.id, it) }
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }.catch { err ->
        if (err is CancellationException) throw err
        Log.e(TAG, "observeCashEntries error", err)
    }

    suspend fun upsertCashEntry(ownerUid: String, entry: CashEntry): Result<Unit> {
        return try {
            requireUserId()
            if (entry.amt <= 0.0) {
                return Result.failure(IllegalArgumentException("Cashbook amount must be greater than zero."))
            }
            val id = entry.id.ifBlank { IdGen.next("CASH") }
            val normalized = entry.copy(
                id = id,
                ownerUid = ownerUid,
                updatedAt = DateUtils.nowIso()
            )
            cashCollection(ownerUid).document(id).set(FirestoreMappers.cashToMap(normalized)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(FirestoreErrorHandler.handleFirestoreError(e, FirestoreOperationType.WRITE, "$SHOPS/$ownerUid/cash_entries/${entry.id}"))
        }
    }

    suspend fun deleteCashEntry(ownerUid: String, entryId: String): Result<Unit> {
        return try {
            requireUserId()
            cashCollection(ownerUid).document(entryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(FirestoreErrorHandler.handleFirestoreError(e, FirestoreOperationType.DELETE, "$SHOPS/$ownerUid/cash_entries/$entryId"))
        }
    }

    suspend fun uploadPhoto(ownerUid: String, base64DataUrl: String): Result<String> {
        return try {
            requireUserId()
            val photoId = IdGen.next("PH")
            val payload = mapOf(
                "data" to base64DataUrl,
                "ownerUid" to ownerUid,
                "updatedAt" to DateUtils.nowIso()
            )
            photoDoc(ownerUid, photoId).set(payload).await()
            Result.success("photoref:$photoId")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(FirestoreErrorHandler.handleFirestoreError(e, FirestoreOperationType.CREATE, "$SHOPS/$ownerUid/photos"))
        }
    }

    suspend fun loadPhotoData(ownerUid: String, photoRef: String): String? {
        if (photoRef.isBlank()) return null
        if (photoRef.startsWith("data:image/")) return photoRef
        val photoId = photoRef.removePrefix("photoref:").trim()
        if (photoId.isBlank()) return null
        return try {
            photoDoc(ownerUid, photoId).get().await().getString("data")
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    suspend fun appendActivityLog(
        ownerUid: String,
        role: UserRoleContext,
        action: String,
        module: String,
        title: String,
        detail: String,
        changes: List<String> = emptyList()
    ) {
        try {
            if (auth.currentUser == null || ownerUid.isBlank()) return
            val logId = IdGen.next("ACT")
            val payload = hashMapOf<String, Any?>(
                "ownerUid" to ownerUid,
                "ts" to FieldValue.serverTimestamp(),
                "tsClient" to DateUtils.nowIso(),
                "actorName" to role.actorName.take(120),
                "actorEmail" to role.actorEmail.take(254),
                "actorRole" to if (role.staffMode) "STAFF" else "OWNER",
                "action" to action.take(16),
                "module" to module.take(60),
                "title" to title.take(200),
                "detail" to detail.take(1000),
                "changes" to changes.take(50)
            )
            activityCollection(ownerUid).document(logId).set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Activity log failed: ${e.message}")
        }
    }

    fun observeActivityLogs(ownerUid: String): Flow<List<ActivityLogEntry>> = callbackFlow {
        val reg = activityCollection(ownerUid)
            .orderBy("ts", Query.Direction.DESCENDING)
            .limit(150)
            .addSnapshotListener(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE.let { _ ->
                com.google.firebase.firestore.EventListener { snap, err ->
                    if (err != null) {
                        close(FirestoreErrorHandler.handleFirestoreError(err, FirestoreOperationType.LIST, "$SHOPS/$ownerUid/activity_logs"))
                        return@EventListener
                    }
                    val entries = snap?.documents?.map { d ->
                        val ts = d.getTimestamp("ts", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        @Suppress("UNCHECKED_CAST")
                        val changes = (d.get("changes") as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                        ActivityLogEntry(
                            id = d.id,
                            ownerUid = d.getString("ownerUid").orEmpty(),
                            tsMillis = ts?.toDate()?.time ?: 0L,
                            tsClient = d.getString("tsClient").orEmpty(),
                            actorName = d.getString("actorName").orEmpty(),
                            actorEmail = d.getString("actorEmail").orEmpty(),
                            actorRole = d.getString("actorRole") ?: "OWNER",
                            action = d.getString("action") ?: "EDIT",
                            module = d.getString("module").orEmpty(),
                            title = d.getString("title").orEmpty(),
                            detail = d.getString("detail").orEmpty(),
                            changes = changes
                        )
                    } ?: emptyList()
                    trySend(entries)
                }
            })
        awaitClose { reg.remove() }
    }.catch { err ->
        if (err is CancellationException) throw err
        Log.e(TAG, "observeActivityLogs error", err)
    }

    suspend fun upsertStaffLink(ownerUid: String, staff: StaffMember): Result<Unit> {
        val email = staff.email.trim().lowercase()
        if (email.isBlank() || !email.contains("@")) return Result.success(Unit)
        return try {
            requireUserId()
            val payload = mapOf(
                "staffEmail" to email,
                "staffName" to staff.name.ifBlank { email.substringBefore("@") }.take(120),
                "ownerUid" to ownerUid,
                "accessMode" to staff.accessMode,
                "permissions" to staff.permissions.toMap(),
                "updatedAt" to DateUtils.nowIso()
            )
            db.collection(STAFF_LINKS).document(email).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(FirestoreErrorHandler.handleFirestoreError(e, FirestoreOperationType.WRITE, "$STAFF_LINKS/$email"))
        }
    }

    suspend fun deleteStaffLink(email: String): Result<Unit> {
        val clean = email.trim().lowercase()
        if (clean.isBlank()) return Result.success(Unit)
        return try {
            requireUserId()
            db.collection(STAFF_LINKS).document(clean).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(FirestoreErrorHandler.handleFirestoreError(e, FirestoreOperationType.DELETE, "$STAFF_LINKS/$clean"))
        }
    }

    suspend fun fetchSecurePinHash(ownerUid: String): String? {
        return try {
            db.collection(SECURE_PIN).document(ownerUid).get().await().getString("pinHash")
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    suspend fun saveSecurePinHash(ownerUid: String, pinHash: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection(SECURE_PIN).document(ownerUid).set(
                mapOf("pinHash" to pinHash, "updatedAt" to System.currentTimeMillis())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(FirestoreErrorHandler.handleFirestoreError(e, FirestoreOperationType.WRITE, "$SECURE_PIN/$ownerUid"))
        }
    }

    suspend fun saveUserUpi(uid: String, prefs: UpiPrefs): Result<Unit> {
        return try {
            requireUserId()
            db.collection(USER_UPI).document(uid).set(
                mapOf(
                    "upiId" to prefs.upiId.take(120),
                    "upiName" to prefs.upiName.take(120),
                    "updatedAt" to DateUtils.nowIso()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(FirestoreErrorHandler.handleFirestoreError(e, FirestoreOperationType.WRITE, "$USER_UPI/$uid"))
        }
    }
}
