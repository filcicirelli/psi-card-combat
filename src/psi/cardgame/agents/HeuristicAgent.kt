/*
 * =================================================================================================
 *  HeuristicAgent.kt  -  the default AI: 8 rules by priority                Presented by: Oskar
 * =================================================================================================
 *  WHAT IT IS
 *    A rule-based agent, the "Normal" level of the game. Every time it has to act it reads the
 *    game state again and checks a fixed list of rules, from the most urgent to the least urgent.
 *    The FIRST rule that applies decides the action. It plays ONE card per call: after each card
 *    the engine asks again, and the agent re-plans with the new coins and the new hand.
 *    Inside a rule the choice of the cards is exact: all the combinations are tried
 *    (bestCombination in AgentTools.kt). The full explanation is in the wiki, page "Agent logic".
 *
 *  THE 8 RULES
 *    1. LETHAL    the attack cards we can pay for kill the opponent now -> attack
 *    2. SURVIVE   estimate the opponent's damage on its next turn (the "threat"). If it would leave
 *                 us below 10 HP, play the cheapest shield/heal cards that cover the gap, or
 *                 refresh to find some
 *    3. SAVE      the hand has a strong attack card (35+ damage) that we cannot pay for now but
 *                 can within 2 turns -> keep the coins for it. This rule plays no card: it only
 *                 lowers the coins that rules 4-6 may spend (the "budget")
 *    4. ATTACK    spend the budget on the attack cards with the most total damage
 *    5. FORTIFY   with the budget left, raise the shield up to the threat
 *    6. HEAL      with the budget left, a heal card that wastes no healing
 *    7. REFRESH   nothing useful in the hand and nothing worth keeping -> pay 3 coins to redraw
 *    8. END TURN  (the coins not spent are kept for the next turn)
 *
 *  PARAMETERS  (tuned with thousands of simulated games)
 *    threatPerCoin   4.5   damage per enemy coin we expect (attack cards give 3.3 to 4.7)
 *    safetyMargin     10   HP we want to keep after the opponent's expected attack
 *    minSaveDamage    35   only attack cards with at least this damage are worth saving for
 *    maxSaveTurns      2   how many turns we accept to wait for a saved card
 *
 *  FUNCTIONS
 *    chooseAction(view)        checks the 8 rules in order (it reads like the list above)
 *    tryLethal, trySurvive, tryAttack, tryFortify, tryHeal, tryRefresh
 *                              one function per rule: each returns an Action, or null when its
 *                              rule does not apply
 *    cardWorthSavingFor(view)  rule 3: position of the card to save for, or null
 *    coinsWeMaySpend(view, savedCard)   rule 3: the budget for rules 4-6
 *
 *  VARIABLES (inside chooseAction)
 *    threat      damage the opponent could deal next turn = (its coins + 10) x 4.5
 *    inDanger    true if after that attack we would have less than 10 HP
 *    savedCard   position of the card we are saving coins for (null = none)
 *    budget      coins that rules 4-6 may spend now
 *    note        " (saving coins for the ...)", added to the reasons when saving
 * =================================================================================================
 */
package psi.cardgame.agents

import psi.cardgame.engine.Action
import psi.cardgame.engine.CardType
import psi.cardgame.engine.GameConfig
import psi.cardgame.engine.GameView

class HeuristicAgent : Agent("Heuristic") {
    private val threatPerCoin = 4.5
    private val safetyMargin = 10
    private val minSaveDamage = 35
    private val maxSaveTurns = 2

    override fun chooseAction(view: GameView): Action {
        // Rule 1 - LETHAL
        val lethal = tryLethal(view)
        if (lethal != null) return lethal

        // Rule 2 - SURVIVE
        val threat = expectedThreat(view, threatPerCoin)
        val inDanger = hpAfterAttack(view, threat) < safetyMargin
        if (inDanger) {
            val survive = trySurvive(view, threat)
            if (survive != null) return survive
        }

        // Rule 3 - SAVE: no card is played, it decides how many coins the next rules may spend
        val savedCard = if (inDanger) null else cardWorthSavingFor(view)
        val budget = coinsWeMaySpend(view, savedCard)
        val note = if (savedCard == null) "" else " (saving coins for the ${view.myHand[savedCard].name})"

        // Rules 4 to 7
        val attack = tryAttack(view, budget, savedCard, note)
        if (attack != null) return attack

        val fortify = tryFortify(view, budget, threat, note)
        if (fortify != null) return fortify

        val heal = tryHeal(view, budget)
        if (heal != null) return heal

        val refresh = tryRefresh(view, savedCard)
        if (refresh != null) return refresh

        // Rule 8 - END TURN
        if (savedCard != null) return endTurn("SAVE: keeping the coins for the ${view.myHand[savedCard].name}")
        return endTurn()
    }

    /** Rule 1 - LETHAL: our strongest affordable attack deals at least the opponent's shield + HP. */
    private fun tryLethal(view: GameView): Action? {
        val hand = view.myHand
        val attack = strongestAttack(hand, positionsOfType(hand, CardType.ATTACK), view.myCoins)
        if (!isLethal(view, attack)) return null
        return play(view, attack, "LETHAL: this attack kills the opponent")
    }

