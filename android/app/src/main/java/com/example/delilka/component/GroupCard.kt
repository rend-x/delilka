package com.example.delilka.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.delilka.ui.component.CircleBadge
import com.example.delilka.ui.groups.GroupItemUi
import com.example.delilka.ui.util.formatMembersCount
import com.example.delilka.ui.util.toRubString
import kotlin.math.abs

@Composable
fun GroupCard(
    group: GroupItemUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (amountColor, statusText) = when {
        group.myBalanceMinor > 0L -> Color(0xFF10B981) to "Тебе должны"
        group.myBalanceMinor < 0L -> Color(0xFFEF4444) to "Ты должен"
        else -> Color(0xFF6B7280) to "Всё оплачено"
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircleBadge(
                text = group.emoji,
                backgroundColor = group.iconBgColor
            )

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = group.name,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF1A1C1E),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = formatMembersCount(group.membersCount),
                    fontSize = 13.sp,
                    color = Color(0xFF8A9099)
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = abs(group.myBalanceMinor).toRubString(),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = amountColor
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = statusText,
                    fontSize = 12.sp,
                    color = Color(0xFF8A9099)
                )
            }
        }
    }
}