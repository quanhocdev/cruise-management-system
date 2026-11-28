package com.project.cruise.android.ui.passenger.screen

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import com.project.cruise.android.ui.common.OceanBottomBar
import com.project.cruise.android.ui.common.*
import com.project.cruise.android.ui.passenger.components.profile.*
import com.project.cruise.android.viewmodel.auth.*

@Composable
fun ProfileScreen(
    authViewModel: AuthViewModel,
    onHomeClick: () -> Unit,
    onMyBookingsClick: () -> Unit,
    onMessagesClick: () -> Unit,
    onNotificationClick: () -> Unit = {},
    onMyFeedbackClick: () -> Unit = {},
    unreadCount: Long = 0L,
    onLogout: () -> Unit,
) {
    val state by authViewModel.meState.collectAsState()

    LaunchedEffect(Unit) {
        authViewModel.getCurrentUser()
    }

    ProfileContent(
        state = state,
        onHomeClick = onHomeClick,
        onMyBookingsClick = onMyBookingsClick,
        onMessagesClick = onMessagesClick,
        onNotificationClick = onNotificationClick,
        onMyFeedbackClick = onMyFeedbackClick,
        unreadCount = unreadCount,
        onLogout = { authViewModel.logout(onLogout) },
        onRetry = { authViewModel.getCurrentUser() },
    )
}

@Composable
fun ProfileContent(
    state: MeState,
    onHomeClick: () -> Unit,
    onMyBookingsClick: () -> Unit,
    onMessagesClick: () -> Unit,
    onNotificationClick: () -> Unit,
    unreadCount: Long,
    onLogout: () -> Unit,
    onRetry: () -> Unit,
    onMyFeedbackClick: () -> Unit = {},
) {
    var confirmLogout by rememberSaveable { mutableStateOf(false) }

    PassengerPage(
        "Tài khoản",
        "Không gian cá nhân của bạn",
        bottomBar = {
            OceanBottomBar(
                isLoggedIn = true,
                currentRoute = "passenger_profile",
                unreadCount = unreadCount,
                onHomeClick = onHomeClick,
                onLoginClick = {},
                onUserClick = {},
                onNotificationClick = onNotificationClick,
            )
        },
    ) {
        when (state) {
            MeState.Idle,
            MeState.Loading -> item(key = "me-loading") { PassengerLoading() }
            is MeState.Error -> item(key = "me-error") { PassengerError(state.message, onRetry) }
            is MeState.Success ->
                item(key = "me-hero") { ProfileHeroCard(username = state.username, role = state.role) }
        }

        item(key = "grp-trips") { ProfileGroupLabel("Hành trình của bạn") }
        item(key = "act-bookings") {
            ProfileActionItem(
                title = "Chuyến đi của tôi",
                subtitle = "Xem booking, theo dõi hành trình và hành khách",
                glyph = PassengerGlyph.TICKET,
                onClick = onMyBookingsClick,
                highlight = true,
            )
        }
        item(key = "act-feedback") {
            ProfileActionItem(
                title = "Đánh giá của tôi",
                subtitle = "Xem lời mời đánh giá và chia sẻ cảm nhận về chuyến đi",
                onClick = onMyFeedbackClick,
            ) { tint -> Icon(Icons.Filled.Star, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp)) }
        }

        item(key = "grp-support") { ProfileGroupLabel("Hỗ trợ") }
        item(key = "act-messages") {
            ProfileActionItem(
                title = "Tin nhắn",
                subtitle = "Trò chuyện với đội ngũ hỗ trợ",
                glyph = PassengerGlyph.MESSAGE,
                onClick = onMessagesClick,
            )
        }

        item(key = "logout") { LogoutButton(onClick = { confirmLogout = true }) }
        item(key = "footer") { ProfileFooter() }
    }

    if (confirmLogout)
        LogoutConfirmDialog(
            onConfirm = {
                confirmLogout = false
                onLogout()
            },
            onDismiss = { confirmLogout = false },
        )
}