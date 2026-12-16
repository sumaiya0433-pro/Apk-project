package com.example.viewmodel

import android.content.Context
import com.example.data.ShopMetaSnapshot
import com.example.data.ShopRepository
import com.example.model.ActivityLogEntry
import com.example.model.CashEntry
import com.example.model.DateUtils
import com.example.model.ExpenseItem
import com.example.model.FirestoreMappers
import com.example.model.IdGen
import com.example.model.InvestmentItem
import com.example.model.JobTicket
import com.example.model.KhataEntry
import com.example.model.KhataParty
import com.example.model.LoanItem
import com.example.model.NoteItem
import com.example.model.OrderItem
import com.example.model.PhoneDeal
import com.example.model.PinCrypto
import com.example.model.RecycleBinItem
import com.example.model.ShopBackupPayload
import com.example.model.ShopSettings
import com.example.model.StaffMember
import com.example.model.StaffPayout
import com.example.model.StockItem
import com.example.model.StockLog
import com.example.model.UserRoleContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope

data class ShopUiState(
    val ownerUid: String = "",
    val role: UserRoleContext = UserRoleContext(),
    val isLoading: Boolean = true,
    val syncBadge: String = "Cloud Sync",
    val meta: ShopMetaSnapshot = ShopMetaSnapshot(),
    val jobs: List<JobTicket> = emptyList(),
    val parties: List<KhataParty> = emptyList(),
    val stock: List<StockItem> = emptyList(),
    val cashEntries: List<CashEntry> = emptyList(),
    val phoneDeals: List<PhoneDeal> = emptyList(),
    val orders: List<OrderItem> = emptyList(),
    val staff: List<StaffMember> = emptyList(),
    val recycleBin: List<RecycleBinItem> = emptyList(),
    val activityLogs: List<ActivityLogEntry> = emptyList(),
    val hasConfiguredPin: Boolean = false,
    val pinUnlockedUntilMillis: Long = 0L,
    val undoRestoreBackup: ShopBackupPayload? = null,
    val toastMessage: String? = null,
    val errorMessage: String? = null
) {
    val isPinCurrentlyUnlocked: Boolean
        get() = !meta.settings.pinLockEnabled || !hasConfiguredPin ||
            System.currentTimeMillis() < pinUnlockedUntilMillis
}

