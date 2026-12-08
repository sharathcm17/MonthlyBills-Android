package com.example.monthlybills

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.example.monthlybills.data.*
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale

private val Green = Color(0xFF087F6B)
private val Mint = Color(0xFF58D6B2)
private val Orange = Color(0xFFE6A45B)
private val LightCanvas = Color(0xFFF3F6F5)
private val LightInk = Color(0xFF172B2A)
private val LightMuted = Color(0xFF748581)

class MainActivity : FragmentActivity() {
    private val requestPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) requestPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        BillReminderWorker.schedule(this)
        val prefs = getSharedPreferences("monthly_bills_settings", MODE_PRIVATE)
        val dao = AppDatabase.get(this).billDao()
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        if (prefs.getBoolean("biometric_lock", false) && BiometricManager.from(this).canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
            prefs.edit().putBoolean("biometric_lock", false).apply()
        }
        var unlock by mutableStateOf(!prefs.getBoolean("biometric_lock", false))
        setContent {
            var themeChoice by remember { mutableStateOf(prefs.getString("theme", "system") ?: "system") }
            val dark = when (themeChoice) {
                "dark" -> true
                "light" -> false
                else -> androidx.compose.foundation.isSystemInDarkTheme()
            }
            val colors = if (dark) darkColorScheme(
                primary = Mint, onPrimary = Color(0xFF06251F), secondary = Color(0xFF9DB9B2),
                background = Color(0xFF0B1220), surface = Color(0xFF141F2E),
                surfaceVariant = Color(0xFF202D3D), onBackground = Color(0xFFEAF2F0),
                onSurface = Color(0xFFEAF2F0), onSurfaceVariant = Color(0xFFA5B5B1)
            ) else lightColorScheme(
                primary = Green, onPrimary = Color.White, secondary = Color(0xFF577A72),
                background = LightCanvas, surface = Color.White, surfaceVariant = Color(0xFFE8EFEC),
                onBackground = LightInk, onSurface = LightInk, onSurfaceVariant = LightMuted
            )
            MaterialTheme(colorScheme = colors) {
                if (!unlock) {
                    LockScreen(onUnlock = { authenticate { unlock = true } })
                } else {
                    BillsApp(
                        dao = dao,
                        themeChoice = themeChoice,
                        onThemeChange = { themeChoice = it; prefs.edit().putString("theme", it).apply() },
                        onAdd = { bill -> lifecycleScope.launch { dao.insertBill(bill) } },
                        onUpdate = { bill -> lifecycleScope.launch { dao.updateBill(bill) } },
                        onDelete = { bill -> lifecycleScope.launch { dao.deleteBill(bill) } },
                        onSetMonthAmount = { id, amount, month -> lifecycleScope.launch { dao.setMonthlyAmount(MonthlyAmount(id, month, amount)) } },
                        onPaid = { bill, month, amount -> lifecycleScope.launch { dao.markPaid(Payment(bill.id, month, amountPaid = amount)) } },
                        onUndoPaid = { bill, month -> lifecycleScope.launch { dao.undoPayment(bill.id, month) } },
                        onBiometricChanged = { enabled ->
                            if (!enabled) {
                                prefs.edit().putBoolean("biometric_lock", false).apply()
                                true
                            } else if (BiometricManager.from(this).canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS) {
                                prefs.edit().putBoolean("biometric_lock", true).apply()
                                authenticate { unlock = true }
                                true
                            } else false
                        }
                    )
                }
            }
        }
    }

    private fun authenticate(onSuccess: () -> Unit) {
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        if (BiometricManager.from(this).canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) return
        val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { onSuccess() }
        })
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock Monthly Bills")
            .setSubtitle("Use fingerprint, face or your device screen lock")
            .setAllowedAuthenticators(authenticators)
            .build()
        prompt.authenticate(info)
    }
}

@Composable
private fun LockScreen(onUnlock: () -> Unit) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Default.Lock, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(54.dp))
        Spacer(Modifier.height(16.dp))
        Text("Monthly Bills is locked", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Authenticate to view your bills and payment history", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(22.dp))
        Button(onClick = onUnlock) { Text("Unlock with biometrics") }
    }
}

