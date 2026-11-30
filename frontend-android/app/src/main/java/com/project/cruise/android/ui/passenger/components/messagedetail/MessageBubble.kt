package com.project.cruise.android.ui.passenger.components.messagedetail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.project.cruise.android.data.dto.chat.MessageResponse
import com.project.cruise.android.ui.common.PassengerGlyph
import com.project.cruise.android.ui.common.PassengerIcon
import com.project.cruise.android.ui.common.passengerTime
import com.project.cruise.android.ui.theme.*

private val AVATAR_SIZE = 28.dp

/**
 * Bong bóng tin nhắn. Của tôi: nền navy, giờ màu vàng. Của hỗ trợ: nền trắng, kèm avatar nhỏ.
 * Tin liên tiếp của cùng một người: chỉ tin cuối nhóm ([showTail]) có đuôi, avatar và giờ.
 */
@Composable
fun MessageBubble(
    message: MessageResponse,
    isMine: Boolean,
    modifier: Modifier = Modifier,
    showTail: Boolean = true,
) {
    val shape = RoundedCornerShape(
        topStart = 18.dp,
        topEnd = 18.dp,
        bottomStart = if (isMine || !showTail) 18.dp else 4.dp,
        bottomEnd = if (!isMine || !showTail) 18.dp else 4.dp,
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom,
    ) {
        if (!isMine) {
            if (showTail) {
                Box(
                    Modifier.size(AVATAR_SIZE).clip(CircleShape).background(OceanNavy),
                    contentAlignment = Alignment.Center,
                ) { PassengerIcon(PassengerGlyph.MESSAGE, OceanGold, Modifier.size(16.dp)) }
            } else {
                Spacer(Modifier.width(AVATAR_SIZE))
            }
            Spacer(Modifier.width(8.dp))
        }

        Surface(
            modifier = Modifier.widthIn(max = 280.dp),
            color = if (isMine) OceanNavy else Color.White,
            border = if (isMine) null else BorderStroke(1.dp, OceanLine),
            shape = shape,
            shadowElevation = if (isMine) 0.dp else 1.dp,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.End,
            ) {
                Text(
                    text = message.content,
                    color = if (isMine) Color.White else OceanNavy,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.fillMaxWidth(),
                )

                val time = message.sentAt?.takeIf { it.isNotBlank() }?.let { passengerTime(it) }
                if (showTail && time != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = time,
                        color = if (isMine) OceanGold else OceanSlate,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
    }
}