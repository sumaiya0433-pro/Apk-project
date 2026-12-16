package com.example.model

import androidx.annotation.Keep
import kotlinx.serialization.Serializable

@Keep
@Serializable
enum class ShopThemeId(val id: String, val label: String, val darkScheme: Boolean) {
    AMBER("amber", "Amber Gold", true),
    CYAN("cyan", "Electric Cyan", true),
    GREEN("green", "Emerald Shop", true),
    PURPLE("purple", "Royal Violet", true),
    DAYLIGHT("daylight", "Daylight Pro", false),
    VELVET("velvet", "Velvet Eclipse", true);

    companion object {
        fun fromId(raw: String?): ShopThemeId =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: AMBER
    }
}

@Keep
@Serializable
enum class NavDestination(val id: String, val label: String, val permKey: String) {
    HOME("home", "Home", "home"),
    JOBS("jobs", "Service", "jobs"),
    TC("tc", "Tc Service", "tc"),
    KHATA("khata", "Khata", "khata"),
    STOCK("stock", "Stock", "stock"),
    CASH("cash", "Cashbook", "cash"),
    PHONES("phones", "Phones", "phones"),
    ORDERS("orders", "Orders", "orders"),
    NOTE("note", "Notes", "note"),
    STAFF("staff", "Staff", "staff"),
    FINANCE("finance", "Finance", "finance"),
    ACTIVITY("activity", "Activity", "activity"),
    SETTINGS("settings", "Settings", "settings");

    companion object {
        fun fromId(id: String?): NavDestination =
            entries.firstOrNull { it.id == id } ?: HOME
    }
}

@Keep
@Serializable
data class StaffPermissions(
    val jobs: Boolean = true,
    val tc: Boolean = true,
    val khata: Boolean = true,
    val phones: Boolean = false,
    val staff: Boolean = false,
    val stock: Boolean = true,
    val note: Boolean = false,
    val orders: Boolean = true,
    val finance: Boolean = false,
    val cash: Boolean = false,
    val activity: Boolean = false,
    val settings: Boolean = false,
    val dashboards: Boolean = false,
    val selectStock: Boolean = true,
    val canAdd: Boolean = true,
    val canEdit: Boolean = true,
    val canDelete: Boolean = false,
    val canPayAdv: Boolean = false,
    val logout: Boolean = true
) {
    fun allows(permKey: String): Boolean = when (permKey) {
        "home", "logout" -> true
        "jobs" -> jobs
        "tc" -> tc
        "khata" -> khata
        "phones" -> phones
        "staff" -> staff
        "stock" -> stock
        "note" -> note
        "orders" -> orders
        "finance" -> finance
        "cash" -> cash
        "activity" -> activity
        "settings" -> settings
        "dashboards" -> dashboards
        "selectStock" -> selectStock
        "canAdd" -> canAdd
        "canEdit" -> canEdit
        "canDelete" -> canDelete
        "canPayAdv" -> canPayAdv
        else -> false
    }

    fun toMap(): Map<String, Boolean> = mapOf(
        "jobs" to jobs,
        "tc" to tc,
        "khata" to khata,
        "phones" to phones,
        "staff" to staff,
        "stock" to stock,
        "note" to note,
        "orders" to orders,
        "finance" to finance,
        "cash" to cash,
        "activity" to activity,
        "settings" to settings,
        "dashboards" to dashboards,
        "selectStock" to selectStock,
        "canAdd" to canAdd,
        "canEdit" to canEdit,
        "canDelete" to canDelete,
        "canPayAdv" to canPayAdv,
        "logout" to logout
    )

    companion object {
        fun full(): StaffPermissions = StaffPermissions(
            jobs = true, tc = true, khata = true, phones = true, staff = true,
            stock = true, note = true, orders = true, finance = true, cash = true,
            activity = true, settings = true, dashboards = true, selectStock = true,
            canAdd = true, canEdit = true, canDelete = true, canPayAdv = true, logout = true
        )

        fun fromMap(map: Map<String, Any?>?): StaffPermissions {
            if (map == null) return StaffPermissions()
            fun b(k: String, d: Boolean) = (map[k] as? Boolean) ?: d
            return StaffPermissions(
                jobs = b("jobs", true),
                tc = b("tc", true),
                khata = b("khata", true),
                phones = b("phones", false),
                staff = b("staff", false),
                stock = b("stock", true),
                note = b("note", false),
                orders = b("orders", true),
                finance = b("finance", false),
                cash = b("cash", false),
                activity = b("activity", false),
                settings = b("settings", false),
                dashboards = b("dashboards", false),
                selectStock = b("selectStock", true),
                canAdd = b("canAdd", true),
                canEdit = b("canEdit", true),
                canDelete = b("canDelete", false),
                canPayAdv = b("canPayAdv", false),
                logout = b("logout", true)
            )
        }
    }
}

