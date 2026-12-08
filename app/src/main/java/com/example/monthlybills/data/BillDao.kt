package com.example.monthlybills.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface BillDao {
    @Query("SELECT * FROM bills WHERE active = 1 ORDER BY dueDay ASC, name ASC")
    fun observeBills(): Flow<List<Bill>>

    @Query("SELECT * FROM payments ORDER BY paidAt DESC")
    fun observePayments(): Flow<List<Payment>>

    @Query("SELECT * FROM monthly_amounts WHERE monthKey = :monthKey")
    fun observeMonthlyAmounts(monthKey: String): Flow<List<MonthlyAmount>>

    @Insert
    suspend fun insertBill(bill: Bill): Long

    @Update
    suspend fun updateBill(bill: Bill)

    @Delete
    suspend fun deleteBill(bill: Bill)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setMonthlyAmount(amount: MonthlyAmount)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun markPaid(payment: Payment)

    @Query("DELETE FROM payments WHERE billId = :billId AND monthKey = :monthKey")
    suspend fun undoPayment(billId: Long, monthKey: String)
}
