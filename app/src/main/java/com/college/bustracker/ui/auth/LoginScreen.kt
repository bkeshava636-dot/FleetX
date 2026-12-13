package com.college.bustracker.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import com.college.bustracker.R
import com.college.bustracker.data.model.UserProfile
import com.college.bustracker.data.model.UserRole
import com.college.bustracker.ui.common.SwissCard
import com.college.bustracker.ui.common.SwissLanguageChip
import com.college.bustracker.ui.common.SwissThemeToggleButton
import com.college.bustracker.ui.theme.FleetXMonoFamily
import com.college.bustracker.ui.theme.FleetXTheme

@Composable
fun StaffLoginScreen(
    authViewModel: AuthViewModel,
    onLoginSuccess: (UserProfile) -> Unit,
    onNavigateBack: () -> Unit
) {
    val isLoading by authViewModel.isLoading.collectAsState()
    val errorMessage by authViewModel.errorMessage.collectAsState()
    val currentUser by authViewModel.currentUser.collectAsState()
    val focusManager = LocalFocusManager.current

    androidx.compose.runtime.LaunchedEffect(currentUser) {
        val user = currentUser
        if (user != null) {
            onLoginSuccess(user)
        }
    }

    var selectedTabIndex by remember { mutableIntStateOf(0) } // 0: Driver, 1: Admin
    var userIdInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }

    // Admin Password Recovery State
    var showForgotPasswordDialog by remember { mutableStateOf(false) }
    var forgotPasswordInput by remember { mutableStateOf("") }
    var resetFeedbackMessage by remember { mutableStateOf<String?>(null) }
    var resetFeedbackIsError by remember { mutableStateOf(false) }
    val isResetLoading by authViewModel.isResetLoading.collectAsState()

    val currentRole = if (selectedTabIndex == 0) UserRole.DRIVER else UserRole.ADMIN
    val palette = FleetXTheme.colors

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.surface)
            .statusBarsPadding()
    ) {
        // Swiss Top Back Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            androidx.compose.material3.Surface(
                shape = RoundedCornerShape(999.dp),
                color = palette.surfaceCard,
                border = BorderStroke(1.dp, palette.outlineStrong),
                modifier = Modifier
                    .height(38.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onNavigateBack)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.return_to_student_portal),
                        tint = palette.onSurface,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Student View",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.onSurface
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SwissThemeToggleButton()
                SwissLanguageChip(onClick = { showLanguageDialog = true })
            }
        }

        // Scrollable content area with imePadding for soft keyboard support
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            SwissCard(cornerRadius = 22.dp) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Deep Navy Swiss Header inside Auth Card
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.graphite)
                            .padding(horizontal = 20.dp, vertical = 18.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .background(palette.primary, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (selectedTabIndex == 0) Icons.Default.Badge else Icons.Default.Security,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.staff_auth_title),
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.onGraphite
                                )
                                Text(
                                    text = "DRIVER & ADMIN ACCESS",
                                    fontFamily = FleetXMonoFamily,
                                    fontSize = 10.sp,
                                    color = palette.onGraphite.copy(alpha = 0.75f),
                                    letterSpacing = 0.6.sp
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Pill Segmented Role Tabs
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(palette.surface, RoundedCornerShape(999.dp))
                                .border(1.dp, palette.outline, RoundedCornerShape(999.dp))
                                .padding(4.dp)
                                .selectableGroup(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(
                                0 to stringResource(R.string.role_bus_driver),
                                1 to stringResource(R.string.role_administrator)
                            ).forEach { (tabIdx, title) ->
                                val selected = selectedTabIndex == tabIdx
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(if (selected) palette.primary else Color.Transparent)
                                        .selectable(
                                            selected = selected,
                                            role = Role.Tab,
                                            onClick = {
                                                selectedTabIndex = tabIdx
                                                authViewModel.clearError()
                                            }
                                        )
                                        .padding(vertical = 10.dp, horizontal = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = title,
                                        fontSize = 13.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                        color = if (selected) Color.White else palette.textMuted,
                                        maxLines = 1,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = if (selectedTabIndex == 0) {
                                stringResource(R.string.driver_login_desc)
                            } else {
                                stringResource(R.string.admin_login_desc)
                            },
                            fontSize = 12.sp,
                            color = palette.textMuted,
                            textAlign = TextAlign.Center,
                            lineHeight = 17.sp
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        // Error Banner
                        if (errorMessage != null) {
                            androidx.compose.material3.Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 14.dp),
                                shape = RoundedCornerShape(12.dp),
                                color = palette.errorTint,
                                border = BorderStroke(1.dp, palette.error.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = errorMessage ?: "",
                                    color = palette.onErrorTint,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        // ID Field
                        Text(
                            text = if (selectedTabIndex == 0) stringResource(R.string.driver_staff_id) else stringResource(R.string.admin_id),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.onSurfaceCard,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Start
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = userIdInput,
                            onValueChange = {
                                userIdInput = it
                                authViewModel.clearError()
                            },
                            placeholder = {
                                Text(
                                    if (selectedTabIndex == 0) stringResource(R.string.enter_driver_id) else stringResource(R.string.enter_admin_username),
                                    color = palette.textSubtle,
                                    fontSize = 13.sp
                                )
                            },
                            leadingIcon = {
                                Icon(Icons.Default.Person, contentDescription = null, tint = palette.primary)
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Text,
                                imeAction = ImeAction.Next
                            ),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = palette.primary,
                                unfocusedBorderColor = palette.outlineStrong,
                                focusedTextColor = palette.onSurfaceCard,
                                unfocusedTextColor = palette.onSurfaceCard,
                                focusedContainerColor = palette.surface,
                                unfocusedContainerColor = palette.surface
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Password Field
                        Text(
                            text = stringResource(R.string.password_label),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.onSurfaceCard,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Start
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = passwordInput,
                            onValueChange = {
                                passwordInput = it
                                authViewModel.clearError()
                            },
                            placeholder = {
                                Text(stringResource(R.string.enter_password), color = palette.textSubtle, fontSize = 13.sp)
                            },
                            leadingIcon = {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = palette.textMuted)
                            },
                            trailingIcon = {
                                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                    Icon(
                                        imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                        contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                        tint = palette.textMuted
                                    )
                                }
                            },
                            singleLine = true,
                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    focusManager.clearFocus()
                                    authViewModel.loginWithId(userIdInput, passwordInput, currentRole, onLoginSuccess)
                                }
                            ),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = palette.primary,
                                unfocusedBorderColor = palette.outlineStrong,
                                focusedTextColor = palette.onSurfaceCard,
                                unfocusedTextColor = palette.onSurfaceCard,
                                focusedContainerColor = palette.surface,
                                unfocusedContainerColor = palette.surface
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Forgot Password option (Admin only)
                        if (selectedTabIndex == 1) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(
                                    onClick = {
                                        forgotPasswordInput = userIdInput.trim()
                                        resetFeedbackMessage = null
                                        resetFeedbackIsError = false
                                        showForgotPasswordDialog = true
                                    }
                                ) {
                                    Text(
                                        text = stringResource(R.string.forgot_password_q),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.primary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                        } else {
                            Spacer(modifier = Modifier.height(20.dp))
                        }

                        // Pill Sign In Submit Button
                        Button(
                            onClick = {
                                focusManager.clearFocus()
                                authViewModel.loginWithId(userIdInput, passwordInput, currentRole, onLoginSuccess)
                            },
                            enabled = !isLoading && userIdInput.isNotBlank() && passwordInput.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.5.dp
                                )
                            } else {
                                Text(
                                    text = if (selectedTabIndex == 0) stringResource(R.string.sign_in_as_driver) else stringResource(R.string.sign_in_as_admin),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "FLEETX CAMPUS TRANSIT",
                fontFamily = FleetXMonoFamily,
                fontSize = 11.sp,
                color = palette.textMuted,
                letterSpacing = 0.8.sp
            )
        }

        // Admin Password Recovery Dialog
        if (showForgotPasswordDialog) {
            AlertDialog(
                onDismissRequest = {
                    if (!isResetLoading) {
                        showForgotPasswordDialog = false
                        resetFeedbackMessage = null
                    }
                },
                title = {
                    Text(
                        text = stringResource(R.string.reset_admin_password),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.onSurfaceCard
                    )
                },
                text = {
                    Column {
                        Text(
                            text = stringResource(R.string.reset_admin_password_desc),
                            fontSize = 13.sp,
                            color = palette.textMuted,
                            lineHeight = 18.sp
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        OutlinedTextField(
                            value = forgotPasswordInput,
                            onValueChange = {
                                forgotPasswordInput = it
                                resetFeedbackMessage = null
                            },
                            placeholder = {
                                Text(stringResource(R.string.enter_admin_id_placeholder), fontSize = 13.sp, color = palette.textSubtle)
                            },
                            label = {
                                Text(stringResource(R.string.enter_admin_id_label), fontSize = 12.sp)
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (resetFeedbackMessage != null) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = resetFeedbackMessage ?: "",
                                fontSize = 12.sp,
                                color = if (resetFeedbackIsError) palette.error else palette.success,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            authViewModel.sendAdminPasswordReset(forgotPasswordInput) { result ->
                                result.fold(
                                    onSuccess = {
                                        resetFeedbackIsError = false
                                        resetFeedbackMessage = "Password reset email sent. Please check your inbox and spam folder."
                                    },
                                    onFailure = { ex ->
                                        resetFeedbackIsError = true
                                        resetFeedbackMessage = ex.message ?: "Could not process password reset."
                                    }
                                )
                            }
                        },
                        enabled = !isResetLoading && forgotPasswordInput.isNotBlank(),
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                    ) {
                        if (isResetLoading) {
                            CircularProgressIndicator(
                                color = Color.White,
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(stringResource(R.string.send_reset_link), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            showForgotPasswordDialog = false
                            resetFeedbackMessage = null
                        },
                        enabled = !isResetLoading
                    ) {
                        Text(stringResource(R.string.close), fontSize = 13.sp, color = palette.textMuted)
                    }
                },
                shape = RoundedCornerShape(20.dp),
                containerColor = palette.surfaceCard
            )
        }

        if (showLanguageDialog) {
            com.college.bustracker.ui.common.LanguageSelectionDialog(
                onDismiss = { showLanguageDialog = false }
            )
        }
    }
}