@Keep
@Serializable
data class UserRoleContext(
    val currentUid: String = "",
    val ownerUid: String = "",
    val actorEmail: String = "",
    val actorName: String = "Owner",
    val staffMode: Boolean = false,
    val accessMode: String = "FULL",
    val permissions: StaffPermissions = StaffPermissions.full()
) {
    val isOwner: Boolean get() = !staffMode && currentUid.isNotBlank() && currentUid == ownerUid
    fun hasPerm(key: String): Boolean =
        if (isOwner || (staffMode && accessMode == "FULL")) true else permissions.allows(key)
}

@Keep
@Serializable
data class JobAddIn(
    val id: String = "",
    val name: String = "",
    val amount: Double = 0.0,
    val stockId: String = "",
    val qty: Int = 1,
    val cost: Double = 0.0
)

@Keep
@Serializable
data class JobTicket(
    val id: String = "",
    val ticketType: String = "SERVICE", // SERVICE or TC_SERVICE
    val jobMode: String = "PICKUP",     // PICKUP / DELIVERY / SUBMIT / COLLECT
    val customer: String = "",
    val phone: String = "",
    val supplierName: String = "",
    val supplierId: String = "",
    val model: String = "",
    val fault: String = "",
    val status: String = "PROCESSING",  // TC_SERVICE, PROCESSING, COMPLETE, FAILED
    val bill: Double = 0.0,
    val advance: Double = 0.0,
    val paid: Double = 0.0,
    val cost: Double = 0.0,
    val paymentState: String = "UNPAID", // UNPAID, ADVANCE, PAID
    val payMode: String = "CASH",        // CASH, ONLINE, SPLIT
    val cashPaid: Double = 0.0,
    val onlinePaid: Double = 0.0,
    val date: String = "",
    val time: String = "",
    val dueCollectedAt: String = "",
    val lockPass: String = "",
    val lockPattern: String = "",
    val warrantyDays: Int = 0,
    val warrantyNote: String = "",
    val partsUsed: String = "",
    val addIns: List<JobAddIn> = emptyList(),
    val stockDeducted: Boolean = false,
    val photoRef: String = "",
    val notes: String = "",
    val enteredBy: String = "",
    val enteredRole: String = "OWNER",
    val updatedAt: String = ""
) {
    val totalEffectiveBill: Double get() = bill + addIns.sumOf { it.amount }
    val totalCost: Double get() = cost + addIns.sumOf { it.cost * it.qty }
    val totalPaid: Double get() = maxOf(paid, advance)
    val dueAmount: Double get() = maxOf(0.0, totalEffectiveBill - totalPaid)
}

@Keep
@Serializable
data class KhataEntry(
    val id: String = "",
    val type: String = "GAVE",   // GAVE, GOT, RETURN
    val amt: Double = 0.0,
    val origAmt: Double = 0.0,
    val date: String = "",
    val time: String = "",
    val desc: String = "",
    val payMode: String = "CASH",
    val stockId: String = "",
    val stockName: String = "",
    val stockQty: Int = 0,
    val linkedJobId: String = "",
    val linkedOrderId: String = "",
    val enteredBy: String = ""
)

@Keep
@Serializable
data class KhataParty(
    val id: String = "",
    val name: String = "",
    val phone: String = "",
    val partyType: String = "CUSTOMER", // CUSTOMER or SUPPLIER
    val address: String = "",
    val entries: List<KhataEntry> = emptyList(),
    val updatedAt: String = ""
) {
    val netBalance: Double
        get() = entries.sumOf {
            when (it.type) {
                "GAVE" -> it.amt
                "GOT" -> -it.amt
                else -> 0.0 // RETURN is Rs 0 net impact
            }
        }
}

@Keep
@Serializable
data class StockLog(
    val id: String = "",
    val type: String = "IN", // IN or OUT
    val qty: Int = 0,
    val costPrice: Double = 0.0,
    val sellPrice: Double = 0.0,
    val date: String = "",
    val desc: String = "",
    val actor: String = ""
)

