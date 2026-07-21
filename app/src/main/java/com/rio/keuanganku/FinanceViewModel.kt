package com.rio.keuanganku

import android.app.Application
import android.content.Context
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rio.keuanganku.data.AppDatabase
import com.rio.keuanganku.data.Budget
import com.rio.keuanganku.data.Category
import com.rio.keuanganku.data.Debt
import com.rio.keuanganku.data.TYPE_PEMASUKAN
import com.rio.keuanganku.data.TYPE_PENGELUARAN
import com.rio.keuanganku.data.Txn
import com.rio.keuanganku.pdf.PdfExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.YearMonth

@OptIn(ExperimentalCoroutinesApi::class)
class FinanceViewModel(app: Application) : AndroidViewModel(app) {

    private val db = AppDatabase.get(app)
    private val txnDao = db.txnDao()
    private val catDao = db.categoryDao()
    private val budgetDao = db.budgetDao()
    private val debtDao = db.debtDao()
    private val prefs = app.getSharedPreferences("settings", Context.MODE_PRIVATE)

    val month = MutableStateFlow(YearMonth.now())

    // ---------- Dark mode ----------
    val darkMode = MutableStateFlow(prefs.getBoolean("dark", false))
    fun toggleDark() {
        darkMode.value = !darkMode.value
        prefs.edit().putBoolean("dark", darkMode.value).apply()
    }

    val categories = catDao.all()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val txns = month.flatMapLatest { ym ->
        val (s, e) = ym.rangeMillis()
        txnDao.byRange(s, e)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Transaksi bulan sebelumnya — untuk perbandingan di layar Analisis */
    val prevMonthTxns = month.flatMapLatest { ym ->
        val (s, e) = ym.minusMonths(1).rangeMillis()
        txnDao.byRange(s, e)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Transaksi 6 bulan terakhir (termasuk bulan aktif) — untuk grafik tren */
    val trendTxns = month.flatMapLatest { ym ->
        val s = ym.minusMonths(5).rangeMillis().first
        val e = ym.rangeMillis().second
        txnDao.byRange(s, e)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Saldo total sepanjang waktu (semua pemasukan - semua pengeluaran) */
    val totalBalance = txnDao.totalBalance()
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0.0)

    val budgets = month.flatMapLatest { ym ->
        budgetDao.byMonth(ym.monthKey())
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val debts = debtDao.all()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        viewModelScope.launch {
            if (catDao.count() == 0) {
                defaultCategories().forEach { catDao.insert(it) }
            }
        }
    }

    fun prevMonth() { month.value = month.value.minusMonths(1) }
    fun nextMonth() { month.value = month.value.plusMonths(1) }

    // ---------- Transaksi ----------
    fun addTxn(t: Txn) = viewModelScope.launch { txnDao.insert(t) }
    fun updateTxn(t: Txn) = viewModelScope.launch { txnDao.update(t) }
    fun deleteTxn(t: Txn) = viewModelScope.launch { txnDao.delete(t) }

    // ---------- Kategori ----------
    fun addCategory(c: Category) = viewModelScope.launch { catDao.insert(c) }
    fun updateCategory(c: Category) = viewModelScope.launch { catDao.update(c) }
    fun deleteCategory(c: Category) = viewModelScope.launch { catDao.delete(c) }

    // ---------- Anggaran ----------
    fun setBudget(categoryId: Long, amount: Double) = viewModelScope.launch {
        budgetDao.upsert(Budget(categoryId = categoryId, monthKey = month.value.monthKey(), amount = amount))
    }
    fun deleteBudget(b: Budget) = viewModelScope.launch { budgetDao.delete(b) }

    // ---------- Utang Piutang ----------
    fun addDebt(d: Debt) = viewModelScope.launch { debtDao.insert(d) }
    fun updateDebt(d: Debt) = viewModelScope.launch { debtDao.update(d) }
    fun deleteDebt(d: Debt) = viewModelScope.launch { debtDao.delete(d) }
    fun payDebt(d: Debt, amount: Double) = viewModelScope.launch {
        debtDao.update(d.copy(paid = (d.paid + amount).coerceAtMost(d.amount)))
    }

    // ---------- Export PDF ----------
    fun exportPdf(context: Context) = viewModelScope.launch {
        val result = withContext(Dispatchers.IO) {
            PdfExporter.export(
                context = context,
                ym = month.value,
                txns = txns.value,
                categories = categories.value,
                budgets = budgets.value,
                debts = debts.value
            )
        }
        Toast.makeText(context, result, Toast.LENGTH_LONG).show()
    }

    private fun defaultCategories() = listOf(
        Category(name = "Gaji", type = TYPE_PEMASUKAN, color = 0xFF009540),
        Category(name = "Bonus / THR", type = TYPE_PEMASUKAN, color = 0xFF2E7D32),
        Category(name = "Usaha Sampingan", type = TYPE_PEMASUKAN, color = 0xFF00897B),
        Category(name = "Investasi", type = TYPE_PEMASUKAN, color = 0xFF00695C),
        Category(name = "Pemasukan Lainnya", type = TYPE_PEMASUKAN, color = 0xFF4CAF50),
        Category(name = "Makan & Minum", type = TYPE_PENGELUARAN, color = 0xFFE53935),
        Category(name = "Belanja Rumah Tangga", type = TYPE_PENGELUARAN, color = 0xFFF4511E),
        Category(name = "Transportasi", type = TYPE_PENGELUARAN, color = 0xFFFB8C00),
        Category(name = "Pendidikan", type = TYPE_PENGELUARAN, color = 0xFF3949AB),
        Category(name = "Kesehatan", type = TYPE_PENGELUARAN, color = 0xFF8E24AA),
        Category(name = "Cicilan / KPR", type = TYPE_PENGELUARAN, color = 0xFF6D4C41),
        Category(name = "Listrik & Air", type = TYPE_PENGELUARAN, color = 0xFF00ACC1),
        Category(name = "Internet & Pulsa", type = TYPE_PENGELUARAN, color = 0xFF7CB342),
        Category(name = "Hiburan", type = TYPE_PENGELUARAN, color = 0xFFFFB300),
        Category(name = "Pengeluaran Lainnya", type = TYPE_PENGELUARAN, color = 0xFF757575)
    )
}
