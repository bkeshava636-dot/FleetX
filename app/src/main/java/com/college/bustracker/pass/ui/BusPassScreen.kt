package com.college.bustracker.pass.ui

import android.content.Context
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.verticalScroll
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.college.bustracker.R
import com.college.bustracker.pass.model.BusPass
import com.college.bustracker.pass.storage.BusPassStorage
import com.college.bustracker.ui.common.PerforatedTicketDivider
import com.college.bustracker.ui.common.SwissCard
import com.college.bustracker.ui.common.SwissMonoPill
import com.college.bustracker.ui.common.SwissThemeToggleButton
import com.college.bustracker.ui.theme.CollegePrimary
import com.college.bustracker.ui.theme.FleetXMonoFamily
import com.college.bustracker.ui.theme.FleetXTheme
import com.college.bustracker.ui.theme.StatusActiveGreen
import com.college.bustracker.ui.theme.StatusDangerRed
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Main "My Bus Pass" Screen.
 * Routes between IDLE (Saved Pass or Empty State), Camera Scanner, Corner Adjustment, and Review.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusPassScreen(
    viewModel: BusPassViewModel,
    onNavigateBack: () -> Unit,
    showBackButton: Boolean = true,
    busNumberLabel: String? = null,
    stopShortLabel: String? = null
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()

    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var showReplaceConfirmDialog by remember { mutableStateOf(false) }

    // General error toast
    LaunchedEffect(uiState.generalError) {
        uiState.generalError?.let { err ->
            Toast.makeText(context, err, Toast.LENGTH_LONG).show()
            viewModel.clearGeneralError()
        }
    }

    when (uiState.currentStep) {
        ScanStep.IDLE, ScanStep.SAVED -> {
            BusPassIdleContent(
                uiState = uiState,
                onStartScan = { viewModel.startScanning(isReplacement = false) },
                onRequestReplace = { showReplaceConfirmDialog = true },
                onRequestDelete = { showDeleteConfirmDialog = true },
                onResumeDraft = { viewModel.resumeDraft() },
                onDiscardDraft = { viewModel.discardDraft() },
                onAttachReceipt = { uri -> viewModel.attachFeeReceipt(context, uri) },
                onDeleteReceipt = { viewModel.deleteFeeReceipt() },
                onNavigateBack = onNavigateBack,
                showBackButton = showBackButton,
                busNumberLabel = busNumberLabel,
                stopShortLabel = stopShortLabel
            )
        }

        ScanStep.SCANNING_FRONT, ScanStep.SCANNING_BACK -> {
            val isFront = uiState.currentStep == ScanStep.SCANNING_FRONT
            BusPassScannerScreen(
                viewModel = viewModel,
                isFrontSide = isFront,
                onNavigateBack = {
                    viewModel.cancelScanning()
                }
            )
        }

        ScanStep.ADJUST_FRONT, ScanStep.ADJUST_BACK -> {
            val rawBitmap = uiState.pendingRawBitmap
            val corners = uiState.pendingCorners
            if (rawBitmap != null && corners != null) {
                CornerAdjustmentScreen(
                    rawBitmap = rawBitmap,
                    initialCorners = corners,
                    onConfirmed = { adjusted ->
                        viewModel.confirmManualCorners(adjusted)
                    },
                    onReset = {
                        viewModel.openManualCornerAdjustment()
                    },
                    onCancel = {
                        if (uiState.currentStep == ScanStep.ADJUST_FRONT && uiState.draftFrontBitmap != null) {
                            viewModel.cancelCornerAdjustmentToStep(ScanStep.FRONT_CONFIRMED)
                        } else if (uiState.currentStep == ScanStep.ADJUST_BACK && uiState.draftBackBitmap != null) {
                            viewModel.cancelCornerAdjustmentToStep(ScanStep.REVIEW)
                        } else {
                            viewModel.cancelScanning()
                        }
                    }
                )
            } else {
                viewModel.cancelScanning()
            }
        }

        ScanStep.FRONT_CONFIRMED -> {
            // Screen transitioning between front confirmed and back scan
            FrontScanConfirmedPrompt(
                frontBitmap = uiState.draftFrontBitmap,
                onProceedToBack = { viewModel.proceedToBackScan() },
                onAdjustCrop = { viewModel.openAdjustFrontCrop() },
                onRetakeFront = { viewModel.retakeFront() },
                onCancel = { viewModel.cancelScanning() }
            )
        }

        ScanStep.REVIEW, ScanStep.SAVING -> {
            BusPassReviewScreen(
                frontBitmap = uiState.draftFrontBitmap,
                backBitmap = uiState.draftBackBitmap,
                isDuplicateWarning = uiState.isDuplicateWarning,
                isSaving = uiState.isSaving,
                onAdjustFrontCrop = { viewModel.openAdjustFrontCrop() },
                onAdjustBackCrop = { viewModel.openAdjustBackCrop() },
                onRetakeFront = { viewModel.retakeFront() },
                onRetakeBack = { viewModel.retakeBack() },
                onConfirmSave = { viewModel.savePass() },
                onCancel = { viewModel.cancelScanning() }
            )
        }

        ScanStep.ERROR -> {
            // Return to IDLE
            viewModel.cancelScanning()
        }
    }

    // Replace confirmation dialog (leaves existing pass completely intact if cancelled)
    if (showReplaceConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showReplaceConfirmDialog = false },
            icon = { Icon(Icons.Default.Refresh, contentDescription = null, tint = CollegePrimary) },
            title = { Text(stringResource(R.string.replace_bus_pass_title), fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    stringResource(R.string.replace_bus_pass_desc),
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showReplaceConfirmDialog = false
                        viewModel.startScanning(isReplacement = true)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CollegePrimary)
                ) {
                    Text(stringResource(R.string.continue_to_scan))
                }
            },
            dismissButton = {
                TextButton(onClick = { showReplaceConfirmDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // Delete confirmation dialog
    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            icon = { Icon(Icons.Default.Delete, contentDescription = null, tint = StatusDangerRed) },
            title = { Text(stringResource(R.string.delete_bus_pass_title), fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    stringResource(R.string.delete_bus_pass_desc),
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirmDialog = false
                        viewModel.deletePass()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusDangerRed)
                ) {
                    Text(stringResource(R.string.delete_permanently))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

/**
 * Idle state displaying either the saved Digital Bus Pass with flip view or empty state prompt.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BusPassIdleContent(
    uiState: BusPassUiState,
    onStartScan: () -> Unit,
    onRequestReplace: () -> Unit,
    onRequestDelete: () -> Unit,
    onResumeDraft: () -> Unit,
    onDiscardDraft: () -> Unit,
    onAttachReceipt: (android.net.Uri) -> Unit,
    onDeleteReceipt: () -> Unit,
    onNavigateBack: () -> Unit,
    showBackButton: Boolean = true,
    busNumberLabel: String? = null,
    stopShortLabel: String? = null
) {
    val savedPass = uiState.savedPass
    val context = LocalContext.current
    val storage = remember { BusPassStorage(context) }
    val palette = FleetXTheme.colors

    var selectedSideTab by remember { mutableIntStateOf(0) } // 0 = Front, 1 = Back, 2 = Receipt
    var inspectBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var showDeleteReceiptDialog by remember { mutableStateOf(false) }

    val receiptPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            onAttachReceipt(uri)
        }
    }

    Scaffold(
        topBar = {
            Surface(
                color = palette.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (showBackButton) {
                                IconButton(
                                    onClick = onNavigateBack,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .background(palette.surfaceCard, CircleShape)
                                        .border(1.dp, palette.outline, CircleShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = stringResource(R.string.back),
                                        tint = palette.onSurface,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .background(palette.primary, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.QrCodeScanner,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.my_bus_pass),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 18.sp,
                                    color = palette.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.digital_pass_subtitle),
                                    fontFamily = FleetXMonoFamily,
                                    fontSize = 10.sp,
                                    color = palette.textMuted
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SwissMonoPill(
                                text = stringResource(R.string.offline_ready_badge),
                                containerColor = palette.successTint,
                                contentColor = palette.onSuccessTint
                            )
                            if (showBackButton) {
                                SwissThemeToggleButton()
                            }
                        }
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(palette.outline))
                }
            }
        },
        containerColor = palette.surface
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Draft In-Progress Prompt (if previously interrupted)
            if (uiState.hasDraftFront && savedPass == null) {
                SwissCard(
                    modifier = Modifier.padding(bottom = 16.dp),
                    cornerRadius = 18.dp,
                    containerColor = palette.primaryTint,
                    borderColor = palette.primary.copy(alpha = 0.35f)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Info, contentDescription = null, tint = palette.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.unfinished_scan_detected), fontWeight = FontWeight.Bold, color = palette.onPrimaryTint)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            stringResource(R.string.unfinished_scan_desc),
                            fontSize = 13.sp,
                            color = palette.onPrimaryTint.copy(alpha = 0.85f)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = onDiscardDraft) {
                                Text(stringResource(R.string.discard_draft), color = palette.textMuted)
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = onResumeDraft,
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                            ) {
                                Text(stringResource(R.string.continue_action), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            if (savedPass != null) {
                // SAVED PASS VIEWER - Swiss Ticket-Stub Digital Wallet (lazy async WebP/JPEG decode on IO)
                if (selectedSideTab == 2 && savedPass.receiptImagePath.isNullOrBlank()) {
                    selectedSideTab = 0
                }

                val activeImagePath = when (selectedSideTab) {
                    0 -> savedPass.frontImagePath
                    1 -> savedPass.backImagePath
                    2 -> savedPass.receiptImagePath
                    else -> savedPass.frontImagePath
                }

                val currentBmp by androidx.compose.runtime.produceState<Bitmap?>(
                    initialValue = null,
                    key1 = activeImagePath
                ) {
                    value = null
                    value = if (!activeImagePath.isNullOrBlank()) {
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            storage.loadBitmap(activeImagePath, maxDimension = 1600)
                        }
                    } else {
                        null
                    }
                }
                val receiptBmp = savedPass.receiptImagePath?.takeIf { it.isNotBlank() }

                SwissCard(cornerRadius = 22.dp) {
                    Column {
                        // Deep Navy Ticket Header
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(palette.graphite)
                                .padding(horizontal = 18.dp, vertical = 16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "BITM CAMPUS TRANSIT",
                                        fontFamily = FleetXMonoFamily,
                                        fontSize = 10.sp,
                                        color = palette.onGraphite.copy(alpha = 0.72f),
                                        letterSpacing = 0.7.sp
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = stringResource(R.string.my_bus_pass),
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = palette.onGraphite
                                    )
                                }
                                SwissMonoPill(
                                    text = stringResource(R.string.pass_status_verified),
                                    containerColor = palette.success,
                                    contentColor = Color.White,
                                    leadingDotColor = Color.White
                                )
                            }
                        }

                        // Perforated Swiss Ticket-Stub Divider with side cutouts
                        PerforatedTicketDivider(
                            notchBackgroundColor = palette.surface,
                            borderColor = palette.outline,
                            dashColor = palette.outlineStrong
                        )

                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                            // Side Pill Selector & Quick Flip
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = palette.surface,
                                    border = BorderStroke(1.dp, palette.outline),
                                    modifier = Modifier.height(40.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .padding(3.dp)
                                            .selectableGroup()
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = if (selectedSideTab == 0) palette.primary else Color.Transparent,
                                            modifier = Modifier.selectable(
                                                selected = selectedSideTab == 0,
                                                role = Role.Tab,
                                                onClick = { selectedSideTab = 0 }
                                            )
                                        ) {
                                            Text(
                                                text = stringResource(R.string.pass_front_side),
                                                color = if (selectedSideTab == 0) Color.White else palette.textMuted,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = if (selectedSideTab == 1) palette.primary else Color.Transparent,
                                            modifier = Modifier.selectable(
                                                selected = selectedSideTab == 1,
                                                role = Role.Tab,
                                                onClick = { selectedSideTab = 1 }
                                            )
                                        ) {
                                            Text(
                                                text = stringResource(R.string.pass_back_side),
                                                color = if (selectedSideTab == 1) Color.White else palette.textMuted,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                            )
                                        }
                                        if (receiptBmp != null) {
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = if (selectedSideTab == 2) palette.primary else Color.Transparent,
                                                modifier = Modifier.selectable(
                                                    selected = selectedSideTab == 2,
                                                    role = Role.Tab,
                                                    onClick = { selectedSideTab = 2 }
                                                )
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.pass_fee_receipt),
                                                    color = if (selectedSideTab == 2) Color.White else palette.textMuted,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp,
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                IconButton(
                                    onClick = { selectedSideTab = if (selectedSideTab == 0) 1 else 0 },
                                    modifier = Modifier
                                        .size(40.dp)
                                        .background(palette.primaryTint, CircleShape)
                                        .border(1.dp, palette.primary.copy(alpha = 0.25f), CircleShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FlipCameraAndroid,
                                        contentDescription = stringResource(R.string.pass_flip_card),
                                        tint = palette.primary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }

                            // Framed Card Display
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xFF0A0F1D),
                                border = BorderStroke(1.dp, palette.outlineStrong),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(255.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clickable { inspectBitmap = currentBmp },
                                    contentAlignment = Alignment.Center
                                ) {
                                    val resolvedBmp = currentBmp
                                    if (resolvedBmp != null) {
                                        Image(
                                            bitmap = resolvedBmp.asImageBitmap(),
                                            contentDescription = when (selectedSideTab) {
                                                0 -> stringResource(R.string.front_pass)
                                                1 -> stringResource(R.string.back_pass)
                                                else -> stringResource(R.string.pass_fee_receipt)
                                            },
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(8.dp)
                                        )

                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = Color.Black.copy(alpha = 0.72f),
                                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(10.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.ZoomIn,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(14.dp),
                                                    tint = Color.White
                                                )
                                                Spacer(modifier = Modifier.width(5.dp))
                                                Text(
                                                    stringResource(R.string.pass_tap_to_zoom),
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = Color.White
                                                )
                                            }
                                        }
                                    } else {
                                        Text(stringResource(R.string.image_unavailable), color = Color(0xFF94A3B8))
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // OPTIONAL FEE RECEIPT SECTION
                if (receiptBmp != null) {
                    SwissCard(cornerRadius = 18.dp) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { selectedSideTab = 2 }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .background(palette.primaryTint, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ReceiptLong,
                                        contentDescription = null,
                                        tint = palette.primary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = stringResource(R.string.fee_receipt_attached),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = palette.onSurfaceCard
                                    )
                                    Text(
                                        text = stringResource(R.string.fee_receipt_subtext),
                                        fontSize = 12.sp,
                                        color = palette.textMuted
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { receiptPickerLauncher.launch("image/*") },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = stringResource(R.string.replace_receipt),
                                        tint = palette.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { showDeleteReceiptDialog = true },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = stringResource(R.string.delete_receipt),
                                        tint = palette.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick = { receiptPickerLauncher.launch("image/*") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.45f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = palette.surfaceCard,
                            contentColor = palette.primary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.ReceiptLong,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = palette.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            stringResource(R.string.attach_fee_receipt),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.primary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Actions: Replace or Delete
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onRequestReplace,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, palette.outlineStrong),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = palette.surfaceCard,
                            contentColor = palette.primary
                        )
                    ) {
                        Icon(imageVector = Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(17.dp), tint = palette.primary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.rescan_pass), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = palette.primary)
                    }

                    OutlinedButton(
                        onClick = onRequestDelete,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, palette.error.copy(alpha = 0.4f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = palette.errorTint.copy(alpha = 0.5f),
                            contentColor = palette.error
                        )
                    ) {
                        Icon(imageVector = Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(17.dp), tint = palette.error)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.delete_pass), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = palette.error)
                    }
                }

                if (showDeleteReceiptDialog) {
                    AlertDialog(
                        onDismissRequest = { showDeleteReceiptDialog = false },
                        icon = { Icon(Icons.Default.Delete, contentDescription = null, tint = palette.error) },
                        title = { Text(stringResource(R.string.remove_fee_receipt_title), fontWeight = FontWeight.Bold) },
                        text = {
                            Text(stringResource(R.string.remove_fee_receipt_desc), fontSize = 14.sp)
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    showDeleteReceiptDialog = false
                                    onDeleteReceipt()
                                },
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = palette.error)
                            ) {
                                Text(stringResource(R.string.remove_action))
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showDeleteReceiptDialog = false }) {
                                Text(stringResource(R.string.cancel))
                            }
                        }
                    )
                }

            } else {
                // SWISS TICKET-STUB EMPTY STATE
                Spacer(modifier = Modifier.height(36.dp))
                SwissCard(cornerRadius = 22.dp) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(palette.graphite)
                                .padding(horizontal = 18.dp, vertical = 16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "BITM CAMPUS TRANSIT",
                                        fontFamily = FleetXMonoFamily,
                                        fontSize = 10.sp,
                                        color = palette.onGraphite.copy(alpha = 0.7f),
                                        letterSpacing = 0.7.sp
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = busNumberLabel ?: stringResource(R.string.my_bus_pass),
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = palette.onGraphite
                                    )
                                }
                                if (!stopShortLabel.isNullOrBlank()) {
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = stringResource(R.string.pass_stop_caption),
                                            fontFamily = FleetXMonoFamily,
                                            fontSize = 10.sp,
                                            color = palette.onGraphite.copy(alpha = 0.65f),
                                            letterSpacing = 0.6.sp
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = stopShortLabel,
                                            fontFamily = FleetXMonoFamily,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.onGraphite
                                        )
                                    }
                                } else {
                                    SwissMonoPill(
                                        text = stringResource(R.string.pass_status_not_scanned),
                                        containerColor = palette.onGraphite.copy(alpha = 0.14f),
                                        contentColor = palette.onGraphite
                                    )
                                }
                            }
                        }

                        PerforatedTicketDivider(
                            notchBackgroundColor = palette.surface,
                            borderColor = palette.outline,
                            dashColor = palette.outlineStrong
                        )

                        Column(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(190.dp)
                                    .background(Color(0xFFF1F6FF), RoundedCornerShape(16.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                SmartTransitIdIllustration(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(18.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(20.dp))

                            Button(
                                onClick = onStartScan,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp),
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                                elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
                            ) {
                                Icon(imageVector = Icons.Default.QrCodeScanner, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(stringResource(R.string.scan_pass_now), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }

    // Inspect Zoom Dialog
    inspectBitmap?.let { bmp ->
        InspectZoomDialog(
            bitmap = bmp,
            title = if (selectedSideTab == 0) stringResource(R.string.front_pass) else stringResource(R.string.back_pass),
            onDismiss = { inspectBitmap = null }
        )
    }
}

/**
 * Mid-scan prompt shown when front side has been confirmed, instructing student to turn card over.
 */
@Composable
private fun FrontScanConfirmedPrompt(
    frontBitmap: Bitmap?,
    onProceedToBack: () -> Unit,
    onAdjustCrop: () -> Unit,
    onRetakeFront: () -> Unit,
    onCancel: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0F172A))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .background(StatusActiveGreen.copy(alpha = 0.2f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = StatusActiveGreen,
                    modifier = Modifier.size(36.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = stringResource(R.string.front_side_captured),
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(R.string.flip_pass_to_scan_back),
                color = Color(0xFF94A3B8),
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Preview of cropped front pass
            if (frontBitmap != null) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .height(190.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
                    border = CardDefaults.outlinedCardBorder()
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = frontBitmap.asImageBitmap(),
                            contentDescription = stringResource(R.string.front_pass),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(8.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Option to refine/adjust crop manually
            OutlinedButton(
                onClick = onAdjustCrop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF38BDF8)),
                border = BorderStroke(1.dp, Color(0xFF38BDF8))
            ) {
                Icon(
                    imageVector = Icons.Default.CropFree,
                    contentDescription = null,
                    tint = Color(0xFF38BDF8),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    stringResource(R.string.adjust_crop_corners),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF38BDF8)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = onProceedToBack,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CollegePrimary)
            ) {
                Icon(imageVector = Icons.Default.FlipCameraAndroid, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.use_photo_and_scan_back), fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = onRetakeFront) {
                    Icon(imageVector = Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.retake_front), color = Color(0xFF94A3B8))
                }
                TextButton(onClick = onCancel) {
                    Text(stringResource(R.string.cancel), color = Color(0xFFEF4444))
                }
            }
        }
    }
}

