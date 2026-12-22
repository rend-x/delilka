package com.example.delilka.ui.groups

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.delilka.component.AppBottomBar
import com.example.delilka.component.MainTab
import com.example.delilka.domain.GroupMemberUi
import kotlin.math.abs

data class PaymentDetailsUi(
    val recipientName: String,
    val bankName: String,
    val phoneNumber: String
)

enum class MemberProfileMode {
    YOU_OWE,
    OWED_TO_YOU,
    SETTLED
}

@Composable
fun GroupMemberProfileScreen(
    member: GroupMemberUi,
    username: String,
    balanceMinor: Long,
    paymentDetails: PaymentDetailsUi?,
    isCurrentUserOwner: Boolean = false,
    isMemberAddedByAdmin: Boolean = false,
    onBackClick: () -> Unit,
    onRemoveMemberClick: (String) -> Unit,
    onSbpTransferClick: () -> Unit,
    onMarkPaidClick: () -> Unit,
    onConfirmOrCloseDebtByAdminClick: () -> Unit,
    onRemindClick: () -> Unit,
    onEditDetailsClick: () -> Unit,
    onGroupsTabClick: () -> Unit,
    onProfileTabClick: () -> Unit = {},
    onHistoryTabClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showDeleteDialog by remember { mutableStateOf(false) }

    val mode = when {
        balanceMinor < 0L -> MemberProfileMode.YOU_OWE
        balanceMinor > 0L -> MemberProfileMode.OWED_TO_YOU
        else -> MemberProfileMode.SETTLED
    }

    val canAdminCloseDebt = isCurrentUserOwner && isMemberAddedByAdmin && balanceMinor != 0L
    val showDeleteButton = isCurrentUserOwner && !member.isCurrentUser

    val bannerBg = when (mode) {
        MemberProfileMode.YOU_OWE -> DelilkaPalette.DebtBackground
        MemberProfileMode.OWED_TO_YOU -> DelilkaPalette.CreditBackground
        MemberProfileMode.SETTLED -> DelilkaPalette.PrimaryLight
    }
    val bannerTextColor = when (mode) {
        MemberProfileMode.YOU_OWE -> DelilkaPalette.DebtText
        MemberProfileMode.OWED_TO_YOU -> DelilkaPalette.CreditText
        MemberProfileMode.SETTLED -> DelilkaPalette.TextSecondary
    }
    val bannerLabel = when (mode) {
        MemberProfileMode.YOU_OWE -> "Ты должен"
        MemberProfileMode.OWED_TO_YOU -> "Тебе должны"
        MemberProfileMode.SETTLED -> "Долгов нет"
    }

    val detailsTitle = when (mode) {
        MemberProfileMode.YOU_OWE -> "Реквизиты"
        MemberProfileMode.OWED_TO_YOU, MemberProfileMode.SETTLED -> "Мои реквизиты"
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
                        .padding(horizontal = 4.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Назад",
                            tint = DelilkaPalette.TextPrimary
                        )
                    }
                    Text(
                        text = "На главный экран",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = DelilkaPalette.TextPrimary
                    )
                }
            }
        },
        bottomBar = {
            AppBottomBar(
                selectedTab = MainTab.Groups,
                onTabSelected = { tab ->
                    when (tab) {
                        MainTab.Groups -> onGroupsTabClick()
                        MainTab.History -> onHistoryTabClick()
                        MainTab.Profile -> onProfileTabClick()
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
                .padding(horizontal = 16.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            MemberBadgeAvatar(
                initials = member.initials,
                badgeColor = member.badgeColor,
                size = 68.dp
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = member.name,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
                color = DelilkaPalette.TextPrimary
            )
            Text(
                text = username,
                fontSize = 13.sp,
                color = DelilkaPalette.TextSecondary
            )

            Spacer(modifier = Modifier.height(14.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = bannerBg
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 14.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = bannerLabel,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = bannerTextColor
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = formatRublesWhole(abs(balanceMinor)),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = bannerTextColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = detailsTitle,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = DelilkaPalette.TextPrimary
                )

                if (showDeleteButton) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = DelilkaPalette.Surface,
                        border = BorderStroke(1.dp, DelilkaPalette.Border),
                        modifier = Modifier.clickable { showDeleteDialog = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PersonRemove,
                                contentDescription = null,
                                tint = DelilkaPalette.DebtText,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Удалить участника",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = DelilkaPalette.DebtText
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(
                        elevation = 6.dp,
                        shape = RoundedCornerShape(20.dp),
                        ambientColor = DelilkaPalette.Primary.copy(alpha = 0.08f),
                        spotColor = DelilkaPalette.Primary.copy(alpha = 0.08f)
                    ),
                shape = RoundedCornerShape(20.dp),
                color = DelilkaPalette.Surface
            ) {
                if (paymentDetails == null) {
                    Text(
                        text = "Реквизиты не указаны",
                        fontSize = 14.sp,
                        color = DelilkaPalette.TextSecondary,
                        modifier = Modifier.padding(18.dp)
                    )
                } else {
                    Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
                        Text("Получатель", fontSize = 12.sp, color = DelilkaPalette.TextSecondary)
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(paymentDetails.recipientName, fontSize = 16.sp, color = DelilkaPalette.TextPrimary)

                        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = DelilkaPalette.Divider)

                        Text("Банк", fontSize = 12.sp, color = DelilkaPalette.TextSecondary)
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(paymentDetails.bankName, fontSize = 16.sp, color = DelilkaPalette.TextPrimary)

                        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = DelilkaPalette.Divider)

                        Text("Номер телефона", fontSize = 12.sp, color = DelilkaPalette.TextSecondary)
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(paymentDetails.phoneNumber, fontSize = 16.sp, color = DelilkaPalette.TextPrimary)
                            if (mode == MemberProfileMode.YOU_OWE) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentCopy,
                                    contentDescription = "Скопировать номер",
                                    tint = DelilkaPalette.Primary,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clickable {
                                            val clipboard =
                                                context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            clipboard.setPrimaryClip(
                                                ClipData.newPlainText("Номер телефона", paymentDetails.phoneNumber)
                                            )
                                            Toast.makeText(context, "Номер скопирован", Toast.LENGTH_SHORT).show()
                                        }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            when (mode) {
                MemberProfileMode.YOU_OWE -> {
                    Button(
                        onClick = onSbpTransferClick,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DelilkaPalette.Primary,
                            contentColor = DelilkaPalette.Surface
                        ),
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Text("Перевести по СБП", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = {
                            if (canAdminCloseDebt) {
                                onConfirmOrCloseDebtByAdminClick()
                            } else {
                                onMarkPaidClick()
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, DelilkaPalette.Primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Text(
                            text = if (canAdminCloseDebt) "Закрыть долг (админ)" else "Отметить оплату",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = DelilkaPalette.Primary
                        )
                    }
                }

                MemberProfileMode.OWED_TO_YOU -> {
                    Button(
                        onClick = onMarkPaidClick,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DelilkaPalette.Primary,
                            contentColor = DelilkaPalette.Surface
                        ),
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Text("Подтвердить оплату", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    }

                    if (canAdminCloseDebt) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = onConfirmOrCloseDebtByAdminClick,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DelilkaPalette.CreditText,
                                contentColor = DelilkaPalette.Surface
                            ),
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                        ) {
                            Text("Закрыть долг", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = onEditDetailsClick,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, DelilkaPalette.Primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Text(
                            text = "Изменить реквизиты",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = DelilkaPalette.Primary
                        )
                    }
                }

                MemberProfileMode.SETTLED -> {
                    OutlinedButton(
                        onClick = onEditDetailsClick,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, DelilkaPalette.Primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Text(
                            text = "Изменить реквизиты",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = DelilkaPalette.Primary
                        )
                    }
                }
            }
        }

        if (showDeleteDialog) {
            AlertDialog(
                onDismissRequest = { showDeleteDialog = false },
                title = { Text("Удалить участника?") },
                text = {
                    Text(
                        text = if (balanceMinor != 0L) {
                            "Удалить «${member.name}» и перераспределить его долги между остальными участниками на сервере?"
                        } else {
                            "Удалить «${member.name}» из группы?"
                        }
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showDeleteDialog = false
                            onRemoveMemberClick(member.id)
                        }
                    ) {
                        Text("Удалить", color = DelilkaPalette.DebtText)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteDialog = false }) {
                        Text("Отмена")
                    }
                }
            )
        }
    }
}

private fun formatRublesWhole(minor: Long): String {
    val safeMinor = abs(minor)
    val rubles = safeMinor / 100
    val kopeks = safeMinor % 100
    return if (kopeks == 0L) "$rubles ₽" else "$rubles,${kopeks.toString().padStart(2, '0')} ₽"
}

@Preview(showBackground = true)
@Composable
private fun GroupMemberProfileYouOwePreview() {
    GroupMemberProfileScreen(
        member = GroupMemberUi(
            id = "m-2",
            name = "Саша",
            initials = "С",
            badgeColor = DelilkaPalette.AvatarPinkBg
        ),
        username = "@nagibator3000",
        balanceMinor = -46000L,
        paymentDetails = PaymentDetailsUi(
            recipientName = "Александр А. А.",
            bankName = "ФантикБанк",
            phoneNumber = "8 900 123 45 67"
        ),
        isCurrentUserOwner = true,
        isMemberAddedByAdmin = false,
        onBackClick = {},
        onRemoveMemberClick = {},
        onSbpTransferClick = {},
        onMarkPaidClick = {},
        onConfirmOrCloseDebtByAdminClick = {},
        onRemindClick = {},
        onEditDetailsClick = {},
        onGroupsTabClick = {}
    )
}