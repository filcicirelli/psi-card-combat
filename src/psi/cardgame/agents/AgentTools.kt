/*
 * =================================================================================================
 *  AgentTools.kt  -  helper functions shared by the AI agents                 Presented by: Filippo
 * =================================================================================================
 *  The building blocks the agents use to read the game and to choose cards. Two words:
 *    position   the index of a card in the hand (0 = first card)
 *    plan       a list of positions = a group of cards to play, e.g. [0, 2] = 1st and 3rd card
 *
 *  The key algorithm is bestCombination: it tries EVERY group of cards we can pay for and keeps
 *  the one with the best score. A hand has at most 4 cards, so there are only 2^4 = 16 groups:
 *  trying all of them is instant and always finds the best one (an exhaustive search of a tiny
 *  "knapsack problem").
 *
 *  Kotlin: `score: (List<Card>) -> Int` is a parameter that is itself a function. The caller
 *          writes it between braces: bestCombination(hand, attacks, coins) { cards -> pointsOf(cards) }
 * =================================================================================================
 */
package psi.cardgame.agents

import psi.cardgame.engine.Card
import psi.cardgame.engine.CardType
import psi.cardgame.engine.GameConfig
import psi.cardgame.engine.GameView
import kotlin.math.roundToInt

// ---- Reading the hand ---------------------------------------------------------------------------

/** Positions of the cards of one type: hand [Attack, Shield, Attack] and ATTACK -> [0, 2]. */
fun positionsOfType(hand: List<Card>, type: CardType): List<Int> {
    val positions = mutableListOf<Int>()
    for (i in hand.indices) {
        if (hand[i].type == type) positions.add(i)
    }
    return positions
}

/** Coins needed to play all the cards of the plan. */
fun totalCost(hand: List<Card>, plan: List<Int>): Int {
    var sum = 0
    for (position in plan) sum += hand[position].cost
    return sum
}

/** Sum of the values of the cards of the plan (damage, shield points or HP). */
fun totalValue(hand: List<Card>, plan: List<Int>): Int {
    var sum = 0
    for (position in plan) sum += hand[position].value
    return sum
}

/** Sum of the values of a list of cards. */
fun pointsOf(cards: List<Card>): Int {
    var sum = 0
    for (card in cards) sum += card.value
    return sum
}

/** The same, counting only the cards of one type. */
fun pointsOfType(cards: List<Card>, type: CardType): Int {
    var sum = 0
    for (card in cards) {
        if (card.type == type) sum += card.value
    }
    return sum
}

/** Position of the card of the plan with the highest value. */
fun strongestCard(hand: List<Card>, plan: List<Int>): Int {
    var strongest = plan[0]
    for (position in plan) {
        if (hand[position].value > hand[strongest].value) strongest = position
    }
    return strongest
}

// ---- Choosing cards -----------------------------------------------------------------------------

/**
 * Every subset of the positions (4 cards -> 16 subsets). For each new card, every combination found
 * so far is copied once with the new card added. Example: [0, 1] gives [], [0], [1], [0, 1].
 */
fun allCombinations(positions: List<Int>): List<List<Int>> {
    var combinations: List<List<Int>> = listOf(emptyList())
    for (position in positions) {
        val withThisCard = combinations.map { combination -> combination + position }
        combinations = combinations + withThisCard
    }
    return combinations
}

/**
 * The combination of [candidates] with the highest score that costs at most [budget] coins.
 * On a tie the cheaper one wins. An empty plan if no combination scores above 0.
 */
fun bestCombination(
    hand: List<Card>,
    candidates: List<Int>,
    budget: Int,
    score: (List<Card>) -> Int,
): List<Int> {
    var best: List<Int> = emptyList()
    var bestScore = 0
    var bestCost = Int.MAX_VALUE
    for (combination in allCombinations(candidates)) {
        if (combination.isEmpty()) continue
        val cost = totalCost(hand, combination)
        if (cost > budget) continue                          // we cannot pay for it
        val cards = combination.map { position -> hand[position] }
        val value = score(cards)
        val isBetter = value > bestScore
        val isAsGoodButCheaper = value == bestScore && value > 0 && cost < bestCost
        if (isBetter || isAsGoodButCheaper) {
            best = combination
            bestScore = value
            bestCost = cost
        }
    }
    return best
}

/** The attack cards with the most total damage that the budget can pay for. */
fun strongestAttack(hand: List<Card>, attackPositions: List<Int>, budget: Int): List<Int> =
    bestCombination(hand, attackPositions, budget) { cards -> pointsOf(cards) }

// ---- Reading the game state ---------------------------------------------------------------------

/**
 * The "threat": damage the opponent could deal on its next turn = (its coins + 10 of income) x
 * damagePerCoin. Its coins are public. Example: 6 coins and 4.5 give (6 + 10) x 4.5 = 72.
 */
fun expectedThreat(view: GameView, damagePerCoin: Double): Int =
    ((view.oppCoins + GameConfig.INCOME) * damagePerCoin).roundToInt()

/** Our HP after an attack of [damage]: the shield absorbs first. */
fun hpAfterAttack(view: GameView, damage: Int): Int = view.myHp - maxOf(0, damage - view.myShield)

/** Damage needed to knock the opponent out = its shield + its HP. */
fun damageToKill(view: GameView): Int = view.oppShield + view.oppHp

/** True if the attack plan knocks the opponent out now. */
fun isLethal(view: GameView, attackPlan: List<Int>): Boolean =
    attackPlan.isNotEmpty() && totalValue(view.myHand, attackPlan) >= damageToKill(view)

/** Shield points we can still gain before the maximum (100). */
fun shieldRoom(view: GameView): Int = GameConfig.MAX_SHIELD - view.myShield

/** HP we can still heal before the maximum (100). */
fun missingHp(view: GameView): Int = GameConfig.MAX_HP - view.myHp

/** Turns of income to wait before we can pay [cost]. Example: cost 18 with 9 coins -> 1 turn (9 + 10 = 19). */
fun turnsToAfford(cost: Int, coins: Int): Int {
    if (cost <= coins) return 0
    val missingCoins = cost - coins
    return (missingCoins + GameConfig.INCOME - 1) / GameConfig.INCOME     // division rounded up
}

/** True if a refresh is allowed now AND leaves at least [coinsToKeep] coins to play a new card. */
fun canRefreshAndKeep(view: GameView, coinsToKeep: Int): Boolean =
    view.canRefresh && view.myCoins - GameConfig.REFRESH_COST >= coinsToKeep