@Keep
@Serializable
data class StockItem(
    val id: String = "",
    val name: String = "",
    val category: String = "Display Combo",
    val qty: Int = 0,
    val minAlert: Int = 2,
    val buyPrice: Double = 0.0,
    val sellPrice: Double = 0.0,
    val supplier: String = "",
    val sku: String = "",
    val logs: List<StockLog> = emptyList(),
    val updatedAt: String = ""
)

@Keep
@Serializable
data class CashEntry(
    val id: String = "",
    val ownerUid: String = "",
    val type: String = "IN", // IN or OUT
    val mode: String = "CASH", // CASH, ONLINE, UPI, SPLIT
    val amt: Double = 0.0,
    val cashAmt: Double = 0.0,
    val onlineAmt: Double = 0.0,
    val date: String = "",
    val time: String = "",
    val desc: String = "",
    val category: String = "Shop",
    val stockId: String = "",
    val stockName: String = "",
    val stockQty: Int = 0,
    val profit: Double = 0.0,
    val photoRef: String = "",
    val linkedJobId: String = "",
    val linkedOrderId: String = "",
    val enteredBy: String = "",
    val enteredRole: String = "OWNER",
    val updatedAt: String = ""
)

@Keep
@Serializable
data class PhoneDeal(
    val id: String = "",
    val dealType: String = "SELL", // BUY or SELL
    val condition: String = "OLD", // OLD or NEW
    val brandModel: String = "",
    val imei1: String = "",
    val imei2: String = "",
    val partyName: String = "",
    val partyPhone: String = "",
    val amount: Double = 0.0,
    val buyCost: Double = 0.0,
    val paidAmount: Double = 0.0,
    val payMode: String = "CASH",
    val warrantyText: String = "",
    val terms: String = "",
    val date: String = "",
    val photoRef: String = "",
    val notes: String = "",
    val enteredBy: String = "",
    val updatedAt: String = ""
) {
    val dueAmount: Double get() = maxOf(0.0, amount - paidAmount)
    val profit: Double get() = if (dealType == "SELL" && buyCost > 0) amount - buyCost else 0.0
}

@Keep
@Serializable
data class OrderItem(
    val id: String = "",
    val custName: String = "",
    val custPhone: String = "",
    val items: String = "",
    val category: String = "General",
    val status: String = "Order Book", // Order Book, Collect Order, Complete Order, Delivery Order, Cancel Order
    val totalAmt: Double = 0.0,
    val advanceAmt: Double = 0.0,
    val paidAmt: Double = 0.0,
    val payMode: String = "CASH",
    val cashAmt: Double = 0.0,
    val onlineAmt: Double = 0.0,
    val supplierName: String = "",
    val date: String = "",
    val photoRef: String = "",
    val notes: String = "",
    val enteredBy: String = "",
    val updatedAt: String = ""
) {
    val totalPaid: Double get() = maxOf(paidAmt, advanceAmt)
    val dueAmount: Double get() = maxOf(0.0, totalAmt - totalPaid)
}

@Keep
@Serializable
data class NoteItem(
    val id: String = "",
    val title: String = "",
    val body: String = "",
    val priority: String = "MEDIUM", // HIGH, MEDIUM, LOW
    val date: String = "",
    val photoRef: String = "",
    val pinned: Boolean = false,
    val updatedAt: String = ""
)

@Keep
@Serializable
data class LoanItem(
    val id: String = "",
    val name: String = "",
    val bankName: String = "",
    val accountNo: String = "",
    val category: String = "Shop Loan",
    val principal: Double = 0.0,
    val annualRate: Double = 12.0,
    val tenureMonths: Int = 12,
    val emiAmount: Double = 0.0,
    val startDate: String = "",
    val manualPaidMonths: Int = 0,
    val autoCountMonths: Boolean = true,
    val notes: String = "",
    val updatedAt: String = ""
)

@Keep
@Serializable
data class InvestmentItem(
    val id: String = "",
    val name: String = "",
    val type: String = "SIP", // Mutual Fund, SIP, Stocks, Gold, FD, Other
    val invested: Double = 0.0,
    val currentValue: Double = 0.0,
    val date: String = "",
    val note: String = "",
    val updatedAt: String = ""
) {
    val gainLoss: Double get() = currentValue - invested
}

