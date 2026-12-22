package com.example.delilka.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.delilka.component.AppBottomBar
import com.example.delilka.component.MainTab
import com.example.delilka.ui.groups.DelilkaPalette

@Composable
fun ProfileScreen(
    name: String,
    phoneOrHandle: String,
    sbpPhone: String = "+7 900 123-45-67",
    cardMasked: String = "•••• •••• •••• 4412",
    cardCopyValue: String = cardMasked,
    initials: String = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?",
    onLogoutClick: () -> Unit,
    onGroupsTabClick: () -> Unit,
    onHistoryTabClick: () -> Unit = {},
    onEditSbpClick: () -> Unit = {},
    onEditCardClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    fun copyValue(label: String, value: String, toastText: String) {
        if (value.isBlank()) return
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, value))
        Toast.makeText(context, toastText, Toast.LENGTH_SHORT).show()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = DelilkaPalette.Background,
        topBar = {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = DelilkaPalette.Surface,
                shadowElevation = 1.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Профиль",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = DelilkaPalette.TextPrimary
                    )
                    IconButton(onClick = onLogoutClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Logout,
                            contentDescription = "Выйти из аккаунта",
                            tint = DelilkaPalette.DebtText
                        )
                    }
                }
            }
        },
        bottomBar = {
            AppBottomBar(
                selectedTab = MainTab.Profile,
                onTabSelected = { tab ->
                    when (tab) {
                        MainTab.Groups -> onGroupsTabClick()
                        MainTab.History -> onHistoryTabClick()
                        MainTab.Profile -> Unit
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(DelilkaPalette.Primary),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initials,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = DelilkaPalette.Surface
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = name,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                color = DelilkaPalette.TextPrimary
            )

            if (phoneOrHandle.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = phoneOrHandle,
                    fontSize = 14.sp,
                    color = DelilkaPalette.TextSecondary
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(
                        elevation = 8.dp,
                        shape = RoundedCornerShape(24.dp),
                        ambientColor = DelilkaPalette.Primary.copy(alpha = 0.08f),
                        spotColor = DelilkaPalette.Primary.copy(alpha = 0.08f)
                    ),
                shape = RoundedCornerShape(24.dp),
                color = DelilkaPalette.Surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Реквизиты для переводов",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = DelilkaPalette.TextPrimary
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Box(
                        modifier = Modifier
                            .size(164.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .border(
                                border = BorderStroke(1.dp, DelilkaPalette.Border),
                                shape = RoundedCornerShape(16.dp)
                            )
                            .background(DelilkaPalette.Surface),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.QrCode2,
                            contentDescription = "QR-код для перевода",
                            tint = DelilkaPalette.TextPrimary,
                            modifier = Modifier.size(136.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Отсканируйте, чтобы перевести мне деньги",
                        fontSize = 12.sp,
                        color = DelilkaPalette.TextSecondary
                    )

                    Spacer(modifier = Modifier.height(20.dp))
                    HorizontalDivider(color = DelilkaPalette.Divider)

                    RequisiteRow(
                        label = "ТЕЛЕФОН (СБП)",
                        value = sbpPhone.ifBlank { "Не указан" },
                        onCopyClick = {
                            copyValue("sbp_phone", sbpPhone, "Номер СБП скопирован")
                        },
                        onEditClick = onEditSbpClick
                    )

                    HorizontalDivider(color = DelilkaPalette.Divider)

                    RequisiteRow(
                        label = "КАРТА",
                        value = cardMasked.ifBlank { "Не указана" },
                        onCopyClick = {
                            copyValue("card_number", cardCopyValue, "Номер карты скопирован")
                        },
                        onEditClick = onEditCardClick
                    )
                }
            }
        }
    }
}

@Composable
private fun RequisiteRow(
    label: String,
    value: String,
    onCopyClick: () -> Unit,
    onEditClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
        ) {
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.6.sp,
                color = DelilkaPalette.TextSecondary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = DelilkaPalette.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            IconButton(
                onClick = onEditClick,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = "Изменить $label",
                    tint = DelilkaPalette.TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = onCopyClick,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.ContentCopy,
                    contentDescription = "Скопировать $label",
                    tint = DelilkaPalette.Primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}