@Composable
private fun BillsApp(
    dao: BillDao,
    themeChoice: String,
    onThemeChange: (String) -> Unit,
    onAdd: (Bill) -> Unit,
    onUpdate: (Bill) -> Unit,
    onDelete: (Bill) -> Unit,
    onSetMonthAmount: (Long, Double, String) -> Unit,
    onPaid: (Bill, String, Double) -> Unit,
    onUndoPaid: (Bill, String) -> Unit,
    onBiometricChanged: (Boolean) -> Boolean
) {
    val bills by dao.observeBills().collectAsState(initial = emptyList())
    val payments by dao.observePayments().collectAsState(initial = emptyList())
    val today = LocalDate.now()
    val monthKey = today.toString().substring(0, 7)
    val monthLabel = remember(monthKey) { SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date()) }
    val monthlyAmounts by dao.observeMonthlyAmounts(monthKey).collectAsState(initial = emptyList())
    val amountMap = monthlyAmounts.associate { it.billId to it.amount }
    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Bill?>(null) }
    var showHistory by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf("All categories") }
    var statusFilter by remember { mutableStateOf("All statuses") }
    val paidIds = payments.filter { it.monthKey == monthKey }.map { it.billId }.toSet()
    val currentAmount: (Bill) -> Double = { amountMap[it.id] ?: it.amount }
    val paidTotal = bills.filter { it.id in paidIds }.sumOf { currentAmount(it) }
    val total = bills.sumOf { currentAmount(it) }
    val fmt = remember { NumberFormat.getCurrencyInstance(Locale("en", "IN")) }
    val categories = listOf("All categories") + bills.map { it.category }.distinct().sorted()
    val filtered = bills.filter { bill ->
        val matchesSearch = bill.name.contains(search, true) || bill.category.contains(search, true)
        val matchesCategory = categoryFilter == "All categories" || bill.category == categoryFilter
        val overdue = bill.id !in paidIds && today.dayOfMonth > bill.dueDay
        val status = when (statusFilter) {
            "Paid" -> bill.id in paidIds
            "Pending" -> bill.id !in paidIds && !overdue
            "Overdue" -> overdue
            else -> true
        }
        matchesSearch && matchesCategory && status
    }.sortedWith(compareBy<Bill> { it.dueDay }.thenBy { it.name })

    when {
        showEditor -> BillEditor(
            initial = editing,
            monthAmount = editing?.let { currentAmount(it) },
            onDismiss = { showEditor = false; editing = null },
            onSave = { bill, monthValue ->
                if (editing == null) onAdd(bill) else {
                    onUpdate(bill)
                    onSetMonthAmount(bill.id, monthValue, monthKey)
                }
                showEditor = false; editing = null
            }
        )
        showHistory -> HistoryScreen(bills, payments, onBack = { showHistory = false })
        else -> Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            floatingActionButton = { FloatingActionButton(onClick = { editing = null; showEditor = true }, shape = RoundedCornerShape(18.dp), containerColor = MaterialTheme.colorScheme.primary, contentColor = Color.White, elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 7.dp)) { Icon(Icons.Default.Add, contentDescription = "Add bill", modifier = Modifier.size(27.dp)) } }
        ) { padding ->
            LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(15.dp)) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("YOUR FINANCES, IN CONTROL", color = MaterialTheme.colorScheme.primary, fontSize = 10.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
                            Text("Monthly Bills", fontSize = 29.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onBackground)
                            Text("A clearer view of what’s due", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        }
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
                            IconButton(onClick = { showHistory = true }) { Icon(Icons.Default.History, contentDescription = "Payment history", tint = MaterialTheme.colorScheme.onSurface) }
                        }
                        Spacer(Modifier.width(7.dp))
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
                            IconButton(onClick = { showSettings = true }) { Icon(Icons.Default.Settings, contentDescription = "Settings", tint = MaterialTheme.colorScheme.onSurface) }
                        }
                    }
                }
                item {
                    Box(
                        Modifier.fillMaxWidth()
                            .background(Brush.linearGradient(listOf(Color(0xFF102B35), Color(0xFF0C6559), Color(0xFF087F6B))), RoundedCornerShape(26.dp))
                    ) {
                        Column(Modifier.fillMaxWidth().padding(21.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(monthLabel.uppercase(), color = Color(0xFFB8D8D0), fontSize = 11.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.weight(1f))
                                Surface(color = Color.White.copy(alpha = .13f), shape = RoundedCornerShape(50)) {
                                    Text("MONTHLY PLAN", color = Color.White, fontSize = 9.sp, letterSpacing = 1.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                                }
                            }
                            Spacer(Modifier.height(13.dp))
                            Text(fmt.format(total), color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)
                            Text("Total planned payments", color = Color(0xFFC5DED8), fontSize = 12.sp)
                            Spacer(Modifier.height(20.dp))
                            val progress = if (total > 0.0) (paidTotal / total).toFloat().coerceIn(0f, 1f) else 0f
                            Box(Modifier.fillMaxWidth().height(6.dp).background(Color.White.copy(alpha = .2f), CircleShape)) {
                                Box(Modifier.fillMaxWidth(progress).height(6.dp).background(Color(0xFF8BE2C6), CircleShape))
                            }
                            Spacer(Modifier.height(15.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                PremiumSummaryStat("PAID", fmt.format(paidTotal), "✓", Modifier.weight(1f))
                                PremiumSummaryStat("REMAINING", fmt.format((total - paidTotal).coerceAtLeast(0.0)), "•", Modifier.weight(1f))
                                PremiumSummaryStat("BILLS", "${bills.size}", "▤", Modifier.weight(1f))
                            }
                        }
                    }
                }
                item {
                    OutlinedTextField(search, { search = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(17.dp), placeholder = { Text("Search bills or categories") }, leadingIcon = { Icon(Icons.Default.Search, null, tint = MaterialTheme.colorScheme.primary) }, colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = MaterialTheme.colorScheme.surface, focusedContainerColor = MaterialTheme.colorScheme.surface, unfocusedBorderColor = Color.Transparent, focusedBorderColor = MaterialTheme.colorScheme.primary))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilterDropdown(categoryFilter, categories, { categoryFilter = it }, Modifier.weight(1f))
                        FilterDropdown(statusFilter, listOf("All statuses", "Paid", "Pending", "Overdue"), { statusFilter = it }, Modifier.weight(1f))
                    }
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Your bills", fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text("${filtered.size} shown", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    }
                }
                if (filtered.isEmpty()) item { EmptyBills(search.isNotBlank() || categoryFilter != "All categories" || statusFilter != "All statuses") }
                items(filtered, key = { it.id }) { bill ->
                    val overdue = bill.id !in paidIds && today.dayOfMonth > bill.dueDay
                    BillRow(
                        bill = bill, amount = currentAmount(bill), paid = bill.id in paidIds, overdue = overdue, fmt = fmt,
                        onToggle = { if (bill.id in paidIds) onUndoPaid(bill, monthKey) else onPaid(bill, monthKey, currentAmount(bill)) },
                        onEdit = { editing = bill; showEditor = true }, onDelete = { onDelete(bill) }
                    )
                }
            }
        }
    }
    if (showSettings) SettingsDialog(themeChoice, onThemeChange, onBiometricChanged, onDismiss = { showSettings = false })
}

