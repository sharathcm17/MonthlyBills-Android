package com.example.monthlybills

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import androidx.room.withTransaction
import com.example.monthlybills.data.*
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val Ink = Color(0xFF17212B)
private val Muted = Color(0xFF75818D)
private val Canvas = Color(0xFFF5F7F8)
private val Green = Color(0xFF16856B)
private val Orange = Color(0xFFF0A34A)

class MainActivity : ComponentActivity() {
    private val requestPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) requestPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        BillReminderWorker.schedule(this)
        val dao = AppDatabase.get(this).billDao()
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = Green, background = Canvas, surface = Color.White,
                    onBackground = Ink, onSurface = Ink
                )
            ) {
                BillsApp(
                    dao = dao,
                    onAdd = { bill -> lifecycleScope.launch { dao.insertBill(bill) } },
                    onUpdate = { bill -> lifecycleScope.launch { dao.updateBill(bill) } },
                    onDelete = { bill -> lifecycleScope.launch { dao.deleteBill(bill) } },
                    onPaid = { bill, month -> lifecycleScope.launch {
                        dao.markPaid(Payment(bill.id, month, amountPaid = bill.amount))
                    } },
                    onUndoPaid = { bill, month -> lifecycleScope.launch { dao.undoPayment(bill.id, month) } }
                )
            }
        }
    }
}

