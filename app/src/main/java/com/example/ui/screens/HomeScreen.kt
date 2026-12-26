package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Expense
import com.example.data.ExpenseCategory
import com.example.data.ExpenseFilter
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.WeatherInfo
import com.example.data.Workspace
import com.example.ui.ExpenseSummary
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.LiveSyncBadge
import com.example.ui.components.categoryColor
import com.example.ui.components.formatArabicDateTime
import com.example.ui.components.formatMoneyWithCurrency
import com.example.ui.components.formatShortDate
import com.example.ui.components.weatherIcon
import com.example.ui.theme.HeroGradientEnd
import com.example.ui.theme.HeroGradientMid
import com.example.ui.theme.HeroGradientStart
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    profile: UserProfile,
    workspace: Workspace?,
    allExpensesState: UiState<List<Expense>>,
    filteredExpenses: List<Expense>,
    grandSummary: ExpenseSummary,
    filteredSummary: ExpenseSummary,
    filter: ExpenseFilter,
    weatherState: UiState<WeatherInfo>,
    isExporting: Boolean,
    onRefreshWeather: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onOpenFilter: () -> Unit,
    onClearFilters: () -> Unit,
    onClearCategoryFilters: () -> Unit,
    onToggleCategoryChip: (ExpenseCategory) -> Unit,
    onAddExpense: () -> Unit,
    onExpenseClick: (Expense) -> Unit,
    onExportExcel: (onlyFiltered: Boolean) -> Unit,
    onShareInvite: () -> Unit
) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    var searchExpanded by remember { mutableStateOf(false) }

    val displayedSummary = if (filter.isActive) filteredSummary else grandSummary

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Modern Welcome Header with Name, Live Date/Time & Live Weather
            item {
                WelcomeWeatherHeader(
                    displayName = profile.displayName,
                    nowMillis = nowMillis,
                    weatherState = weatherState,
                    fallbackCity = profile.cityName,
                    workspace = workspace,
                    onRefreshWeather = onRefreshWeather,
                    onShareInvite = onShareInvite
                )
            }

            // 2. Always-Visible Dynamic Total Expenses Hero Card
            item {
                DynamicTotalHeroCard(
                    summary = displayedSummary,
                    grandSummary = grandSummary,
                    isFiltered = filter.isActive,
                    isLoading = allExpensesState is UiState.Loading,
                    onClearFilters = onClearFilters
                )
            }

            // 3. Action Strip: Search / Filter / Excel Export / Share
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onOpenFilter)
                            .testTag("open_filter_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            BadgedBox(
                                badge = {
                                    if (filter.activeFilterCount > 0) {
                                        Badge { Text(filter.activeFilterCount.toString()) }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.FilterList,
                                    contentDescription = "فلترة بالمدة والنوع",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "فلترة بالمدة",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier
                            .weight(1f)
                            .clickable(enabled = !isExporting) {
                                onExportExcel(filter.isActive)
                            }
                            .testTag("export_excel_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            if (isExporting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.TableChart,
                                    contentDescription = "تصدير شيت إكسيل",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "شيت إكسيل",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (searchExpanded || filter.searchQuery.isNotEmpty()) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        tonalElevation = 1.dp,
                        modifier = Modifier
                            .size(48.dp)
                            .clickable {
                                if (searchExpanded || filter.searchQuery.isNotEmpty()) {
                                    searchExpanded = false
                                    if (filter.searchQuery.isNotEmpty()) {
                                        onSearchQueryChange("")
                                    }
                                } else {
                                    searchExpanded = true
                                }
                            }
                            .testTag("toggle_search_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (searchExpanded || filter.searchQuery.isNotEmpty()) Icons.Filled.Close else Icons.Filled.Search,
                                contentDescription = if (searchExpanded || filter.searchQuery.isNotEmpty()) "إغلاق البحث" else "بحث",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Expandable Search Bar
            item {
                AnimatedVisibility(visible = searchExpanded || filter.searchQuery.isNotEmpty()) {
                    OutlinedTextField(
                        value = filter.searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = { Text("ابحث بالبيان، المشروع، الموكّل أو التفاصيل...") },
                        leadingIcon = { Icon(Icons.Filled.Search, null) },
                        trailingIcon = {
                            if (filter.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchQueryChange("") }) {
                                    Icon(Icons.Filled.Close, contentDescription = "مسح البحث")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_expenses_input")
                    )
                }
            }

            // Quick Category Filter Strip
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = filter.categories.isEmpty(),
                        onClick = onClearCategoryFilters,
                        label = { Text("الكل") }
                    )
                    ExpenseCategory.entries.forEach { cat ->
                        val selected = cat in filter.categories
                        FilterChip(
                            selected = selected,
                            onClick = { onToggleCategoryChip(cat) },
                            label = { Text(cat.arabicLabel) }
                        )
                    }
                }
            }

            // Active Date / Project / Currency Chips summary
            if (filter.startDateMillis != null || filter.endDateMillis != null ||
                filter.projectName.isNotBlank() || filter.currency != null
            ) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (filter.startDateMillis != null || filter.endDateMillis != null) {
                            val fromTxt = filter.startDateMillis?.let { formatShortDate(it) } ?: "البداية"
                            val toTxt = filter.endDateMillis?.let { formatShortDate(it) } ?: "اليوم"
                            InputChip(
                                selected = true,
                                onClick = onOpenFilter,
                                leadingIcon = { Icon(Icons.Filled.CalendarToday, null, Modifier.size(16.dp)) },
                                label = { Text("$fromTxt → $toTxt") }
                            )
                        }
                        if (filter.projectName.isNotBlank()) {
                            InputChip(
                                selected = true,
                                onClick = onOpenFilter,
                                label = { Text("المشروع: ${filter.projectName}") }
                            )
                        }
                        if (filter.currency != null) {
                            InputChip(
                                selected = true,
                                onClick = onOpenFilter,
                                label = { Text(filter.currency.arabicName) }
                            )
                        }
                    }
                }
            }

            // Section Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (filter.isActive) "نتائج البحث والفلتر" else "أحدث المصاريف المسجلة",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${filteredExpenses.size} عملية",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Content States
            when (allExpensesState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = allExpensesState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }
                is UiState.Success -> {
                    if (filteredExpenses.isEmpty()) {
                        item {
                            EmptyExpensesCard(
                                isFiltered = filter.isActive,
                                onClearFilters = onClearFilters,
                                onAddExpense = onAddExpense
                            )
                        }
                    } else {
                        itemsIndexed(
                            items = filteredExpenses,
                            key = { index, exp -> exp.id.ifBlank { "expense_row_$index" } }
                        ) { _, expense ->
                            ExpenseItemCard(
                                expense = expense,
                                onClick = { onExpenseClick(expense) }
                            )
                        }
                    }
                }
            }
        }

        // Primary Add Expense FAB
        ExtendedFloatingActionButton(
            onClick = onAddExpense,
            icon = { Icon(Icons.Filled.Add, contentDescription = "إضافة مصروف") },
            text = {
                Text(
                    text = "تسجيل مصروف",
                    style = MaterialTheme.typography.labelLarge
                )
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(16.dp)
                .testTag("add_expense_fab")
        )
    }
}