    /**
     * Rule 2 - SURVIVE: we are in danger. Play the cheapest shield/heal cards that bring our
     * projected HP back up to the safety margin; if the hand has none, refresh to find some.
     */
    private fun trySurvive(view: GameView, threat: Int): Action? {
        val hand = view.myHand
        val shieldRoom = shieldRoom(view)
        val healRoom = missingHp(view)
        if (shieldRoom + healRoom <= 0) return null              // shield and HP are already full
        val missingProtection = safetyMargin - hpAfterAttack(view, threat)

        // Score of a plan = the protection it really adds, counted only up to what is missing.
        // So every plan that covers the gap gets the same score, and the cheapest one wins.
        val defensiveCards = positionsOfType(hand, CardType.SHIELD) + positionsOfType(hand, CardType.HEAL)
        val defense = bestCombination(hand, defensiveCards, view.myCoins) { cards ->
            val shield = minOf(shieldRoom, pointsOfType(cards, CardType.SHIELD))
            val heal = minOf(healRoom, pointsOfType(cards, CardType.HEAL))
            minOf(missingProtection, shield + heal)
        }
        if (defense.isNotEmpty()) {
            return play(view, defense, "SURVIVE: the opponent could deal $threat damage next turn, $missingProtection more protection needed")
        }
        if (canRefreshAndKeep(view, CardType.SHIELD.cheapestCost)) {
            return refresh("SURVIVE: no shield or heal card, looking for one")
        }
        return null
    }

    /**
     * Rule 3 - SAVE: a strong attack card that we cannot pay for now but can within [maxSaveTurns]
     * turns of income. If there are several, the one with the most damage. Null if there is none.
     */
    private fun cardWorthSavingFor(view: GameView): Int? {
        val hand = view.myHand
        var best: Int? = null
        for (position in positionsOfType(hand, CardType.ATTACK)) {
            val card = hand[position]
            val tooExpensiveNow = card.cost > view.myCoins
            val strongEnough = card.value >= minSaveDamage
            val affordableSoon = turnsToAfford(card.cost, view.myCoins) <= maxSaveTurns
            if (tooExpensiveNow && strongEnough && affordableSoon) {
                if (best == null || card.value > hand[best].value) best = position
            }
        }
        return best
    }

    /**
     * Rule 3 - the budget. Without a saved card: all our coins. With a saved card: only the coins we
     * will not need to buy it once the income arrives.
     * Example: 9 coins and a saved card of 18. After one turn we will have 9 + 10 = 19 coins,
     * so we may spend 19 - 18 = 1 coin now.
     */
    private fun coinsWeMaySpend(view: GameView, savedCard: Int?): Int {
        if (savedCard == null) return view.myCoins
        val cost = view.myHand[savedCard].cost
        val turns = turnsToAfford(cost, view.myCoins)
        val coinsWhenAffordable = view.myCoins + turns * GameConfig.INCOME
        return minOf(view.myCoins, coinsWhenAffordable - cost)
    }

    /** Rule 4 - ATTACK: the attack cards with the most damage within the budget (not the saved card). */
    private fun tryAttack(view: GameView, budget: Int, savedCard: Int?, note: String): Action? {
        val hand = view.myHand
        val attacks = positionsOfType(hand, CardType.ATTACK).filter { position -> position != savedCard }
        val plan = strongestAttack(hand, attacks, budget)
        if (plan.isEmpty()) return null
        return play(view, plan, "ATTACK: the most damage possible with $budget coins$note")
    }

    /** Rule 5 - FORTIFY: raise the shield up to the threat (never above the maximum shield). */
    private fun tryFortify(view: GameView, budget: Int, threat: Int, note: String): Action? {
        val shieldGoal = minOf(GameConfig.MAX_SHIELD, threat)
        if (view.myShield >= shieldGoal) return null
        val missingShield = shieldGoal - view.myShield
        val hand = view.myHand
        val plan = bestCombination(hand, positionsOfType(hand, CardType.SHIELD), budget) { cards ->
            minOf(missingShield, pointsOf(cards))
        }
        if (plan.isEmpty()) return null
        return play(view, plan, "FORTIFY: shield up to $shieldGoal, the opponent could deal $threat damage next turn$note")
    }

    /** Rule 6 - HEAL: the heal card with the most healing that fits the budget and heals at most the missing HP. */
    private fun tryHeal(view: GameView, budget: Int): Action? {
        val hand = view.myHand
        var best: Int? = null
        for (position in positionsOfType(hand, CardType.HEAL)) {
            val card = hand[position]
            val usable = card.cost <= budget && card.value <= missingHp(view)
            if (usable && (best == null || card.value > hand[best].value)) best = position
        }
        if (best == null) return null
        return play(view, listOf(best), "HEAL: spare coins, no healing wasted")
    }

    /** Rule 7 - REFRESH: nothing above was useful. Redraw, unless we are keeping a card we save for. */
    private fun tryRefresh(view: GameView, savedCard: Int?): Action? {
        if (savedCard != null) return null                       // a refresh would throw it away
        if (!canRefreshAndKeep(view, CardType.ATTACK.cheapestCost)) return null
        return refresh("REFRESH: nothing useful in hand")
    }
}
