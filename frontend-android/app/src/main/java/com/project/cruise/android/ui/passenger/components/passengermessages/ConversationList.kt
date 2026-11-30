package com.project.cruise.android.ui.passenger.components.passengermessages

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.project.cruise.android.data.dto.chat.ConversationResponse
import com.project.cruise.android.ui.theme.*

/** Danh sách cuộc trò chuyện, gom theo booking (chỉ hiện nhãn nhóm khi có từ 2 booking trở lên). */
@Composable
fun ConversationList(
    conversations: List<ConversationResponse>,
    onConversationClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val groups = remember(conversations) {
        conversations.groupBy { "${it.bookingCode ?: it.bookingId}" }.toList()
    }
    val showLabels = groups.size > 1

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        groups.forEach { (booking, items) ->
            if (showLabels) {
                item(key = "group-$booking") { ConversationGroupLabel(booking, items.size) }
            }
            items(items = items, key = { it.id }) { conversation ->
                ConversationItem(
                    conversation = conversation,
                    onClick = { onConversationClick(conversation.id) }
                )
            }
        }
    }
}

@Composable
private fun ConversationGroupLabel(booking: String, count: Int) {
    Row(
        Modifier.fillMaxWidth().padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(OceanGold))
        Text(
            "Booking $booking",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = OceanNavy,
        )
        Surface(shape = RoundedCornerShape(50), color = OceanGoldSoft) {
            Text(
                count.toString(),
                Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = OceanGoldDeep,
            )
        }
    }
}