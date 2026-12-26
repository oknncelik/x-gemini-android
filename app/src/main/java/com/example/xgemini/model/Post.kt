package com.example.xgemini.model

data class Post(
    val id: String,
    val authorName: String,
    val authorHandle: String,
    val avatarInitials: String,
    val avatarColorHex: Long,
    val isVerified: Boolean,
    val timeAgo: String,
    val content: String,
    val replyCount: Int,
    val repostCount: Int,
    val likeCount: Int,
    val viewCount: Int,
    val isLiked: Boolean = false,
    val isReposted: Boolean = false,
    val isBookmarked: Boolean = false,
    val isFollowing: Boolean = false,
    val topicTag: String = ""
)
