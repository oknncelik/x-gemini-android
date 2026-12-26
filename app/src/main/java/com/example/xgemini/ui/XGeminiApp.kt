package com.example.xgemini.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.xgemini.model.AppTab
import com.example.xgemini.ui.components.AccountDialog
import com.example.xgemini.ui.components.ApiKeyDialog
import com.example.xgemini.ui.components.AskGeminiBottomSheet
import com.example.xgemini.ui.components.ComposePostDialog
import com.example.xgemini.ui.components.GeminiSparkleIcon
import com.example.xgemini.ui.screens.AskGeminiScreen
import com.example.xgemini.ui.screens.HomeFeedScreen
import com.example.xgemini.ui.screens.PlaceholderTabScreen
import com.example.xgemini.ui.screens.StartupLoginScreen
import com.example.xgemini.ui.theme.XBlack
import com.example.xgemini.ui.theme.XDivider
import com.example.xgemini.ui.theme.XTextPrimary
import com.example.xgemini.ui.theme.XTextSecondary
import com.example.xgemini.viewmodel.XAppViewModel

@Composable
fun XGeminiApp(
    viewModel: XAppViewModel,
    onOpenExternalUrl: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.pendingBrowserUrl) {
        val url = state.pendingBrowserUrl ?: return@LaunchedEffect
        onOpenExternalUrl(url)
        viewModel.consumePendingBrowserUrl()
    }

    if (state.isStartupLoginRequired) {
        StartupLoginScreen(
            loginStep = state.loginStep,
            xSession = state.xSession,
            geminiAuthMode = state.geminiAuthMode,
            xClientId = state.xClientId,
            xClientSecret = state.xClientSecret,
            initialGeminiKey = viewModel.currentSavedApiKey(),
            isXAuthLoading = state.isXAuthLoading,
            xAuthError = state.xAuthError,
            isGeminiVerifying = state.isGeminiVerifying,
            geminiVerifyError = state.geminiVerifyError,
            onSelectStep = viewModel::selectLoginStep,
            onUpdateXClientId = viewModel::updateXClientId,
            onUpdateXClientSecret = viewModel::updateXClientSecret,
            onStartXOAuth = viewModel::startXOAuthLogin,
            onLogoutX = viewModel::logoutX,
            onVerifyGemini = viewModel::verifyAndConnectGemini,
            onOpenExternalUrl = onOpenExternalUrl
        )
        return
    }

    Scaffold(
        containerColor = XBlack,
        contentWindowInsets = WindowInsets.safeDrawing.only(
            WindowInsetsSides.Top + WindowInsetsSides.Horizontal
        ),
        bottomBar = {
            XBottomNavigationBar(
                selectedTab = state.selectedTab,
                onSelectTab = viewModel::selectTab
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (state.selectedTab) {
                AppTab.HOME -> {
                    HomeFeedScreen(
                        posts = state.posts,
                        selectedFeedTab = state.selectedFeedTab,
                        isFeedLoading = state.isFeedLoading,
                        isLoadingMore = state.isLoadingMore,
                        hasMorePosts = !state.nextPaginationToken.isNullOrBlank(),
                        feedError = state.feedError,
                        actionFeedback = state.actionFeedback,
                        hasLiveApiKey = state.hasLiveApiKey,
                        userInitials = state.xSession?.avatarInitials ?: "X",
                        onSelectFeedTab = viewModel::selectFeedTab,
                        onRefreshFeed = viewModel::refreshFeed,
                        onLoadMoreFeed = viewModel::loadMoreFeed,
                        onDismissActionFeedback = viewModel::dismissActionFeedback,
                        onLikeClick = viewModel::toggleLike,
                        onRepostClick = viewModel::toggleRepost,
                        onBookmarkClick = viewModel::toggleBookmark,
                        onAskGeminiForPost = viewModel::openAskGeminiForPost,
                        onOpenComposeDialog = viewModel::openComposeDialog,
                        onOpenApiKeyDialog = viewModel::openApiKeyDialog,
                        onOpenAccountDialog = viewModel::openAccountDialog
                    )
                }

                AppTab.GEMINI -> {
                    AskGeminiScreen(
                        messages = state.geminiChatMessages,
                        isLoading = state.isGeminiChatLoading,
                        hasLiveApiKey = state.hasLiveApiKey,
                        onSendMessage = viewModel::sendGeminiTabMessage,
                        onClearChat = viewModel::clearGeminiTabChat,
                        onOpenApiKeyDialog = viewModel::openApiKeyDialog
                    )
                }

                AppTab.SEARCH,
                AppTab.NOTIFICATIONS,
                AppTab.MESSAGES -> {
                    PlaceholderTabScreen(
                        tab = state.selectedTab,
                        onGoToHome = { viewModel.selectTab(AppTab.HOME) },
                        onGoToGemini = { viewModel.selectTab(AppTab.GEMINI) }
                    )
                }
            }
        }
    }

    state.activePostForGemini?.let { activePost ->
        AskGeminiBottomSheet(
            post = activePost,
            messages = state.postSheetMessages,
            isLoading = state.isPostSheetLoading,
            hasLiveApiKey = state.hasLiveApiKey,
            onDismiss = viewModel::dismissAskGeminiSheet,
            onSendQuestion = viewModel::sendPostGeminiQuestion,
            onOpenApiKeyDialog = viewModel::openApiKeyDialog
        )
    }

    if (state.isComposeDialogOpen) {
        ComposePostDialog(
            authorInitials = state.xSession?.avatarInitials ?: "X",
            isSubmitting = state.isCreatingPost,
            onDismiss = viewModel::dismissComposeDialog,
            onPostSubmit = viewModel::createPost
        )
    }

    if (state.isApiKeyDialogOpen) {
        ApiKeyDialog(
            currentKey = viewModel.currentSavedApiKey(),
            onDismiss = viewModel::dismissApiKeyDialog,
            onSave = viewModel::saveApiKey
        )
    }

    if (state.isAccountDialogOpen) {
        AccountDialog(
            xSession = state.xSession,
            geminiAuthMode = state.geminiAuthMode,
            onDismiss = viewModel::dismissAccountDialog,
            onRefreshXTimeline = viewModel::refreshFeed,
            onOpenApiKeyDialog = viewModel::openApiKeyDialog,
            onLogoutX = viewModel::logoutX,
            onLogoutAll = viewModel::logoutAll
        )
    }
}

