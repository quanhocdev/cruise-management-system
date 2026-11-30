package com.project.cruise.android.ui.passenger.components.messagedetail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.project.cruise.android.ui.common.PassengerGlyph
import com.project.cruise.android.ui.common.PassengerIcon
import com.project.cruise.android.ui.theme.*

/** Header trò chuyện: nền gradient navy→teal kéo dưới thanh trạng thái, avatar vòng vàng, dải vàng ở đáy. */
@Composable
fun MessageDetailHeader(
    conversationId: String,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier
            .fillMaxWidth()
            .background(Brush.horizontalGradient(listOf(OceanNavy, OceanTeal)))
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, top = 10.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBackClick) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Quay lại",
                    tint = Color.White
                )
            }

            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(OceanNavy)
                    .border(2.dp, OceanGold, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                PassengerIcon(PassengerGlyph.MESSAGE, OceanGold, Modifier.size(22.dp))
            }

            Spacer(Modifier.width(12.dp))

            Column {
                Text(
                    text = "Hỗ trợ khách hàng",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Cuộc trò chuyện #${conversationId.take(8)}",
                    color = OceanMint,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        Box(Modifier.fillMaxWidth().height(3.dp).background(OceanGold))
    }
}