package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CurrencyOption
import com.example.data.ExcelExporter
import com.example.data.Expense
import com.example.data.ExpenseCategory
import com.example.data.ExpenseFilter
import com.example.data.PaymentMethod
import com.example.data.PresetCities
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.UserRole
import com.example.data.WakiliRepository
import com.example.data.WeatherCity
import com.example.data.WeatherInfo
import com.example.data.WeatherService
import com.example.data.Workspace
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class ExpenseSummary(
    val totalsByCurrency: Map<CurrencyOption, Double> = emptyMap(),
    val primaryCurrency: CurrencyOption = CurrencyOption.EGP,
    val primaryTotal: Double = 0.0,
    val count: Int = 0
)

@OptIn(ExperimentalCoroutinesApi::class)
class WakiliViewModel(
    val currentUserId: String,
    private val repository: WakiliRepository,
    private val weatherService: WeatherService = WeatherService()
) : ViewModel() {

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    private val _filter = MutableStateFlow(ExpenseFilter())
    val filter: StateFlow<ExpenseFilter> = _filter.asStateFlow()

    private val _weatherState = MutableStateFlow<UiState<WeatherInfo>>(UiState.Loading)
    val weatherState: StateFlow<UiState<WeatherInfo>> = _weatherState.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _isExporting = MutableStateFlow(false)
    val isExporting: StateFlow<Boolean> = _isExporting.asStateFlow()

    private var lastWeatherKey: String? = null
    private var weatherJob: Job? = null

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile()
        .onEach { profile ->
            if (profile != null) {
                val key = "${profile.cityName}_${profile.cityLat}_${profile.cityLon}"
                if (key != lastWeatherKey) {
                    lastWeatherKey = key
                    refreshWeather(profile.cityName, profile.cityLat, profile.cityLon)
                }
            }
        }
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            emit(UiState.Error(rootError.message ?: "تعذّر تحميل بيانات الحساب"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val workspacesState: StateFlow<UiState<List<Workspace>>> = repository.observeWorkspaces()
        .map<List<Workspace>, UiState<List<Workspace>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            emit(UiState.Error(rootError.message ?: "تعذّر تحميل سجلات العمل"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val activeWorkspace: StateFlow<Workspace?> = combine(profileState, workspacesState) { profState, wsState ->
        val workspaces = (wsState as? UiState.Success)?.data ?: return@combine null
        val preferredId = (profState as? UiState.Success)?.data?.activeWorkspaceId
        workspaces.firstOrNull { it.id == preferredId } ?: workspaces.firstOrNull()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = null
    )

    val allExpensesState: StateFlow<UiState<List<Expense>>> = activeWorkspace
        .map { it?.id.orEmpty() }
        .distinctUntilChanged()
        .flatMapLatest { wsId ->
            if (wsId.isBlank()) {
                flowOf<UiState<List<Expense>>>(UiState.Success(emptyList()))
            } else {
                repository.observeExpenses(wsId)
                    .map<List<Expense>, UiState<List<Expense>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        emit(UiState.Error(rootError.message ?: "تعذّر تحميل المصاريف"))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val filteredExpenses: StateFlow<List<Expense>> = combine(allExpensesState, _filter) { expState, f ->
        val all = (expState as? UiState.Success)?.data ?: return@combine emptyList()
        applyFilter(all, f)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptyList()
    )

    val grandSummary: StateFlow<ExpenseSummary> = combine(allExpensesState, activeWorkspace, profileState) { expState, ws, prof ->
        val all = (expState as? UiState.Success)?.data ?: emptyList()
        val fallbackCurrency = ws?.currency() ?: (prof as? UiState.Success)?.data?.currency() ?: CurrencyOption.EGP
        computeSummary(all, fallbackCurrency, preferredCurrencyOverride = null)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = ExpenseSummary()
    )

    val filteredSummary: StateFlow<ExpenseSummary> = combine(filteredExpenses, activeWorkspace, profileState, _filter) { filtered, ws, prof, f ->
        val fallbackCurrency = ws?.currency() ?: (prof as? UiState.Success)?.data?.currency() ?: CurrencyOption.EGP
        computeSummary(filtered, fallbackCurrency, preferredCurrencyOverride = f.currency)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = ExpenseSummary()
    )

    val availableProjects: StateFlow<List<String>> = allExpensesState.map { state ->
        (state as? UiState.Success)?.data
            ?.map { it.projectName.trim() }
            ?.filter { it.isNotEmpty() }
            ?.distinct()
            ?.sorted()
            ?: emptyList()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptyList()
    )

    init {
        // Automatically sync workspace.memberUids onto historical expenses when owner detects a new member
        viewModelScope.launch {
            combine(activeWorkspace, allExpensesState) { ws, expState ->
                val list = (expState as? UiState.Success)?.data ?: return@combine null
                if (ws != null && ws.ownerId == currentUserId && list.isNotEmpty()) {
                    ws to list
                } else null
            }.collect { pair ->
                if (pair != null) {
                    repository.syncMemberUidsToExpenses(pair.first, pair.second)
                }
            }
        }
    }

    private fun computeSummary(
        list: List<Expense>,
        fallbackCurrency: CurrencyOption,
        preferredCurrencyOverride: CurrencyOption?
    ): ExpenseSummary {
        val grouped = list.groupBy { it.currencyEnum() }
            .mapValues { entry -> entry.value.sumOf { it.amount } }
        val primary = preferredCurrencyOverride
            ?: if (grouped.containsKey(fallbackCurrency)) fallbackCurrency
            else grouped.entries.maxByOrNull { it.value }?.key ?: fallbackCurrency
        return ExpenseSummary(
            totalsByCurrency = grouped,
            primaryCurrency = primary,
            primaryTotal = grouped[primary] ?: 0.0,
            count = list.size
        )
    }

    private fun applyFilter(expenses: List<Expense>, f: ExpenseFilter): List<Expense> {
        val q = f.searchQuery.trim().lowercase(Locale.ROOT)
        val startBound = f.startDateMillis?.let { startOfDayMillis(it) }
        val endBound = f.endDateMillis?.let { endOfDayMillis(it) }

        return expenses.filter { exp ->
            if (q.isNotEmpty()) {
                val matches = exp.title.lowercase(Locale.ROOT).contains(q) ||
                    exp.notes.lowercase(Locale.ROOT).contains(q) ||
                    exp.projectName.lowercase(Locale.ROOT).contains(q) ||
                    exp.beneficiary.lowercase(Locale.ROOT).contains(q) ||
                    exp.authorName.lowercase(Locale.ROOT).contains(q) ||
                    exp.categoryEnum().arabicLabel.contains(q)
                if (!matches) return@filter false
            }
            if (startBound != null && exp.executionDateMillis < startBound) return@filter false
            if (endBound != null && exp.executionDateMillis > endBound) return@filter false
            if (f.categories.isNotEmpty() && exp.categoryEnum() !in f.categories) return@filter false
            if (f.paymentMethods.isNotEmpty() && exp.paymentEnum() !in f.paymentMethods) return@filter false
            if (f.projectName.isNotBlank() && !exp.projectName.equals(f.projectName, ignoreCase = true)) return@filter false
            if (f.currency != null && exp.currencyEnum() != f.currency) return@filter false
            true
        }
    }

    private fun startOfDayMillis(millis: Long): Long = Calendar.getInstance().apply {
        timeInMillis = millis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun endOfDayMillis(millis: Long): Long = Calendar.getInstance().apply {
        timeInMillis = millis
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
        set(Calendar.MILLISECOND, 999)
    }.timeInMillis

    // --- Filter Mutations ---

    fun updateSearchQuery(query: String) {
        _filter.value = _filter.value.copy(searchQuery = query)
    }

    fun updateFilter(newFilter: ExpenseFilter) {
        _filter.value = newFilter
    }

    fun clearFilters() {
        _filter.value = ExpenseFilter()
    }

    fun clearCategoryFilters() {
        _filter.value = _filter.value.copy(categories = emptySet())
    }

    fun toggleCategoryFilter(category: ExpenseCategory) {
        val current = _filter.value.categories
        _filter.value = _filter.value.copy(
            categories = if (category in current) current - category else current + category
        )
    }

    // --- Weather ---

    fun refreshWeather(
        cityName: String? = null,
        lat: Double? = null,
        lon: Double? = null
    ) {
        val prof = (profileState.value as? UiState.Success)?.data
        val cName = cityName ?: prof?.cityName?.ifBlank { "القاهرة" } ?: "القاهرة"
        val cLat = lat ?: prof?.cityLat ?: PresetCities.all.first().lat
        val cLon = lon ?: prof?.cityLon ?: PresetCities.all.first().lon

        weatherJob?.cancel()
        weatherJob = viewModelScope.launch {
            _weatherState.value = UiState.Loading
            val res = weatherService.fetchCurrentWeather(cName, cLat, cLon)
            res.fold(
                onSuccess = { _weatherState.value = UiState.Success(it) },
                onFailure = { _weatherState.value = UiState.Error(it.message ?: "تعذّر جلب حالة الطقس") }
            )
        }
    }

    fun selectWeatherCity(city: WeatherCity) {
        viewModelScope.launch {
            lastWeatherKey = "${city.name}_${city.lat}_${city.lon}"
            refreshWeather(city.name, city.lat, city.lon)
            val res = repository.updateCity(city)
            if (res.isFailure) {
                _toastEvents.tryEmit("تم تحديث الطقس مؤقتاً لموقع ${city.name}")
            }
        }
    }

    // --- Onboarding & Profile ---

    fun completeOnboarding(
        displayName: String,
        role: UserRole,
        city: WeatherCity,
        currency: CurrencyOption,
        createNewWorkspace: Boolean,
        workspaceName: String,
        inviteCode: String
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            try {
                val targetWorkspaceId = if (createNewWorkspace) {
                    val wsTitle = workspaceName.trim().ifBlank { "سجل أعمال $displayName" }
                    val wsResult = repository.createWorkspace(wsTitle, displayName, currency)
                    wsResult.getOrElse {
                        _toastEvents.tryEmit(it.message ?: "تعذّر إنشاء سجل العمل")
                        return@launch
                    }.id
                } else {
                    val joinRes = repository.joinWorkspaceByCode(inviteCode)
                    joinRes.getOrElse {
                        _toastEvents.tryEmit(it.message ?: "كود الدعوة غير صحيح أو غير موجود")
                        return@launch
                    }
                }

                val existingProfile = (profileState.value as? UiState.Success)?.data
                val profRes = repository.saveUserProfile(
                    displayName = displayName,
                    role = role,
                    city = city,
                    preferredCurrency = currency,
                    activeWorkspaceId = targetWorkspaceId,
                    isCreate = existingProfile == null
                )
                profRes.fold(
                    onSuccess = { _toastEvents.tryEmit("أهلاً بك يا $displayName!") },
                    onFailure = { _toastEvents.tryEmit(it.message ?: "تعذّر حفظ بيانات الحساب") }
                )
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun updateProfile(
        displayName: String,
        role: UserRole,
        city: WeatherCity,
        currency: CurrencyOption
    ) {
        val currentWsId = activeWorkspace.value?.id.orEmpty()
        val existingProfile = (profileState.value as? UiState.Success)?.data
        viewModelScope.launch {
            _isSaving.value = true
            try {
                val res = repository.saveUserProfile(
                    displayName = displayName,
                    role = role,
                    city = city,
                    preferredCurrency = currency,
                    activeWorkspaceId = currentWsId,
                    isCreate = existingProfile == null
                )
                res.fold(
                    onSuccess = { _toastEvents.tryEmit("تم تحديث بياناتك بنجاح") },
                    onFailure = { _toastEvents.tryEmit(it.message ?: "فشل تحديث البيانات") }
                )
            } finally {
                _isSaving.value = false
            }
        }
    }

    // --- Workspaces ---

    fun createNewWorkspace(name: String, currency: CurrencyOption) {
        val ownerName = (profileState.value as? UiState.Success)?.data?.displayName ?: "وكيل الأعمال"
        viewModelScope.launch {
            _isSaving.value = true
            try {
                val res = repository.createWorkspace(name, ownerName, currency)
                res.fold(
                    onSuccess = { ws ->
                        repository.setActiveWorkspace(ws.id)
                        _filter.value = ExpenseFilter()
                        _toastEvents.tryEmit("تم إنشاء السجل «${ws.name}» بنجاح")
                    },
                    onFailure = { _toastEvents.tryEmit(it.message ?: "تعذّر إنشاء السجل") }
                )
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun joinWorkspace(code: String) {
        viewModelScope.launch {
            _isSaving.value = true
            try {
                val res = repository.joinWorkspaceByCode(code)
                res.fold(
                    onSuccess = { wsId ->
                        repository.setActiveWorkspace(wsId)
                        _filter.value = ExpenseFilter()
                        _toastEvents.tryEmit("تم الانضمام للسجل بنجاح! ستظهر المصاريف لحظياً.")
                    },
                    onFailure = { _toastEvents.tryEmit(it.message ?: "كود الدعوة غير صحيح") }
                )
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun switchWorkspace(workspaceId: String) {
        viewModelScope.launch {
            val res = repository.setActiveWorkspace(workspaceId)
            if (res.isSuccess) {
                _filter.value = ExpenseFilter()
            } else {
                _toastEvents.tryEmit("تعذّر التبديل إلى السجل")
            }
        }
    }

    // --- Expense CRUD ---

    fun saveExpense(
        editingId: String?,
        title: String,
        amount: Double,
        currency: CurrencyOption,
        category: ExpenseCategory,
        projectName: String,
        beneficiary: String,
        notes: String,
        paymentMethod: PaymentMethod,
        executionDateMillis: Long,
        onComplete: () -> Unit
    ) {
        val ws = activeWorkspace.value
        if (ws == null) {
            _toastEvents.tryEmit("يرجى اختيار أو إنشاء سجل عمل أولاً")
            return
        }
        val authorName = (profileState.value as? UiState.Success)?.data?.displayName ?: "وكيل الأعمال"
        viewModelScope.launch {
            _isSaving.value = true
            try {
                val res = if (editingId == null) {
                    repository.addExpense(
                        workspace = ws,
                        authorName = authorName,
                        title = title,
                        amount = amount,
                        currency = currency,
                        category = category,
                        projectName = projectName,
                        beneficiary = beneficiary,
                        notes = notes,
                        paymentMethod = paymentMethod,
                        executionDateMillis = executionDateMillis
                    )
                } else {
                    repository.updateExpense(
                        workspace = ws,
                        expenseId = editingId,
                        authorName = authorName,
                        title = title,
                        amount = amount,
                        currency = currency,
                        category = category,
                        projectName = projectName,
                        beneficiary = beneficiary,
                        notes = notes,
                        paymentMethod = paymentMethod,
                        executionDateMillis = executionDateMillis
                    )
                }
                res.fold(
                    onSuccess = {
                        _toastEvents.tryEmit(
                            if (editingId == null) "تم تسجيل المصروف ومزامنته لحظياً" else "تم تحديث بيانات المصروف"
                        )
                        onComplete()
                    },
                    onFailure = { _toastEvents.tryEmit(it.message ?: "تعذّر حفظ المصروف") }
                )
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun deleteExpense(expense: Expense) {
        viewModelScope.launch {
            _isSaving.value = true
            try {
                val res = repository.deleteExpense(expense.workspaceId, expense.id)
                res.fold(
                    onSuccess = { _toastEvents.tryEmit("تم حذف المصروف") },
                    onFailure = { _toastEvents.tryEmit(it.message ?: "تعذّر حذف المصروف") }
                )
            } finally {
                _isSaving.value = false
            }
        }
    }

    // --- Excel Export ---

    fun exportExcel(context: Context, onlyFiltered: Boolean) {
        val ws = activeWorkspace.value ?: return
        val prof = (profileState.value as? UiState.Success)?.data
        val all = (allExpensesState.value as? UiState.Success)?.data ?: emptyList()
        val listToExport = if (onlyFiltered) filteredExpenses.value else all
        if (listToExport.isEmpty()) {
            _toastEvents.tryEmit("لا توجد مصاريف لتصديرها حالياً")
            return
        }

        val df = SimpleDateFormat("yyyy/MM/dd", Locale.US)
        val f = _filter.value
        val filterSummary = if (!onlyFiltered || !f.isActive) {
            "جميع المصاريف المسجلة"
        } else {
            buildList {
                if (f.startDateMillis != null || f.endDateMillis != null) {
                    val fromStr = f.startDateMillis?.let { df.format(Date(it)) } ?: "البداية"
                    val toStr = f.endDateMillis?.let { df.format(Date(it)) } ?: "اليوم"
                    add("الفترة: من $fromStr إلى $toStr")
                }
                if (f.categories.isNotEmpty()) {
                    add("الأعمال: ${f.categories.joinToString("، ") { it.arabicLabel }}")
                }
                if (f.projectName.isNotBlank()) add("المشروع: ${f.projectName}")
                if (f.currency != null) add("العملة: ${f.currency.arabicName}")
                if (f.searchQuery.isNotBlank()) add("بحث: ${f.searchQuery}")
            }.joinToString(" | ").ifBlank { "نتائج البحث الحالية" }
        }

        viewModelScope.launch {
            _isExporting.value = true
            try {
                val res = ExcelExporter.exportExpensesToXlsx(
                    context = context,
                    workspaceName = ws.name,
                    exportedBy = prof?.displayName ?: "وكيل الأعمال",
                    expenses = listToExport,
                    filterSummary = filterSummary
                )
                res.fold(
                    onSuccess = { file ->
                        _toastEvents.tryEmit("تم إنشاء شيت الإكسيل بنجاح")
                        ExcelExporter.shareXlsxFile(context, file)
                    },
                    onFailure = { _toastEvents.tryEmit("تعذّر تصدير ملف إكسيل") }
                )
            } finally {
                _isExporting.value = false
            }
        }
    }
}
