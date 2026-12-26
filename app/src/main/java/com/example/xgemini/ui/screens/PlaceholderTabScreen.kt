package com.example.xgemini.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.xgemini.model.AppTab
import com.example.xgemini.ui.components.GeminiSparkleIcon
import com.example.xgemini.ui.theme.XBlack
import com.example.xgemini.ui.theme.XBlue
import com.example.xgemini.ui.theme.XDivider
import com.example.xgemini.ui.theme.XSurface
import com.example.xgemini.ui.theme.XTextPrimary
import com.example.xgemini.ui.theme.XTextSecondary

@Composable
fun PlaceholderTabScreen(
    tab: AppTab,
    onGoToHome: () -> Unit,
    onGoToGemini: () -> Unit,
    modifier: Modifier = Modifier
) {
    val icon = when (tab) {
        AppTab.SEARCH -> Icons.Outlined.Search
        AppTab.NOTIFICATIONS -> Icons.Outlined.Notifications
        AppTab.MESSAGES -> Icons.Outlined.MailOutline
        else -> Icons.Outlined.Search
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(XBlack)
            .padding(horizontal = 28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = XSurface,
            border = BorderStroke(1.dp, XDivider),
            modifier = Modifier.size(72.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = tab.label,
                tint = XBlue,
                modifier = Modifier.padding(18.dp)
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = tab.label,
            style = MaterialTheme.typography.headlineSmall
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Bu ekranı ileride kendi özelliklerinle doldurabilirsin.",
            style = MaterialTheme.typography.bodyMedium.copy(color = XTextSecondary),
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(24.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = onGoToHome,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, XDivider)
            ) {
                Text(
                    text = "Ana Sayfa",
                    color = XTextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Button(
                onClick = onGoToGemini,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = XBlue,
                    contentColor = Color.White
                )
            ) {
                GeminiSparkleIcon(
                    modifier = Modifier.size(16.dp),
                    useGradient = false,
                    tint = Color.White
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Gemini'ye sor",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
