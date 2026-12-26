package com.example.xgemini.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.xgemini.model.Post
import com.example.xgemini.ui.components.PostCard
import com.example.xgemini.ui.components.XLogoMark
import com.example.xgemini.ui.theme.XBlack
import com.example.xgemini.ui.theme.XBlue
import com.example.xgemini.ui.theme.XDivider
import com.example.xgemini.ui.theme.XRepostGreen
import com.example.xgemini.ui.theme.XSurface
import com.example.xgemini.ui.theme.XTextPrimary
import com.example.xgemini.ui.theme.XTextSecondary

@Composable
fun HomeFeedScreen(
    posts: List<Post>,
    selectedFeedTab: Int,
    hasLiveApiKey: Boolean,
    userInitials: String,
    xTimelineNotice: String?,
    onSelectFeedTab: (Int) -> Unit,
    onLikeClick: (String) -> Unit,
    onRepostClick: (String) -> Unit,
    onBookmarkClick: (String) -> Unit,
    onAskGeminiForPost: (Post) -> Unit,
    onOpenComposeDialog: () -> Unit,
    onOpenApiKeyDialog: () -> Unit,
    onOpenAccountDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(XBlack)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar with clickable user avatar badge, centered X logo, and API key icon
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(XBlue)
                        .clickable(onClick = onOpenAccountDialog),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = userInitials,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                XLogoMark(
                    modifier = Modifier.size(26.dp),
                    tint = XTextPrimary
                )

                IconButton(
                    onClick = onOpenApiKeyDialog,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Key,
                        contentDescription = "Gemini API anahtarı ayarları",
                        tint = if (hasLiveApiKey) XRepostGreen else XTextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // "Sana Özel" / "Takip Edilenler" tab bar
            Row(modifier = Modifier.fillMaxWidth()) {
                FeedTabItem(
                    label = "Sana Özel",
                    isSelected = selectedFeedTab == 0,
                    onClick = { onSelectFeedTab(0) },
                    modifier = Modifier.weight(1f)
                )
                FeedTabItem(
                    label = "Takip Edilenler",
                    isSelected = selectedFeedTab == 1,
                    onClick = { onSelectFeedTab(1) },
                    modifier = Modifier.weight(1f)
                )
            }
            HorizontalDivider(thickness = 0.5.dp, color = XDivider)

            if (!xTimelineNotice.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(XSurface)
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = xTimelineNotice,
                        style = MaterialTheme.typography.labelSmall.copy(color = XTextSecondary)
                    )
                }
                HorizontalDivider(thickness = 0.5.dp, color = XDivider)
            }

            // Feed list
            if (posts.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Bu sekmede henüz gösterilecek gönderi yok.",
                        style = MaterialTheme.typography.bodyMedium.copy(color = XTextSecondary)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 88.dp)
                ) {
                    items(posts, key = { it.id }) { post ->
                        PostCard(
                            post = post,
                            onLikeClick = { onLikeClick(post.id) },
                            onRepostClick = { onRepostClick(post.id) },
                            onBookmarkClick = { onBookmarkClick(post.id) },
                            onAskGeminiClick = { onAskGeminiForPost(post) }
                        )
                        HorizontalDivider(thickness = 0.5.dp, color = XDivider)
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = onOpenComposeDialog,
            shape = CircleShape,
            containerColor = XBlue,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 18.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Yeni gönderi oluştur",
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
private fun FeedTabItem(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(top = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 15.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (isSelected) XTextPrimary else XTextSecondary
            )
        )
        Spacer(modifier = Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .width(64.dp)
                .height(3.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(if (isSelected) XBlue else Color.Transparent)
        )
    }
}