@Composable
private fun SmartTransitIdIllustration(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val cardW = size.width * 0.62f
        val cardH = cardW * 0.63f
        val left = cx - cardW / 2f
        val top = cy - cardH / 2f

        // Soft elliptical drop shadow beneath tilted card
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x30155EEF), Color(0x00155EEF)),
                center = Offset(cx, cy + cardH * 0.62f),
                radius = cardW * 0.45f
            ),
            topLeft = Offset(cx - cardW * 0.40f, cy + cardH * 0.54f),
            size = Size(cardW * 0.80f, 14.dp.toPx())
        )

        rotate(degrees = 18f, pivot = Offset(cx, cy)) {
            // Card outer dark navy border
            drawRoundRect(
                color = Color(0xFF0F172A),
                topLeft = Offset(left - 2.dp.toPx(), top - 2.dp.toPx()),
                size = Size(cardW + 4.dp.toPx(), cardH + 4.dp.toPx()),
                cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx())
            )
            // Main blue gradient card body
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF3B82F6), Color(0xFF1D4ED8), Color(0xFF1E3A8A)),
                    start = Offset(left, top),
                    end = Offset(left + cardW, top + cardH)
                ),
                topLeft = Offset(left, top),
                size = Size(cardW, cardH),
                cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
            )
            // Glossy diagonal sheen across card
            val sheenPath = Path().apply {
                moveTo(left + cardW * 0.25f, top)
                lineTo(left + cardW * 0.62f, top)
                lineTo(left + cardW * 0.34f, top + cardH)
                lineTo(left + cardW * 0.05f, top + cardH)
                close()
            }
            drawPath(
                path = sheenPath,
                color = Color.White.copy(alpha = 0.14f)
            )
            // Top dark magnetic stripe
            drawRect(
                color = Color(0xFF0B132B),
                topLeft = Offset(left, top + cardH * 0.12f),
                size = Size(cardW, cardH * 0.13f)
            )
            // Avatar circle on left with head + shoulders silhouette
            val avatarR = cardH * 0.16f
            val avatarCenter = Offset(left + cardW * 0.22f, top + cardH * 0.46f)
            drawCircle(
                color = Color(0xFF0F172A),
                radius = avatarR + 1.5.dp.toPx(),
                center = avatarCenter
            )
            drawCircle(
                color = Color.White,
                radius = avatarR,
                center = avatarCenter
            )
            drawCircle(
                color = Color(0xFF334155),
                radius = avatarR * 0.32f,
                center = Offset(avatarCenter.x, avatarCenter.y - avatarR * 0.18f)
            )
            drawArc(
                color = Color(0xFF334155),
                startAngle = 195f,
                sweepAngle = 150f,
                useCenter = true,
                topLeft = Offset(avatarCenter.x - avatarR * 0.56f, avatarCenter.y + avatarR * 0.12f),
                size = Size(avatarR * 1.12f, avatarR * 0.85f)
            )

            // Warm Amber/Gold Contactless NFC Waves on right
            val waveCenter = Offset(left + cardW * 0.80f, top + cardH * 0.48f)
            for (i in 1..3) {
                val r = i * 4.5.dp.toPx()
                drawArc(
                    color = Color(0xFFFBBF24).copy(alpha = 0.92f),
                    startAngle = -42f,
                    sweepAngle = 84f,
                    useCenter = false,
                    topLeft = Offset(waveCenter.x - r, waveCenter.y - r),
                    size = Size(r * 2f, r * 2f),
                    style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Bottom-left ID emblem circle
            val idCenter = Offset(left + cardW * 0.15f, top + cardH * 0.78f)
            drawCircle(
                color = Color.White.copy(alpha = 0.95f),
                radius = cardH * 0.085f,
                center = idCenter
            )
            drawCircle(
                color = Color(0xFF155EEF),
                radius = cardH * 0.035f,
                center = idCenter
            )

            // Bottom skyline silhouettes: mini bus, coach bus, campus building
            val baseBottom = top + cardH * 0.86f
            // Mini bus
            drawRoundRect(
                color = Color.White.copy(alpha = 0.9f),
                topLeft = Offset(left + cardW * 0.30f, baseBottom - cardH * 0.11f),
                size = Size(cardW * 0.09f, cardH * 0.10f),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )
            // Coach bus
            drawRoundRect(
                color = Color.White.copy(alpha = 0.95f),
                topLeft = Offset(left + cardW * 0.42f, baseBottom - cardH * 0.13f),
                size = Size(cardW * 0.14f, cardH * 0.12f),
                cornerRadius = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx())
            )
            // Campus arch + building
            drawRect(
                color = Color.White.copy(alpha = 0.85f),
                topLeft = Offset(left + cardW * 0.60f, baseBottom - cardH * 0.14f),
                size = Size(cardW * 0.12f, cardH * 0.13f)
            )
            drawRect(
                color = Color.White.copy(alpha = 0.9f),
                topLeft = Offset(left + cardW * 0.74f, baseBottom - cardH * 0.22f),
                size = Size(cardW * 0.11f, cardH * 0.21f)
            )
        }
    }
}