@Composable
private fun FilterDropdown(value: String, options: List<String>, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 8.dp)) { Text(value, maxLines = 1) }
        DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option -> DropdownMenuItem(text = { Text(option) }, onClick = { onSelect(option); expanded = false }) }
        }
    }
}

@Composable
private fun PremiumSummaryStat(label: String, value: String, symbol: String, modifier: Modifier = Modifier) {
    Column(modifier.background(Color.White.copy(alpha = .12f), RoundedCornerShape(15.dp)).padding(horizontal = 11.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(symbol, color = Color(0xFF9BE4CB), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(label, color = Color(0xFFB9D9D1), fontSize = 9.sp, letterSpacing = .8.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
        Spacer(Modifier.height(4.dp))
        Text(value, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun EmptyBills(filtered: Boolean) {
    Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 30.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(68.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = .10f), CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.ReceiptLong, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
            }
            Text(if (filtered) "No matching bills" else "Your bill list starts here", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Text(if (filtered) "Try another search or adjust your filters" else "Add your regular payments and keep every due date in one calm, clear place.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        }
    }
}

@Composable
private fun BillRow(bill: Bill, amount: Double, paid: Boolean, overdue: Boolean, fmt: NumberFormat, onToggle: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    var confirmDelete by remember { mutableStateOf(false) }
    Card(shape = RoundedCornerShape(21.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = .11f), RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) { Icon(Icons.Default.ReceiptLong, null, tint = MaterialTheme.colorScheme.primary) }
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text(bill.name, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    Text("${bill.category} · Due ${ordinal(bill.dueDay)}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                }
                Text(fmt.format(amount), fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = when { paid -> Green.copy(alpha = .10f); overdue -> MaterialTheme.colorScheme.error.copy(alpha = .10f); else -> Orange.copy(alpha = .13f) }, shape = RoundedCornerShape(50)) {
                    Text(when { paid -> "PAID"; overdue -> "OVERDUE"; else -> "UPCOMING" }, color = when { paid -> Green; overdue -> MaterialTheme.colorScheme.error; else -> Orange }, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = .7.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onEdit, contentPadding = PaddingValues(horizontal = 5.dp)) { Icon(Icons.Default.Edit, null, modifier = Modifier.size(15.dp)); Text("Edit") }
                TextButton(onClick = { confirmDelete = true }, contentPadding = PaddingValues(horizontal = 5.dp)) { Icon(Icons.Default.Delete, null, modifier = Modifier.size(15.dp)); Text("Delete") }
                Button(onClick = onToggle, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)) { Icon(Icons.Default.Check, null, modifier = Modifier.size(14.dp)); Spacer(Modifier.width(3.dp)); Text(if (paid) "Undo" else "Paid") }
            }
        }
    }
    if (confirmDelete) AlertDialog(onDismissRequest = { confirmDelete = false }, title = { Text("Delete ${bill.name}?") }, text = { Text("The bill will be removed from your active list. Existing payment history is retained.") }, confirmButton = { TextButton(onClick = { onDelete(); confirmDelete = false }) { Text("Delete") } }, dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } })
}

@Composable
private fun BillEditor(initial: Bill?, monthAmount: Double?, onDismiss: () -> Unit, onSave: (Bill, Double) -> Unit) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var defaultAmount by remember { mutableStateOf(initial?.amount?.toString().orEmpty()) }
    var currentAmount by remember { mutableStateOf((monthAmount ?: initial?.amount)?.toString().orEmpty()) }
    var category by remember { mutableStateOf(initial?.category ?: "Utilities") }
    var dueDay by remember { mutableStateOf((initial?.dueDay ?: 5).toString()) }
    var notes by remember { mutableStateOf(initial?.notes.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    val categories = listOf("Utilities", "Rent", "EMI", "Internet", "Mobile", "Insurance", "Subscription", "Other")
    Scaffold(topBar = { TopBar(if (initial == null) "Add bill" else "Edit bill", onDismiss) }, containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(20.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            OutlinedTextField(name, { name = it }, label = { Text("Bill name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(defaultAmount, { defaultAmount = it }, label = { Text("Default monthly amount (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
            if (initial != null) OutlinedTextField(currentAmount, { currentAmount = it }, label = { Text("This month's amount (₹)") }, supportingText = { Text("Use this for variable bills such as electricity or water") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
            Text("Category", fontWeight = FontWeight.SemiBold)
            var expanded by remember { mutableStateOf(false) }
            Box { OutlinedButton(onClick = { expanded = true }) { Text(category) }; DropdownMenu(expanded, { expanded = false }) { categories.forEach { DropdownMenuItem(text = { Text(it) }, onClick = { category = it; expanded = false }) } } }
            OutlinedTextField(dueDay, { dueDay = it.filter(Char::isDigit).take(2) }, label = { Text("Due day (1–31)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(notes, { notes = it }, label = { Text("Notes (optional)") }, modifier = Modifier.fillMaxWidth())
            if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error)
            Spacer(Modifier.weight(1f))
            Button(onClick = {
                val base = defaultAmount.toDoubleOrNull(); val month = (if (initial == null) defaultAmount else currentAmount).toDoubleOrNull(); val day = dueDay.toIntOrNull()
                when {
                    name.isBlank() -> error = "Enter a bill name"
                    base == null || base <= 0 -> error = "Enter a valid default amount"
                    month == null || month <= 0 -> error = "Enter a valid amount for this month"
                    day == null || day !in 1..31 -> error = "Due day must be between 1 and 31"
                    else -> onSave(Bill(initial?.id ?: 0, name.trim(), base, category, day, notes.trim()), month)
                }
            }, modifier = Modifier.fillMaxWidth().height(50.dp)) { Text("Save bill") }
        }
    }
}

@Composable
private fun SettingsDialog(themeChoice: String, onThemeChange: (String) -> Unit, onBiometricChanged: (Boolean) -> Boolean, onDismiss: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("monthly_bills_settings", android.content.Context.MODE_PRIVATE) }
    var reminder5 by remember { mutableStateOf(prefs.getBoolean("reminder_5", true)) }
    var reminder1 by remember { mutableStateOf(prefs.getBoolean("reminder_1", true)) }
    var reminder0 by remember { mutableStateOf(prefs.getBoolean("reminder_0", true)) }
    var biometric by remember { mutableStateOf(prefs.getBoolean("biometric_lock", false)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Settings") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Appearance", fontWeight = FontWeight.SemiBold)
                var expanded by remember { mutableStateOf(false) }
                Box { OutlinedButton(onClick = { expanded = true }) { Text("Theme: ${themeChoice.replaceFirstChar { it.uppercase() }}") }; DropdownMenu(expanded, { expanded = false }) { listOf("system", "light", "dark").forEach { DropdownMenuItem(text = { Text(it.replaceFirstChar { c -> c.uppercase() }) }, onClick = { onThemeChange(it); expanded = false }) } } }
                Divider()
                Text("Payment reminders", fontWeight = FontWeight.SemiBold)
                ReminderSwitch("5 days before", reminder5) { reminder5 = it; prefs.edit().putBoolean("reminder_5", it).apply(); BillReminderWorker.schedule(context) }
                ReminderSwitch("1 day before", reminder1) { reminder1 = it; prefs.edit().putBoolean("reminder_1", it).apply(); BillReminderWorker.schedule(context) }
                ReminderSwitch("On the due date", reminder0) { reminder0 = it; prefs.edit().putBoolean("reminder_0", it).apply(); BillReminderWorker.schedule(context) }
                Divider()
                Text("Privacy", fontWeight = FontWeight.SemiBold)
                ReminderSwitch("Biometric app lock", biometric) { enabled ->
                    if (onBiometricChanged(enabled)) biometric = enabled
                }
                Text("Uses fingerprint or supported device biometrics, with your device PIN/password as fallback. Availability depends on your phone's security settings.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
}

@Composable
private fun ReminderSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text(label, modifier = Modifier.weight(1f)); Switch(checked, onChange) }
}

@Composable
private fun TopBar(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun HistoryScreen(bills: List<Bill>, payments: List<Payment>, onBack: () -> Unit) {
    val billNames = bills.associate { it.id to it.name }
    val fmt = remember { NumberFormat.getCurrencyInstance(Locale("en", "IN")) }
    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            TopBar("Payment history", onBack)
            if (payments.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No payments recorded yet", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            else LazyColumn(contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                items(payments.sortedByDescending { it.paidAt }) { payment ->
                    Card(shape = RoundedCornerShape(15.dp)) { Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text(billNames[payment.billId] ?: "Deleted bill", fontWeight = FontWeight.SemiBold); Text("${payment.monthKey} · ${SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(payment.paidAt))}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp) }
                        Text(fmt.format(payment.amountPaid), fontWeight = FontWeight.Bold, color = Green)
                    } }
                }
            }
        }
    }
}

private fun ordinal(day: Int): String {
    val suffix = if (day in 11..13) "th" else when (day % 10) { 1 -> "st"; 2 -> "nd"; 3 -> "rd"; else -> "th" }
    return "$day$suffix"
}
