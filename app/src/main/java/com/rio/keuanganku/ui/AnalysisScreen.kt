package com.rio.keuanganku.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rio.keuanganku.FinanceViewModel
import com.rio.keuanganku.data.TYPE_PEMASUKAN
import com.rio.keuanganku.data.TYPE_PENGELUARAN
import com.rio.keuanganku.formatDate
import com.rio.keuanganku.formatRp
import com.rio.keuanganku.label
import com.rio.keuanganku.toYearMonth

@Composable
fun AnalysisScreen(vm: FinanceViewModel) {
    val month by vm.month.collectAsState()
    val txns by vm.txns.collectAsState()
    val prevTxns by vm.prevMonthTxns.collectAsState()
    val trendTxns by vm.trendTxns.collectAsState()
    val categories by vm.categories.collectAsState()
    val catMap = categories.associateBy { it.id }

    val income = txns.filter { it.type == TYPE_PEMASUKAN }.sumOf { it.amount }
    val expense = txns.filter { it.type == TYPE_PENGELUARAN }.sumOf { it.amount }
    val prevIncome = prevTxns.filter { it.type == TYPE_PEMASUKAN }.sumOf { it.amount }
    val prevExpense = prevTxns.filter { it.type == TYPE_PENGELUARAN }.sumOf { it.amount }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        SectionTitle("Analisis — ${month.label()}")

        // ---------- Perbandingan bulan lalu ----------
        AnalysisCard("Perbandingan dengan Bulan Lalu") {
            CompareRow("Pemasukan", income, prevIncome, goodWhenUp = true)
            CompareRow("Pengeluaran", expense, prevExpense, goodWhenUp = false)
            CompareRow("Sisa Uang", income - expense, prevIncome - prevExpense, goodWhenUp = true)
        }

        // ---------- Persentase kategori ----------
        AnalysisCard("Persentase Kategori Pengeluaran") {
            val slices = txns.filter { it.type == TYPE_PENGELUARAN }
                .groupBy { it.categoryId }
                .map { (id, list) ->
                    Slice(
                        label = catMap[id]?.name ?: "Lainnya",
                        value = list.sumOf { it.amount },
                        color = Color(catMap[id]?.color ?: 0xFF757575)
                    )
                }
                .sortedByDescending { it.value }
            if (slices.isEmpty()) {
                EmptyHint("Belum ada pengeluaran bulan ini.")
            } else {
                DonutWithLegend(slices, centerLabel = "Total\n${formatRp(expense)}")
            }
        }

        // ---------- Tren 6 bulan ----------
        AnalysisCard("Tren 6 Bulan Terakhir") {
            val months = (5 downTo 0).map { month.minusMonths(it.toLong()) }
            val grouped = trendTxns.groupBy { it.date.toYearMonth() }
            val incomes = months.map { ym ->
                grouped[ym]?.filter { it.type == TYPE_PEMASUKAN }?.sumOf { it.amount } ?: 0.0
            }
            val expenses = months.map { ym ->
                grouped[ym]?.filter { it.type == TYPE_PENGELUARAN }?.sumOf { it.amount } ?: 0.0
            }
            TrendBarChart(months, incomes, expenses)
            Spacer(Modifier.height(8.dp))
        }

        // ---------- Pengeluaran terbesar ----------
        AnalysisCard("Pengeluaran Terbesar Bulan Ini") {
            val topCats = txns.filter { it.type == TYPE_PENGELUARAN }
                .groupBy { it.categoryId }
                .map { (id, list) -> (catMap[id]?.name ?: "Lainnya") to list.sumOf { it.amount } }
                .sortedByDescending { it.second }
                .take(5)
            if (topCats.isEmpty()) {
                EmptyHint("Belum ada pengeluaran bulan ini.")
            } else {
                Text(
                    "Per Kategori",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                topCats.forEachIndexed { i, (name, amt) ->
                    RankRow(i + 1, name, "", amt)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Per Transaksi",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                val topTxns = txns.filter { it.type == TYPE_PENGELUARAN }
                    .sortedByDescending { it.amount }
                    .take(5)
                topTxns.forEachIndexed { i, t ->
                    RankRow(
                        i + 1,
                        if (t.note.isNotBlank()) t.note else (catMap[t.categoryId]?.name ?: "Lainnya"),
                        formatDate(t.date),
                        t.amount
                    )
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun AnalysisCard(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.padding(vertical = 10.dp)) {
            Text(
                title,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
            content()
        }
    }
}

@Composable
private fun RankRow(rank: Int, title: String, subtitle: String, amount: Double) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text("$rank. $title", fontSize = 13.sp, maxLines = 1)
            if (subtitle.isNotEmpty()) {
                Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(
            formatRp(amount),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = RedMoney
        )
    }
}
