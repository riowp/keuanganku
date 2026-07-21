package com.rio.keuanganku.ui

import android.app.DatePickerDialog
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.rio.keuanganku.FinanceViewModel
import com.rio.keuanganku.data.Category
import com.rio.keuanganku.data.TYPE_PEMASUKAN
import com.rio.keuanganku.data.TYPE_PENGELUARAN
import com.rio.keuanganku.data.Txn
import com.rio.keuanganku.formatDate
import com.rio.keuanganku.formatRp
import com.rio.keuanganku.label
import com.rio.keuanganku.ocr.ReceiptScanner
import java.io.File
import java.util.Calendar

@Composable
fun TransactionScreen(vm: FinanceViewModel) {
    val context = LocalContext.current
    val txns by vm.txns.collectAsState()
    val categories by vm.categories.collectAsState()
    val month by vm.month.collectAsState()
    val catMap = categories.associateBy { it.id }

    var showDialog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Txn?>(null) }
    var showScanChoice by remember { mutableStateOf(false) }
    var scanning by remember { mutableStateOf(false) }
    var cameraUri by remember { mutableStateOf<Uri?>(null) }

    fun handleScan(uri: Uri) {
        scanning = true
        ReceiptScanner.scan(context, uri) { result ->
            scanning = false
            if (result == null || (result.amount == null && result.store.isEmpty())) {
                Toast.makeText(context, "Struk tidak terbaca. Coba foto lebih jelas.", Toast.LENGTH_LONG).show()
            } else {
                editing = Txn(
                    id = 0L,
                    amount = result.amount ?: 0.0,
                    type = TYPE_PENGELUARAN,
                    categoryId = 0L,
                    note = result.store,
                    date = result.date ?: System.currentTimeMillis()
                )
                showDialog = true
                Toast.makeText(context, "Struk terbaca! Periksa & pilih kategori.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) cameraUri?.let { handleScan(it) }
    }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { handleScan(it) }
    }

    Scaffold(
        floatingActionButton = {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ExtendedFloatingActionButton(
                    onClick = { showScanChoice = true },
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Text("📷  Scan Struk", fontSize = 13.sp)
                }
                FloatingActionButton(onClick = { editing = null; showDialog = true }) {
                    Icon(Icons.Default.Add, "Tambah transaksi")
                }
            }
        }
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            SectionTitle("Transaksi — ${month.label()}")
            if (txns.isEmpty()) {
                EmptyHint("Belum ada transaksi bulan ini. Tekan + untuk menambah, atau Scan Struk.")
            }
            LazyColumn {
                items(txns, key = { it.id }) { t ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { editing = t; showDialog = true }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                catMap[t.categoryId]?.name ?: "Lainnya",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                            Text(
                                formatDate(t.date) + if (t.note.isNotBlank()) " • ${t.note}" else "",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            (if (t.type == TYPE_PEMASUKAN) "+" else "-") + formatRp(t.amount),
                            color = if (t.type == TYPE_PEMASUKAN) GreenBright else RedMoney,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        IconButton(onClick = { vm.deleteTxn(t) }) {
                            Icon(Icons.Default.Delete, "Hapus", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    // Dialog pilihan sumber scan
    if (showScanChoice) {
        AlertDialog(
            onDismissRequest = { showScanChoice = false },
            title = { Text("Scan Struk") },
            text = { Text("Foto struk atau pilih dari galeri. Aplikasi akan membaca nominal, tanggal, dan nama toko secara otomatis (offline).") },
            confirmButton = {
                TextButton(onClick = {
                    showScanChoice = false
                    val file = File(context.cacheDir, "scan_struk_${System.currentTimeMillis()}.jpg")
                    val uri = FileProvider.getUriForFile(
                        context, context.packageName + ".fileprovider", file
                    )
                    cameraUri = uri
                    takePicture.launch(uri)
                }) { Text("📷 Kamera") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showScanChoice = false
                    pickImage.launch("image/*")
                }) { Text("🖼️ Galeri") }
            }
        )
    }

    // Indikator proses OCR
    if (scanning) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text("Membaca struk…") },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.padding(end = 16.dp))
                    Text("Mohon tunggu sebentar")
                }
            },
            confirmButton = { }
        )
    }

    if (showDialog) {
        TxnDialog(
            initial = editing,
            categories = categories,
            onDismiss = { showDialog = false },
            onSave = { txn ->
                if (txn.id == 0L) vm.addTxn(txn) else vm.updateTxn(txn)
                showDialog = false
            }
        )
    }
}

@Composable
fun TxnDialog(
    initial: Txn?,
    categories: List<Category>,
    onDismiss: () -> Unit,
    onSave: (Txn) -> Unit
) {
    val context = LocalContext.current
    var type by remember { mutableStateOf(initial?.type ?: TYPE_PENGELUARAN) }
    var amountText by remember {
        mutableStateOf(
            initial?.amount?.takeIf { it > 0 }
                ?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() } ?: ""
        )
    }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var date by remember { mutableStateOf(initial?.date ?: System.currentTimeMillis()) }
    var categoryId by remember { mutableStateOf(initial?.categoryId ?: 0L) }
    var catMenuOpen by remember { mutableStateOf(false) }

    val filteredCats = categories.filter { it.type == type }
    val selectedCat = filteredCats.find { it.id == categoryId }
    val isNew = initial == null || initial.id == 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "Tambah Transaksi" else "Edit Transaksi") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = type == TYPE_PENGELUARAN,
                        onClick = { type = TYPE_PENGELUARAN; categoryId = 0L },
                        label = { Text("Pengeluaran") }
                    )
                    FilterChip(
                        selected = type == TYPE_PEMASUKAN,
                        onClick = { type = TYPE_PEMASUKAN; categoryId = 0L },
                        label = { Text("Pemasukan") }
                    )
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Jumlah (Rp)") },
                    singleLine = true
                )
                Box {
                    OutlinedButton(onClick = { catMenuOpen = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(selectedCat?.name ?: "Pilih kategori")
                    }
                    DropdownMenu(expanded = catMenuOpen, onDismissRequest = { catMenuOpen = false }) {
                        filteredCats.forEach { c ->
                            DropdownMenuItem(
                                text = { Text(c.name) },
                                onClick = { categoryId = c.id; catMenuOpen = false }
                            )
                        }
                    }
                }
                OutlinedButton(
                    onClick = {
                        val cal = Calendar.getInstance().apply { timeInMillis = date }
                        DatePickerDialog(
                            context,
                            { _, y, m, d ->
                                cal.set(y, m, d)
                                date = cal.timeInMillis
                            },
                            cal.get(Calendar.YEAR),
                            cal.get(Calendar.MONTH),
                            cal.get(Calendar.DAY_OF_MONTH)
                        ).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Tanggal: ${formatDate(date)}") }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Catatan / nama toko (opsional)") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val amount = amountText.toDoubleOrNull()
                if (amount != null && amount > 0 && categoryId != 0L) {
                    onSave(
                        Txn(
                            id = initial?.id ?: 0L,
                            amount = amount,
                            type = type,
                            categoryId = categoryId,
                            note = note.trim(),
                            date = date
                        )
                    )
                }
            }) { Text("Simpan") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