@Composable
private fun WelcomeWeatherHeader(
    displayName: String,
    nowMillis: Long,
    weatherState: UiState<WeatherInfo>,
    fallbackCity: String,
    workspace: Workspace?,
    onRefreshWeather: () -> Unit,
    onShareInvite: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "مرحباً، $displayName",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = formatArabicDateTime(nowMillis),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                LiveSyncBadge()
            }

            // Weather & Workspace pills row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Weather Card Pill
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onRefreshWeather)
                        .testTag("weather_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        when (weatherState) {
                            is UiState.Loading -> {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                                Text(
                                    text = "جاري تحديث طقس $fallbackCity...",
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            is UiState.Error -> {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "إعادة تحديث الطقس",
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "$fallbackCity • اضغط لتحديث الطقس",
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            is UiState.Success -> {
                                val w = weatherState.data
                                Icon(
                                    imageVector = weatherIcon(w.type, w.isDay),
                                    contentDescription = w.conditionArabic,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "${w.temperatureC}°C",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer
                                        )
                                        Text(
                                            text = "• ${w.conditionArabic}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Filled.LocationOn,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = w.cityName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Workspace Invite Share Pill
                if (workspace != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier
                            .clickable(onClick = onShareInvite)
                            .testTag("share_workspace_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Group,
                                contentDescription = "عدد المشاركين",
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "${workspace.memberUids.size}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = "مشاركة كود الدعوة",
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DynamicTotalHeroCard(
    summary: ExpenseSummary,
    grandSummary: ExpenseSummary,
    isFiltered: Boolean,
    isLoading: Boolean,
    onClearFilters: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        shadowElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("total_expenses_hero_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(HeroGradientStart, HeroGradientMid, HeroGradientEnd)
                    )
                )
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isFiltered) "إجمالي المصاريف (وفق الفلتر)" else "إجمالي المصاريف الكلي",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                    if (isFiltered) {
                        Surface(
                            shape = RoundedCornerShape(50.dp),
                            color = Color.White.copy(alpha = 0.18f),
                            modifier = Modifier.clickable(onClick = onClearFilters)
                        ) {
                            Text(
                                text = "عرض الكل",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                AnimatedContent(
                    targetState = Triple(summary.primaryTotal, summary.primaryCurrency, isLoading),
                    label = "total_amount_anim"
                ) { (amount, curr, loading) ->
                    if (loading) {
                        CircularProgressIndicator(
                            color = Color.White,
                            modifier = Modifier
                                .padding(vertical = 8.dp)
                                .size(28.dp),
                            strokeWidth = 2.5.dp
                        )
                    } else {
                        Text(
                            text = formatMoneyWithCurrency(amount, curr),
                            style = MaterialTheme.typography.displayLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.testTag("total_expenses_value")
                        )
                    }
                }

                // Multi-currency breakdown if more than one currency exists
                if (summary.totalsByCurrency.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        summary.totalsByCurrency.entries
                            .filter { it.key != summary.primaryCurrency }
                            .forEach { (curr, total) ->
                                Surface(
                                    shape = RoundedCornerShape(50.dp),
                                    color = Color.White.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = "+ ${formatMoneyWithCurrency(total, curr)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "عدد العمليات: ${summary.count}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                    if (isFiltered && grandSummary.count > summary.count) {
                        Text(
                            text = "من أصل ${formatMoneyWithCurrency(grandSummary.primaryTotal, grandSummary.primaryCurrency)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpenseItemCard(
    expense: Expense,
    onClick: () -> Unit
) {
    val cat = expense.categoryEnum()
    val color = categoryColor(cat)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("expense_item_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CategoryIconBadge(cat, sizeDp = 46)

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = expense.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = cat.arabicLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = color,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (expense.projectName.isNotBlank()) {
                        Text(
                            text = "• ${expense.projectName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CalendarToday,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = formatShortDate(expense.executionDateMillis),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = expense.authorName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatMoneyWithCurrency(expense.amount, expense.currencyEnum()),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = expense.paymentEnum().arabicLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun EmptyExpensesCard(
    isFiltered: Boolean,
    onClearFilters: () -> Unit,
    onAddExpense: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_ledger_1797925997312),
                contentDescription = "لا توجد مصاريف مسجلة",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(180.dp, 130.dp)
                    .clip(RoundedCornerShape(18.dp))
            )
            Text(
                text = if (isFiltered) "لا توجد مصاريف مطابقة للفلتر" else "دفترك جاهز لتسجيل أول مصروف",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (isFiltered) {
                    "جرّب توسيع نطاق التاريخ أو إزالة أحد الفلاتر لعرض جميع المصاريف."
                } else {
                    "اضغط على زر «تسجيل مصروف» لإضافة تفاصيل المبالغ وتواريخ التنفيذ ومشاركتها فورياً."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (isFiltered) {
                TextButton(onClick = onClearFilters) {
                    Text("إلغاء جميع الفلاتر")
                }
            } else {
                TextButton(onClick = onAddExpense) {
                    Text("تسجيل أول مصروف الآن")
                }
            }
        }
    }
}
