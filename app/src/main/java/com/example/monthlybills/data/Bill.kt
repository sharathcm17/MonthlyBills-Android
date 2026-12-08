package com.example.monthlybills.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "bills")
data class Bill(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val amount: Double,
    val category: String,
    val dueDay: Int,
    val notes: String = "",
    val active: Boolean = true
)

@Entity(tableName = "payments", primaryKeys = ["billId", "monthKey"])
data class Payment(
    val billId: Long,
    val monthKey: String,
    val paidAt: Long = System.currentTimeMillis(),
    val amountPaid: Double
)

@Entity(tableName = "monthly_amounts", primaryKeys = ["billId", "monthKey"])
data class MonthlyAmount(
    val billId: Long,
    val monthKey: String,
    val amount: Double
)
