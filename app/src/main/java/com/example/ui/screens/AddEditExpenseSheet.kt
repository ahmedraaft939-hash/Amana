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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Domain
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Title
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.CurrencyOption
import com.example.data.Expense
import com.example.data.ExpenseCategory
import com.example.data.PaymentMethod
import com.example.ui.components.categoryColor
import com.example.ui.components.categoryIcon
import com.example.ui.components.formatArabicDate
import com.example.ui.components.paymentIcon

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditExpenseSheet(
    editingExpense: Expense?,
    defaultCurrency: CurrencyOption,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        editingId: String?,
        title: String,
        amount: Double,
        currency: CurrencyOption,
        category: ExpenseCategory,
        projectName: String,
        beneficiary: String,
        notes: String,
        paymentMethod: PaymentMethod,
        executionDateMillis: Long
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember(editingExpense) { mutableStateOf(editingExpense?.title.orEmpty()) }
    var amountText by remember(editingExpense) {
        mutableStateOf(
            if (editingExpense != null && editingExpense.amount > 0) {
                if (editingExpense.amount % 1.0 == 0.0) editingExpense.amount.toLong().toString()
                else editingExpense.amount.toString()
            } else ""
        )
    }
    var currency by remember(editingExpense) {
        mutableStateOf(editingExpense?.currencyEnum() ?: defaultCurrency)
    }
    var category by remember(editingExpense) {
        mutableStateOf(editingExpense?.categoryEnum() ?: ExpenseCategory.CONSTRUCTION)
    }
    var projectName by remember(editingExpense) { mutableStateOf(editingExpense?.projectName.orEmpty()) }
    var beneficiary by remember(editingExpense) { mutableStateOf(editingExpense?.beneficiary.orEmpty()) }
    var notes by remember(editingExpense) { mutableStateOf(editingExpense?.notes.orEmpty()) }
    var paymentMethod by remember(editingExpense) {
        mutableStateOf(editingExpense?.paymentEnum() ?: PaymentMethod.CASH)
    }
    var executionDateMillis by remember(editingExpense) {
        mutableLongStateOf(editingExpense?.executionDateMillis ?: System.currentTimeMillis())
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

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
                    text = if (editingExpense == null) "تسجيل مصروف جديد" else "تعديل بيانات المصروف",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "إغلاق")
                }
            }

            // Amount & Currency
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { input ->
                        val cleaned = input.replace(",", ".")
                        if (cleaned.isEmpty() || cleaned.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                            amountText = cleaned
                            errorMsg = null
                        }
                    },
                    label = { Text("المبلغ *") },
                    placeholder = { Text("0.00") },
                    leadingIcon = { Icon(Icons.Filled.AttachMoney, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("expense_amount_input")
                )
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(56.dp)
                        .padding(top = 6.dp)
                        .testTag("expense_date_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CalendarToday,
                        contentDescription = "تاريخ التنفيذ",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "تاريخ التنفيذ",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = { showDatePicker = true }) {
                        Text(
                            text = formatArabicDate(executionDateMillis),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Currency Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CurrencyOption.entries.forEach { curr ->
                    FilterChip(
                        selected = currency == curr,
                        onClick = { currency = curr },
                        label = { Text("${curr.arabicName} (${curr.symbol})") }
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = {
                    if (it.length <= 120) {
                        title = it
                        errorMsg = null
                    }
                },
                label = { Text("بيان المصروف (استخدمته في إيه؟) *") },
                placeholder = { Text("مثال: شراء أسمنت وحديد للدور الثاني") },
                leadingIcon = { Icon(Icons.Filled.Title, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("expense_title_input")
            )

            // Work Category
            Text(
                text = "نوعية الأعمال",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExpenseCategory.entries.forEach { cat ->
                    val color = categoryColor(cat)
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        leadingIcon = {
                            Icon(
                                imageVector = categoryIcon(cat),
                                contentDescription = null,
                                tint = if (category == cat) color else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = color.copy(alpha = 0.16f),
                            selectedLabelColor = MaterialTheme.colorScheme.onSurface
                        ),
                        label = { Text(cat.arabicLabel) }
                    )
                }
            }

            OutlinedTextField(
                value = projectName,
                onValueChange = { if (it.length <= 100) projectName = it },
                label = { Text("اسم المشروع أو العقار") },
                placeholder = { Text("مثال: عمارة التجمع الخامس - قطعة 14") },
                leadingIcon = { Icon(Icons.Filled.Domain, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("expense_project_input")
            )

            OutlinedTextField(
                value = beneficiary,
                onValueChange = { if (it.length <= 100) beneficiary = it },
                label = { Text("اسم الموكّل / المقاول / المورّد") },
                placeholder = { Text("مثال: المهندس خالد / شركة النيل") },
                leadingIcon = { Icon(Icons.Filled.PersonOutline, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("expense_beneficiary_input")
            )

            // Payment Method
            Text(
                text = "طريقة الدفع",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PaymentMethod.entries.forEach { method ->
                    FilterChip(
                        selected = paymentMethod == method,
                        onClick = { paymentMethod = method },
                        leadingIcon = {
                            Icon(paymentIcon(method), null, Modifier.size(18.dp))
                        },
                        label = { Text(method.arabicLabel) }
                    )
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { if (it.length <= 1000) notes = it },
                label = { Text("تفاصيل إضافية وملاحظات") },
                placeholder = { Text("اكتب أي تفاصيل تساعدك عند المراجعة لاحقاً...") },
                leadingIcon = { Icon(Icons.Filled.Description, contentDescription = null) },
                minLines = 3,
                maxLines = 5,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("expense_notes_input")
            )

            if (errorMsg != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMsg ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Button(
                onClick = {
                    val amount = amountText.toDoubleOrNull()
                    val cleanTitle = title.trim()
                    if (amount == null || amount <= 0.0 || amount > 1_000_000_000.0) {
                        errorMsg = "يرجى إدخال مبلغ صحيح أكبر من صفر"
                        return@Button
                    }
                    if (cleanTitle.isEmpty()) {
                        errorMsg = "يرجى إدخال بيان المصروف"
                        return@Button
                    }
                    onSave(
                        editingExpense?.id,
                        cleanTitle,
                        amount,
                        currency,
                        category,
                        projectName,
                        beneficiary,
                        notes,
                        paymentMethod,
                        executionDateMillis
                    )
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_expense_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("جارٍ الحفظ والمزامنة...")
                } else {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (editingExpense == null) "تسجيل المصروف" else "حفظ التعديلات",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = executionDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { executionDateMillis = it }
                        showDatePicker = false
                    }
                ) {
                    Text("تأكيد")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("إلغاء")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
