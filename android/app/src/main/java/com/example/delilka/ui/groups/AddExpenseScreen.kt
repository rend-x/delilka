package com.example.delilka.ui.groups

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.delilka.component.AppBottomBar
import com.example.delilka.component.MainTab
import com.example.delilka.domain.GroupMemberUi
import kotlin.math.round

@Composable
fun AddExpenseScreen(
    members: List<GroupMemberUi>,
    onCloseClick: () -> Unit,
    onSubmitExpense: (title: String, amountMinor: Long, paidById: String, splitIds: List<String>) -> Unit,
    onGroupsTabClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var title by remember { mutableStateOf("") }
    var amountInput by remember { mutableStateOf("") }
    var paidByMemberId by remember(members) {
        mutableStateOf(members.firstOrNull { it.isCurrentUser }?.id ?: members.firstOrNull()?.id.orEmpty())
    }
    var selectedMemberIds by remember(members) {
        mutableStateOf(members.map { it.id }.toSet())
    }

    val amountMinor = parseRublesToMinor(amountInput)
    val canSubmit = amountMinor > 0L && selectedMemberIds.isNotEmpty() && paidByMemberId.isNotEmpty()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = DelilkaPalette.Background,
        topBar = {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = DelilkaPalette.Surface,
                shadowElevation = 1.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    IconButton(
                        onClick = onCloseClick,
                        modifier = Modifier.align(Alignment.CenterStart)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Закрыть",
                            tint = DelilkaPalette.TextSecondary,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Text(
                        text = "Добавить трату",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = DelilkaPalette.TextPrimary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        },
        bottomBar = {
            AppBottomBar(
                selectedTab = MainTab.Groups,
                onTabSelected = { tab ->
                    if (tab == MainTab.Groups) onGroupsTabClick()
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Column {
                SectionLabel("НАЗВАНИЕ")
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(DelilkaPalette.Surface)
                        .border(1.dp, DelilkaPalette.Border, RoundedCornerShape(16.dp))
                        .padding(horizontal = 16.dp, vertical = 16.dp)
                ) {
                    if (title.isEmpty()) {
                        Text(
                            text = "Например: аренда жилья",
                            fontSize = 15.sp,
                            color = DelilkaPalette.TextSecondary
                        )
                    }
                    BasicTextField(
                        value = title,
                        onValueChange = { title = it },
                        singleLine = true,
                        textStyle = TextStyle(fontSize = 15.sp, color = DelilkaPalette.TextPrimary),
                        cursorBrush = SolidColor(DelilkaPalette.Primary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Column {
                SectionLabel("СУММА")
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(DelilkaPalette.Surface)
                        .border(1.dp, DelilkaPalette.Border, RoundedCornerShape(16.dp))
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (amountInput.isEmpty()) {
                            Text(
                                text = "0 ₽",
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = DelilkaPalette.TextPrimary
                            )
                        }
                        BasicTextField(
                            value = amountInput,
                            onValueChange = { raw ->
                                val filtered = raw.filter { it.isDigit() || it == '.' || it == ',' }
                                if (filtered.count { it == '.' || it == ',' } <= 1) {
                                    amountInput = filtered
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            textStyle = TextStyle(
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = DelilkaPalette.TextPrimary
                            ),
                            cursorBrush = SolidColor(DelilkaPalette.Primary),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (amountInput.isNotEmpty()) {
                        Text(
                            text = "₽",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = DelilkaPalette.TextPrimary
                        )
                    }
                }
            }

            Column {
                SectionLabel("КТО ПЛАТИЛ")
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    members.forEach { member ->
                        val isSelected = member.id == paidByMemberId
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(member.badgeColor)
                                .then(
                                    if (isSelected) {
                                        Modifier.border(2.5.dp, DelilkaPalette.Primary, CircleShape)
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { paidByMemberId = member.id },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = member.initials,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = avatarTextColorFor(member.badgeColor)
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel("РАЗДЕЛИТЬ МЕЖДУ")
                Text(
                    text = if (selectedMemberIds.size == 1 && paidByMemberId in selectedMemberIds) {
                        "Выбраны только вы — долг не создастся"
                    } else {
                        val perPerson = if (selectedMemberIds.isEmpty()) 0L else amountMinor / selectedMemberIds.size
                        "Доля на человека: ${formatRublesWhole(perPerson)}"
                    },
                    fontSize = 12.sp,
                    color = DelilkaPalette.TextSecondary
                )

                members.forEach { member ->
                    val checked = member.id in selectedMemberIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(
                                elevation = 4.dp,
                                shape = RoundedCornerShape(18.dp),
                                ambientColor = DelilkaPalette.Primary.copy(alpha = 0.08f),
                                spotColor = DelilkaPalette.Primary.copy(alpha = 0.08f)
                            )
                            .clip(RoundedCornerShape(18.dp))
                            .background(DelilkaPalette.Surface)
                            .clickable {
                                selectedMemberIds = if (checked) {
                                    selectedMemberIds - member.id
                                } else {
                                    selectedMemberIds + member.id
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MemberBadgeAvatar(
                            initials = member.initials,
                            badgeColor = member.badgeColor,
                            size = 40.dp
                        )

                        Spacer(modifier = Modifier.width(12.dp))

                        Text(
                            text = member.name,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = DelilkaPalette.TextPrimary,
                            modifier = Modifier.weight(1f)
                        )

                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(if (checked) DelilkaPalette.Primary else DelilkaPalette.Border),
                            contentAlignment = Alignment.Center
                        ) {
                            if (checked) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Выбран",
                                    tint = DelilkaPalette.Surface,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = {
                    onSubmitExpense(
                        title,
                        amountMinor,
                        paidByMemberId,
                        selectedMemberIds.toList()
                    )
                },
                enabled = canSubmit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(27.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = DelilkaPalette.Primary,
                    contentColor = DelilkaPalette.Surface,
                    disabledContainerColor = DelilkaPalette.Primary.copy(alpha = 0.45f),
                    disabledContentColor = DelilkaPalette.Surface.copy(alpha = 0.8f)
                ),
                contentPadding = PaddingValues(horizontal = 24.dp)
            ) {
                Text(
                    text = "Добавить трату",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.5.sp,
        color = DelilkaPalette.TextSecondary
    )
}

private fun parseRublesToMinor(input: String): Long {
    val normalized = input.replace(',', '.').trim()
    val value = normalized.toDoubleOrNull() ?: return 0L
    if (value <= 0.0) return 0L
    return round(value * 100).toLong()
}

private fun formatRublesWhole(minor: Long): String {
    val rubles = minor / 100
    val kopeks = minor % 100
    return if (kopeks == 0L) "$rubles ₽" else "$rubles,${kopeks.toString().padStart(2, '0')} ₽"
}