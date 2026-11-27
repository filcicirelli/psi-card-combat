/*
 * =================================================================================================
 *  AgentTools.kt  -  helper functions shared by the AI agents               Presented by: Oskar
 * =================================================================================================
 *  WHAT IT IS
 *    The building blocks the agents use to read the game and to choose cards.
 *    Two words are used everywhere:
 *      position   the index of a card in the hand (0 = first card)
 *      plan       a list of positions = a group of cards to play, e.g. [0, 2] = 1st and 3rd card
 *
 *  READING THE HAND
 *    positionsOfType(hand, type)   positions of the cards of one type:
 *                                  hand [Attack, Shield, Attack] and ATTACK -> [0, 2]
 *    totalCost(hand, plan)         coins needed to play all the cards of the plan
 *    totalValue(hand, plan)        sum of their values (damage, shield points or HP)
 *    pointsOf(cards)               sum of the values of a list of cards
 *    pointsOfType(cards, type)     the same, counting only the cards of one type
 *    strongestCard(hand, plan)     position of the card of the plan with the highest value
 *
 *  CHOOSING CARDS  (the key algorithm of the AI)
 *    allCombinations(positions)    every subset of the positions; with 4 cards 2^4 = 16 subsets
 *    bestCombination(hand, candidates, budget, score)
 *                                  tries EVERY subset that costs at most `budget` coins and returns
 *                                  the one with the highest score (on a tie, the cheaper one).
 *                                  `score` is a function chosen by the caller, so the same search
 *                                  works for attacks (score = damage), shields, heals, ...
 *                                  It is a tiny "knapsack problem": with at most 4 cards in hand
 *                                  there are only 16 subsets, so trying all of them is instant and
 *                                  always gives the best answer (an exhaustive search).
 *    strongestAttack(hand, attacks, budget)   the attack cards with the most damage we can pay
 *
 *  READING THE GAME STATE
 *    expectedThreat(view, damagePerCoin)   damage the opponent could deal on its next turn:
 *                                  (its coins + 10 of income) x damagePerCoin. Its coins are public!
 *    hpAfterAttack(view, damage)   our HP after an attack (the shield absorbs damage first)
 *    damageToKill(view)            damage needed to knock the opponent out = its shield + its HP
 *    isLethal(view, plan)          true if the attack plan knocks the opponent out now
 *    shieldRoom(view)              shield points we can still gain before the maximum (100)
 *    missingHp(view)               HP we can still heal before the maximum (100)
 *    turnsToAfford(cost, coins)    turns of income to wait before we can pay `cost` coins
 *    canRefreshAndKeep(view, n)    a refresh is allowed now AND leaves at least n coins to play
 *
 *  KOTLIN NOTE
 *    `score: (List<Card>) -> Int` is a parameter that is itself a function. The caller writes it
 *    between braces: bestCombination(hand, attacks, coins) { cards -> pointsOf(cards) }
 * =================================================================================================
 */
package psi.cardgame.agents

import psi.cardgame.engine.Card
import psi.cardgame.engine.CardType
import psi.cardgame.engine.GameConfig
import psi.cardgame.engine.GameView
import kotlin.math.roundToInt

// ---- Reading the hand ---------------------------------------------------------------------------

fun positionsOfType(hand: List<Card>, type: CardType): List<Int> {
    val positions = mutableListOf<Int>()
    for (i in hand.indices) {
        if (hand[i].type == type) positions.add(i)
    }
    return positions
}

fun totalCost(hand: List<Card>, plan: List<Int>): Int {
    var sum = 0
    for (position in plan) sum += hand[position].cost
    return sum
}

fun totalValue(hand: List<Card>, plan: List<Int>): Int {
    var sum = 0
    for (position in plan) sum += hand[position].value
    return sum
}

fun pointsOf(cards: List<Card>): Int {
    var sum = 0
    for (card in cards) sum += card.value
    return sum
}

fun pointsOfType(cards: List<Card>, type: CardType): Int {
    var sum = 0
    for (card in cards) {
        if (card.type == type) sum += card.value
    }
    return sum
}

fun strongestCard(hand: List<Card>, plan: List<Int>): Int {
    var strongest = plan[0]
    for (position in plan) {
        if (hand[position].value > hand[strongest].value) strongest = position
    }
    return strongest
}

// ---- Choosing cards -----------------------------------------------------------------------------

/**
 * Built step by step: for each new card, every combination found so far is copied once with the
 * new card added. Example: positions [0, 1] give [], [0], [1], [0, 1].
 */
fun allCombinations(positions: List<Int>): List<List<Int>> {
    var combinations: List<List<Int>> = listOf(emptyList())
    for (position in positions) {
        val withThisCard = combinations.map { combination -> combination + position }
        combinations = combinations + withThisCard
    }
    return combinations
}

/** Returns an empty plan when no combination has a score above 0. */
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

fun strongestAttack(hand: List<Card>, attackPositions: List<Int>, budget: Int): List<Int> =
    bestCombination(hand, attackPositions, budget) { cards -> pointsOf(cards) }

// ---- Reading the game state ---------------------------------------------------------------------

/**
 * On its next turn the opponent will have its coins plus the income, and attack cards give 3.3 to
 * 4.7 damage per coin. Example: 6 coins and damagePerCoin 4.5 give (6 + 10) x 4.5 = 72.
 */
fun expectedThreat(view: GameView, damagePerCoin: Double): Int =
    ((view.oppCoins + GameConfig.INCOME) * damagePerCoin).roundToInt()

fun hpAfterAttack(view: GameView, damage: Int): Int = view.myHp - maxOf(0, damage - view.myShield)

fun damageToKill(view: GameView): Int = view.oppShield + view.oppHp

fun isLethal(view: GameView, attackPlan: List<Int>): Boolean =
    attackPlan.isNotEmpty() && totalValue(view.myHand, attackPlan) >= damageToKill(view)

fun shieldRoom(view: GameView): Int = GameConfig.MAX_SHIELD - view.myShield

fun missingHp(view: GameView): Int = GameConfig.MAX_HP - view.myHp

/** Example: a card of 18 coins with 9 coins in hand: 1 turn (9 + 10 = 19 coins). */
fun turnsToAfford(cost: Int, coins: Int): Int {
    if (cost <= coins) return 0
    val missingCoins = cost - coins
    return (missingCoins + GameConfig.INCOME - 1) / GameConfig.INCOME     // division rounded up
}

fun canRefreshAndKeep(view: GameView, coinsToKeep: Int): Boolean =
    view.canRefresh && view.myCoins - GameConfig.REFRESH_COST >= coinsToKeep
