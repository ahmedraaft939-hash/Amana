package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbCloudy
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CurrencyOption
import com.example.data.Expense
import com.example.data.ExpenseCategory
import com.example.data.PaymentMethod
import com.example.data.WeatherConditionType
import com.example.ui.theme.CatConstruction
import com.example.ui.theme.CatLabor
import com.example.ui.theme.CatLegal
import com.example.ui.theme.CatMaintenance
import com.example.ui.theme.CatOther
import com.example.ui.theme.CatRealEstate
import com.example.ui.theme.CatSupplies
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val moneyFormat = DecimalFormat("#,##0.##", DecimalFormatSymbols(Locale.US))

fun formatAmount(amount: Double): String = moneyFormat.format(amount)

fun formatMoneyWithCurrency(amount: Double, currency: CurrencyOption): String =
    "${formatAmount(amount)} ${currency.symbol}"

fun formatArabicDate(millis: Long): String {
    val sdf = SimpleDateFormat("EEEE، d MMMM yyyy", Locale("ar"))
    return sdf.format(Date(millis))
}

fun formatShortDate(millis: Long): String {
    val sdf = SimpleDateFormat("yyyy/MM/dd", Locale.US)
    return sdf.format(Date(millis))
}

fun formatArabicDateTime(millis: Long): String {
    val sdf = SimpleDateFormat("EEEE، d MMMM yyyy • hh:mm a", Locale("ar"))
    return sdf.format(Date(millis))
}

fun categoryColor(category: ExpenseCategory): Color = when (category) {
    ExpenseCategory.CONSTRUCTION -> CatConstruction
    ExpenseCategory.REAL_ESTATE -> CatRealEstate
    ExpenseCategory.MAINTENANCE -> CatMaintenance
    ExpenseCategory.LEGAL -> CatLegal
    ExpenseCategory.SUPPLIES -> CatSupplies
    ExpenseCategory.LABOR -> CatLabor
    ExpenseCategory.OTHER -> CatOther
}

fun categoryIcon(category: ExpenseCategory): ImageVector = when (category) {
    ExpenseCategory.CONSTRUCTION -> Icons.Filled.Engineering
    ExpenseCategory.REAL_ESTATE -> Icons.Filled.Apartment
    ExpenseCategory.MAINTENANCE -> Icons.Filled.Build
    ExpenseCategory.LEGAL -> Icons.Filled.Gavel
    ExpenseCategory.SUPPLIES -> Icons.Filled.Inventory2
    ExpenseCategory.LABOR -> Icons.Filled.Groups
    ExpenseCategory.OTHER -> Icons.Filled.Category
}

fun paymentIcon(method: PaymentMethod): ImageVector = when (method) {
    PaymentMethod.CASH -> Icons.Filled.Payments
    PaymentMethod.BANK_TRANSFER -> Icons.Filled.AccountBalance
    PaymentMethod.CHECK -> Icons.Filled.ReceiptLong
    PaymentMethod.CARD -> Icons.Filled.CreditCard
}

fun weatherIcon(type: WeatherConditionType, isDay: Boolean): ImageVector = when (type) {
    WeatherConditionType.CLEAR -> if (isDay) Icons.Filled.WbSunny else Icons.Filled.NightsStay
    WeatherConditionType.PARTLY_CLOUDY -> Icons.Filled.WbCloudy
    WeatherConditionType.CLOUDY -> Icons.Filled.Cloud
    WeatherConditionType.FOG -> Icons.Filled.Cloud
    WeatherConditionType.RAIN -> Icons.Filled.WaterDrop
    WeatherConditionType.STORM -> Icons.Filled.Thunderstorm
    WeatherConditionType.SNOW -> Icons.Filled.AcUnit
}

@Composable
fun CategoryIconBadge(
    category: ExpenseCategory,
    sizeDp: Int = 44
) {
    val color = categoryColor(category)
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(color.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = categoryIcon(category),
            contentDescription = category.arabicLabel,
            tint = color,
            modifier = Modifier.size((sizeDp * 0.52).dp)
        )
    }
}

@Composable
fun ExpenseDetailDialog(
    expense: Expense,
    canModify: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val cat = expense.categoryEnum()
    val color = categoryColor(cat)

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CategoryIconBadge(cat, sizeDp = 42)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = expense.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = cat.arabicLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = color
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "المبلغ المصروف",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = formatMoneyWithCurrency(expense.amount, expense.currencyEnum()),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                DetailRow("تاريخ التنفيذ", formatArabicDate(expense.executionDateMillis))
                if (expense.projectName.isNotBlank()) {
                    DetailRow("المشروع / العقار", expense.projectName)
                }
                if (expense.beneficiary.isNotBlank()) {
                    DetailRow("الجهة / الموكّل", expense.beneficiary)
                }
                DetailRow("طريقة الدفع", expense.paymentEnum().arabicLabel)
                DetailRow("المسجّل بواسطة", expense.authorName)

                if (expense.notes.isNotBlank()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = "التفاصيل والملاحظات",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = expense.notes,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        },
        confirmButton = {
            if (canModify) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.testTag("delete_expense_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "حذف المصروف",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("حذف")
                    }
                    Button(
                        onClick = onEdit,
                        modifier = Modifier.testTag("edit_expense_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "تعديل المصروف",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("تعديل")
                    }
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text("إغلاق")
                }
            }
        },
        dismissButton = {
            if (canModify) {
                TextButton(onClick = onDismiss) {
                    Text("إغلاق")
                }
            }
        }
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 12.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun LiveSyncBadge(modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(50.dp),
        color = Color(0xFF22A06B).copy(alpha = 0.14f),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF22A06B))
            )
            Text(
                text = "مزامنة لحظية",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF157A4F),
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
