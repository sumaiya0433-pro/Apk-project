package com.example.model

import java.util.UUID

object IdGen {
    fun next(prefix: String): String {
        val raw = UUID.randomUUID().toString().replace("-", "").take(12)
        val cleanPrefix = prefix.replace(Regex("[^a-zA-Z0-9_-]"), "")
        return "${cleanPrefix}_${System.currentTimeMillis()}_$raw"
    }
}

private fun Any?.asStr(default: String = ""): String = this?.toString() ?: default
private fun Any?.asDbl(default: Double = 0.0): Double = when (this) {
    is Number -> this.toDouble()
    is String -> this.toDoubleOrNull() ?: default
    else -> default
}
private fun Any?.asInt(default: Int = 0): Int = when (this) {
    is Number -> this.toInt()
    is String -> this.toDoubleOrNull()?.toInt() ?: default
    else -> default
}
private fun Any?.asBool(default: Boolean = false): Boolean = when (this) {
    is Boolean -> this
    is String -> this.equals("true", ignoreCase = true)
    else -> default
}
@Suppress("UNCHECKED_CAST")
private fun Any?.asMapList(): List<Map<String, Any?>> =
    (this as? List<*>)?.mapNotNull { it as? Map<String, Any?> } ?: emptyList()

@Suppress("UNCHECKED_CAST")
private fun Any?.asStrMap(): Map<String, Any?> = (this as? Map<String, Any?>) ?: emptyMap()

object FirestoreMappers {

    fun jobToMap(j: JobTicket): Map<String, Any?> = mapOf(
        "id" to j.id,
        "ticketType" to j.ticketType,
        "jobMode" to j.jobMode,
        "customer" to j.customer,
        "phone" to j.phone,
        "supplierName" to j.supplierName,
        "supplierId" to j.supplierId,
        "model" to j.model,
        "fault" to j.fault,
        "status" to j.status,
        "bill" to j.bill,
        "advance" to j.advance,
        "paid" to j.paid,
        "cost" to j.cost,
        "paymentState" to j.paymentState,
        "payMode" to j.payMode,
        "cashPaid" to j.cashPaid,
        "onlinePaid" to j.onlinePaid,
        "date" to j.date,
        "time" to j.time,
        "dueCollectedAt" to j.dueCollectedAt,
        "lockPass" to j.lockPass,
        "lockPattern" to j.lockPattern,
        "warrantyDays" to j.warrantyDays,
        "warrantyNote" to j.warrantyNote,
        "partsUsed" to j.partsUsed,
        "addIns" to j.addIns.map {
            mapOf("id" to it.id, "name" to it.name, "amount" to it.amount, "stockId" to it.stockId, "qty" to it.qty, "cost" to it.cost)
        },
        "stockDeducted" to j.stockDeducted,
        "photoRef" to j.photoRef,
        "notes" to j.notes,
        "enteredBy" to j.enteredBy,
        "enteredRole" to j.enteredRole,
        "updatedAt" to j.updatedAt
    )

    fun mapToJob(m: Map<String, Any?>): JobTicket {
        val addIns = m["addIns"].asMapList().map { a ->
            JobAddIn(
                id = a["id"].asStr(),
                name = a["name"].asStr(),
                amount = a["amount"].asDbl(),
                stockId = a["stockId"].asStr(),
                qty = a["qty"].asInt(1),
                cost = a["cost"].asDbl()
            )
        }
        return JobTicket(
            id = m["id"].asStr(),
            ticketType = m["ticketType"].asStr("SERVICE"),
            jobMode = m["jobMode"].asStr("PICKUP"),
            customer = m["customer"].asStr(),
            phone = m["phone"].asStr(),
            supplierName = m["supplierName"].asStr(),
            supplierId = m["supplierId"].asStr(),
            model = m["model"].asStr(),
            fault = m["fault"].asStr(),
            status = m["status"].asStr("PROCESSING"),
            bill = m["bill"].asDbl(),
            advance = m["advance"].asDbl(),
            paid = m["paid"].asDbl(),
            cost = m["cost"].asDbl(),
            paymentState = m["paymentState"].asStr("UNPAID"),
            payMode = m["payMode"].asStr("CASH"),
            cashPaid = m["cashPaid"].asDbl(),
            onlinePaid = m["onlinePaid"].asDbl(),
            date = m["date"].asStr(),
            time = m["time"].asStr(),
            dueCollectedAt = m["dueCollectedAt"].asStr(),
            lockPass = m["lockPass"].asStr(),
            lockPattern = m["lockPattern"].asStr(),
            warrantyDays = m["warrantyDays"].asInt(),
            warrantyNote = m["warrantyNote"].asStr(),
            partsUsed = m["partsUsed"].asStr(),
            addIns = addIns,
            stockDeducted = m["stockDeducted"].asBool(),
            photoRef = m["photoRef"].asStr(m["photo"].asStr()),
            notes = m["notes"].asStr(),
            enteredBy = m["enteredBy"].asStr(),
            enteredRole = m["enteredRole"].asStr("OWNER"),
            updatedAt = m["updatedAt"].asStr()
        )
    }

