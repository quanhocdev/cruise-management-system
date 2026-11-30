package com.project.cruise.android.ui.passenger.components.passengermessages

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.project.cruise.android.ui.theme.*

/** Danh sách phòng ban: mã gửi lên server -> tên hiển thị. */
val MessageDepartments = listOf(
    "ONBOARD" to "Nhân viên trên tàu",
    "CONVENIENCE" to "Dịch vụ tiện ích",
    "SHORE" to "Hoạt động trên bờ"
)

fun departmentLabel(code: String): String =
    MessageDepartments.firstOrNull { it.first == code }?.second ?: code

fun departmentIcon(code: String): ImageVector =
    when (code) {
        "CONVENIENCE" -> Icons.Filled.Settings
        "SHORE" -> Icons.Filled.LocationOn
        else -> Icons.Filled.Person
    }

/** Màu nền và màu icon theo phòng ban để nhìn là phân biệt được: navy+vàng, teal+trắng, vàng+navy. */
data class DepartmentColors(val background: Color, val tint: Color)

fun departmentColors(code: String): DepartmentColors =
    when (code) {
        "ONBOARD" -> DepartmentColors(OceanNavy, OceanGold)
        "CONVENIENCE" -> DepartmentColors(OceanTeal, Color.White)
        "SHORE" -> DepartmentColors(OceanGold, OceanNavy)
        else -> DepartmentColors(OceanMintSoft, OceanTeal)
    }