package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterAltOff
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CurrencyOption
import com.example.data.ExpenseCategory
import com.example.data.ExpenseFilter
import com.example.data.PaymentMethod
import com.example.ui.components.categoryIcon
import com.example.ui.components.formatShortDate
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterSheet(
    currentFilter: ExpenseFilter,
    availableProjects: List<String>,
    onDismiss: () -> Unit,
    onApply: (ExpenseFilter) -> Unit,
    onClear: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var startDate by remember(currentFilter) { mutableStateOf(currentFilter.startDateMillis) }
    var endDate by remember(currentFilter) { mutableStateOf(currentFilter.endDateMillis) }
    var categories by remember(currentFilter) { mutableStateOf(currentFilter.categories) }
    var paymentMethods by remember(currentFilter) { mutableStateOf(currentFilter.paymentMethods) }
    var projectName by remember(currentFilter) { mutableStateOf(currentFilter.projectName) }
    var currency by remember(currentFilter) { mutableStateOf(currentFilter.currency) }

    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "بحث وفلترة المصاريف",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "إغلاق")
                }
            }

            Text(
                text = "تحديد المدة (من يوم/شهر/سنة إلى يوم/شهر/سنة)",
                style = MaterialTheme.typography.titleSmall
            )

            // Quick date range presets
            val todayStart = remember {
                Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }
            }
            val startKey = startDate?.let { formatShortDate(it) }
            val endKey = endDate?.let { formatShortDate(it) }
            val todayKey = formatShortDate(todayStart.timeInMillis)
            val sevenDaysAgoKey = formatShortDate((todayStart.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, -6)
            }.timeInMillis)
            val monthStartKey = formatShortDate((todayStart.clone() as Calendar).apply {
                set(Calendar.DAY_OF_MONTH, 1)
            }.timeInMillis)
            val yearStartKey = formatShortDate((todayStart.clone() as Calendar).apply {
                set(Calendar.MONTH, Calendar.JANUARY)
                set(Calendar.DAY_OF_MONTH, 1)
            }.timeInMillis)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = startDate == null && endDate == null,
                    onClick = {
                        startDate = null
                        endDate = null
                    },
                    label = { Text("كل التواريخ") }
                )
                FilterChip(
                    selected = startKey == todayKey && endKey == todayKey,
                    onClick = {
                        val now = System.currentTimeMillis()
                        startDate = now
                        endDate = now
                    },
                    label = { Text("اليوم") }
                )
                FilterChip(
                    selected = startKey == sevenDaysAgoKey && endKey == todayKey,
                    onClick = {
                        val cal = Calendar.getInstance()
                        endDate = cal.timeInMillis
                        cal.add(Calendar.DAY_OF_YEAR, -6)
                        startDate = cal.timeInMillis
                    },
                    label = { Text("آخر 7 أيام") }
                )
                FilterChip(
                    selected = startKey == monthStartKey && endKey == todayKey,
                    onClick = {
                        val cal = Calendar.getInstance()
                        endDate = cal.timeInMillis
                        cal.set(Calendar.DAY_OF_MONTH, 1)
                        startDate = cal.timeInMillis
                    },
                    label = { Text("هذا الشهر") }
                )
                FilterChip(
                    selected = startKey == yearStartKey && endKey == todayKey,
                    onClick = {
                        val cal = Calendar.getInstance()
                        endDate = cal.timeInMillis
                        cal.set(Calendar.MONTH, Calendar.JANUARY)
                        cal.set(Calendar.DAY_OF_MONTH, 1)
                        startDate = cal.timeInMillis
                    },
                    label = { Text("هذا العام") }
                )
            }

            // Custom From / To pickers
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { showStartPicker = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("filter_start_date_button")
                ) {
                    Icon(Icons.Filled.CalendarMonth, null, Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(
                        text = startDate?.let { "من: ${formatShortDate(it)}" } ?: "من تاريخ",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                OutlinedButton(
                    onClick = { showEndPicker = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("filter_end_date_button")
                ) {
                    Icon(Icons.Filled.CalendarMonth, null, Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(
                        text = endDate?.let { "إلى: ${formatShortDate(it)}" } ?: "إلى تاريخ",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            // Categories
            Text(
                text = "نوعية الأعمال",
                style = MaterialTheme.typography.titleSmall
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExpenseCategory.entries.forEach { cat ->
                    val selected = cat in categories
                    FilterChip(
                        selected = selected,
                        onClick = {
                            categories = if (selected) categories - cat else categories + cat
                        },
                        leadingIcon = { Icon(categoryIcon(cat), null, Modifier.size(16.dp)) },
                        label = { Text(cat.arabicLabel) }
                    )
                }
            }

            // Projects
            if (availableProjects.isNotEmpty()) {
                Text(
                    text = "المشروع / العقار",
                    style = MaterialTheme.typography.titleSmall
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = projectName.isBlank(),
                        onClick = { projectName = "" },
                        label = { Text("الكل") }
                    )
                    availableProjects.forEach { proj ->
                        FilterChip(
                            selected = projectName == proj,
                            onClick = { projectName = if (projectName == proj) "" else proj },
                            label = { Text(proj) }
                        )
                    }
                }
            }

            // Payment Method
            Text(
                text = "طريقة الدفع",
                style = MaterialTheme.typography.titleSmall
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PaymentMethod.entries.forEach { pm ->
                    val selected = pm in paymentMethods
                    FilterChip(
                        selected = selected,
                        onClick = {
                            paymentMethods = if (selected) paymentMethods - pm else paymentMethods + pm
                        },
                        label = { Text(pm.arabicLabel) }
                    )
                }
            }

            // Currency
            Text(
                text = "العملة",
                style = MaterialTheme.typography.titleSmall
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = currency == null,
                    onClick = { currency = null },
                    label = { Text("جميع العملات") }
                )
                CurrencyOption.entries.forEach { curr ->
                    FilterChip(
                        selected = currency == curr,
                        onClick = { currency = curr },
                        label = { Text("${curr.arabicName} (${curr.symbol})") }
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onClear()
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("clear_filters_button")
                ) {
                    Icon(Icons.Filled.FilterAltOff, null, Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("إلغاء الكل")
                }

                Button(
                    onClick = {
                        val fixedStart = if (startDate != null && endDate != null && startDate!! > endDate!!) {
                            endDate
                        } else startDate
                        val fixedEnd = if (startDate != null && endDate != null && startDate!! > endDate!!) {
                            startDate
                        } else endDate
                        onApply(
                            currentFilter.copy(
                                startDateMillis = fixedStart,
                                endDateMillis = fixedEnd,
                                categories = categories,
                                paymentMethods = paymentMethods,
                                projectName = projectName,
                                currency = currency
                            )
                        )
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("apply_filters_button")
                ) {
                    Text(
                        text = "تطبيق الفلتر",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }
    }

    if (showStartPicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = startDate ?: System.currentTimeMillis())
        DatePickerDialog(
            onDismissRequest = { showStartPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { startDate = it }
                    showStartPicker = false
                }) { Text("تأكيد") }
            },
            dismissButton = {
                TextButton(onClick = { showStartPicker = false }) { Text("إلغاء") }
            }
        ) { DatePicker(state = state) }
    }

    if (showEndPicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = endDate ?: System.currentTimeMillis())
        DatePickerDialog(
            onDismissRequest = { showEndPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { endDate = it }
                    showEndPicker = false
                }) { Text("تأكيد") }
            },
            dismissButton = {
                TextButton(onClick = { showEndPicker = false }) { Text("إلغاء") }
            }
        ) { DatePicker(state = state) }
    }
}
