package com.example.xgemini.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.rounded.Verified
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.xgemini.model.GeminiAuthMode
import com.example.xgemini.model.XAccountSession
import com.example.xgemini.model.XAuthMode
import com.example.xgemini.ui.theme.XBlue
import com.example.xgemini.ui.theme.XDivider
import com.example.xgemini.ui.theme.XErrorRed
import com.example.xgemini.ui.theme.XRepostGreen
import com.example.xgemini.ui.theme.XSurface
import com.example.xgemini.ui.theme.XSurfaceElevated
import com.example.xgemini.ui.theme.XTextPrimary
import com.example.xgemini.ui.theme.XTextSecondary

@Composable
fun AccountDialog(
    xSession: XAccountSession?,
    geminiAuthMode: GeminiAuthMode,
    onDismiss: () -> Unit,
    onRefreshXTimeline: () -> Unit,
    onOpenApiKeyDialog: () -> Unit,
    onLogoutX: () -> Unit,
    onLogoutAll: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = XSurface,
            border = BorderStroke(1.dp, XDivider),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Hesap ve Bağlantılar",
                    style = MaterialTheme.typography.titleMedium
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Connected X Account section
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = XSurfaceElevated,
                    border = BorderStroke(1.dp, XDivider),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(XBlue),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = xSession?.avatarInitials ?: "X",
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
                                        text = xSession?.displayName ?: "Bağlı değil",
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (xSession?.isVerified == true) {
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
                                    text = xSession?.handle ?: "",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (xSession != null) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = XRepostGreen.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = if (xSession.mode == XAuthMode.OAUTH) {
                                            "X OAuth 2.0"
                                        } else {
                                            "Yerel Hesap"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = XRepostGreen
                                        ),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        if (xSession?.mode == XAuthMode.OAUTH) {
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = {
                                    onRefreshXTimeline()
                                    onDismiss()
                                },
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, XDivider),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = null,
                                    tint = XBlue,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "X Akışını Yenile",
                                    color = XTextPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Gemini Status section
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = XSurfaceElevated,
                    border = BorderStroke(1.dp, XDivider),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            GeminiSparkleIcon(
                                modifier = Modifier.size(20.dp),
                                useGradient = true
                            )
                            Column {
                                Text(
                                    text = "Gemini",
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Text(
                                    text = when (geminiAuthMode) {
                                        GeminiAuthMode.LIVE -> "Canlı • gemini-helium"
                                        GeminiAuthMode.DEMO -> "Demo Modu"
                                        GeminiAuthMode.NONE -> "Bağlı değil"
                                    },
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = if (geminiAuthMode == GeminiAuthMode.LIVE) {
                                            XRepostGreen
                                        } else {
                                            Color(0xFFFFB020)
                                        }
                                    )
                                )
                            }
                        }

                        TextButton(
                            onClick = {
                                onDismiss()
                                onOpenApiKeyDialog()
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Key,
                                contentDescription = null,
                                tint = XBlue,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "API Anahtarını Değiştir",
                                color = XBlue,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(thickness = 0.5.dp, color = XDivider)
                Spacer(modifier = Modifier.height(10.dp))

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
                        Text(
                            text = "X Çıkış Yap",
                            color = XTextPrimary,
                            maxLines = 1
                        )
                    }
                    OutlinedButton(
                        onClick = onLogoutAll,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, XErrorRed.copy(alpha = 0.6f)),
                        modifier = Modifier.weight(1.2f)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Logout,
                            contentDescription = null,
                            tint = XErrorRed,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Tüm Oturumlardan Çık",
                            color = XErrorRed,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text(text = "Kapat", color = XTextSecondary)
                }
            }
        }
    }
}
