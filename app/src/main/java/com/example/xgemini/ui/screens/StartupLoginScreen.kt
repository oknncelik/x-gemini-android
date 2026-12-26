package com.example.xgemini.ui.screens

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.xgemini.data.XOAuthPkce
import com.example.xgemini.model.GeminiAuthMode
import com.example.xgemini.model.XAccountSession
import com.example.xgemini.model.XAuthMode
import com.example.xgemini.ui.components.GeminiSparkleIcon
import com.example.xgemini.ui.components.XLogoMark
import com.example.xgemini.ui.theme.GeminiBlue
import com.example.xgemini.ui.theme.XBlack
import com.example.xgemini.ui.theme.XBlue
import com.example.xgemini.ui.theme.XDivider
import com.example.xgemini.ui.theme.XErrorRed
import com.example.xgemini.ui.theme.XRepostGreen
import com.example.xgemini.ui.theme.XSurface
import com.example.xgemini.ui.theme.XSurfaceElevated
import com.example.xgemini.ui.theme.XTextPrimary
import com.example.xgemini.ui.theme.XTextSecondary

private const val AI_STUDIO_KEY_URL = "https://aistudio.google.com/apikey"

@Composable
fun StartupLoginScreen(
    loginStep: Int,
    xSession: XAccountSession?,
    geminiAuthMode: GeminiAuthMode,
    xClientId: String,
    initialGeminiKey: String,
    isXAuthLoading: Boolean,
    xAuthError: String?,
    isGeminiVerifying: Boolean,
    geminiVerifyError: String?,
    onSelectStep: (Int) -> Unit,
    onUpdateXClientId: (String) -> Unit,
    onStartXOAuth: (String) -> Unit,
    onLocalXLogin: (displayName: String, handle: String, password: String) -> Unit,
    onLogoutX: () -> Unit,
    onVerifyGemini: (String) -> Unit,
    onContinueGeminiDemo: () -> Unit,
    onOpenExternalUrl: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(XBlack)
            .safeDrawingPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        // Header brand mark: X + Gemini sparkle
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            XLogoMark(
                modifier = Modifier.size(34.dp),
                tint = XTextPrimary
            )
            Text(
                text = "+",
                style = MaterialTheme.typography.titleLarge.copy(color = XTextSecondary)
            )
            GeminiSparkleIcon(
                modifier = Modifier.size(34.dp),
                useGradient = true
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = "X Gemini'ye Hoş Geldin",
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "Başlamak için X hesabına ve Gemini bağlantısına giriş yap.",
            style = MaterialTheme.typography.bodyMedium.copy(color = XTextSecondary),
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(22.dp))

        // 2-step clickable progress pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LoginStepPill(
                label = "1. X Hesabı",
                isActive = loginStep == 0,
                isCompleted = xSession != null,
                onClick = { onSelectStep(0) },
                modifier = Modifier.weight(1f)
            )
            LoginStepPill(
                label = "2. Gemini",
                isActive = loginStep == 1,
                isCompleted = geminiAuthMode != GeminiAuthMode.NONE,
                onClick = { onSelectStep(1) },
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        if (loginStep == 0) {
            XLoginStepCard(
                xSession = xSession,
                xClientId = xClientId,
                isXAuthLoading = isXAuthLoading,
                xAuthError = xAuthError,
                onUpdateXClientId = onUpdateXClientId,
                onStartXOAuth = onStartXOAuth,
                onLocalXLogin = onLocalXLogin,
                onLogoutX = onLogoutX,
                onGoToGeminiStep = { onSelectStep(1) }
            )
        } else {
            GeminiLoginStepCard(
                initialGeminiKey = initialGeminiKey,
                isGeminiVerifying = isGeminiVerifying,
                geminiVerifyError = geminiVerifyError,
                onVerifyGemini = onVerifyGemini,
                onContinueGeminiDemo = onContinueGeminiDemo,
                onOpenAiStudio = { onOpenExternalUrl(AI_STUDIO_KEY_URL) },
                onBackToXStep = { onSelectStep(0) }
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun LoginStepPill(
    label: String,
    isActive: Boolean,
    isCompleted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = when {
        isActive -> XBlue
        isCompleted -> XRepostGreen.copy(alpha = 0.7f)
        else -> XDivider
    }
    val bgColor = if (isActive) XSurfaceElevated else XSurface

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(if (isActive) 1.5.dp else 1.dp, borderColor),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (isCompleted) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Tamamlandı",
                    tint = XRepostGreen,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    color = if (isActive || isCompleted) XTextPrimary else XTextSecondary,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun XLoginStepCard(
    xSession: XAccountSession?,
    xClientId: String,
    isXAuthLoading: Boolean,
    xAuthError: String?,
    onUpdateXClientId: (String) -> Unit,
    onStartXOAuth: (String) -> Unit,
    onLocalXLogin: (displayName: String, handle: String, password: String) -> Unit,
    onLogoutX: () -> Unit,
    onGoToGeminiStep: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var selectedMode by rememberSaveable { mutableIntStateOf(0) } // 0 = OAuth, 1 = Yerel
    var displayName by rememberSaveable { mutableStateOf("") }
    var handle by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var isPasswordVisible by remember { mutableStateOf(false) }
    var callbackCopied by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = XSurface,
        border = BorderStroke(1.dp, XDivider),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            if (xSession != null) {
                Text(
                    text = "X Hesabı Bağlı",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(12.dp))

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = XSurfaceElevated,
                    border = BorderStroke(1.dp, XRepostGreen.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(XBlue),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = xSession.avatarInitials,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = xSession.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (xSession.isVerified) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.Verified,
                                        contentDescription = "Onaylı",
                                        tint = XBlue,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text(
                                text = xSession.handle,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (xSession.mode == XAuthMode.OAUTH) "X OAuth 2.0" else "Yerel Hesap",
                                style = MaterialTheme.typography.labelSmall.copy(color = XRepostGreen)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onLogoutX,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, XDivider),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(text = "Çıkış Yap", color = XTextPrimary)
                    }
                    Button(
                        onClick = onGoToGeminiStep,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = XBlue,
                            contentColor = Color.White
                        ),
                        modifier = Modifier.weight(1.3f)
                    ) {
                        Text(text = "Gemini Adımına Geç", fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                Text(
                    text = "X Hesabına Giriş Yap",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(12.dp))

                // Mode toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(XBlack)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ModeTabButton(
                        label = "X OAuth 2.0",
                        isSelected = selectedMode == 0,
                        onClick = { selectedMode = 0 },
                        modifier = Modifier.weight(1f)
                    )
                    ModeTabButton(
                        label = "Yerel Hesap",
                        isSelected = selectedMode == 1,
                        onClick = { selectedMode = 1 },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (selectedMode == 0) {
                    Text(
                        text = "Gerçek X hesabınızla PKCE (OAuth 2.0) girişi için X Developer Portal'dan aldığınız Client ID değerini girin.",
                        style = MaterialTheme.typography.bodySmall
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = xClientId,
                        onValueChange = onUpdateXClientId,
                        label = { Text("X Client ID") },
                        singleLine = true,
                        colors = authTextFieldColors(XBlue),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Callback URL card with 1-tap copy
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = XBlack,
                        border = BorderStroke(1.dp, XDivider),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (callbackCopied) "Callback URL (Kopyalandı)" else "Callback URL",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (callbackCopied) XRepostGreen else XTextSecondary
                                    )
                                )
                                Text(
                                    text = XOAuthPkce.REDIRECT_URI,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = XTextPrimary,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(XOAuthPkce.REDIRECT_URI))
                                    callbackCopied = true
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentCopy,
                                    contentDescription = "Callback URL kopyala",
                                    tint = if (callbackCopied) XRepostGreen else XTextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    if (!xAuthError.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        AuthErrorBanner(message = xAuthError)
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = { onStartXOAuth(xClientId) },
                        enabled = !isXAuthLoading,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = XTextPrimary,
                            contentColor = XBlack
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        if (isXAuthLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = XBlack
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = "Doğrulanıyor...", fontWeight = FontWeight.Bold)
                        } else {
                            XLogoMark(modifier = Modifier.size(16.dp), tint = XBlack)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = "X ile Giriş Yap", fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    Text(
                        text = "X Developer Portal olmadan uygulamayı kendi profilinizle hemen kullanmak için yerel oturum açabilirsiniz.",
                        style = MaterialTheme.typography.bodySmall
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("Ad Soyad") },
                        singleLine = true,
                        colors = authTextFieldColors(XBlue),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = handle,
                        onValueChange = { handle = it },
                        label = { Text("Kullanıcı adı (@...)") },
                        singleLine = true,
                        colors = authTextFieldColors(XBlue),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Şifre (en az 4 karakter)") },
                        singleLine = true,
                        visualTransformation = if (isPasswordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            IconButton(onClick = { isPasswordVisible = !isPasswordVisible }) {
                                Icon(
                                    imageVector = if (isPasswordVisible) {
                                        Icons.Outlined.VisibilityOff
                                    } else {
                                        Icons.Outlined.Visibility
                                    },
                                    contentDescription = if (isPasswordVisible) "Gizle" else "Göster",
                                    tint = XTextSecondary
                                )
                            }
                        },
                        colors = authTextFieldColors(XBlue),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (!xAuthError.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        AuthErrorBanner(message = xAuthError)
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = { onLocalXLogin(displayName, handle, password) },
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = XBlue,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text(text = "Yerel Hesapla Giriş Yap", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun GeminiLoginStepCard(
    initialGeminiKey: String,
    isGeminiVerifying: Boolean,
    geminiVerifyError: String?,
    onVerifyGemini: (String) -> Unit,
    onContinueGeminiDemo: () -> Unit,
    onOpenAiStudio: () -> Unit,
    onBackToXStep: () -> Unit
) {
    var apiKeyText by rememberSaveable(initialGeminiKey) { mutableStateOf(initialGeminiKey) }
    var isVisible by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = XSurface,
        border = BorderStroke(1.dp, XDivider),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GeminiSparkleIcon(modifier = Modifier.size(20.dp), useGradient = true)
                Text(
                    text = "Gemini Bağlantısı",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Canlı gemini-helium yanıtlarını açmak için Google AI Studio API anahtarınızı girin. Anahtar doğrulandıktan sonra güvenle bu cihazda saklanır.",
                style = MaterialTheme.typography.bodySmall
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = onOpenAiStudio,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, XDivider),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Outlined.OpenInNew,
                    contentDescription = null,
                    tint = GeminiBlue,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Google AI Studio'dan Anahtar Al",
                    color = XTextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = apiKeyText,
                onValueChange = { apiKeyText = it },
                label = { Text("GEMINI_API_KEY") },
                singleLine = true,
                visualTransformation = if (isVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    IconButton(onClick = { isVisible = !isVisible }) {
                        Icon(
                            imageVector = if (isVisible) {
                                Icons.Outlined.VisibilityOff
                            } else {
                                Icons.Outlined.Visibility
                            },
                            contentDescription = if (isVisible) "Gizle" else "Göster",
                            tint = XTextSecondary
                        )
                    }
                },
                colors = authTextFieldColors(GeminiBlue),
                modifier = Modifier.fillMaxWidth()
            )

            if (!geminiVerifyError.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                AuthErrorBanner(message = geminiVerifyError)
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = { onVerifyGemini(apiKeyText) },
                enabled = !isGeminiVerifying,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = XBlue,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                if (isGeminiVerifying) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "Doğrulanıyor...", fontWeight = FontWeight.Bold)
                } else {
                    Text(text = "Doğrula ve Bağlan", fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onBackToXStep) {
                    Text(text = "Geri", color = XTextSecondary)
                }
                TextButton(
                    onClick = onContinueGeminiDemo,
                    enabled = !isGeminiVerifying
                ) {
                    Text(
                        text = "Şimdilik Demo Modu ile devam et",
                        color = XTextPrimary,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun ModeTabButton(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = if (isSelected) XSurfaceElevated else Color.Transparent,
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(vertical = 9.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    color = if (isSelected) XTextPrimary else XTextSecondary,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                )
            )
        }
    }
}

@Composable
private fun AuthErrorBanner(message: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = XErrorRed.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, XErrorRed.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = "Hata",
                tint = XErrorRed,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall.copy(color = XTextPrimary)
            )
        }
    }
}

@Composable
private fun authTextFieldColors(accent: Color) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = accent,
    unfocusedBorderColor = XDivider,
    focusedContainerColor = XBlack,
    unfocusedContainerColor = XBlack,
    focusedTextColor = XTextPrimary,
    unfocusedTextColor = XTextPrimary,
    focusedLabelColor = accent,
    unfocusedLabelColor = XTextSecondary,
    cursorColor = accent
)
