package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val roleLabel: String = UserRole.AGENT.name,
    val activeWorkspaceId: String = "",
    val cityName: String = "القاهرة",
    val cityLat: Double = 30.0444,
    val cityLon: Double = 31.2357,
    val preferredCurrency: String = CurrencyOption.EGP.code,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun role(): UserRole = UserRole.fromRaw(roleLabel)
    fun currency(): CurrencyOption = CurrencyOption.fromCode(preferredCurrency)
}

@Keep
@IgnoreExtraProperties
data class Workspace(
    @DocumentId val id: String = "",
    val name: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val inviteCode: String = "",
    val memberUids: List<String> = emptyList(),
    val defaultCurrency: String = CurrencyOption.EGP.code,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun currency(): CurrencyOption = CurrencyOption.fromCode(defaultCurrency)
}

@Keep
@IgnoreExtraProperties
data class Expense(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val workspaceId: String = "",
    val workspaceOwnerId: String = "",
    val memberUids: List<String> = emptyList(),
    val title: String = "",
    val amount: Double = 0.0,
    val currency: String = CurrencyOption.EGP.code,
    val category: String = ExpenseCategory.CONSTRUCTION.name,
    val projectName: String = "",
    val beneficiary: String = "",
    val notes: String = "",
    val paymentMethod: String = PaymentMethod.CASH.name,
    val executionDateMillis: Long = 0L,
    val executionDateKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun categoryEnum(): ExpenseCategory = ExpenseCategory.fromRaw(category)
    fun paymentEnum(): PaymentMethod = PaymentMethod.fromRaw(paymentMethod)
    fun currencyEnum(): CurrencyOption = CurrencyOption.fromCode(currency)
}

enum class UserRole(val arabicLabel: String, val description: String) {
    AGENT("وكيل أعمال", "تسجيل المصاريف وإدارة المشاريع ومشاركتها"),
    CLIENT("موكّل / صاحب مشروع", "متابعة المصاريف والتقارير لحظياً");

    companion object {
        fun fromRaw(raw: String): UserRole =
            entries.firstOrNull { it.name == raw } ?: AGENT
    }
}

enum class ExpenseCategory(val arabicLabel: String) {
    CONSTRUCTION("إنشاءات ومقاولات"),
    REAL_ESTATE("عقارات واستثمار"),
    MAINTENANCE("صيانة وتشطيب"),
    LEGAL("تراخيص وقانونية"),
    SUPPLIES("مشتريات ومواد"),
    LABOR("عمالة ومصنعيات"),
    OTHER("أخرى ومتنوعة");

    companion object {
        fun fromRaw(raw: String): ExpenseCategory =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class PaymentMethod(val arabicLabel: String) {
    CASH("نقداً"),
    BANK_TRANSFER("تحويل بنكي"),
    CHECK("شيك"),
    CARD("بطاقة إلكترونية");

    companion object {
        fun fromRaw(raw: String): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: CASH
    }
}

enum class CurrencyOption(val code: String, val symbol: String, val arabicName: String) {
    EGP("EGP", "ج.م", "جنيه مصري"),
    SAR("SAR", "ر.س", "ريال سعودي"),
    AED("AED", "د.إ", "درهم إماراتي"),
    USD("USD", "$", "دولار أمريكي"),
    QAR("QAR", "ر.ق", "ريال قطري"),
    KWD("KWD", "د.ك", "دينار كويتي"),
    JOD("JOD", "د.أ", "دينار أردني"),
    MAD("MAD", "د.م", "درهم مغربي");

    companion object {
        fun fromCode(code: String): CurrencyOption =
            entries.firstOrNull { it.code == code } ?: EGP
    }
}

data class WeatherCity(
    val name: String,
    val country: String,
    val lat: Double,
    val lon: Double
)

object PresetCities {
    val all = listOf(
        WeatherCity("القاهرة", "مصر", 30.0444, 31.2357),
        WeatherCity("الإسكندرية", "مصر", 31.2001, 29.9187),
        WeatherCity("الرياض", "السعودية", 24.7136, 46.6753),
        WeatherCity("جدة", "السعودية", 21.4858, 39.1925),
        WeatherCity("دبي", "الإمارات", 25.2048, 55.2708),
        WeatherCity("أبوظبي", "الإمارات", 24.4539, 54.3773),
        WeatherCity("الدوحة", "قطر", 25.2854, 51.5310),
        WeatherCity("الكويت", "الكويت", 29.3759, 47.9774),
        WeatherCity("عمّان", "الأردن", 31.9454, 35.9284),
        WeatherCity("الدار البيضاء", "المغرب", 33.5731, -7.5898),
        WeatherCity("المنامة", "البحرين", 26.2285, 50.5860),
        WeatherCity("مسقط", "عُمان", 23.5880, 58.3829)
    )
}

enum class WeatherConditionType {
    CLEAR, PARTLY_CLOUDY, CLOUDY, FOG, RAIN, STORM, SNOW
}

data class WeatherInfo(
    val cityName: String,
    val temperatureC: Int,
    val conditionArabic: String,
    val type: WeatherConditionType,
    val isDay: Boolean,
    val fetchedAtMillis: Long = System.currentTimeMillis()
)

data class ExpenseFilter(
    val searchQuery: String = "",
    val startDateMillis: Long? = null,
    val endDateMillis: Long? = null,
    val categories: Set<ExpenseCategory> = emptySet(),
    val paymentMethods: Set<PaymentMethod> = emptySet(),
    val projectName: String = "",
    val currency: CurrencyOption? = null
) {
    val isActive: Boolean
        get() = searchQuery.isNotBlank() ||
            startDateMillis != null ||
            endDateMillis != null ||
            categories.isNotEmpty() ||
            paymentMethods.isNotEmpty() ||
            projectName.isNotBlank() ||
            currency != null

    val activeFilterCount: Int
        get() {
            var count = 0
            if (startDateMillis != null || endDateMillis != null) count++
            if (categories.isNotEmpty()) count++
            if (paymentMethods.isNotEmpty()) count++
            if (projectName.isNotBlank()) count++
            if (currency != null) count++
            return count
        }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
