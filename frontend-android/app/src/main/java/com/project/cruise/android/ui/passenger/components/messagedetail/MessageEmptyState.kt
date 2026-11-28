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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.project.cruise.android.ui.common.PassengerGlyph
import com.project.cruise.android.ui.common.PassengerIcon
import com.project.cruise.android.ui.theme.*

private val QUICK_REPLIES = listOf(
    "Tôi cần hỗ trợ về booking của mình",
    "Cho tôi hỏi về lịch trình chuyến đi",
    "Tôi muốn hỏi về thanh toán",
)

/** Trạng thái chưa có tin nhắn, kèm vài câu gợi ý gửi nhanh để bắt đầu trò chuyện. */
@Composable
fun MessageEmptyState(
    modifier: Modifier = Modifier,
    onQuickReply: (String) -> Unit = {},
) {
    Column(
        modifier = modifier.padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(80.dp)
                .clip(CircleShape)
                .background(OceanGoldSoft),
            contentAlignment = Alignment.Center
        ) {
            PassengerIcon(PassengerGlyph.MESSAGE, OceanGoldDeep, Modifier.size(36.dp))
        }
        Text(
            text = "Chưa có tin nhắn",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = OceanNavy
        )
        Text(
            text = "Hãy gửi lời chào đầu tiên để bắt đầu trò chuyện với bộ phận hỗ trợ!",
            style = MaterialTheme.typography.bodyMedium,
            color = OceanSlate,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(4.dp))
        QUICK_REPLIES.forEach { text ->
            Surface(
                onClick = { onQuickReply(text) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(50),
                color = Color.White,
                border = BorderStroke(1.5.dp, OceanGold),
            ) {
                Text(
                    text,
                    Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = OceanNavy,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}