    fun partyToMap(p: KhataParty): Map<String, Any?> = mapOf(
        "id" to p.id,
        "name" to p.name,
        "phone" to p.phone,
        "partyType" to p.partyType,
        "address" to p.address,
        "updatedAt" to p.updatedAt,
        "entries" to p.entries.map { e ->
            mapOf(
                "id" to e.id, "type" to e.type, "amt" to e.amt, "origAmt" to e.origAmt,
                "date" to e.date, "time" to e.time, "desc" to e.desc, "payMode" to e.payMode,
                "stockId" to e.stockId, "stockName" to e.stockName, "stockQty" to e.stockQty,
                "linkedJobId" to e.linkedJobId, "linkedOrderId" to e.linkedOrderId,
                "enteredBy" to e.enteredBy
            )
        }
    )

    fun mapToParty(m: Map<String, Any?>): KhataParty {
        val entries = m["entries"].asMapList().map { e ->
            KhataEntry(
                id = e["id"].asStr(),
                type = e["type"].asStr("GAVE"),
                amt = e["amt"].asDbl(),
                origAmt = e["origAmt"].asDbl(),
                date = e["date"].asStr(),
                time = e["time"].asStr(),
                desc = e["desc"].asStr(),
                payMode = e["payMode"].asStr("CASH"),
                stockId = e["stockId"].asStr(),
                stockName = e["stockName"].asStr(),
                stockQty = e["stockQty"].asInt(),
                linkedJobId = e["linkedJobId"].asStr(),
                linkedOrderId = e["linkedOrderId"].asStr(),
                enteredBy = e["enteredBy"].asStr()
            )
        }
        return KhataParty(
            id = m["id"].asStr(),
            name = m["name"].asStr(),
            phone = m["phone"].asStr(),
            partyType = m["partyType"].asStr("CUSTOMER"),
            address = m["address"].asStr(),
            entries = entries,
            updatedAt = m["updatedAt"].asStr()
        )
    }

    fun stockToMap(s: StockItem): Map<String, Any?> = mapOf(
        "id" to s.id,
        "name" to s.name,
        "category" to s.category,
        "qty" to s.qty,
        "minAlert" to s.minAlert,
        "buyPrice" to s.buyPrice,
        "sellPrice" to s.sellPrice,
        "supplier" to s.supplier,
        "sku" to s.sku,
        "updatedAt" to s.updatedAt,
        "logs" to s.logs.takeLast(120).map { l ->
            mapOf(
                "id" to l.id, "type" to l.type, "qty" to l.qty,
                "costPrice" to l.costPrice, "sellPrice" to l.sellPrice,
                "date" to l.date, "desc" to l.desc, "actor" to l.actor
            )
        }
    )

    fun mapToStock(m: Map<String, Any?>): StockItem {
        val logs = m["logs"].asMapList().map { l ->
            StockLog(
                id = l["id"].asStr(),
                type = l["type"].asStr("IN"),
                qty = l["qty"].asInt(),
                costPrice = l["costPrice"].asDbl(),
                sellPrice = l["sellPrice"].asDbl(),
                date = l["date"].asStr(),
                desc = l["desc"].asStr(),
                actor = l["actor"].asStr()
            )
        }
        return StockItem(
            id = m["id"].asStr(),
            name = m["name"].asStr(),
            category = m["category"].asStr("General"),
            qty = m["qty"].asInt(),
            minAlert = m["minAlert"].asInt(2),
            buyPrice = m["buyPrice"].asDbl(),
            sellPrice = m["sellPrice"].asDbl(),
            supplier = m["supplier"].asStr(),
            sku = m["sku"].asStr(),
            logs = logs,
            updatedAt = m["updatedAt"].asStr()
        )
    }

