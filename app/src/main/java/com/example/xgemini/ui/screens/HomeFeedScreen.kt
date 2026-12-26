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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.xgemini.model.HomeFeedTab
import com.example.xgemini.model.Post
import com.example.xgemini.ui.components.PostCard
import com.example.xgemini.ui.components.XLogoMark
import com.example.xgemini.ui.theme.XBlack
import com.example.xgemini.ui.theme.XBlue
import com.example.xgemini.ui.theme.XDivider
import com.example.xgemini.ui.theme.XErrorRed
import com.example.xgemini.ui.theme.XRepostGreen
import com.example.xgemini.ui.theme.XSurface
import com.example.xgemini.ui.theme.XTextPrimary
import com.example.xgemini.ui.theme.XTextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeFeedScreen(
    posts: List<Post>,
    selectedFeedTab: HomeFeedTab,
    isFeedLoading: Boolean,
    isLoadingMore: Boolean,
    hasMorePosts: Boolean,
    feedError: String?,
    actionFeedback: String?,
    hasLiveApiKey: Boolean,
    userInitials: String,
    onSelectFeedTab: (HomeFeedTab) -> Unit,
    onRefreshFeed: () -> Unit,
    onLoadMoreFeed: () -> Unit,
    onDismissActionFeedback: () -> Unit,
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
            // Top bar with clickable avatar, X logo, refresh, and API key icon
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

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onRefreshFeed,
                        enabled = !isFeedLoading,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Akışı yenile",
                            tint = XTextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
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
            }

            // Real X API v2 feed tabs: Ana Akış / Gönderilerim / Yer İmleri
            Row(modifier = Modifier.fillMaxWidth()) {
                HomeFeedTab.entries.forEach { tab ->
                    FeedTabItem(
                        label = tab.label,
                        isSelected = selectedFeedTab == tab,
                        onClick = { onSelectFeedTab(tab) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            HorizontalDivider(thickness = 0.5.dp, color = XDivider)

            // Dismissible feedback banner for actions / pagination errors
            if (!actionFeedback.isNullOrBlank()) {
                Surface(
                    color = XSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = actionFeedback,
                            style = MaterialTheme.typography.labelSmall.copy(color = XTextPrimary),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onDismissActionFeedback,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Bildirimi kapat",
                                tint = XTextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
                HorizontalDivider(thickness = 0.5.dp, color = XDivider)
            }

            // Feed body wrapped with PullToRefreshBox
            PullToRefreshBox(
                isRefreshing = isFeedLoading && posts.isNotEmpty(),
                onRefresh = onRefreshFeed,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when {
                    isFeedLoading && posts.isEmpty() -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(
                                color = XBlue,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(30.dp)
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "X akışı yükleniyor...",
                                style = MaterialTheme.typography.bodyMedium.copy(color = XTextSecondary)
                            )
                        }
                    }

                    feedError != null && posts.isEmpty() -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 28.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = "Hata",
                                tint = XErrorRed,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = feedError,
                                style = MaterialTheme.typography.bodyMedium.copy(color = XTextPrimary),
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(18.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = onOpenAccountDialog,
                                    shape = RoundedCornerShape(999.dp),
                                    border = BorderStroke(1.dp, XDivider)
                                ) {
                                    Text(text = "Hesap Ayarları", color = XTextPrimary)
                                }
                                Button(
                                    onClick = onRefreshFeed,
                                    shape = RoundedCornerShape(999.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = XBlue,
                                        contentColor = Color.White
                                    )
                                ) {
                                    Text(text = "Tekrar Dene", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    posts.isEmpty() -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Bu sekmede henüz gönderi yok.",
                                style = MaterialTheme.typography.bodyMedium.copy(color = XTextSecondary),
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            OutlinedButton(
                                onClick = onRefreshFeed,
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, XDivider)
                            ) {
                                Text(text = "Yenile", color = XTextPrimary)
                            }
                        }
                    }

                    else -> {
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

                            if (hasMorePosts) {
                                item(key = "load_more") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 16.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        OutlinedButton(
                                            onClick = onLoadMoreFeed,
                                            enabled = !isLoadingMore,
                                            shape = RoundedCornerShape(999.dp),
                                            border = BorderStroke(1.dp, XDivider)
                                        ) {
                                            if (isLoadingMore) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(16.dp),
                                                    strokeWidth = 2.dp,
                                                    color = XBlue
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(text = "Yükleniyor...", color = XTextPrimary)
                                            } else {
                                                Text(text = "Daha fazla yükle", color = XTextPrimary)
                                            }
                                        }
                                    }
                                }
                            }
                        }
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
                fontSize = 14.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (isSelected) XTextPrimary else XTextSecondary
            ),
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .width(56.dp)
                .height(3.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(if (isSelected) XBlue else Color.Transparent)
        )
    }
}
