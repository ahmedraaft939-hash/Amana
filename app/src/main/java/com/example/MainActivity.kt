package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.attemptAutoSignIn
import com.example.auth.isFirebaseInitialized
import com.example.auth.signOut
import com.example.data.Expense
import com.example.data.UiState
import com.example.data.WakiliRepository
import com.example.ui.WakiliViewModel
import com.example.ui.components.ExpenseDetailDialog
import com.example.ui.screens.AddEditExpenseSheet
import com.example.ui.screens.AnalyticsAndReportsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.FilterSheet
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.WorkspaceAndSettingsScreen
import com.example.ui.screens.shareInviteCode
import com.example.ui.theme.WakiliTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

private enum class AppTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME("الرئيسية", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    REPORTS("التقارير", Icons.Filled.Analytics, Icons.Outlined.Analytics, "nav_reports"),
    WORKSPACE("المشاركة", Icons.Filled.Groups, Icons.Outlined.Groups, "nav_workspace")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WakiliTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    WakiliRootApp()
                }
            }
        }
    }
}

@Composable
private fun WakiliRootApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val firebaseReady = remember(context) { isFirebaseInitialized(context) }

    var currentUser by remember {
        mutableStateOf(if (firebaseReady) Firebase.auth.currentUser else null)
    }
    var checkingAutoSignIn by remember {
        mutableStateOf(firebaseReady && currentUser == null)
    }

    DisposableEffect(firebaseReady) {
        if (!firebaseReady) {
            return@DisposableEffect onDispose { }
        }
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(firebaseReady) {
        if (firebaseReady && currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    currentUser = Firebase.auth.currentUser
                    checkingAutoSignIn = false
                },
                onUnauthenticated = { checkingAutoSignIn = false },
                scope = scope
            )
        }
    }

    when {
        checkingAutoSignIn -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        !firebaseReady -> {
            AuthScreen(
                firebaseConfigured = false,
                onAuthSuccess = {}
            )
        }
        currentUser == null -> {
            AuthScreen(
                firebaseConfigured = true,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser }
            )
        }
        else -> {
            val user = currentUser!!
            key(user.uid) {
                AuthenticatedApp(
                    uid = user.uid,
                    suggestedName = user.displayName.orEmpty(),
                    onSignOut = {
                        signOut(
                            credentialManager = credentialManager,
                            scope = scope,
                            onSignOutComplete = { currentUser = null }
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedApp(
    uid: String,
    suggestedName: String,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val repository = remember(context) { WakiliRepository(context.applicationContext) }
    val viewModel: WakiliViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer { WakiliViewModel(currentUserId = uid, repository = repository) }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val workspacesState by viewModel.workspacesState.collectAsStateWithLifecycle()
    val activeWorkspace by viewModel.activeWorkspace.collectAsStateWithLifecycle()
    val allExpensesState by viewModel.allExpensesState.collectAsStateWithLifecycle()
    val filteredExpenses by viewModel.filteredExpenses.collectAsStateWithLifecycle()
    val grandSummary by viewModel.grandSummary.collectAsStateWithLifecycle()
    val filteredSummary by viewModel.filteredSummary.collectAsStateWithLifecycle()
    val availableProjects by viewModel.availableProjects.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val weatherState by viewModel.weatherState.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val isExporting by viewModel.isExporting.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val uiScope = rememberCoroutineScope()
    LaunchedEffect(viewModel) {
        viewModel.toastEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    var currentTab by remember { mutableStateOf(AppTab.HOME) }
    var showAddEditSheet by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<Expense?>(null) }
    var inspectingExpense by remember { mutableStateOf<Expense?>(null) }
    var showFilterSheet by remember { mutableStateOf(false) }

    if (currentTab != AppTab.HOME) {
        BackHandler { currentTab = AppTab.HOME }
    }

    when (val pState = profileState) {
        is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = pState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        }
        is UiState.Success -> {
            val profile = pState.data
            if (profile == null) {
                OnboardingScreen(
                    suggestedName = suggestedName,
                    isSaving = isSaving,
                    onComplete = { name, role, city, curr, createNew, wsName, code ->
                        viewModel.completeOnboarding(
                            displayName = name,
                            role = role,
                            city = city,
                            currency = curr,
                            createNewWorkspace = createNew,
                            workspaceName = wsName,
                            inviteCode = code
                        )
                    }
                )
            } else {
                val allExpenses = (allExpensesState as? UiState.Success)?.data ?: emptyList()
                val workspaces = (workspacesState as? UiState.Success)?.data ?: emptyList()

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 600.dp

                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        contentWindowInsets = WindowInsets.safeDrawing,
                        bottomBar = {
                            if (!useRail) {
                                NavigationBar {
                                    AppTab.entries.forEach { tab ->
                                        val selected = currentTab == tab
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { currentTab = tab },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label
                                                )
                                            },
                                            label = { Text(tab.label) },
                                            modifier = Modifier.testTag(tab.testTag)
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (useRail) {
                                NavigationRail {
                                    AppTab.entries.forEach { tab ->
                                        val selected = currentTab == tab
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { currentTab = tab },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label
                                                )
                                            },
                                            label = { Text(tab.label) },
                                            modifier = Modifier.testTag(tab.testTag)
                                        )
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize(),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                Box(
                                    modifier = Modifier
                                        .widthIn(max = 720.dp)
                                        .fillMaxSize()
                                ) {
                                    when (currentTab) {
                                        AppTab.HOME -> {
                                            HomeScreen(
                                                profile = profile,
                                                workspace = activeWorkspace,
                                                allExpensesState = allExpensesState,
                                                filteredExpenses = filteredExpenses,
                                                grandSummary = grandSummary,
                                                filteredSummary = filteredSummary,
                                                filter = filter,
                                                weatherState = weatherState,
                                                isExporting = isExporting,
                                                onRefreshWeather = { viewModel.refreshWeather() },
                                                onSearchQueryChange = { viewModel.updateSearchQuery(it) },
                                                onOpenFilter = { showFilterSheet = true },
                                                onClearFilters = { viewModel.clearFilters() },
                                                onClearCategoryFilters = { viewModel.clearCategoryFilters() },
                                                onToggleCategoryChip = { viewModel.toggleCategoryFilter(it) },
                                                onAddExpense = {
                                                    editingExpense = null
                                                    showAddEditSheet = true
                                                },
                                                onExpenseClick = { inspectingExpense = it },
                                                onExportExcel = { onlyFiltered ->
                                                    viewModel.exportExcel(context, onlyFiltered)
                                                },
                                                onShareInvite = {
                                                    activeWorkspace?.let { shareInviteCode(context, it) }
                                                        ?: run { currentTab = AppTab.WORKSPACE }
                                                }
                                            )
                                        }
                                        AppTab.REPORTS -> {
                                            AnalyticsAndReportsScreen(
                                                allExpenses = allExpenses,
                                                filteredExpenses = filteredExpenses,
                                                grandSummary = grandSummary,
                                                filteredSummary = filteredSummary,
                                                filter = filter,
                                                isExporting = isExporting,
                                                onExportExcel = { onlyFiltered ->
                                                    viewModel.exportExcel(context, onlyFiltered)
                                                },
                                                onOpenFilter = { showFilterSheet = true }
                                            )
                                        }
                                        AppTab.WORKSPACE -> {
                                            WorkspaceAndSettingsScreen(
                                                profile = profile,
                                                workspaces = workspaces,
                                                activeWorkspace = activeWorkspace,
                                                isSaving = isSaving,
                                                onUpdateProfile = { name, role, city, curr ->
                                                    viewModel.updateProfile(name, role, city, curr)
                                                },
                                                onSelectCity = { viewModel.selectWeatherCity(it) },
                                                onSwitchWorkspace = { viewModel.switchWorkspace(it) },
                                                onCreateWorkspace = { name, curr ->
                                                    viewModel.createNewWorkspace(name, curr)
                                                },
                                                onJoinWorkspace = { code ->
                                                    viewModel.joinWorkspace(code)
                                                },
                                                onShowToast = { msg ->
                                                    uiScope.launch {
                                                        snackbarHostState.showSnackbar(msg)
                                                    }
                                                },
                                                onSignOut = onSignOut
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (showAddEditSheet) {
                        AddEditExpenseSheet(
                            editingExpense = editingExpense,
                            defaultCurrency = activeWorkspace?.currency() ?: profile.currency(),
                            isSaving = isSaving,
                            onDismiss = { showAddEditSheet = false },
                            onSave = { editId, title, amount, curr, cat, proj, ben, notes, pm, dateMillis ->
                                viewModel.saveExpense(
                                    editingId = editId,
                                    title = title,
                                    amount = amount,
                                    currency = curr,
                                    category = cat,
                                    projectName = proj,
                                    beneficiary = ben,
                                    notes = notes,
                                    paymentMethod = pm,
                                    executionDateMillis = dateMillis,
                                    onComplete = {
                                        showAddEditSheet = false
                                        editingExpense = null
                                    }
                                )
                            }
                        )
                    }

                    if (showFilterSheet) {
                        FilterSheet(
                            currentFilter = filter,
                            availableProjects = availableProjects,
                            onDismiss = { showFilterSheet = false },
                            onApply = { viewModel.updateFilter(it) },
                            onClear = { viewModel.clearFilters() }
                        )
                    }

                    inspectingExpense?.let { exp ->
                        val canModify = exp.userId == uid || exp.workspaceOwnerId == uid
                        ExpenseDetailDialog(
                            expense = exp,
                            canModify = canModify,
                            onDismiss = { inspectingExpense = null },
                            onEdit = {
                                editingExpense = exp
                                inspectingExpense = null
                                showAddEditSheet = true
                            },
                            onDelete = {
                                viewModel.deleteExpense(exp)
                                inspectingExpense = null
                            }
                        )
                    }
                }
            }
        }
    }
}