@Composable
private fun XBottomNavigationBar(
    selectedTab: AppTab,
    onSelectTab: (AppTab) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(XBlack)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(thickness = 0.5.dp, color = XDivider)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            AppTab.entries.forEach { tab ->
                val isSelected = tab == selectedTab
                val interactionSource = remember { MutableInteractionSource() }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = { onSelectTab(tab) }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (tab == AppTab.GEMINI) {
                        GeminiSparkleIcon(
                            modifier = Modifier.size(if (isSelected) 28.dp else 24.dp),
                            useGradient = isSelected,
                            tint = XTextSecondary
                        )
                    } else {
                        val icon = when (tab) {
                            AppTab.HOME -> if (isSelected) Icons.Rounded.Home else Icons.Outlined.Home
                            AppTab.SEARCH -> if (isSelected) Icons.Rounded.Search else Icons.Outlined.Search
                            AppTab.NOTIFICATIONS -> if (isSelected) {
                                Icons.Rounded.Notifications
                            } else {
                                Icons.Outlined.Notifications
                            }
                            AppTab.MESSAGES -> if (isSelected) Icons.Rounded.Mail else Icons.Outlined.MailOutline
                            AppTab.GEMINI -> Icons.Rounded.Home
                        }
                        Icon(
                            imageVector = icon,
                            contentDescription = tab.label,
                            tint = if (isSelected) XTextPrimary else XTextSecondary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
        }
    }
}