class ShopViewModel(
    private val ownerUid: String,
    private val roleContext: UserRoleContext,
    private val repository: ShopRepository,
    appContext: Context
) : ViewModel() {

    private val prefs = appContext.getSharedPreferences("st_pin_prefs_$ownerUid", Context.MODE_PRIVATE)
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    private val _uiState = MutableStateFlow(
        ShopUiState(
            ownerUid = ownerUid,
            role = roleContext,
            hasConfiguredPin = !prefs.getString("pin_hash", null).isNullOrBlank()
        )
    )
    val uiState: StateFlow<ShopUiState> = _uiState.asStateFlow()

    // Track remote itemIds for staff safe-append compliance with Firestore rules
    private val remoteIds = mutableMapOf<String, List<String>>()

    init {
        startObservers()
        refreshCloudPin()
    }

    private fun startObservers() {
        viewModelScope.launch {
            repository.observeShopMeta(ownerUid).collect { meta ->
                _uiState.update { it.copy(meta = meta, isLoading = false, syncBadge = "Cloud Sync") }
            }
        }
        viewModelScope.launch {
            repository.observeModuleList(ownerUid, "jobs", FirestoreMappers::mapToJob).collect { (list, ids) ->
                remoteIds["jobs"] = ids
                _uiState.update { it.copy(jobs = list, isLoading = false) }
            }
        }
        viewModelScope.launch {
            repository.observeModuleList(ownerUid, "parties", FirestoreMappers::mapToParty).collect { (list, ids) ->
                remoteIds["parties"] = ids
                _uiState.update { it.copy(parties = list, isLoading = false) }
            }
        }
        viewModelScope.launch {
            repository.observeModuleList(ownerUid, "stock", FirestoreMappers::mapToStock).collect { (list, ids) ->
                remoteIds["stock"] = ids
                _uiState.update { it.copy(stock = list, isLoading = false) }
            }
        }
        viewModelScope.launch {
            repository.observeCashEntries(ownerUid).collect { list ->
                _uiState.update { it.copy(cashEntries = list, isLoading = false) }
            }
        }
        viewModelScope.launch {
            repository.observeModuleList(ownerUid, "phoneDeals", FirestoreMappers::mapToPhoneDeal).collect { (list, ids) ->
                remoteIds["phoneDeals"] = ids
                _uiState.update { it.copy(phoneDeals = list, isLoading = false) }
            }
        }
        viewModelScope.launch {
            repository.observeModuleList(ownerUid, "orders", FirestoreMappers::mapToOrder).collect { (list, ids) ->
                remoteIds["orders"] = ids
                _uiState.update { it.copy(orders = list, isLoading = false) }
            }
        }
        if (roleContext.isOwner || roleContext.hasPerm("staff")) {
            viewModelScope.launch {
                repository.observeModuleList(ownerUid, "staff", FirestoreMappers::mapToStaff).collect { (list, ids) ->
                    remoteIds["staff"] = ids
                    _uiState.update { it.copy(staff = list) }
                }
            }
        }
        if (roleContext.isOwner) {
            viewModelScope.launch {
                repository.observeModuleList(ownerUid, "recycleBin", FirestoreMappers::mapToRecycle).collect { (list, ids) ->
                    remoteIds["recycleBin"] = ids
                    _uiState.update { it.copy(recycleBin = list) }
                }
            }
            viewModelScope.launch {
                repository.observeActivityLogs(ownerUid).collect { logs ->
                    _uiState.update { it.copy(activityLogs = logs) }
                }
            }
        }
    }

    private fun refreshCloudPin() {
        if (!roleContext.isOwner) return
        viewModelScope.launch {
            val hash = repository.fetchSecurePinHash(ownerUid)
            if (!hash.isNullOrBlank()) {
                prefs.edit().putString("pin_hash", hash).apply()
                _uiState.update { it.copy(hasConfiguredPin = true) }
            }
        }
    }

    fun showToast(msg: String) {
        _uiState.update { it.copy(toastMessage = msg) }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    // ---------------- PIN Lock ----------------

    fun setOwnerPin(pin: String) {
        if (!roleContext.isOwner) return showToast("Only owner can configure PIN.")
        if (pin.length !in 4..6 || !pin.all { it.isDigit() }) {
            return showToast("PIN must be 4 to 6 digits.")
        }
        val hash = PinCrypto.hashPin(pin)
        prefs.edit().putString("pin_hash", hash).apply()
        _uiState.update {
            it.copy(
                hasConfiguredPin = true,
                pinUnlockedUntilMillis = System.currentTimeMillis() + 5 * 60_000L
            )
        }
        updateSettings(_uiState.value.meta.settings.copy(pinLockEnabled = true))
        viewModelScope.launch {
            repository.saveSecurePinHash(ownerUid, hash)
            showToast("Owner Security PIN enabled.")
        }
    }

    fun verifyOwnerPin(pin: String): Boolean {
        val hash = prefs.getString("pin_hash", null) ?: return false
        val ok = PinCrypto.verifyPin(pin, hash)
        if (ok) {
            _uiState.update { it.copy(pinUnlockedUntilMillis = System.currentTimeMillis() + 5 * 60_000L) }
            showToast("Unlocked for 5 minutes.")
        } else {
            showToast("Incorrect PIN.")
        }
        return ok
    }

    fun disableOwnerPin() {
        if (!roleContext.isOwner) return
        updateSettings(_uiState.value.meta.settings.copy(pinLockEnabled = false))
        showToast("PIN protection disabled.")
    }

    // ---------------- Photo Upload/Fetch ----------------

    suspend fun uploadPhotoDataUrl(dataUrl: String): String? {
        val res = repository.uploadPhoto(ownerUid, dataUrl)
        return res.getOrElse {
            showToast(it.message ?: "Photo upload failed")
            null
        }
    }

    suspend fun resolvePhotoDataUrl(photoRef: String): String? =
        repository.loadPhotoData(ownerUid, photoRef)

    // ---------------- Settings & Meta ----------------

    fun updateSettings(newSettings: ShopSettings) {
        if (!roleContext.isOwner) {
            // Staff can still save personal UPI preferences
            viewModelScope.launch {
                repository.saveUserUpi(roleContext.currentUid, newSettings.upiPrefs)
                _uiState.update { it.copy(meta = it.meta.copy(settings = newSettings)) }
                showToast("Preferences updated.")
            }
            return
        }
        val nextMeta = _uiState.value.meta.copy(settings = newSettings)
        _uiState.update { it.copy(meta = nextMeta) }
        viewModelScope.launch {
            val res = repository.saveShopMeta(ownerUid, nextMeta)
            if (res.isFailure) showToast(res.exceptionOrNull()?.message ?: "Failed to save settings")
            else showToast("Settings saved & synced.")
        }
    }

    // ---------------- Jobs & TC Service ----------------

    fun saveJob(job: JobTicket) {
        val state = _uiState.value
        val existing = state.jobs.firstOrNull { it.id == job.id }
        val isEdit = existing != null
        if (!roleContext.hasPerm(if (isEdit) "canEdit" else "canAdd")) {
            return showToast("Permission denied.")
        }

        val id = job.id.ifBlank { IdGen.next(if (job.ticketType == "TC_SERVICE") "TC" else "JOB") }
        val computedTotal = job.totalEffectiveBill
        val effectivePaid = maxOf(job.paid, job.advance)
        val payState = when {
            effectivePaid <= 0.0 -> "UNPAID"
            effectivePaid < computedTotal -> "ADVANCE"
            else -> "PAID"
        }

        val finalJob = job.copy(
            id = id,
            paid = effectivePaid,
            paymentState = payState,
            date = job.date.ifBlank { DateUtils.today() },
            time = job.time.ifBlank { DateUtils.nowTime() },
            enteredBy = if (isEdit) job.enteredBy.ifBlank { roleContext.actorName } else roleContext.actorName,
            enteredRole = if (isEdit) job.enteredRole else if (roleContext.staffMode) "STAFF" else "OWNER",
            updatedAt = DateUtils.nowIso()
        )

        val updatedList = if (isEdit) {
            state.jobs.map { if (it.id == id) finalJob else it }
        } else {
            listOf(finalJob) + state.jobs
        }

        viewModelScope.launch {
            val res = repository.saveModuleList(
                ownerUid = ownerUid,
                key = "jobs",
                itemsMaps = updatedList.map(FirestoreMappers::jobToMap),
                ids = updatedList.map { it.id },
                existingRemoteIds = remoteIds["jobs"].orEmpty(),
                isStaff = roleContext.staffMode
            )
            if (res.isFailure) {
                showToast(res.exceptionOrNull()?.message ?: "Failed to save job")
                return@launch
            }

            // Reconcile Stock Add-Ins delta
            reconcileJobStockAddIns(existing, finalJob)

            // Sync payment delta to Cashbook
            if (existing == null) {
                if (effectivePaid > 0.0) {
                    val splitCash = if (finalJob.payMode == "SPLIT") finalJob.cashPaid else if (finalJob.payMode == "CASH") effectivePaid else 0.0
                    val splitOnline = if (finalJob.payMode == "SPLIT") finalJob.onlinePaid else if (finalJob.payMode == "ONLINE") effectivePaid else 0.0
                    repository.upsertCashEntry(
                        ownerUid,
                        CashEntry(
                            id = IdGen.next("JC"),
                            ownerUid = ownerUid,
                            type = "IN",
                            mode = finalJob.payMode,
                            amt = effectivePaid,
                            cashAmt = splitCash,
                            onlineAmt = splitOnline,
                            date = finalJob.date,
                            time = DateUtils.nowTime(),
                            desc = "${if (finalJob.ticketType == "TC_SERVICE") "TC" else "Job"} ${finalJob.customer} (${finalJob.model})",
                            category = "Service",
                            linkedJobId = finalJob.id,
                            enteredBy = roleContext.actorName,
                            enteredRole = if (roleContext.staffMode) "STAFF" else "OWNER"
                        )
                    )
                }
            } else {
                val delta = finalJob.totalPaid - existing.totalPaid
                if (delta > 0.01) {
                    repository.upsertCashEntry(
                        ownerUid,
                        CashEntry(
                            id = IdGen.next("JADJ"),
                            ownerUid = ownerUid,
                            type = "IN",
                            mode = finalJob.payMode,
                            amt = delta,
                            date = DateUtils.today(),
                            time = DateUtils.nowTime(),
                            desc = "Extra payment: ${finalJob.customer} (${finalJob.model})",
                            category = "Service",
                            linkedJobId = finalJob.id,
                            enteredBy = roleContext.actorName,
                            enteredRole = if (roleContext.staffMode) "STAFF" else "OWNER"
                        )
                    )
                } else if (delta < -0.01) {
                    repository.upsertCashEntry(
                        ownerUid,
                        CashEntry(
                            id = IdGen.next("JREF"),
                            ownerUid = ownerUid,
                            type = "OUT",
                            mode = finalJob.payMode,
                            amt = kotlin.math.abs(delta),
                            date = DateUtils.today(),
                            time = DateUtils.nowTime(),
                            desc = "Refund/Adj: ${finalJob.customer} (${finalJob.model})",
                            category = "Service",
                            linkedJobId = finalJob.id,
                            enteredBy = roleContext.actorName,
                            enteredRole = if (roleContext.staffMode) "STAFF" else "OWNER"
                        )
                    )
                }
            }

            // TC Service Supplier Khata sync on COLLECT mode
            if (finalJob.ticketType == "TC_SERVICE" && finalJob.jobMode == "COLLECT" &&
                finalJob.supplierName.isNotBlank() && finalJob.cost > 0.0 && existing == null
            ) {
                syncSupplierKhataFromTc(finalJob)
            }

            repository.appendActivityLog(
                ownerUid = ownerUid,
                role = roleContext,
                action = if (isEdit) "EDIT" else "ADD",
                module = if (finalJob.ticketType == "TC_SERVICE") "Tc Service" else "Service",
                title = "${finalJob.customer} • ${finalJob.model}",
                detail = "Status ${finalJob.status} | Bill ₹${finalJob.totalEffectiveBill.toInt()} | Paid ₹${finalJob.totalPaid.toInt()}",
                changes = if (isEdit) listOf("Status: ${existing?.status} -> ${finalJob.status}", "Paid: ₹${existing?.totalPaid?.toInt()} -> ₹${finalJob.totalPaid.toInt()}") else listOf("Created ticket")
            )
            showToast(if (isEdit) "Ticket updated." else "Ticket saved.")
        }
    }

    fun collectJobDue(job: JobTicket, amountNow: Double, payMode: String, cashPart: Double = 0.0, onlinePart: Double = 0.0) {
        if (amountNow <= 0.0) return
        val newPaid = job.totalPaid + amountNow
        val updated = job.copy(
            paid = newPaid,
            payMode = payMode,
            cashPaid = if (payMode == "SPLIT") job.cashPaid + cashPart else job.cashPaid,
            onlinePaid = if (payMode == "SPLIT") job.onlinePaid + onlinePart else job.onlinePaid,
            dueCollectedAt = DateUtils.today(),
            status = if (newPaid >= job.totalEffectiveBill && job.status == "PROCESSING") "COMPLETE" else job.status
        )
        saveJob(updated)
    }

    fun deleteJob(job: JobTicket) {
        if (!roleContext.isOwner && !roleContext.hasPerm("canDelete")) {
            return showToast("Only owner can move items to Recycle Bin.")
        }
        val state = _uiState.value
        val remaining = state.jobs.filterNot { it.id == job.id }
        val binItem = RecycleBinItem(
            id = IdGen.next("BIN"),
            module = "jobs",
            title = "${job.customer} • ${job.model}",
            subtitle = "${job.ticketType} | Bill ₹${job.totalEffectiveBill.toInt()}",
            deletedAt = DateUtils.nowIso(),
            deletedBy = roleContext.actorName,
            payloadJson = json.encodeToString(job)
        )
        val nextBin = listOf(binItem) + state.recycleBin

        viewModelScope.launch {
            // Return linked stock add-ins
            reconcileJobStockAddIns(job, null)
            repository.saveModuleList(
                ownerUid, "jobs", remaining.map(FirestoreMappers::jobToMap),
                remaining.map { it.id }, remoteIds["jobs"].orEmpty(), isStaff = false
            )
            repository.saveModuleList(
                ownerUid, "recycleBin", nextBin.map(FirestoreMappers::recycleToMap),
                nextBin.map { it.id }, remoteIds["recycleBin"].orEmpty(), isStaff = false
            )
            repository.appendActivityLog(ownerUid, roleContext, "DELETE", "Service", binItem.title, "Moved to Recycle Bin")
            showToast("Moved to Recycle Bin.")
        }
    }

    private suspend fun reconcileJobStockAddIns(oldJob: JobTicket?, newJob: JobTicket?) {
        val currentStock = _uiState.value.stock.toMutableList()
        var changed = false

        fun adjust(stockId: String, deltaQty: Int, desc: String) {
            if (stockId.isBlank() || deltaQty == 0) return
            val idx = currentStock.indexOfFirst { it.id == stockId }
            if (idx >= 0) {
                val item = currentStock[idx]
                val nextQty = (item.qty + deltaQty).coerceAtLeast(0)
                val log = StockLog(
                    id = IdGen.next("SL"),
                    type = if (deltaQty > 0) "IN" else "OUT",
                    qty = kotlin.math.abs(deltaQty),
                    costPrice = item.buyPrice,
                    sellPrice = item.sellPrice,
                    date = DateUtils.today(),
                    desc = desc,
                    actor = roleContext.actorName
                )
                currentStock[idx] = item.copy(qty = nextQty, logs = item.logs + log, updatedAt = DateUtils.nowIso())
                changed = true
            }
        }

        oldJob?.addIns?.forEach { a -> adjust(a.stockId, +a.qty, "Returned from job ${oldJob.customer}") }
        newJob?.addIns?.forEach { a -> adjust(a.stockId, -a.qty, "Used on job ${newJob.customer}") }

        if (changed) {
            repository.saveModuleList(
                ownerUid, "stock", currentStock.map(FirestoreMappers::stockToMap),
                currentStock.map { it.id }, remoteIds["stock"].orEmpty(), isStaff = roleContext.staffMode
            )
        }
    }

    private suspend fun syncSupplierKhataFromTc(job: JobTicket) {
        val parties = _uiState.value.parties.toMutableList()
        val idx = parties.indexOfFirst {
            it.partyType == "SUPPLIER" && it.name.equals(job.supplierName.trim(), ignoreCase = true)
        }
        val entry = KhataEntry(
            id = IdGen.next("KE"),
            type = "GOT", // We received service/credit owed TO supplier -> negative balance (You Will Give)
            amt = job.cost,
            origAmt = job.cost,
            date = job.date,
            time = DateUtils.nowTime(),
            desc = "TC Collect: ${job.customer} (${job.model})",
            linkedJobId = job.id,
            enteredBy = roleContext.actorName
        )
        if (idx >= 0) {
            val p = parties[idx]
            parties[idx] = p.copy(entries = listOf(entry) + p.entries, updatedAt = DateUtils.nowIso())
        } else {
            parties.add(
                0,
                KhataParty(
                    id = IdGen.next("PTY"),
                    name = job.supplierName.trim(),
                    partyType = "SUPPLIER",
                    entries = listOf(entry),
                    updatedAt = DateUtils.nowIso()
                )
            )
        }
        repository.saveModuleList(
            ownerUid, "parties", parties.map(FirestoreMappers::partyToMap),
            parties.map { it.id }, remoteIds["parties"].orEmpty(), isStaff = roleContext.staffMode
        )
    }

    // ---------------- Khata ----------------

    fun saveParty(party: KhataParty) {
        val isEdit = _uiState.value.parties.any { it.id == party.id }
        val id = party.id.ifBlank { IdGen.next("PTY") }
        val normalized = party.copy(id = id, updatedAt = DateUtils.nowIso())
        val next = if (isEdit) _uiState.value.parties.map { if (it.id == id) normalized else it }
        else listOf(normalized) + _uiState.value.parties

        viewModelScope.launch {
            repository.saveModuleList(
                ownerUid, "parties", next.map(FirestoreMappers::partyToMap),
                next.map { it.id }, remoteIds["parties"].orEmpty(), isStaff = roleContext.staffMode
            )
            repository.appendActivityLog(ownerUid, roleContext, if (isEdit) "EDIT" else "ADD", "Khata", normalized.name, "${normalized.partyType} ledger")
            showToast(if (isEdit) "Party updated." else "Party added.")
        }
    }

    fun addKhataEntry(
        partyId: String,
        type: String,
        amount: Double,
        desc: String,
        payMode: String,
        stockItem: StockItem? = null,
        stockQty: Int = 0
    ) {
        val party = _uiState.value.parties.firstOrNull { it.id == partyId } ?: return
        val isReturn = type == "RETURN"
        val entry = KhataEntry(
            id = IdGen.next("KE"),
            type = type,
            amt = if (isReturn) 0.0 else amount,
            origAmt = amount,
            date = DateUtils.today(),
            time = DateUtils.nowTime(),
            desc = desc.ifBlank { if (isReturn) "Item Returned" else type },
            payMode = payMode,
            stockId = stockItem?.id.orEmpty(),
            stockName = stockItem?.name.orEmpty(),
            stockQty = stockQty,
            enteredBy = roleContext.actorName
        )
        val updatedParty = party.copy(entries = listOf(entry) + party.entries, updatedAt = DateUtils.nowIso())
        val nextParties = _uiState.value.parties.map { if (it.id == partyId) updatedParty else it }

        viewModelScope.launch {
            repository.saveModuleList(
                ownerUid, "parties", nextParties.map(FirestoreMappers::partyToMap),
                nextParties.map { it.id }, remoteIds["parties"].orEmpty(), isStaff = roleContext.staffMode
            )
            if (stockItem != null && stockQty > 0) {
                val delta = if (isReturn) +stockQty else -stockQty
                adjustStock(stockItem.id, if (delta > 0) "IN" else "OUT", kotlin.math.abs(delta), stockItem.buyPrice, stockItem.sellPrice, "Khata: ${party.name}")
            }
            repository.appendActivityLog(ownerUid, roleContext, "ADD", "Khata", "${party.name} ($type)", "₹${amount.toInt()} • ${entry.desc}")
            showToast("Khata entry saved.")
        }
    }

    fun deleteParty(party: KhataParty) {
        if (!roleContext.isOwner) return showToast("Only owner can delete Khata party.")
        val next = _uiState.value.parties.filterNot { it.id == party.id }
        val bin = RecycleBinItem(
            id = IdGen.next("BIN"), module = "parties", title = party.name,
            subtitle = "${party.partyType} • ${party.entries.size} entries",
            deletedAt = DateUtils.nowIso(), deletedBy = roleContext.actorName,
            payloadJson = json.encodeToString(party)
        )
        val nextBin = listOf(bin) + _uiState.value.recycleBin
        viewModelScope.launch {
            repository.saveModuleList(ownerUid, "parties", next.map(FirestoreMappers::partyToMap), next.map { it.id }, remoteIds["parties"].orEmpty(), false)
            repository.saveModuleList(ownerUid, "recycleBin", nextBin.map(FirestoreMappers::recycleToMap), nextBin.map { it.id }, remoteIds["recycleBin"].orEmpty(), false)
            repository.appendActivityLog(ownerUid, roleContext, "DELETE", "Khata", party.name, "Moved to Recycle Bin")
            showToast("Moved to Recycle Bin.")
        }
    }

    // ---------------- Stock ----------------

    fun saveStockItem(item: StockItem) {
        val isEdit = _uiState.value.stock.any { it.id == item.id }
        val id = item.id.ifBlank { IdGen.next("STK") }
        val normalized = item.copy(id = id, updatedAt = DateUtils.nowIso())
        val next = if (isEdit) _uiState.value.stock.map { if (it.id == id) normalized else it }
        else listOf(normalized) + _uiState.value.stock
        viewModelScope.launch {
            repository.saveModuleList(ownerUid, "stock", next.map(FirestoreMappers::stockToMap), next.map { it.id }, remoteIds["stock"].orEmpty(), roleContext.staffMode)
            repository.appendActivityLog(ownerUid, roleContext, if (isEdit) "EDIT" else "ADD", "Stock", normalized.name, "Qty ${normalized.qty}")
            showToast(if (isEdit) "Stock updated." else "Stock item added.")
        }
    }

    fun adjustStock(stockId: String, type: String, qty: Int, costPrice: Double, sellPrice: Double, desc: String) {
        if (qty <= 0) return
        val item = _uiState.value.stock.firstOrNull { it.id == stockId } ?: return
        val nextQty = if (type == "IN") item.qty + qty else (item.qty - qty).coerceAtLeast(0)
        val log = StockLog(
            id = IdGen.next("SL"), type = type, qty = qty,
            costPrice = costPrice, sellPrice = sellPrice,
            date = DateUtils.today(), desc = desc, actor = roleContext.actorName
        )
        val updated = item.copy(
            qty = nextQty,
            buyPrice = if (costPrice > 0) costPrice else item.buyPrice,
            sellPrice = if (sellPrice > 0) sellPrice else item.sellPrice,
            logs = item.logs + log,
            updatedAt = DateUtils.nowIso()
        )
        val next = _uiState.value.stock.map { if (it.id == stockId) updated else it }
        viewModelScope.launch {
            repository.saveModuleList(ownerUid, "stock", next.map(FirestoreMappers::stockToMap), next.map { it.id }, remoteIds["stock"].orEmpty(), roleContext.staffMode)
            showToast("Stock ${if (type == "IN") "+$qty" else "-$qty"} updated.")
        }
    }

    fun mergeDuplicateStock() {
        val grouped = _uiState.value.stock.groupBy { it.name.trim().lowercase() }
        if (grouped.size == _uiState.value.stock.size) return showToast("No duplicate items found.")
        val merged = grouped.values.map { list ->
            val primary = list.first()
            if (list.size == 1) primary else primary.copy(
                qty = list.sumOf { it.qty },
                logs = list.flatMap { it.logs }.takeLast(120),
                updatedAt = DateUtils.nowIso()
            )
        }
        viewModelScope.launch {
            repository.saveModuleList(ownerUid, "stock", merged.map(FirestoreMappers::stockToMap), merged.map { it.id }, remoteIds["stock"].orEmpty(), false)
            showToast("Duplicates merged (${_uiState.value.stock.size} -> ${merged.size}).")
        }
    }

    fun seedDisplayComboCatalog() {
        val existingNames = _uiState.value.stock.map { it.name.trim().lowercase() }.toSet()
        val sampleModels = listOf(
            "Samsung A12 / M12 Combo", "Samsung A21s Combo", "Samsung A32 / A51 OLED",
            "Redmi Note 10 / 10S AMOLED", "Redmi Note 11 / 12 Combo", "Redmi 9A / 9C / 10A Combo",
            "Realme C11 / C12 / C15 Combo", "Realme C35 / Narzo 50A Combo", "Realme 9i / 10 Pro Combo",
            "Vivo Y20 / Y21 / Y12s Combo", "Vivo Y16 / Y02 Combo", "Vivo T1 / V23 Combo",
            "Oppo A53 / A33 Combo", "Oppo A16 / A54 / F19 Combo", "Poco M3 / Redmi 9T Combo",
            "Infinix Hot 12 / Smart 6 Combo", "Tecno Spark 8 / 9 Combo", "iPhone 11 / 12 Display"
        )
        val toAdd = sampleModels
            .filter { it.lowercase() !in existingNames }
            .map { name ->
                StockItem(
                    id = IdGen.next("STK"),
                    name = name,
                    category = "Display Combo",
                    qty = 0,
                    minAlert = 2,
                    buyPrice = 650.0,
                    sellPrice = 1200.0,
                    updatedAt = DateUtils.nowIso()
                )
            }
        if (toAdd.isEmpty()) return showToast("Display Combo catalog already synced.")
        val next = _uiState.value.stock + toAdd
        viewModelScope.launch {
            repository.saveModuleList(ownerUid, "stock", next.map(FirestoreMappers::stockToMap), next.map { it.id }, remoteIds["stock"].orEmpty(), roleContext.staffMode)
            showToast("Added ${toAdd.size} Display Combos.")
        }
    }

    fun deleteStockItem(item: StockItem) {
        if (!roleContext.isOwner) return showToast("Only owner can delete stock.")
        val next = _uiState.value.stock.filterNot { it.id == item.id }
        val bin = RecycleBinItem(
            id = IdGen.next("BIN"), module = "stock", title = item.name,
            subtitle = "${item.category} • Qty ${item.qty}", deletedAt = DateUtils.nowIso(),
            deletedBy = roleContext.actorName, payloadJson = json.encodeToString(item)
        )
        val nextBin = listOf(bin) + _uiState.value.recycleBin
        viewModelScope.launch {
            repository.saveModuleList(ownerUid, "stock", next.map(FirestoreMappers::stockToMap), next.map { it.id }, remoteIds["stock"].orEmpty(), false)
            repository.saveModuleList(ownerUid, "recycleBin", nextBin.map(FirestoreMappers::recycleToMap), nextBin.map { it.id }, remoteIds["recycleBin"].orEmpty(), false)
            showToast("Moved to Recycle Bin.")
        }
    }

    // ---------------- Cashbook ----------------

    fun saveCashEntry(entry: CashEntry, stockItem: StockItem? = null, stockQty: Int = 0) {
        if (entry.amt <= 0.0) return showToast("Enter an amount greater than ₹0.")
        val profit = if (stockItem != null && stockQty > 0 && entry.type == "IN") {
            maxOf(0.0, entry.amt - stockItem.buyPrice * stockQty)
        } else entry.profit

        val finalEntry = entry.copy(
            id = entry.id.ifBlank { IdGen.next("CASH") },
            ownerUid = ownerUid,
            date = entry.date.ifBlank { DateUtils.today() },
            time = entry.time.ifBlank { DateUtils.nowTime() },
            stockId = stockItem?.id ?: entry.stockId,
            stockName = stockItem?.name ?: entry.stockName,
            stockQty = if (stockQty > 0) stockQty else entry.stockQty,
            profit = profit,
            enteredBy = entry.enteredBy.ifBlank { roleContext.actorName },
            enteredRole = if (roleContext.staffMode) "STAFF" else "OWNER"
        )

        viewModelScope.launch {
            val res = repository.upsertCashEntry(ownerUid, finalEntry)
            if (res.isFailure) {
                showToast(res.exceptionOrNull()?.message ?: "Failed to save cash entry")
                return@launch
            }
            if (stockItem != null && stockQty > 0 && entry.id.isBlank()) {
                adjustStock(stockItem.id, if (entry.type == "IN") "OUT" else "IN", stockQty, stockItem.buyPrice, entry.amt / stockQty, "Cashbook: ${finalEntry.desc}")
            }
            repository.appendActivityLog(ownerUid, roleContext, if (entry.id.isBlank()) "ADD" else "EDIT", "Cashbook", "${finalEntry.type} ₹${finalEntry.amt.toInt()}", finalEntry.desc)
            showToast("Cashbook entry saved.")
        }
    }

    fun deleteCashEntry(entry: CashEntry) {
        viewModelScope.launch {
            val res = repository.deleteCashEntry(ownerUid, entry.id)
            if (res.isFailure) showToast(res.exceptionOrNull()?.message ?: "Delete denied")
            else {
                repository.appendActivityLog(ownerUid, roleContext, "DELETE", "Cashbook", "${entry.type} ₹${entry.amt.toInt()}", entry.desc)
                showToast("Cash entry deleted.")
            }
        }
    }

    // ---------------- Phone Deals ----------------

    fun savePhoneDeal(deal: PhoneDeal, postToCashbook: Boolean = true) {
        val isEdit = _uiState.value.phoneDeals.any { it.id == deal.id }
        val id = deal.id.ifBlank { IdGen.next("PHD") }
        val normalized = deal.copy(
            id = id,
            date = deal.date.ifBlank { DateUtils.today() },
            enteredBy = deal.enteredBy.ifBlank { roleContext.actorName },
            updatedAt = DateUtils.nowIso()
        )
        val next = if (isEdit) _uiState.value.phoneDeals.map { if (it.id == id) normalized else it }
        else listOf(normalized) + _uiState.value.phoneDeals

        viewModelScope.launch {
            repository.saveModuleList(ownerUid, "phoneDeals", next.map(FirestoreMappers::phoneDealToMap), next.map { it.id }, remoteIds["phoneDeals"].orEmpty(), roleContext.staffMode)
            if (!isEdit && postToCashbook && normalized.paidAmount > 0.0) {
                repository.upsertCashEntry(
                    ownerUid,
                    CashEntry(
                        id = IdGen.next("PHC"),
                        ownerUid = ownerUid,
                        type = if (normalized.dealType == "SELL") "IN" else "OUT",
                        mode = normalized.payMode,
                        amt = normalized.paidAmount,
                        date = normalized.date,
                        time = DateUtils.nowTime(),
                        desc = "Phone ${normalized.dealType} (${normalized.condition}): ${normalized.brandModel} - ${normalized.partyName}",
                        category = "Phone Deal",
                        profit = normalized.profit,
                        enteredBy = roleContext.actorName
                    )
                )
            }
            repository.appendActivityLog(ownerUid, roleContext, if (isEdit) "EDIT" else "ADD", "Phone Deals", "${normalized.dealType} ${normalized.brandModel}", "₹${normalized.amount.toInt()}")
            showToast(if (isEdit) "Phone deal updated." else "Phone deal saved.")
        }
    }

    fun deletePhoneDeal(deal: PhoneDeal) {
        if (!roleContext.isOwner) return showToast("Only owner can delete phone deals.")
        val next = _uiState.value.phoneDeals.filterNot { it.id == deal.id }
        val bin = RecycleBinItem(
            id = IdGen.next("BIN"), module = "phoneDeals", title = deal.brandModel,
            subtitle = "${deal.dealType} • ${deal.partyName} • ₹${deal.amount.toInt()}",
            deletedAt = DateUtils.nowIso(), deletedBy = roleContext.actorName, payloadJson = json.encodeToString(deal)
        )
        val nextBin = listOf(bin) + _uiState.value.recycleBin
        viewModelScope.launch {
            repository.saveModuleList(ownerUid, "phoneDeals", next.map(FirestoreMappers::phoneDealToMap), next.map { it.id }, remoteIds["phoneDeals"].orEmpty(), false)
            repository.saveModuleList(ownerUid, "recycleBin", nextBin.map(FirestoreMappers::recycleToMap), nextBin.map { it.id }, remoteIds["recycleBin"].orEmpty(), false)
            showToast("Moved to Recycle Bin.")
        }
    }

    // ---------------- Orders ----------------

    fun saveOrder(order: OrderItem) {
        val existing = _uiState.value.orders.firstOrNull { it.id == order.id }
        val isEdit = existing != null
        val id = order.id.ifBlank { IdGen.next("ORD") }
        val normalized = order.copy(
            id = id,
            date = order.date.ifBlank { DateUtils.today() },
            enteredBy = order.enteredBy.ifBlank { roleContext.actorName },
            updatedAt = DateUtils.nowIso()
        )
        val next = if (isEdit) _uiState.value.orders.map { if (it.id == id) normalized else it }
        else listOf(normalized) + _uiState.value.orders

        viewModelScope.launch {
            repository.saveModuleList(ownerUid, "orders", next.map(FirestoreMappers::orderToMap), next.map { it.id }, remoteIds["orders"].orEmpty(), roleContext.staffMode)
            val deltaPaid = normalized.totalPaid - (existing?.totalPaid ?: 0.0)
            if (deltaPaid > 0.01) {
                repository.upsertCashEntry(
                    ownerUid,
                    CashEntry(
                        id = IdGen.next("OC"),
                        ownerUid = ownerUid,
                        type = "IN",
                        mode = normalized.payMode,
                        amt = deltaPaid,
                        cashAmt = normalized.cashAmt,
                        onlineAmt = normalized.onlineAmt,
                        date = DateUtils.today(),
                        time = DateUtils.nowTime(),
                        desc = "Order ${normalized.custName}: ${normalized.items}",
                        category = "Order",
                        linkedOrderId = normalized.id,
                        enteredBy = roleContext.actorName
                    )
                )
            }
            repository.appendActivityLog(ownerUid, roleContext, if (isEdit) "EDIT" else "ADD", "Orders", normalized.custName, "${normalized.status} • ${normalized.items}")
            showToast(if (isEdit) "Order updated." else "Order saved.")
        }
    }

    fun deleteOrder(order: OrderItem) {
        if (!roleContext.isOwner) return showToast("Only owner can delete orders.")
        val next = _uiState.value.orders.filterNot { it.id == order.id }
        val bin = RecycleBinItem(
            id = IdGen.next("BIN"), module = "orders", title = "${order.custName} • ${order.items}",
            subtitle = "${order.status} • ₹${order.totalAmt.toInt()}", deletedAt = DateUtils.nowIso(),
            deletedBy = roleContext.actorName, payloadJson = json.encodeToString(order)
        )
        val nextBin = listOf(bin) + _uiState.value.recycleBin
        viewModelScope.launch {
            repository.saveModuleList(ownerUid, "orders", next.map(FirestoreMappers::orderToMap), next.map { it.id }, remoteIds["orders"].orEmpty(), false)
            repository.saveModuleList(ownerUid, "recycleBin", nextBin.map(FirestoreMappers::recycleToMap), nextBin.map { it.id }, remoteIds["recycleBin"].orEmpty(), false)
            showToast("Moved to Recycle Bin.")
        }
    }

    // ---------------- Staff ----------------

    fun saveStaff(member: StaffMember) {
        if (!roleContext.isOwner) return showToast("Only owner can manage staff.")
        val existing = _uiState.value.staff.firstOrNull { it.id == member.id }
        val isEdit = existing != null
        val id = member.id.ifBlank { IdGen.next("STF") }
        val normalized = member.copy(
            id = id,
            email = member.email.trim().lowercase(),
            joiningDate = member.joiningDate.ifBlank { DateUtils.today() },
            updatedAt = DateUtils.nowIso()
        )
        val next = if (isEdit) _uiState.value.staff.map { if (it.id == id) normalized else it }
        else listOf(normalized) + _uiState.value.staff

        viewModelScope.launch {
            repository.saveModuleList(ownerUid, "staff", next.map(FirestoreMappers::staffToMap), next.map { it.id }, remoteIds["staff"].orEmpty(), false)
            if (existing != null && existing.email.isNotBlank() && !existing.email.equals(normalized.email, ignoreCase = true)) {
                repository.deleteStaffLink(existing.email)
            }
            if (normalized.email.isNotBlank()) {
                repository.upsertStaffLink(ownerUid, normalized)
            }
            showToast(if (isEdit) "Staff updated." else "Staff added & role synced.")
        }
    }

    fun markStaffAttendance(staffId: String, date: String, status: String) {
        if (!roleContext.isOwner) return
        val s = _uiState.value.staff.firstOrNull { it.id == staffId } ?: return
        val nextAtt = s.attendance.toMutableMap().apply {
            if (status.isBlank()) remove(date) else put(date, status)
        }
        saveStaff(s.copy(attendance = nextAtt))
    }

    fun recordStaffPayout(staffId: String, amount: Double, payMode: String, note: String) {
        if (!roleContext.isOwner || amount <= 0.0) return
        val s = _uiState.value.staff.firstOrNull { it.id == staffId } ?: return
        val payout = StaffPayout(
            id = IdGen.next("PAY"), amount = amount, date = DateUtils.today(),
            payMode = payMode, note = note.ifBlank { "Salary Payout" }
        )
        val updated = s.copy(payouts = listOf(payout) + s.payouts)
        saveStaff(updated)
        viewModelScope.launch {
            repository.upsertCashEntry(
                ownerUid,
                CashEntry(
                    id = IdGen.next("SAL"),
                    ownerUid = ownerUid,
                    type = "OUT",
                    mode = payMode,
                    amt = amount,
                    date = DateUtils.today(),
                    time = DateUtils.nowTime(),
                    desc = "Salary: ${s.name} (${payout.note})",
                    category = "Salary",
                    enteredBy = roleContext.actorName
                )
            )
        }
    }

    fun deleteStaff(member: StaffMember) {
        if (!roleContext.isOwner) return
        val next = _uiState.value.staff.filterNot { it.id == member.id }
        val bin = RecycleBinItem(
            id = IdGen.next("BIN"), module = "staff", title = member.name,
            subtitle = "${member.roleTitle} • ${member.email}", deletedAt = DateUtils.nowIso(),
            deletedBy = roleContext.actorName, payloadJson = json.encodeToString(member)
        )
        val nextBin = listOf(bin) + _uiState.value.recycleBin
        viewModelScope.launch {
            repository.saveModuleList(ownerUid, "staff", next.map(FirestoreMappers::staffToMap), next.map { it.id }, remoteIds["staff"].orEmpty(), false)
            repository.saveModuleList(ownerUid, "recycleBin", nextBin.map(FirestoreMappers::recycleToMap), nextBin.map { it.id }, remoteIds["recycleBin"].orEmpty(), false)
            if (member.email.isNotBlank()) repository.deleteStaffLink(member.email)
            showToast("Staff moved to Recycle Bin.")
        }
    }

    // ---------------- Notes & Finance (Owner) ----------------

    fun saveNote(note: NoteItem) {
        val m = _uiState.value.meta
        val id = note.id.ifBlank { IdGen.next("NOTE") }
        val norm = note.copy(id = id, date = note.date.ifBlank { DateUtils.today() }, updatedAt = DateUtils.nowIso())
        val exists = m.notes.any { it.id == id }
        val nextNotes = if (exists) m.notes.map { if (it.id == id) norm else it } else listOf(norm) + m.notes
        persistMeta(m.copy(notes = nextNotes), if (exists) "Note updated." else "Note added.")
    }

    fun deleteNote(noteId: String) {
        val m = _uiState.value.meta
        persistMeta(m.copy(notes = m.notes.filterNot { it.id == noteId }), "Note deleted.")
    }

    fun saveLoan(loan: LoanItem) {
        val m = _uiState.value.meta
        val id = loan.id.ifBlank { IdGen.next("LN") }
        val norm = loan.copy(id = id, startDate = loan.startDate.ifBlank { DateUtils.today() }, updatedAt = DateUtils.nowIso())
        val exists = m.loans.any { it.id == id }
        val next = if (exists) m.loans.map { if (it.id == id) norm else it } else listOf(norm) + m.loans
        persistMeta(m.copy(loans = next), if (exists) "Loan updated." else "Loan added.")
    }

    fun deleteLoan(loanId: String) {
        val m = _uiState.value.meta
        persistMeta(m.copy(loans = m.loans.filterNot { it.id == loanId }), "Loan deleted.")
    }

    fun saveInvestment(inv: InvestmentItem) {
        val m = _uiState.value.meta
        val id = inv.id.ifBlank { IdGen.next("INV") }
        val norm = inv.copy(id = id, date = inv.date.ifBlank { DateUtils.today() }, updatedAt = DateUtils.nowIso())
        val exists = m.investments.any { it.id == id }
        val next = if (exists) m.investments.map { if (it.id == id) norm else it } else listOf(norm) + m.investments
        persistMeta(m.copy(investments = next), if (exists) "Investment updated." else "Investment added.")
    }

    fun deleteInvestment(invId: String) {
        val m = _uiState.value.meta
        persistMeta(m.copy(investments = m.investments.filterNot { it.id == invId }), "Investment deleted.")
    }

    fun saveExpense(exp: ExpenseItem) {
        val m = _uiState.value.meta
        val id = exp.id.ifBlank { IdGen.next("EXP") }
        val norm = exp.copy(id = id, date = exp.date.ifBlank { DateUtils.today() }, updatedAt = DateUtils.nowIso())
        val exists = m.expenses.any { it.id == id }
        val next = if (exists) m.expenses.map { if (it.id == id) norm else it } else listOf(norm) + m.expenses
        persistMeta(m.copy(expenses = next), if (exists) "Expense updated." else "Expense added.")
    }

    fun deleteExpense(expId: String) {
        val m = _uiState.value.meta
        persistMeta(m.copy(expenses = m.expenses.filterNot { it.id == expId }), "Expense deleted.")
    }

    private fun persistMeta(nextMeta: ShopMetaSnapshot, msg: String) {
        if (!roleContext.isOwner) return showToast("Only owner can edit Finance & Notes.")
        _uiState.update { it.copy(meta = nextMeta) }
        viewModelScope.launch {
            val res = repository.saveShopMeta(ownerUid, nextMeta)
            if (res.isFailure) showToast(res.exceptionOrNull()?.message ?: "Save failed")
            else showToast(msg)
        }
    }

    // ---------------- Recycle Bin & Backup ----------------

    fun restoreFromRecycleBin(item: RecycleBinItem) {
        if (!roleContext.isOwner) return
        val remainingBin = _uiState.value.recycleBin.filterNot { it.id == item.id }
        viewModelScope.launch {
            runCatching {
                when (item.module) {
                    "jobs" -> {
                        val job = json.decodeFromString<JobTicket>(item.payloadJson)
                        val next = listOf(job) + _uiState.value.jobs
                        repository.saveModuleList(ownerUid, "jobs", next.map(FirestoreMappers::jobToMap), next.map { it.id }, remoteIds["jobs"].orEmpty(), false)
                        reconcileJobStockAddIns(null, job)
                    }
                    "parties" -> {
                        val p = json.decodeFromString<KhataParty>(item.payloadJson)
                        val next = listOf(p) + _uiState.value.parties
                        repository.saveModuleList(ownerUid, "parties", next.map(FirestoreMappers::partyToMap), next.map { it.id }, remoteIds["parties"].orEmpty(), false)
                    }
                    "stock" -> {
                        val s = json.decodeFromString<StockItem>(item.payloadJson)
                        val next = listOf(s) + _uiState.value.stock
                        repository.saveModuleList(ownerUid, "stock", next.map(FirestoreMappers::stockToMap), next.map { it.id }, remoteIds["stock"].orEmpty(), false)
                    }
                    "phoneDeals" -> {
                        val d = json.decodeFromString<PhoneDeal>(item.payloadJson)
                        val next = listOf(d) + _uiState.value.phoneDeals
                        repository.saveModuleList(ownerUid, "phoneDeals", next.map(FirestoreMappers::phoneDealToMap), next.map { it.id }, remoteIds["phoneDeals"].orEmpty(), false)
                    }
                    "orders" -> {
                        val o = json.decodeFromString<OrderItem>(item.payloadJson)
                        val next = listOf(o) + _uiState.value.orders
                        repository.saveModuleList(ownerUid, "orders", next.map(FirestoreMappers::orderToMap), next.map { it.id }, remoteIds["orders"].orEmpty(), false)
                    }
                    "staff" -> {
                        val st = json.decodeFromString<StaffMember>(item.payloadJson)
                        val next = listOf(st) + _uiState.value.staff
                        repository.saveModuleList(ownerUid, "staff", next.map(FirestoreMappers::staffToMap), next.map { it.id }, remoteIds["staff"].orEmpty(), false)
                        if (st.email.isNotBlank()) repository.upsertStaffLink(ownerUid, st)
                    }
                }
                repository.saveModuleList(ownerUid, "recycleBin", remainingBin.map(FirestoreMappers::recycleToMap), remainingBin.map { it.id }, remoteIds["recycleBin"].orEmpty(), false)
                showToast("Restored ${item.title}.")
            }.onFailure {
                showToast("Unable to restore item: ${it.message}")
            }
        }
    }

    fun purgeRecycleBinItem(item: RecycleBinItem) {
        if (!roleContext.isOwner) return
        val next = _uiState.value.recycleBin.filterNot { it.id == item.id }
        viewModelScope.launch {
            repository.saveModuleList(ownerUid, "recycleBin", next.map(FirestoreMappers::recycleToMap), next.map { it.id }, remoteIds["recycleBin"].orEmpty(), false)
            showToast("Permanently removed.")
        }
    }

    fun exportBackupJson(): String {
        val s = _uiState.value
        val payload = ShopBackupPayload(
            exportedAt = DateUtils.nowIso(),
            ownerUid = ownerUid,
            settings = s.meta.settings,
            jobs = s.jobs,
            parties = s.parties,
            stock = s.stock,
            cashEntries = s.cashEntries,
            phoneDeals = s.phoneDeals,
            orders = s.orders,
            notes = s.meta.notes,
            loans = s.meta.loans,
            investments = s.meta.investments,
            expenses = s.meta.expenses,
            staff = s.staff,
            recycleBin = s.recycleBin
        )
        return json.encodeToString(payload)
    }

    fun restoreFromBackupJson(rawJson: String, merge: Boolean = true) {
        if (!roleContext.isOwner) return showToast("Only owner can restore backups.")
        runCatching {
            val backup = json.decodeFromString<ShopBackupPayload>(rawJson)
            val cur = _uiState.value
            val snapshot = ShopBackupPayload(
                exportedAt = DateUtils.nowIso(),
                ownerUid = ownerUid,
                settings = cur.meta.settings,
                jobs = cur.jobs,
                parties = cur.parties,
                stock = cur.stock,
                cashEntries = cur.cashEntries,
                phoneDeals = cur.phoneDeals,
                orders = cur.orders,
                notes = cur.meta.notes,
                loans = cur.meta.loans,
                investments = cur.meta.investments,
                expenses = cur.meta.expenses,
                staff = cur.staff,
                recycleBin = cur.recycleBin
            )
            _uiState.update { it.copy(undoRestoreBackup = snapshot) }

            val mergedJobs = if (merge) (cur.jobs + backup.jobs).distinctBy { it.id } else backup.jobs
            val mergedParties = if (merge) (cur.parties + backup.parties).distinctBy { it.id } else backup.parties
            val mergedStock = if (merge) (cur.stock + backup.stock).distinctBy { it.id } else backup.stock
            val mergedDeals = if (merge) (cur.phoneDeals + backup.phoneDeals).distinctBy { it.id } else backup.phoneDeals
            val mergedOrders = if (merge) (cur.orders + backup.orders).distinctBy { it.id } else backup.orders
            val mergedStaff = if (merge) (cur.staff + backup.staff).distinctBy { it.id } else backup.staff

            viewModelScope.launch {
                repository.saveModuleList(ownerUid, "jobs", mergedJobs.map(FirestoreMappers::jobToMap), mergedJobs.map { it.id }, remoteIds["jobs"].orEmpty(), false)
                repository.saveModuleList(ownerUid, "parties", mergedParties.map(FirestoreMappers::partyToMap), mergedParties.map { it.id }, remoteIds["parties"].orEmpty(), false)
                repository.saveModuleList(ownerUid, "stock", mergedStock.map(FirestoreMappers::stockToMap), mergedStock.map { it.id }, remoteIds["stock"].orEmpty(), false)
                repository.saveModuleList(ownerUid, "phoneDeals", mergedDeals.map(FirestoreMappers::phoneDealToMap), mergedDeals.map { it.id }, remoteIds["phoneDeals"].orEmpty(), false)
                repository.saveModuleList(ownerUid, "orders", mergedOrders.map(FirestoreMappers::orderToMap), mergedOrders.map { it.id }, remoteIds["orders"].orEmpty(), false)
                repository.saveModuleList(ownerUid, "staff", mergedStaff.map(FirestoreMappers::staffToMap), mergedStaff.map { it.id }, remoteIds["staff"].orEmpty(), false)
                backup.cashEntries.forEach { repository.upsertCashEntry(ownerUid, it) }
                showToast(if (merge) "Backup merged successfully!" else "Backup restored!")
            }
        }.onFailure {
            showToast("Invalid backup JSON: ${it.message}")
        }
    }

    fun undoLastRestore() {
        val snap = _uiState.value.undoRestoreBackup ?: return
        restoreFromBackupJson(json.encodeToString(snap), merge = false)
        _uiState.update { it.copy(undoRestoreBackup = null) }
    }
}
