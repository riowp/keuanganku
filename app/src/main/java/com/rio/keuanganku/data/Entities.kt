package com.rio.keuanganku.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

const val TYPE_PEMASUKAN = "PEMASUKAN"
const val TYPE_PENGELUARAN = "PENGELUARAN"
const val DEBT_UTANG = "UTANG"      // saya berutang ke orang lain
const val DEBT_PIUTANG = "PIUTANG"  // orang lain berutang ke saya

@Entity(tableName = "categories")
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String,               // PEMASUKAN / PENGELUARAN
    val color: Long = 0xFF009540
)

@Entity(tableName = "transactions")
data class Txn(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amount: Double,
    val type: String,               // PEMASUKAN / PENGELUARAN
    val categoryId: Long,
    val note: String = "",
    val date: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "budgets",
    indices = [Index(value = ["categoryId", "monthKey"], unique = true)]
)
data class Budget(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long,
    val monthKey: String,           // contoh: "2026-07"
    val amount: Double
)

@Entity(tableName = "debts")
data class Debt(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val person: String,
    val amount: Double,
    val paid: Double = 0.0,
    val type: String,               // UTANG / PIUTANG
    val dueDate: Long? = null,
    val note: String = ""
) {
    val remaining: Double get() = (amount - paid).coerceAtLeast(0.0)
    val isSettled: Boolean get() = paid >= amount
}
