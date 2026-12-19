package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.BluetoothConnected
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.PaperWidth
import com.example.ui.components.FlatSectionHeader
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.OrangeContainer
import com.example.ui.theme.SafetyOrange
import com.example.ui.theme.StockGoodContainer
import com.example.ui.theme.StockGoodGreen
import com.example.ui.theme.StockLowAmber
import com.example.ui.theme.StockLowContainer
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.viewmodel.PosViewModel

@Composable
fun SettingsScreen(
    viewModel: PosViewModel,
    userEmail: String,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val printerState by viewModel.printerState.collectAsStateWithLifecycle()

    var branchName by remember(printerState.config.branchName) {
        mutableStateOf(printerState.config.branchName)
    }
    var branchPhone by remember(printerState.config.branchPhone) {
        mutableStateOf(printerState.config.branchPhone)
    }

    val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val allGranted = result.values.all { it }
        viewModel.onBluetoothPermissionResult(allGranted)
    }

    LaunchedEffect(Unit) {
        viewModel.refreshBluetoothPermissionState()
    }

    fun requestBluetoothAndScan() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !printerState.hasBluetoothPermission) {
            bluetoothPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.BLUETOOTH_SCAN,
                )
            )
        } else {
            viewModel.scanPairedDevices()
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = SafetyOrange,
        unfocusedBorderColor = HairlineBorder,
        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
        cursorColor = SafetyOrange,
        focusedLabelColor = SafetyOrange,
        unfocusedLabelColor = TextSecondary,
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Screen Title
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "HARDWARE & SYNC",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = SafetyOrange,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.6.sp,
                    ),
                )
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary,
                )
            }

            // 1. Bluetooth Thermal Printer Settings
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlatSectionHeader(
                    title = stringResource(R.string.settings_printer_section),
                    icon = Icons.Outlined.Print,
                )
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, HairlineBorder),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        // Selected Printer Status Banner
                        val hasPrinter = printerState.config.hasPrinter
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = if (hasPrinter) StockGoodContainer else StockLowContainer,
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(
                                1.dp,
                                if (hasPrinter) StockGoodGreen.copy(alpha = 0.4f) else StockLowAmber.copy(alpha = 0.4f),
                            ),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = if (hasPrinter) Icons.Outlined.BluetoothConnected else Icons.Outlined.Bluetooth,
                                    contentDescription = null,
                                    tint = if (hasPrinter) StockGoodGreen else StockLowAmber,
                                    modifier = Modifier.size(20.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (hasPrinter) printerState.config.selectedName else "No Printer Selected",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = if (hasPrinter) {
                                            "${printerState.config.selectedAddress} • ${printerState.config.paperWidth.label}"
                                        } else {
                                            "Scan paired Bluetooth devices below to save a thermal printer."
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (hasPrinter) StockGoodGreen else StockLowAmber,
                                    )
                                }
                            }
                        }

                        // Paper Width Selector (58mm / 80mm)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(R.string.settings_paper_width),
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                PaperWidth.entries.forEach { width ->
                                    val active = printerState.config.paperWidth == width
                                    Surface(
                                        onClick = { viewModel.selectPaperWidth(width) },
                                        color = if (active) OrangeContainer else MaterialTheme.colorScheme.surfaceVariant,
                                        shape = MaterialTheme.shapes.small,
                                        border = BorderStroke(
                                            1.dp,
                                            if (active) SafetyOrange else HairlineBorder,
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 50.dp)
                                            .testTag("paper_width_${width.mm}mm"),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                        ) {
                                            Text(
                                                text = "${width.mm}mm",
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontWeight = FontWeight.Bold,
                                                ),
                                                color = if (active) SafetyOrange else TextPrimary,
                                            )
                                            Text(
                                                text = "${width.charsPerLine} chars/line",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (active) SafetyOrange else TextTertiary,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Android 12+ Permission Notice
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !printerState.hasBluetoothPermission) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, HairlineBorder),
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_permission_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                        }

                        // Action Buttons: Scan & Test Print
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = { requestBluetoothAndScan() },
                                enabled = !printerState.isScanning,
                                border = BorderStroke(1.dp, SafetyOrange),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("scan_printers_button"),
                            ) {
                                if (printerState.isScanning) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        color = SafetyOrange,
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = null,
                                        tint = SafetyOrange,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(
                                    text = if (!printerState.hasBluetoothPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                        "Allow & Scan"
                                    } else {
                                        "Scan Devices"
                                    },
                                    color = SafetyOrange,
                                    maxLines = 1,
                                )
                            }

                            Button(
                                onClick = viewModel::runTestPrint,
                                enabled = !printerState.isPrinting,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SafetyOrange,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("test_print_button"),
                            ) {
                                if (printerState.isPrinting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.Print,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(
                                    text = stringResource(R.string.settings_test_print),
                                    maxLines = 1,
                                )
                            }
                        }

                        // Last Printer Error
                        val lastErr = printerState.lastError
                        if (lastErr != null) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = ErrorContainer,
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.4f)),
                            ) {
                                Text(
                                    text = lastErr,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ErrorRed,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                        }

                        // Paired Bluetooth Devices List
                        if (printerState.pairedDevices.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Paired Bluetooth Devices",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextSecondary,
                                )
                                printerState.pairedDevices.forEach { device ->
                                    val isSelected = device.address.equals(
                                        printerState.config.selectedAddress,
                                        ignoreCase = true,
                                    )
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(MaterialTheme.shapes.small)
                                            .clickable { viewModel.selectPrinter(device) },
                                        color = if (isSelected) OrangeContainer else MaterialTheme.colorScheme.surfaceVariant,
                                        shape = MaterialTheme.shapes.small,
                                        border = BorderStroke(
                                            1.dp,
                                            if (isSelected) SafetyOrange else HairlineBorder,
                                        ),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 52.dp)
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = device.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = TextPrimary,
                                                )
                                                Text(
                                                    text = device.address,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = TextSecondary,
                                                )
                                            }
                                            if (isSelected) {
                                                Icon(
                                                    imageVector = Icons.Outlined.CheckCircle,
                                                    contentDescription = "Selected printer",
                                                    tint = SafetyOrange,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Branch / Receipt Header Info
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlatSectionHeader(
                    title = stringResource(R.string.settings_branch_section),
                    icon = Icons.Outlined.Storefront,
                )
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, HairlineBorder),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = branchName,
                            onValueChange = { branchName = it.take(100) },
                            label = { Text(stringResource(R.string.settings_branch_name)) },
                            singleLine = true,
                            colors = fieldColors,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("branch_name_input"),
                        )
                        OutlinedTextField(
                            value = branchPhone,
                            onValueChange = { branchPhone = it.take(40) },
                            label = { Text(stringResource(R.string.settings_branch_phone)) },
                            singleLine = true,
                            colors = fieldColors,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("branch_phone_input"),
                        )
                        OutlinedButton(
                            onClick = { viewModel.saveBranchInfo(branchName, branchPhone) },
                            border = BorderStroke(1.dp, HairlineBorder),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("save_branch_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.settings_save_branch),
                                color = TextPrimary,
                            )
                        }
                    }
                }
            }

            // 3. Seed Sample Data (Firestore)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlatSectionHeader(
                    title = stringResource(R.string.settings_data_section),
                    icon = Icons.Outlined.CloudDownload,
                )
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, HairlineBorder),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = if (viewModel.isGuestMode) {
                                "Restores any missing waterproofing sample products (Sealant 1L, Waterproof Coating 4L, Membrane Roll, Bituminous Primer 5L, Crystalline Mortar 20kg) on this device."
                            } else {
                                "Adds 5 waterproofing products (Sealant 1L, Waterproof Coating 4L, Membrane Roll, Bituminous Primer 5L, Crystalline Mortar 20kg) into Firestore."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                        Button(
                            onClick = viewModel::seedSampleData,
                            enabled = !printerState.isSeeding,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SafetyOrange,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("seed_sample_data_button"),
                        ) {
                            if (printerState.isSeeding) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.CloudDownload,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(
                                text = stringResource(R.string.settings_seed_data),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                    }
                }
            }

            // 4. Account Section
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlatSectionHeader(
                    title = stringResource(R.string.settings_account_section),
                    icon = Icons.Outlined.AccountCircle,
                )
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, HairlineBorder),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (viewModel.isGuestMode) "Active mode" else "Signed in as",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextTertiary,
                            )
                            Text(
                                text = userEmail.ifBlank { "Google Account" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        OutlinedButton(
                            onClick = onSignOut,
                            border = BorderStroke(
                                1.dp,
                                if (viewModel.isGuestMode) SafetyOrange.copy(alpha = 0.7f) else ErrorRed.copy(alpha = 0.5f),
                            ),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("sign_out_button"),
                        ) {
                            Icon(
                                imageVector = if (viewModel.isGuestMode) Icons.Outlined.AccountCircle else Icons.AutoMirrored.Outlined.Logout,
                                contentDescription = null,
                                tint = if (viewModel.isGuestMode) SafetyOrange else ErrorRed,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(
                                text = if (viewModel.isGuestMode) "Google Sign-In" else stringResource(R.string.auth_sign_out),
                                color = if (viewModel.isGuestMode) SafetyOrange else ErrorRed,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