@Keep
@Serializable
data class ExpenseItem(
    val id: String = "",
    val title: String = "",
    val category: String = "Rent",
    val amount: Double = 0.0,
    val date: String = "",
    val payMode: String = "CASH",
    val note: String = "",
    val updatedAt: String = ""
)

@Keep
@Serializable
data class StaffPayout(
    val id: String = "",
    val amount: Double = 0.0,
    val date: String = "",
    val payMode: String = "CASH",
    val note: String = ""
)

@Keep
@Serializable
data class StaffMember(
    val id: String = "",
    val name: String = "",
    val phone: String = "",
    val email: String = "",
    val roleTitle: String = "Technician",
    val salaryType: String = "MONTHLY", // MONTHLY or DAILY
    val baseSalary: Double = 0.0,
    val joiningDate: String = "",
    val accessMode: String = "LIMITED", // FULL or LIMITED
    val permissions: StaffPermissions = StaffPermissions(),
    val attendance: Map<String, String> = emptyMap(), // YYYY-MM-DD -> P, A, H, PL
    val attOff: Map<String, Boolean> = emptyMap(),
    val autoAttendance: Boolean = false,
    val payouts: List<StaffPayout> = emptyList(),
    val updatedAt: String = ""
)

@Keep
@Serializable
data class RecycleBinItem(
    val id: String = "",
    val module: String = "", // jobs, tc, khata, stock, phones, orders, note, staff
    val title: String = "",
    val subtitle: String = "",
    val deletedAt: String = "",
    val deletedBy: String = "",
    val payloadJson: String = ""
)

@Keep
@Serializable
data class ActivityLogEntry(
    val id: String = "",
    val ownerUid: String = "",
    val tsMillis: Long = 0L,
    val tsClient: String = "",
    val actorName: String = "",
    val actorEmail: String = "",
    val actorRole: String = "OWNER",
    val action: String = "EDIT", // ADD, EDIT, DELETE
    val module: String = "",
    val title: String = "",
    val detail: String = "",
    val changes: List<String> = emptyList()
)

@Keep
@Serializable
data class UpiPrefs(
    val upiId: String = "sumaiyatelecom@upi",
    val upiName: String = "Sumaiya Telecom",
    val paySoundEnabled: Boolean = true
)

@Keep
@Serializable
data class ClockPrefs(
    val showAnalog: Boolean = true,
    val showDigital: Boolean = true,
    val use24Hour: Boolean = false,
    val showSeconds: Boolean = true,
    val style: String = "GLASS", // GLASS, NEON, MINIMAL
    val customLabel: String = "NANDIGRAM • LIVE",
    val hideClock: Boolean = false
)

@Keep
@Serializable
data class ShopSettings(
    val shopName: String = "Sumaiya Telecom",
    val shopTagline: String = "Fast Repair • Genuine Spares • Trusted Khata",
    val themeId: String = "amber",
    val useDynamicColor: Boolean = false,
    val fontScale: Float = 1.0f,
    val upiPrefs: UpiPrefs = UpiPrefs(),
    val clockPrefs: ClockPrefs = ClockPrefs(),
    val defaultTab: String = "home",
    val visibleTabs: List<String> = NavDestination.entries.map { it.id },
    val stockCategories: List<String> = listOf(
        "Display Combo", "Battery", "Charging Flex", "Speaker & Mic",
        "Back Glass", "Tempered Glass", "IC & Board", "Accessories", "General"
    ),
    val orderCategories: List<String> = listOf("General", "Display", "Battery", "Accessory", "IC/Part"),
    val pinLockEnabled: Boolean = false
)

@Keep
@Serializable
data class ShopBackupPayload(
    val version: Int = 2,
    val exportedAt: String = "",
    val ownerUid: String = "",
    val settings: ShopSettings = ShopSettings(),
    val jobs: List<JobTicket> = emptyList(),
    val parties: List<KhataParty> = emptyList(),
    val stock: List<StockItem> = emptyList(),
    val cashEntries: List<CashEntry> = emptyList(),
    val phoneDeals: List<PhoneDeal> = emptyList(),
    val orders: List<OrderItem> = emptyList(),
    val notes: List<NoteItem> = emptyList(),
    val loans: List<LoanItem> = emptyList(),
    val investments: List<InvestmentItem> = emptyList(),
    val expenses: List<ExpenseItem> = emptyList(),
    val staff: List<StaffMember> = emptyList(),
    val recycleBin: List<RecycleBinItem> = emptyList()
)
