package com.example.xgemini.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.xgemini.model.Post
import com.example.xgemini.ui.theme.XBlue
import com.example.xgemini.ui.theme.XDivider
import com.example.xgemini.ui.theme.XLikePink
import com.example.xgemini.ui.theme.XRepostGreen
import com.example.xgemini.ui.theme.XSurface
import com.example.xgemini.ui.theme.XTextPrimary
import com.example.xgemini.ui.theme.XTextSecondary

private val highlightRegex = Regex("([#@][\\p{L}\\p{N}_]+)")

@Composable
fun PostCard(
    post: Post,
    onLikeClick: () -> Unit,
    onRepostClick: () -> Unit,
    onBookmarkClick: () -> Unit,
    onAskGeminiClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val styledContent = remember(post.content) { highlightHashtagsAndMentions(post.content) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        // Avatar circle
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(Color(post.avatarColorHex)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = post.avatarInitials,
                style = MaterialTheme.typography.labelMedium.copy(
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            // Header row: Author metadata + "Gemini'ye sor" pill button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = post.authorName,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (post.isVerified) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = "Onaylı hesap",
                            tint = XBlue,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "${post.authorHandle} · ${post.timeAgo}",
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Replaces X's Grok icon button on posts with "Gemini'ye sor"
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = XSurface,
                    border = BorderStroke(1.dp, XDivider),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onAskGeminiClick)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GeminiSparkleIcon(
                            modifier = Modifier.size(14.dp),
                            useGradient = true
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Gemini'ye sor",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = XTextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp
                            ),
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = styledContent,
                style = MaterialTheme.typography.bodyLarge
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Action bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PostStatAction(
                    icon = Icons.Outlined.ChatBubbleOutline,
                    contentDescription = "Yanıtla",
                    countText = formatCount(post.replyCount),
                    tint = XTextSecondary,
                    onClick = onAskGeminiClick
                )
                PostStatAction(
                    icon = Icons.Outlined.Repeat,
                    contentDescription = "Yeniden paylaş",
                    countText = formatCount(post.repostCount),
                    tint = if (post.isReposted) XRepostGreen else XTextSecondary,
                    onClick = onRepostClick
                )
                PostStatAction(
                    icon = if (post.isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = "Beğen",
                    countText = formatCount(post.likeCount),
                    tint = if (post.isLiked) XLikePink else XTextSecondary,
                    onClick = onLikeClick
                )
                PostStatAction(
                    icon = Icons.Outlined.BarChart,
                    contentDescription = "Görüntülenme",
                    countText = formatCount(post.viewCount),
                    tint = XTextSecondary,
                    onClick = {}
                )
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onBookmarkClick)
                        .padding(4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (post.isBookmarked) {
                            Icons.Rounded.Bookmark
                        } else {
                            Icons.Outlined.BookmarkBorder
                        },
                        contentDescription = "Yer imlerine ekle",
                        tint = if (post.isBookmarked) XBlue else XTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PostStatAction(
    icon: ImageVector,
    contentDescription: String,
    countText: String,
    tint: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = countText,
            style = MaterialTheme.typography.labelSmall.copy(color = tint, fontSize = 12.sp)
        )
    }
}

private fun highlightHashtagsAndMentions(content: String): AnnotatedString = buildAnnotatedString {
    append(content)
    highlightRegex.findAll(content).forEach { match ->
        addStyle(
            style = SpanStyle(color = XBlue),
            start = match.range.first,
            end = match.range.last + 1
        )
    }
}

private fun formatCount(count: Int): String = when {
    count >= 1_000_000 -> String.format("%.1fM", count / 1_000_000f)
    count >= 10_000 -> String.format("%dB", count / 1_000)
    count >= 1_000 -> String.format("%.1fB", count / 1_000f)
    else -> count.toString()
}
