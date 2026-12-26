package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.CurrencyOption
import com.example.data.PresetCities
import com.example.data.UserProfile
import com.example.data.UserRole
import com.example.data.WeatherCity
import com.example.data.Workspace

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkspaceAndSettingsScreen(
    profile: UserProfile,
    workspaces: List<Workspace>,
    activeWorkspace: Workspace?,
    isSaving: Boolean,
    onUpdateProfile: (String, UserRole, WeatherCity, CurrencyOption) -> Unit,
    onSelectCity: (WeatherCity) -> Unit,
    onSwitchWorkspace: (String) -> Unit,
    onCreateWorkspace: (String, CurrencyOption) -> Unit,
    onJoinWorkspace: (String) -> Unit,
    onShowToast: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current

    var displayName by remember(profile.displayName) { mutableStateOf(profile.displayName) }
    var selectedRole by remember(profile.roleLabel) { mutableStateOf(profile.role()) }
    var selectedCurrency by remember(profile.preferredCurrency) { mutableStateOf(profile.currency()) }
    var selectedCity by remember(profile.cityName, profile.cityLat, profile.cityLon) {
        mutableStateOf(
            PresetCities.all.firstOrNull { it.name == profile.cityName }
                ?: WeatherCity(profile.cityName.ifBlank { "القاهرة" }, "", profile.cityLat, profile.cityLon)
        )
    }
    var cityDropdownExpanded by remember { mutableStateOf(false) }

    var showCreateWsDialog by remember { mutableStateOf(false) }
    var showJoinWsDialog by remember { mutableStateOf(false) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            fetchLastKnownCoarseLocation(context)?.let { (lat, lon) ->
                val gpsCity = WeatherCity("موقعي الحالي", "", lat, lon)
                selectedCity = gpsCity
                onSelectCity(gpsCity)
                onShowToast("تم تحديث حالة الطقس حسب موقعك الحالي")
            } ?: onShowToast("تعذّر تحديد الموقع الحالي الآن، اختر مدينتك من القائمة")
        } else {
            onShowToast("يمكنك اختيار مدينتك يدوياً من القائمة لعرض حالة الطقس")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "المشاركة والإعدادات",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "أضف الوكلاء والموكّلين لمتابعة المصاريف لحظياً فور تسجيلها.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Active Workspace Invite Card
        if (activeWorkspace != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "السجل النشط: ${activeWorkspace.name}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "عدد المشاركين: ${activeWorkspace.memberUids.size} • شارك كود الدعوة مع أي وكيل أو موكّل لمتابعة كل المصاريف لحظياً.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = "كود الدعوة",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = activeWorkspace.inviteCode,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Row {
                                    IconButton(
                                        onClick = {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(ClipData.newPlainText("invite_code", activeWorkspace.inviteCode))
                                            onShowToast("تم نسخ كود الدعوة: ${activeWorkspace.inviteCode}")
                                        },
                                        modifier = Modifier.testTag("copy_invite_code_button")
                                    ) {
                                        Icon(Icons.Filled.ContentCopy, contentDescription = "نسخ كود الدعوة")
                                    }
                                    IconButton(
                                        onClick = {
                                            shareInviteCode(context, activeWorkspace)
                                        },
                                        modifier = Modifier.testTag("share_invite_code_button")
                                    ) {
                                        Icon(Icons.Filled.Share, contentDescription = "مشاركة كود الدعوة")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Workspaces List & Actions
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "سجلات العمل والمساحات المشتركة",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    workspaces.forEach { ws ->
                        val isActive = ws.id == activeWorkspace?.id
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isActive) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSwitchWorkspace(ws.id) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ws.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "كود: ${ws.inviteCode} • ${ws.memberUids.size} مشارك",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isActive) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = "السجل النشط",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showCreateWsDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("create_workspace_button")
                        ) {
                            Icon(Icons.Filled.AddBusiness, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("سجل جديد")
                        }
                        OutlinedButton(
                            onClick = { showJoinWsDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("join_workspace_button")
                        ) {
                            Icon(Icons.Filled.GroupAdd, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("انضمام بكود")
                        }
                    }
                }
            }
        }

        // Profile & Weather Preferences
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "بيانات الحساب والطقس",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { if (it.length <= 60) displayName = it },
                        label = { Text("الاسم الظاهر في رسالة الترحيب") },
                        leadingIcon = { Icon(Icons.Filled.Person, null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        UserRole.entries.forEach { role ->
                            FilterChip(
                                selected = selectedRole == role,
                                onClick = { selectedRole = role },
                                label = { Text(role.arabicLabel) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ExposedDropdownMenuBox(
                            expanded = cityDropdownExpanded,
                            onExpandedChange = { cityDropdownExpanded = it },
                            modifier = Modifier.weight(1f)
                        ) {
                            OutlinedTextField(
                                value = selectedCity.name,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("مدينة الطقس") },
                                leadingIcon = { Icon(Icons.Filled.LocationCity, null) },
                                trailingIcon = {
                                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = cityDropdownExpanded)
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            )
                            ExposedDropdownMenu(
                                expanded = cityDropdownExpanded,
                                onDismissRequest = { cityDropdownExpanded = false }
                            ) {
                                PresetCities.all.forEach { city ->
                                    DropdownMenuItem(
                                        text = { Text("${city.name} (${city.country})") },
                                        onClick = {
                                            selectedCity = city
                                            cityDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = {
                                val hasPerm = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasPerm) {
                                    fetchLastKnownCoarseLocation(context)?.let { (lat, lon) ->
                                        val gpsCity = WeatherCity("موقعي الحالي", "", lat, lon)
                                        selectedCity = gpsCity
                                        onSelectCity(gpsCity)
                                        onShowToast("تم تحديث الطقس حسب موقعك الحالي")
                                    } ?: onShowToast("تعذّر الحصول على الموقع حالياً")
                                } else {
                                    locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                                }
                            },
                            modifier = Modifier.testTag("detect_gps_weather_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MyLocation,
                                contentDescription = "استخدام موقعي الحالي للطقس",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Text(
                        text = "العملة المفضلة",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CurrencyOption.entries.forEach { curr ->
                            FilterChip(
                                selected = selectedCurrency == curr,
                                onClick = { selectedCurrency = curr },
                                label = { Text("${curr.arabicName} (${curr.symbol})") }
                            )
                        }
                    }

                    Button(
                        onClick = {
                            if (displayName.trim().length < 2) {
                                onShowToast("يرجى إدخال اسم صحيح")
                            } else {
                                onUpdateProfile(displayName, selectedRole, selectedCity, selectedCurrency)
                            }
                        },
                        enabled = !isSaving,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_profile_button")
                    ) {
                        Text("حفظ إعدادات الحساب")
                    }
                }
            }
        }

        // Sign Out
        item {
            OutlinedButton(
                onClick = onSignOut,
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("تسجيل الخروج")
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showCreateWsDialog) {
        var newName by remember { mutableStateOf("") }
        var newCurr by remember { mutableStateOf(selectedCurrency) }
        val isNameValid = newName.trim().length >= 2
        AlertDialog(
            onDismissRequest = { showCreateWsDialog = false },
            title = { Text("إنشاء سجل عمل جديد") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { if (it.length <= 80) newName = it },
                        label = { Text("اسم السجل / المشروع") },
                        placeholder = { Text("مثال: فيلا الشيخ زايد") },
                        supportingText = {
                            if (newName.isNotEmpty() && !isNameValid) {
                                Text("أدخل حرفين على الأقل")
                            }
                        },
                        isError = newName.isNotEmpty() && !isNameValid,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CurrencyOption.entries.forEach { curr ->
                            FilterChip(
                                selected = newCurr == curr,
                                onClick = { newCurr = curr },
                                label = { Text(curr.symbol) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = isNameValid,
                    onClick = {
                        onCreateWorkspace(newName.trim(), newCurr)
                        showCreateWsDialog = false
                    }
                ) { Text("إنشاء") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateWsDialog = false }) { Text("إلغاء") }
            }
        )
    }

    if (showJoinWsDialog) {
        var code by remember { mutableStateOf("") }
        val isCodeValid = code.length in 6..12
        AlertDialog(
            onDismissRequest = { showJoinWsDialog = false },
            title = { Text("الانضمام لسجل بكود الدعوة") },
            text = {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(12) },
                    label = { Text("كود الدعوة") },
                    placeholder = { Text("مثال: AB3K9P") },
                    supportingText = {
                        if (code.isNotEmpty() && !isCodeValid) {
                            Text("يجب أن يكون الكود 6 أحرف أو أرقام على الأقل")
                        }
                    },
                    isError = code.isNotEmpty() && !isCodeValid,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = isCodeValid,
                    onClick = {
                        onJoinWorkspace(code)
                        showJoinWsDialog = false
                    }
                ) { Text("انضمام") }
            },
            dismissButton = {
                TextButton(onClick = { showJoinWsDialog = false }) { Text("إلغاء") }
            }
        )
    }
}

fun shareInviteCode(context: Context, workspace: Workspace) {
    val shareText =
        "دعوة لمتابعة مصاريف وأعمال «${workspace.name}» لحظياً على تطبيق وكيلي.\nكود الدعوة: ${workspace.inviteCode}"
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "كود دعوة - ${workspace.name}")
        putExtra(Intent.EXTRA_TEXT, shareText)
    }
    val chooser = Intent.createChooser(intent, "مشاركة كود الدعوة")
    chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(chooser)
}

@SuppressLint("MissingPermission")
private fun fetchLastKnownCoarseLocation(context: Context): Pair<Double, Double>? {
    return try {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val providers = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
        for (p in providers) {
            val loc = runCatching { lm.getLastKnownLocation(p) }.getOrNull()
            if (loc != null) return loc.latitude to loc.longitude
        }
        null
    } catch (_: Exception) {
        null
    }
}