@Composable
private fun BillsApp(
    dao: BillDao,
    onAdd: (Bill) -> Unit,
    onUpdate: (Bill) -> Unit,
    onDelete: (Bill) -> Unit,
    onPaid: (Bill, String) -> Unit,
    onUndoPaid: (Bill, String) -> Unit
) {
    val bills by dao.observeBills().collectAsState(initial = emptyList())
    val payments by dao.observePayments().collectAsState(initial = emptyList())
    val monthKey = remember { SimpleDateFormat("yyyy-MM", Locale.US).format(Date()) }
    val monthLabel = remember { SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date()) }
    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Bill?>(null) }
    var showHistory by remember { mutableStateOf(false) }

    val paidIds = payments.filter { it.monthKey == monthKey }.map { it.billId }.toSet()
    val paidTotal = bills.filter { it.id in paidIds }.sumOf { it.amount }
    val total = bills.sumOf { it.amount }
    val pending = bills.filter { it.id !in paidIds }
    val fmt = remember { NumberFormat.getCurrencyInstance(Locale("en", "IN")) }

    if (showEditor) {
        BillEditor(
            initial = editing,
            onDismiss = { showEditor = false; editing = null },
            onSave = {
                if (editing == null) onAdd(it) else onUpdate(it)
                showEditor = false; editing = null
            }
        )
    } else if (showHistory) {
        HistoryScreen(bills, payments, onBack = { showHistory = false })
    } else {
        Scaffold(
            containerColor = Canvas,
            floatingActionButton = {
                FloatingActionButton(
                    onClick = { editing = null; showEditor = true },
                    containerColor = Green, contentColor = Color.White
                ) { Icon(Icons.Default.Add, contentDescription = "Add bill") }
            }
        ) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text("Good to see you", color = Muted, fontSize = 13.sp)
                            Text("Monthly Bills", fontSize = 27.sp, fontWeight = FontWeight.Bold, color = Ink)
                        }
                        IconButton(onClick = { showHistory = true }) {
                            Icon(Icons.Default.History, contentDescription = "Payment history", tint = Ink)
                        }
                    }
                }
                item {
                    Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Ink)) {
                        Column(Modifier.fillMaxWidth().padding(20.dp)) {
                            Text(monthLabel, color = Color(0xFFB7C2CB), fontSize = 14.sp)
                            Spacer(Modifier.height(8.dp))
                            Text(fmt.format(total), color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                            Text("Total recurring this month", color = Color(0xFFB7C2CB), fontSize = 13.sp)
                            Spacer(Modifier.height(20.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                SummaryPill("Paid", fmt.format(paidTotal), Color(0xFFB8E6D9))
                                SummaryPill("Pending", "${pending.size} bills", Color(0xFFFFD6A8))
                            }
                        }
                    }
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Upcoming bills", fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text("${pending.size} pending", color = Muted, fontSize = 12.sp)
                    }
                }
                if (bills.isEmpty()) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(20.dp)) {
                            Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.ReceiptLong, null, tint = Green, modifier = Modifier.size(34.dp))
                                Spacer(Modifier.height(8.dp))
                                Text("No bills added yet", fontWeight = FontWeight.SemiBold)
                                Text("Tap + to add your first recurring bill", color = Muted, fontSize = 13.sp)
                            }
                        }
                    }
                } else {
                    items(bills, key = { it.id }) { bill ->
                        BillRow(
                            bill = bill,
                            paid = bill.id in paidIds,
                            fmt = fmt,
                            onToggle = { if (bill.id in paidIds) onUndoPaid(bill, monthKey) else onPaid(bill, monthKey) },
                            onEdit = { editing = bill; showEditor = true },
                            onDelete = { onDelete(bill) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryPill(label: String, value: String, tint: Color) {
    Column(Modifier.background(Color(0xFF2B3945), RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 10.dp)) {
        Text(label, color = Color(0xFFB7C2CB), fontSize = 11.sp)
        Text(value, color = tint, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
}

@Composable
private fun BillRow(
    bill: Bill, paid: Boolean, fmt: NumberFormat,
    onToggle: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit
) {
    var confirmDelete by remember { mutableStateOf(false) }
    Card(shape = RoundedCornerShape(19.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.fillMaxWidth().padding(15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(42.dp).background(Color(0xFFEAF4F1), CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.ReceiptLong, null, tint = Green)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(bill.name, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    Text("${bill.category}  ·  Due ${ordinal(bill.dueDay)}", color = Muted, fontSize = 12.sp)
                }
                Text(fmt.format(bill.amount), fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (paid) "Paid this month" else "Payment pending", color = if (paid) Green else Orange, fontSize = 12.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = onEdit, contentPadding = PaddingValues(horizontal = 8.dp)) { Icon(Icons.Default.Edit, null, modifier = Modifier.size(16.dp)); Text("Edit") }
                TextButton(onClick = { confirmDelete = true }, contentPadding = PaddingValues(horizontal = 8.dp)) { Icon(Icons.Default.Delete, null, modifier = Modifier.size(16.dp)); Text("Delete") }
                Button(onClick = onToggle, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                    Icon(Icons.Default.Check, null, modifier = Modifier.size(15.dp)); Spacer(Modifier.width(4.dp))
                    Text(if (paid) "Undo" else "Paid")
                }
            }
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete ${bill.name}?") },
            text = { Text("This removes the bill from your active monthly list. Existing payment history is retained.") },
            confirmButton = { TextButton(onClick = { onDelete(); confirmDelete = false }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun BillEditor(initial: Bill?, onDismiss: () -> Unit, onSave: (Bill) -> Unit) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var amount by remember { mutableStateOf(initial?.amount?.toString().orEmpty()) }
    var category by remember { mutableStateOf(initial?.category ?: "Utilities") }
    var dueDay by remember { mutableStateOf((initial?.dueDay ?: 5).toString()) }
    var notes by remember { mutableStateOf(initial?.notes.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    val categories = listOf("Utilities", "Rent", "EMI", "Internet", "Mobile", "Insurance", "Subscription", "Other")
    Scaffold(
        topBar = {
            TopAppBarCompat(
                title = if (initial == null) "Add bill" else "Edit bill",
                onBack = onDismiss
            )
        },
        containerColor = Canvas
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(name, { name = it }, label = { Text("Bill name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(amount, { amount = it }, label = { Text("Monthly amount (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
            Text("Category", fontWeight = FontWeight.SemiBold)
            var expanded by remember { mutableStateOf(false) }
            Box {
                OutlinedButton(onClick = { expanded = true }) { Text(category) }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    categories.forEach { DropdownMenuItem(text = { Text(it) }, onClick = { category = it; expanded = false }) }
                }
            }
            OutlinedTextField(dueDay, { dueDay = it.filter(Char::isDigit).take(2) }, label = { Text("Due day (1–31)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(notes, { notes = it }, label = { Text("Notes (optional)") }, modifier = Modifier.fillMaxWidth())
            if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error)
            Spacer(Modifier.weight(1f))
            Button(
                onClick = {
                    val a = amount.toDoubleOrNull()
                    val d = dueDay.toIntOrNull()
                    if (name.isBlank()) error = "Enter a bill name"
                    else if (a == null || a <= 0) error = "Enter a valid amount"
                    else if (d == null || d !in 1..31) error = "Due day must be between 1 and 31"
                    else onSave(Bill(initial?.id ?: 0, name.trim(), a, category, d, notes.trim()))
                },
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) { Text("Save bill") }
        }
    }
}

@Composable
private fun TopAppBarCompat(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().background(Color.White).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun HistoryScreen(bills: List<Bill>, payments: List<Payment>, onBack: () -> Unit) {
    val billNames = bills.associate { it.id to it.name }
    val fmt = remember { NumberFormat.getCurrencyInstance(Locale("en", "IN")) }
    Scaffold(containerColor = Canvas) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            TopAppBarCompat("Payment history", onBack)
            if (payments.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("No payments recorded yet", color = Muted) }
            } else {
                LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(payments.sortedByDescending { it.paidAt }) { payment ->
                        Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(16.dp)) {
                            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(billNames[payment.billId] ?: "Deleted bill", fontWeight = FontWeight.SemiBold)
                                    Text("${payment.monthKey} · ${SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(payment.paidAt))}", color = Muted, fontSize = 12.sp)
                                }
                                Text(fmt.format(payment.amountPaid), fontWeight = FontWeight.Bold, color = Green)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun ordinal(day: Int): String {
    val suffix = if (day in 11..13) "th" else when (day % 10) { 1 -> "st"; 2 -> "nd"; 3 -> "rd"; else -> "th" }
    return "$day$suffix"
}
