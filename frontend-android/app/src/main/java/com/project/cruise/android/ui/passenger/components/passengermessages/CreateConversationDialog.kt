package com.project.cruise.android.ui.passenger.components.passengermessages

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.project.cruise.android.data.dto.chat.ConfirmedBookingResponse
import com.project.cruise.android.ui.theme.*

/** Hộp thoại tạo cuộc trò chuyện: chọn booking (dropdown) và bộ phận (3 thẻ chọn nhanh, mục chọn viền vàng). */
@Composable
fun CreateConversationDialog(
    bookings: List<ConfirmedBookingResponse>,
    onDismiss: () -> Unit,
    onCreate: (Long, String) -> Unit
) {
    var selectedBooking by remember { mutableStateOf<ConfirmedBookingResponse?>(null) }
    var selectedDepartment by remember { mutableStateOf("ONBOARD") }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = Color.White,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Tạo cuộc trò chuyện", fontWeight = FontWeight.Bold, color = OceanNavy)
                Text(
                    "Chọn booking và bộ phận bạn cần hỗ trợ.",
                    style = MaterialTheme.typography.bodySmall,
                    color = OceanSlate,
                )
            }
        },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                DropdownField(
                    label = "Booking đã xác nhận",
                    valueText = selectedBooking?.let { it.bookingCode ?: "Booking #${it.bookingId}" },
                    placeholder = "Chọn booking",
                    items = bookings,
                    itemLabel = { it.bookingCode ?: "Booking #${it.bookingId}" },
                    onSelect = { selectedBooking = it }
                )

                Text("Bộ phận hỗ trợ", style = MaterialTheme.typography.labelMedium, color = OceanSlate)
                MessageDepartments.forEach { (code, label) ->
                    DepartmentOption(
                        code = code,
                        label = label,
                        selected = selectedDepartment == code,
                        onClick = { selectedDepartment = code },
                    )
                }

                if (bookings.isEmpty()) {
                    Surface(color = OceanCoral.copy(alpha = .12f), shape = RoundedCornerShape(12.dp)) {
                        Text(
                            "Bạn chưa có booking đã xác nhận.",
                            color = OceanCoral,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedBooking != null,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = OceanGold,
                    contentColor = OceanNavy,
                    disabledContainerColor = OceanLine,
                    disabledContentColor = OceanSlate,
                ),
                onClick = {
                    selectedBooking?.let { onCreate(it.bookingId, selectedDepartment) }
                }
            ) {
                Text("Tạo", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Hủy", color = OceanSlate)
            }
        }
    )
}

@Composable
private fun DepartmentOption(code: String, label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = departmentColors(code)
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) Color(0xFFFFFBEB) else Color.White,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) OceanGold else OceanLine),
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier.size(38.dp).clip(CircleShape).background(colors.background),
                contentAlignment = Alignment.Center,
            ) {
                Icon(departmentIcon(code), contentDescription = null, tint = colors.tint, modifier = Modifier.size(20.dp))
            }
            Text(
                label,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = OceanNavy,
            )
            if (selected) {
                Box(
                    Modifier.size(22.dp).clip(CircleShape).background(OceanGold),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.Check, null, tint = OceanNavy, modifier = Modifier.size(14.dp)) }
            }
        }
    }
}

@Composable
private fun <T> DropdownField(
    label: String,
    valueText: String?,
    placeholder: String,
    items: List<T>,
    itemLabel: (T) -> String,
    onSelect: (T) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = OceanSlate)

        Box {
            Surface(
                onClick = { expanded = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = Color.White,
                border = BorderStroke(if (expanded) 2.dp else 1.dp, if (expanded) OceanGold else OceanLine)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = valueText ?: placeholder,
                        modifier = Modifier.weight(1f),
                        color = if (valueText != null) OceanNavy else OceanSlate,
                        fontWeight = if (valueText != null) FontWeight.SemiBold else FontWeight.Normal,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = null,
                        tint = OceanGoldDeep
                    )
                }
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                items.forEach { item ->
                    DropdownMenuItem(
                        text = { Text(itemLabel(item), color = OceanNavy) },
                        onClick = {
                            onSelect(item)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}