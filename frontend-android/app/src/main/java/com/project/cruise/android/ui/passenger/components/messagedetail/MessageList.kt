package com.project.cruise.android.ui.passenger.components.messagedetail

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.project.cruise.android.data.dto.chat.MessageResponse
import com.project.cruise.android.ui.common.passengerDate
import com.project.cruise.android.ui.theme.OceanGold
import com.project.cruise.android.ui.theme.OceanNavy
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private sealed interface ChatItem {
    val key: String

    data class DateLabel(override val key: String, val label: String) : ChatItem
    data class Bubble(val message: MessageResponse, val isMine: Boolean, val showTail: Boolean) : ChatItem {
        override val key: String get() = "msg-${message.id}"
    }
}

private val DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy")

private fun dateOf(message: MessageResponse?): String? =
    message?.sentAt?.takeIf { it.isNotBlank() }?.let { passengerDate(it) }?.takeIf { it != "Chưa cập nhật" }

/** Chèn nhãn ngày và đánh dấu tin cuối mỗi nhóm (cùng người gửi, cùng ngày). */
private fun buildChatItems(messages: List<MessageResponse>, currentUserId: String): List<ChatItem> {
    val today = LocalDate.now().format(DATE_FORMAT)
    val yesterday = LocalDate.now().minusDays(1).format(DATE_FORMAT)
    val out = mutableListOf<ChatItem>()
    var lastDate: String? = null

    messages.forEachIndexed { index, message ->
        val date = dateOf(message)
        if (date != null && date != lastDate) {
            val label = when (date) {
                today -> "Hôm nay"
                yesterday -> "Hôm qua"
                else -> date
            }
            out += ChatItem.DateLabel("date-$index-$date", label)
            lastDate = date
        }
        val next = messages.getOrNull(index + 1)
        val sameGroup = next != null &&
                next.senderUserId == message.senderUserId &&
                (dateOf(next) == date || dateOf(next) == null)
        out += ChatItem.Bubble(message, message.senderUserId == currentUserId, showTail = !sameGroup)
    }
    return out
}

@Composable
fun MessageList(
    messages: List<MessageResponse>,
    currentUserId: String,
    listState: LazyListState,
    modifier: Modifier = Modifier
) {
    val chatItems = remember(messages, currentUserId) { buildChatItems(messages, currentUserId) }
    val scope = rememberCoroutineScope()

    // Lần đầu nhảy thẳng xuống cuối; các tin mới sau đó cuộn mượt.
    var firstScroll by remember { mutableStateOf(true) }
    LaunchedEffect(chatItems.size) {
        if (chatItems.isEmpty()) return@LaunchedEffect
        if (firstScroll) {
            listState.scrollToItem(chatItems.lastIndex)
            firstScroll = false
        } else {
            listState.animateScrollToItem(chatItems.lastIndex)
        }
    }

    val atBottom by remember { derivedStateOf { !listState.canScrollForward } }

    Box(modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(items = chatItems, key = { it.key }) { item ->
                when (item) {
                    is ChatItem.DateLabel -> MessageDateLabel(item.label)
                    is ChatItem.Bubble -> MessageBubble(
                        message = item.message,
                        isMine = item.isMine,
                        showTail = item.showTail,
                        // Cách nhóm ra một chút so với tin liền nhau.
                        modifier = Modifier.padding(bottom = if (item.showTail) 8.dp else 0.dp),
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = !atBottom,
            modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp),
        ) {
            SmallFloatingActionButton(
                onClick = { scope.launch { listState.animateScrollToItem(chatItems.lastIndex) } },
                containerColor = OceanGold,
                contentColor = OceanNavy,
            ) { Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Xuống tin mới nhất") }
        }
    }
}