    fun cashToMap(c: CashEntry): Map<String, Any?> {
        val m = mutableMapOf<String, Any?>(
            "id" to c.id,
            "ownerUid" to c.ownerUid,
            "type" to c.type,
            "mode" to c.mode.take(20),
            "amt" to c.amt,
            "cashAmt" to c.cashAmt,
            "onlineAmt" to c.onlineAmt,
            "date" to c.date.take(32),
            "time" to c.time,
            "desc" to c.desc.take(500),
            "category" to c.category,
            "stockId" to c.stockId,
            "stockName" to c.stockName,
            "stockQty" to c.stockQty,
            "profit" to c.profit,
            "photoRef" to c.photoRef,
            "enteredBy" to c.enteredBy,
            "enteredRole" to c.enteredRole,
            "updatedAt" to c.updatedAt
        )
        if (c.linkedJobId.isNotBlank()) m["linkedJobId"] = c.linkedJobId
        if (c.linkedOrderId.isNotBlank()) m["linkedOrderId"] = c.linkedOrderId
        return m
    }

    fun mapToCash(docId: String, m: Map<String, Any?>): CashEntry = CashEntry(
        id = m["id"].asStr(docId),
        ownerUid = m["ownerUid"].asStr(),
        type = m["type"].asStr("IN"),
        mode = m["mode"].asStr("CASH"),
        amt = m["amt"].asDbl(),
        cashAmt = m["cashAmt"].asDbl(),
        onlineAmt = m["onlineAmt"].asDbl(),
        date = m["date"].asStr(),
        time = m["time"].asStr(),
        desc = m["desc"].asStr(),
        category = m["category"].asStr("Shop"),
        stockId = m["stockId"].asStr(),
        stockName = m["stockName"].asStr(),
        stockQty = m["stockQty"].asInt(),
        profit = m["profit"].asDbl(),
        photoRef = m["photoRef"].asStr(),
        linkedJobId = m["linkedJobId"].asStr(),
        linkedOrderId = m["linkedOrderId"].asStr(),
        enteredBy = m["enteredBy"].asStr(),
        enteredRole = m["enteredRole"].asStr("OWNER"),
        updatedAt = m["updatedAt"].asStr()
    )

    fun phoneDealToMap(d: PhoneDeal): Map<String, Any?> = mapOf(
        "id" to d.id, "dealType" to d.dealType, "condition" to d.condition,
        "brandModel" to d.brandModel, "imei1" to d.imei1, "imei2" to d.imei2,
        "partyName" to d.partyName, "partyPhone" to d.partyPhone,
        "amount" to d.amount, "buyCost" to d.buyCost, "paidAmount" to d.paidAmount,
        "payMode" to d.payMode, "warrantyText" to d.warrantyText, "terms" to d.terms,
        "date" to d.date, "photoRef" to d.photoRef, "notes" to d.notes,
        "enteredBy" to d.enteredBy, "updatedAt" to d.updatedAt
    )

    fun mapToPhoneDeal(m: Map<String, Any?>): PhoneDeal = PhoneDeal(
        id = m["id"].asStr(),
        dealType = m["dealType"].asStr("SELL"),
        condition = m["condition"].asStr("OLD"),
        brandModel = m["brandModel"].asStr(),
        imei1 = m["imei1"].asStr(),
        imei2 = m["imei2"].asStr(),
        partyName = m["partyName"].asStr(),
        partyPhone = m["partyPhone"].asStr(),
        amount = m["amount"].asDbl(),
        buyCost = m["buyCost"].asDbl(),
        paidAmount = m["paidAmount"].asDbl(),
        payMode = m["payMode"].asStr("CASH"),
        warrantyText = m["warrantyText"].asStr(),
        terms = m["terms"].asStr(),
        date = m["date"].asStr(),
        photoRef = m["photoRef"].asStr(),
        notes = m["notes"].asStr(),
        enteredBy = m["enteredBy"].asStr(),
        updatedAt = m["updatedAt"].asStr()
    )

