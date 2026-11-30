package com.project.cruise.android.ui.passenger.components.profile

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.project.cruise.android.ui.common.*
import com.project.cruise.android.ui.theme.*

/** Hero tài khoản: avatar chữ cái đầu trong vòng vàng, nhãn vai trò nền vàng, sóng mờ làm họa tiết. */
@Composable
fun ProfileHeroCard(
    username: String,
    role: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(OceanNavy, OceanTeal)))
    ) {
        Canvas(Modifier.matchParentSize()) {
            for (i in 0..3) {
                val path = Path().apply {
                    moveTo(-20f, size.height * .74f + i * 16f)
                    cubicTo(
                        size.width * .3f, size.height * .52f + i * 16f,
                        size.width * .7f, size.height * .96f + i * 16f,
                        size.width + 20f, size.height * .68f + i * 16f,
                    )
                }
                drawPath(path, OceanMint.copy(alpha = .13f), style = Stroke(2f))
            }
        }
        Column(
            Modifier.fillMaxWidth().padding(vertical = 28.dp, horizontal = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier.size(92.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = .14f))
                    .border(3.dp, OceanGold, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                val initial = username.trim().firstOrNull()?.uppercase()
                if (initial != null) {
                    Text(
                        initial,
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = OceanGold,
                    )
                } else {
                    PassengerIcon(PassengerGlyph.PERSON, OceanGold, Modifier.size(44.dp))
                }
            }
            Text(
                username,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
            Surface(shape = RoundedCornerShape(50), color = OceanGold) {
                Text(
                    roleLabel(role),
                    Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = OceanNavy,
                )
            }
        }
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(3.dp).background(OceanGold))
    }
}

private fun roleLabel(role: String): String =
    role.removePrefix("ROLE_").let { if (it == "PASSENGER") "Hành khách" else it }