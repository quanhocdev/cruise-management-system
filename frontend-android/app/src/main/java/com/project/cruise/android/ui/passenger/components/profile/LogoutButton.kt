package com.project.cruise.android.ui.passenger.components.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.project.cruise.android.ui.common.*
import com.project.cruise.android.ui.theme.*

@Composable
fun LogoutButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 54.dp),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White, contentColor = OceanCoral),
        border = BorderStroke(1.dp, OceanCoral.copy(alpha = .5f)),
        shape = RoundedCornerShape(18.dp),
    ) {
        PassengerIcon(PassengerGlyph.EXIT, OceanCoral)
        Spacer(Modifier.width(10.dp))
        Text("Đăng xuất", fontWeight = FontWeight.SemiBold)
    }
}

/** Hộp thoại xác nhận: "Ở lại" là nút vàng nổi bật, "Đăng xuất" là chữ đỏ nhẹ hơn để tránh bấm nhầm. */
@Composable
fun LogoutConfirmDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = Color.White,
        title = { Text("Đăng xuất tài khoản?", fontWeight = FontWeight.Bold, color = OceanNavy) },
        text = {
            Text(
                "Bạn có thể đăng nhập lại để xem các chuyến đi của mình.",
                color = OceanSlate,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Đăng xuất", color = OceanCoral, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = OceanGold, contentColor = OceanNavy),
            ) { Text("Ở lại", fontWeight = FontWeight.Bold) }
        },
    )
}