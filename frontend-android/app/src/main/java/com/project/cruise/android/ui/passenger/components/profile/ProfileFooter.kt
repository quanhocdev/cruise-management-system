package com.project.cruise.android.ui.passenger.components.profile

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.project.cruise.android.BuildConfig
import com.project.cruise.android.ui.theme.OceanSlate

/** Dòng phiên bản nhỏ ở cuối trang, thay cho thẻ giới thiệu cố định. */
@Composable
fun ProfileFooter(modifier: Modifier = Modifier) {
    Text(
        "OceanCruise · v${BuildConfig.VERSION_NAME}",
        modifier.fillMaxWidth().padding(vertical = 4.dp),
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.labelSmall,
        color = OceanSlate,
    )
}