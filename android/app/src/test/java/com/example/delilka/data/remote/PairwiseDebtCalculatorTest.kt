package com.example.delilka.data.remote

import com.example.delilka.data.remote.PairwiseDebtCalculator.Expense
import com.example.delilka.data.remote.PairwiseDebtCalculator.Part
import com.example.delilka.data.remote.PairwiseDebtCalculator.Repayment
import org.junit.Assert.assertEquals
import org.junit.Test

class PairwiseDebtCalculatorTest {

    // Суммы в копейках
    private fun expense(payer: String, amount: Long, vararg split: String) = Expense(
        contributions = listOf(Part(payer, amount)),
        shares = split.mapIndexed { i, id ->
            Part(id, amount / split.size + if (i < amount % split.size) 1L else 0L)
        }
    )

    private fun balances(vararg expenses: Expense, repayments: List<Repayment> = emptyList()) =
        PairwiseDebtCalculator.balancesRelativeTo("me", expenses.toList(), repayments)
            .filterValues { it != 0L }

    private val first = expense("me", 50_000, "me", "1")
    private val second = expense("2", 60_000, "me", "2", "3")
    private val third = expense("3", 100_000, "me", "1", "2", "3")

    @Test
    fun iPaidForTwo() {
        assertEquals(mapOf("1" to 25_000L), balances(first))
    }

    @Test
    fun unrelatedExpenseKeepsDebtOfMember1() {
        assertEquals(mapOf("1" to 25_000L, "2" to -20_000L), balances(first, second))
    }

    @Test
    fun fullScenario() {
        assertEquals(
            mapOf("1" to 25_000L, "2" to -20_000L, "3" to -25_000L),
            balances(first, second, third)
        )
    }

    @Test
    fun oppositeDebtsOfOnePairAreNetted() {
        assertEquals(
            mapOf("1" to 15_000L),
            balances(first, expense("1", 20_000, "me", "1"))
        )
    }

    @Test
    fun expenseWithoutMeChangesNothing() {
        assertEquals(emptyMap<String, Long>(), balances(expense("2", 30_000, "1", "3")))
    }

    @Test
    fun payerOutsideSplitIsOwedFullAmount() {
        assertEquals(
            mapOf("1" to 5_000L, "2" to 5_000L),
            balances(expense("me", 10_000, "1", "2"))
        )
    }

    @Test
    fun remainderKopecksAreNotLost() {
        assertEquals(
            mapOf("1" to 3_333L, "2" to 3_333L),
            balances(expense("me", 10_000, "me", "1", "2"))
        )
    }

    @Test
    fun severalPayers() {
        val shared = Expense(
            contributions = listOf(Part("me", 20_000), Part("1", 10_000)),
            shares = listOf(Part("me", 10_000), Part("1", 10_000), Part("2", 10_000))
        )
        assertEquals(mapOf("2" to 10_000L), balances(shared))
    }

    @Test
    fun repaymentToMeReducesDebt() {
        assertEquals(
            mapOf("1" to 15_000L),
            balances(first, repayments = listOf(Repayment("1", "me", 10_000)))
        )
    }

    @Test
    fun myRepaymentClosesMyDebt() {
        assertEquals(
            emptyMap<String, Long>(),
            balances(second, repayments = listOf(Repayment("me", "2", 20_000)))
        )
    }

    @Test
    fun repaymentBetweenOthersChangesNothing() {
        assertEquals(
            mapOf("1" to 25_000L),
            balances(first, repayments = listOf(Repayment("3", "2", 20_000)))
        )
    }
}