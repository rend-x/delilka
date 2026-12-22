package com.example.delilka.data.remote

/**
 * Долги считаются отдельно по каждой паре «я — участник» и не переносятся на третьих лиц.
 * Положительный баланс: участник должен мне. Отрицательный: я должен участнику.
 */
object PairwiseDebtCalculator {

    data class Part(val memberId: String, val amountMinor: Long)

    data class Expense(val contributions: List<Part>, val shares: List<Part>)

    data class Repayment(val senderId: String, val recipientId: String, val amountMinor: Long)

    fun balancesRelativeTo(
        myId: String,
        expenses: List<Expense>,
        repayments: List<Repayment> = emptyList()
    ): Map<String, Long> {
        val balances = mutableMapOf<String, Long>()

        fun add(memberId: String, delta: Long) {
            balances[memberId] = (balances[memberId] ?: 0L) + delta
        }

        for (expense in expenses) {
            // Сальдо участников внутри одной траты: внёс минус своя доля
            val net = sortedMapOf<String, Long>()
            expense.contributions.forEach { net[it.memberId] = (net[it.memberId] ?: 0L) + it.amountMinor }
            expense.shares.forEach { net[it.memberId] = (net[it.memberId] ?: 0L) - it.amountMinor }

            // Должники этой траты платят тем, кто за неё переплатил
            val creditors = net.filterValues { it > 0L }.map { Part(it.key, it.value) }.toMutableList()
            var index = 0
            for ((debtorId, value) in net) {
                var debt = -value
                while (debt > 0L && index < creditors.size) {
                    val creditor = creditors[index]
                    val transfer = minOf(debt, creditor.amountMinor)
                    if (creditor.memberId == myId) add(debtorId, transfer)
                    if (debtorId == myId) add(creditor.memberId, -transfer)
                    debt -= transfer
                    creditors[index] = creditor.copy(amountMinor = creditor.amountMinor - transfer)
                    if (creditors[index].amountMinor == 0L) index++
                }
            }
        }

        for (repayment in repayments) {
            if (repayment.senderId == myId) add(repayment.recipientId, repayment.amountMinor)
            if (repayment.recipientId == myId) add(repayment.senderId, -repayment.amountMinor)
        }

        return balances
    }
}