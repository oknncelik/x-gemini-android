package com.example.xgemini.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.xgemini.model.GeminiMessage
import com.example.xgemini.ui.components.GeminiLoadingIndicator
import com.example.xgemini.ui.components.GeminiMessageBubble
import com.example.xgemini.ui.components.GeminiSparkleIcon
import com.example.xgemini.ui.components.GeminiStatusChip
import com.example.xgemini.ui.theme.GeminiBlue
import com.example.xgemini.ui.theme.XBlack
import com.example.xgemini.ui.theme.XBlue
import com.example.xgemini.ui.theme.XDivider
import com.example.xgemini.ui.theme.XRepostGreen
import com.example.xgemini.ui.theme.XSurface
import com.example.xgemini.ui.theme.XSurfaceElevated
import com.example.xgemini.ui.theme.XTextPrimary
import com.example.xgemini.ui.theme.XTextSecondary

private data class StarterPrompt(
    val title: String,
    val subtitle: String,
    val prompt: String
)

private val starterPrompts = listOf(
    StarterPrompt(
        title = "Gündemi özetle",
        subtitle = "Bugünün öne çıkan teknoloji başlıkları",
        prompt = "Teknoloji ve yapay zeka dünyasındaki güncel trendleri kısaca özetle."
    ),
    StarterPrompt(
        title = "Gönderi fikri üret",
        subtitle = "X için dikkat çekici bir paylaşım yaz",
        prompt = "Android ve Kotlin geliştiricileri için etkileşim alacak kısa bir X gönderisi öner."
    ),
    StarterPrompt(
        title = "Konuyu basitleştir",
        subtitle = "Karmaşık bir kavramı sade anlat",
        prompt = "Büyük dil modellerinin nasıl çalıştığını yeni başlayan birine sade şekilde açıkla."
    ),
    StarterPrompt(
        title = "Yanıt tonu öner",
        subtitle = "Kibar ve net bir cevap taslağı oluştur",
        prompt = "Yapıcı bir tartışmaya kibar ama net bir yanıt nasıl yazılır, örnek ver."
    )
)

@Composable
fun AskGeminiScreen(
    messages: List<GeminiMessage>,
    isLoading: Boolean,
    hasLiveApiKey: Boolean,
    onSendMessage: (String) -> Unit,
    onClearChat: () -> Unit,
    onOpenApiKeyDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    var inputText by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, isLoading) {
        val total = messages.size + if (isLoading) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(XBlack)
            .imePadding()
    ) {
        // Top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GeminiSparkleIcon(
                    modifier = Modifier.size(22.dp),
                    useGradient = true
                )
                Text(
                    text = "Gemini'ye sor",
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp)
                )
                GeminiStatusChip(hasLiveApiKey = hasLiveApiKey)
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClearChat) {
                    Icon(
                        imageVector = Icons.Outlined.AddComment,
                        contentDescription = "Yeni sohbet başlat",
                        tint = XTextSecondary,
                        modifier = Modifier.size(21.dp)
                    )
                }
                IconButton(onClick = onOpenApiKeyDialog) {
                    Icon(
                        imageVector = Icons.Outlined.Key,
                        contentDescription = "Gemini API anahtarı ayarları",
                        tint = if (hasLiveApiKey) XRepostGreen else XTextSecondary,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = XDivider)

        // Content area
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (messages.isEmpty() && !isLoading) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(modifier = Modifier.height(12.dp))
                    GeminiSparkleIcon(
                        modifier = Modifier.size(56.dp),
                        useGradient = true
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Gemini'ye sor",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Gündemi özetle, gönderi taslağı oluştur veya aklındaki herhangi bir soruyu doğrudan Gemini'ye yönelt.",
                        style = MaterialTheme.typography.bodyMedium.copy(color = XTextSecondary),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(24.dp))

                    // 2x2 starter prompt cards
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        starterPrompts.chunked(2).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowItems.forEach { starter ->
                                    StarterPromptCard(
                                        starter = starter,
                                        enabled = !isLoading,
                                        onClick = { onSendMessage(starter.prompt) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(messages, key = { it.id }) { message ->
                        GeminiMessageBubble(message = message)
                    }
                    if (isLoading) {
                        item(key = "tab_loading") {
                            GeminiLoadingIndicator()
                        }
                    }
                }
            }
        }

        // Bottom composer pill
        HorizontalDivider(thickness = 0.5.dp, color = XDivider)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = {
                    Text(
                        text = "Gemini'ye bir şey sor...",
                        style = MaterialTheme.typography.bodyMedium.copy(color = XTextSecondary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(999.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = GeminiBlue,
                    unfocusedBorderColor = XDivider,
                    focusedContainerColor = XSurface,
                    unfocusedContainerColor = XSurface,
                    focusedTextColor = XTextPrimary,
                    unfocusedTextColor = XTextPrimary,
                    cursorColor = GeminiBlue
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(
                    onSend = {
                        if (inputText.isNotBlank() && !isLoading) {
                            onSendMessage(inputText)
                            inputText = ""
                        }
                    }
                ),
                modifier = Modifier.weight(1f)
            )

            val canSend = inputText.isNotBlank() && !isLoading
            IconButton(
                onClick = {
                    if (canSend) {
                        onSendMessage(inputText)
                        inputText = ""
                    }
                },
                enabled = canSend,
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(if (canSend) XBlue else XSurfaceElevated)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Gönder",
                    tint = if (canSend) Color.White else XTextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun StarterPromptCard(
    starter: StarterPrompt,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = XSurface,
        border = BorderStroke(1.dp, XDivider),
        modifier = modifier
            .height(104.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = starter.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = starter.subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
