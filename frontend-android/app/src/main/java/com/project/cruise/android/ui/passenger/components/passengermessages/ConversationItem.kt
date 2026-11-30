package com.project.cruise.android.ui.passenger.components.passengermessages

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.project.cruise.android.data.dto.chat.ConversationResponse
import com.project.cruise.android.ui.common.PassengerPill
import com.project.cruise.android.ui.common.PillTone
import com.project.cruise.android.ui.common.passengerDate
import com.project.cruise.android.ui.common.passengerTime
import com.project.cruise.android.ui.theme.*

/** Thẻ một cuộc trò chuyện: icon phòng ban có màu riêng, trạng thái dạng pill, thời gian cập nhật. */
@Composable
fun ConversationItem(
    conversation: ConversationResponse,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = departmentColors(conversation.department)
    val status = conversation.status.toString()

    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = Color.White,
        border = BorderStroke(1.dp, OceanLine),
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(colors.background),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = departmentIcon(conversation.department),
                    contentDescription = null,
                    tint = colors.tint,
                    modifier = Modifier.size(26.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = departmentLabel(conversation.department),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = OceanNavy,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Booking: ${conversation.bookingCode ?: conversation.bookingId}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = OceanSlate,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PassengerPill(statusLabel(status), statusTone(status))
                    conversation.updatedAt?.takeIf { it.isNotBlank() }?.let {
                        Text(
                            text = formatUpdated(it),
                            style = MaterialTheme.typography.labelSmall,
                            color = OceanSlate,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Icon(
                imageVector = Icons.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = OceanGoldDeep
            )
        }
    }
}

private fun statusLabel(status: String): String =
    when (status.uppercase()) {
        "OPEN", "ACTIVE" -> "Đang mở"
        "CLOSED" -> "Đã đóng"
        else -> status
    }

private fun statusTone(status: String): PillTone =
    when (status.uppercase()) {
        "OPEN", "ACTIVE" -> PillTone.POSITIVE
        "CLOSED" -> PillTone.NEUTRAL
        else -> PillTone.WARNING
    }

/** "dd/MM/yyyy · HH:mm"; nếu không đọc được định dạng thì giữ nguyên chuỗi gốc. */
private fun formatUpdated(raw: String): String {
    val date = passengerDate(raw)
    val time = passengerTime(raw)
    return if (date == raw || time == raw) raw else "$date · $time"
}