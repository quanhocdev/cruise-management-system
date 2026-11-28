package com.project.cruise.android.ui.passenger.components.passengermessages

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.project.cruise.android.ui.theme.*

/** Header danh sách: gradient navy→teal kéo dưới thanh trạng thái, nút tạo mới màu vàng, dải vàng ở đáy. */
@Composable
fun ConversationsHeader(
    onBackClick: () -> Unit,
    onCreateClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier
            .fillMaxWidth()
            .background(Brush.horizontalGradient(listOf(OceanNavy, OceanTeal)))
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 12.dp, top = 10.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBackClick) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Quay lại",
                    tint = Color.White
                )
            }

            Column(Modifier.weight(1f)) {
                Text(
                    text = "Tin nhắn",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = "Trao đổi với bộ phận hỗ trợ",
                    style = MaterialTheme.typography.bodySmall,
                    color = OceanMint
                )
            }

            FilledIconButton(
                onClick = onCreateClick,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = OceanGold,
                    contentColor = OceanNavy
                ),
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Tạo cuộc trò chuyện mới")
            }
        }
        Box(Modifier.fillMaxWidth().height(3.dp).background(OceanGold))
    }
}