    fun orderToMap(o: OrderItem): Map<String, Any?> = mapOf(
        "id" to o.id, "custName" to o.custName, "custPhone" to o.custPhone,
        "items" to o.items, "category" to o.category, "status" to o.status,
        "totalAmt" to o.totalAmt, "advanceAmt" to o.advanceAmt, "paidAmt" to o.paidAmt,
        "payMode" to o.payMode, "cashAmt" to o.cashAmt, "onlineAmt" to o.onlineAmt,
        "supplierName" to o.supplierName, "date" to o.date, "photoRef" to o.photoRef,
        "notes" to o.notes, "enteredBy" to o.enteredBy, "updatedAt" to o.updatedAt
    )

    fun mapToOrder(m: Map<String, Any?>): OrderItem = OrderItem(
        id = m["id"].asStr(),
        custName = m["custName"].asStr(),
        custPhone = m["custPhone"].asStr(),
        items = m["items"].asStr(),
        category = m["category"].asStr("General"),
        status = m["status"].asStr("Order Book"),
        totalAmt = m["totalAmt"].asDbl(),
        advanceAmt = m["advanceAmt"].asDbl(),
        paidAmt = m["paidAmt"].asDbl(),
        payMode = m["payMode"].asStr("CASH"),
        cashAmt = m["cashAmt"].asDbl(),
        onlineAmt = m["onlineAmt"].asDbl(),
        supplierName = m["supplierName"].asStr(),
        date = m["date"].asStr(),
        photoRef = m["photoRef"].asStr(),
        notes = m["notes"].asStr(),
        enteredBy = m["enteredBy"].asStr(),
        updatedAt = m["updatedAt"].asStr()
    )

    fun staffToMap(s: StaffMember): Map<String, Any?> = mapOf(
        "id" to s.id, "name" to s.name, "phone" to s.phone, "email" to s.email,
        "roleTitle" to s.roleTitle, "salaryType" to s.salaryType, "baseSalary" to s.baseSalary,
        "joiningDate" to s.joiningDate, "accessMode" to s.accessMode,
        "permissions" to s.permissions.toMap(),
        "attendance" to s.attendance,
        "attOff" to s.attOff,
        "autoAttendance" to s.autoAttendance,
        "payouts" to s.payouts.map { p ->
            mapOf("id" to p.id, "amount" to p.amount, "date" to p.date, "payMode" to p.payMode, "note" to p.note)
        },
        "updatedAt" to s.updatedAt
    )

    fun mapToStaff(m: Map<String, Any?>): StaffMember {
        val attRaw = m["attendance"].asStrMap()
        val att = attRaw.mapValues { (_, v) -> v.asStr() }
        val offRaw = m["attOff"].asStrMap()
        val attOff = offRaw.mapValues { (_, v) -> v.asBool() }
        val payouts = m["payouts"].asMapList().map { p ->
            StaffPayout(
                id = p["id"].asStr(),
                amount = p["amount"].asDbl(),
                date = p["date"].asStr(),
                payMode = p["payMode"].asStr("CASH"),
                note = p["note"].asStr()
            )
        }
        return StaffMember(
            id = m["id"].asStr(),
            name = m["name"].asStr(),
            phone = m["phone"].asStr(),
            email = m["email"].asStr(),
            roleTitle = m["roleTitle"].asStr("Technician"),
            salaryType = m["salaryType"].asStr("MONTHLY"),
            baseSalary = m["baseSalary"].asDbl(),
            joiningDate = m["joiningDate"].asStr(),
            accessMode = m["accessMode"].asStr("LIMITED"),
            permissions = StaffPermissions.fromMap(m["permissions"].asStrMap()),
            attendance = att,
            attOff = attOff,
            autoAttendance = m["autoAttendance"].asBool(),
            payouts = payouts,
            updatedAt = m["updatedAt"].asStr()
        )
    }

