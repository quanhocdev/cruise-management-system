package com.project.cruise.android.ui.passenger.components.profile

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
import androidx.compose.ui.unit.dp
import com.project.cruise.android.ui.common.*
import com.project.cruise.android.ui.theme.*

/** Phiên bản dùng glyph có sẵn (giữ chữ ký cũ, thêm [highlight]). */
@Composable
fun ProfileActionItem(
    title: String,
    subtitle: String,
    glyph: PassengerGlyph,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
) = ProfileActionItem(title, subtitle, onClick, modifier, highlight) { tint ->
    PassengerIcon(glyph, tint, Modifier.size(24.dp))
}

/**
 * Mục hành động trong Tài khoản. [highlight] = mục chính: viền vàng, nền vàng nhạt, icon vàng.
 * [icon] nhận màu tint phù hợp để vẽ bất kỳ icon nào (ví dụ ngôi sao Material).
 */
@Composable
fun ProfileActionItem(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
    icon: @Composable (tint: Color) -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        color = if (highlight) Color(0xFFFFFBEB) else Color.White,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(if (highlight) 1.5.dp else 1.dp, if (highlight) OceanGold else OceanLine),
        shadowElevation = if (highlight) 3.dp else 1.dp,
    ) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                Modifier.size(48.dp).clip(CircleShape).background(if (highlight) OceanGold else OceanMintSoft),
                contentAlignment = Alignment.Center,
            ) {
                icon(if (highlight) OceanNavy else OceanTeal)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = OceanNavy,
                )
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = OceanSlate)
            }
            PassengerIcon(PassengerGlyph.ARROW, if (highlight) OceanGoldDeep else OceanSlate, Modifier.size(20.dp))
        }
    }
}

/** Nhãn nhóm mục: chấm vàng + chữ in hoa nhỏ. */
@Composable
fun ProfileGroupLabel(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(OceanGold))
        Text(
            text.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = OceanGoldDeep,
        )
    }
}