    fun recycleToMap(r: RecycleBinItem): Map<String, Any?> = mapOf(
        "id" to r.id, "module" to r.module, "title" to r.title, "subtitle" to r.subtitle,
        "deletedAt" to r.deletedAt, "deletedBy" to r.deletedBy, "payloadJson" to r.payloadJson
    )

    fun mapToRecycle(m: Map<String, Any?>): RecycleBinItem = RecycleBinItem(
        id = m["id"].asStr(),
        module = m["module"].asStr(),
        title = m["title"].asStr(),
        subtitle = m["subtitle"].asStr(),
        deletedAt = m["deletedAt"].asStr(),
        deletedBy = m["deletedBy"].asStr(),
        payloadJson = m["payloadJson"].asStr()
    )

    fun noteToMap(n: NoteItem): Map<String, Any?> = mapOf(
        "id" to n.id, "title" to n.title, "body" to n.body, "priority" to n.priority,
        "date" to n.date, "photoRef" to n.photoRef, "pinned" to n.pinned, "updatedAt" to n.updatedAt
    )

    fun mapToNote(m: Map<String, Any?>): NoteItem = NoteItem(
        id = m["id"].asStr(), title = m["title"].asStr(), body = m["body"].asStr(),
        priority = m["priority"].asStr("MEDIUM"), date = m["date"].asStr(),
        photoRef = m["photoRef"].asStr(), pinned = m["pinned"].asBool(), updatedAt = m["updatedAt"].asStr()
    )

    fun loanToMap(l: LoanItem): Map<String, Any?> = mapOf(
        "id" to l.id, "name" to l.name, "bankName" to l.bankName, "accountNo" to l.accountNo,
        "category" to l.category, "principal" to l.principal, "annualRate" to l.annualRate,
        "tenureMonths" to l.tenureMonths, "emiAmount" to l.emiAmount, "startDate" to l.startDate,
        "manualPaidMonths" to l.manualPaidMonths, "autoCountMonths" to l.autoCountMonths,
        "notes" to l.notes, "updatedAt" to l.updatedAt
    )

    fun mapToLoan(m: Map<String, Any?>): LoanItem = LoanItem(
        id = m["id"].asStr(), name = m["name"].asStr(), bankName = m["bankName"].asStr(),
        accountNo = m["accountNo"].asStr(), category = m["category"].asStr("Shop Loan"),
        principal = m["principal"].asDbl(), annualRate = m["annualRate"].asDbl(12.0),
        tenureMonths = m["tenureMonths"].asInt(12), emiAmount = m["emiAmount"].asDbl(),
        startDate = m["startDate"].asStr(), manualPaidMonths = m["manualPaidMonths"].asInt(),
        autoCountMonths = m["autoCountMonths"].asBool(true), notes = m["notes"].asStr(),
        updatedAt = m["updatedAt"].asStr()
    )

    fun invToMap(i: InvestmentItem): Map<String, Any?> = mapOf(
        "id" to i.id, "name" to i.name, "type" to i.type, "invested" to i.invested,
        "currentValue" to i.currentValue, "date" to i.date, "note" to i.note, "updatedAt" to i.updatedAt
    )

    fun mapToInv(m: Map<String, Any?>): InvestmentItem = InvestmentItem(
        id = m["id"].asStr(), name = m["name"].asStr(), type = m["type"].asStr("SIP"),
        invested = m["invested"].asDbl(), currentValue = m["currentValue"].asDbl(),
        date = m["date"].asStr(), note = m["note"].asStr(), updatedAt = m["updatedAt"].asStr()
    )

    fun expToMap(e: ExpenseItem): Map<String, Any?> = mapOf(
        "id" to e.id, "title" to e.title, "category" to e.category, "amount" to e.amount,
        "date" to e.date, "payMode" to e.payMode, "note" to e.note, "updatedAt" to e.updatedAt
    )

    fun mapToExp(m: Map<String, Any?>): ExpenseItem = ExpenseItem(
        id = m["id"].asStr(), title = m["title"].asStr(), category = m["category"].asStr("Rent"),
        amount = m["amount"].asDbl(), date = m["date"].asStr(), payMode = m["payMode"].asStr("CASH"),
        note = m["note"].asStr(), updatedAt = m["updatedAt"].asStr()
    )
}
