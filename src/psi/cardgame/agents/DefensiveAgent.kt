/*
 * =================================================================================================
 *  DefensiveAgent.kt  -  DEFENSIVE strategy ("turtle"): protect the HP first  Presented by: Filippo
 * =================================================================================================
 *  It expects the worst case: the opponent spends all its coins on the best attack cards
 *  (4.7 damage per coin). It keeps its shield above that threat, heals, and attacks only with the
 *  coins left. It wins by outlasting: after 50 rounds the player with more HP wins.
 *  Rules, in order (the first one that applies decides):
 *
 *    1. LETHAL    our attack cards can kill the opponent now -> attack
 *    2. SHIELD    raise the shield to threat + 10 (at most 100)
 *    3. HEAL      heal the missing HP, without wasting healing
 *    4. REFRESH   shield still too low and no shield card -> look for one
 *    5. ATTACK    with the coins left
 *    6. REFRESH   defense done and no attack card -> look for attack cards
 *    7. END TURN
 * =================================================================================================
 */
package psi.cardgame.agents

import psi.cardgame.engine.Action
import psi.cardgame.engine.CardType
import psi.cardgame.engine.GameConfig
import psi.cardgame.engine.GameView

class DefensiveAgent : Agent("Defensive") {
    private val threatPerCoin = 4.7      // worst case: the best attack card gives 4.7 damage per coin
    private val shieldMargin = 10        // extra shield above the expected threat

    override fun chooseAction(view: GameView): Action {
        val hand = view.myHand
        val attacks = positionsOfType(hand, CardType.ATTACK)       // positions of the cards of each type
        val shields = positionsOfType(hand, CardType.SHIELD)
        val heals = positionsOfType(hand, CardType.HEAL)

        // Rule 1: LETHAL
        val attack = strongestAttack(hand, attacks, view.myCoins)
        if (isLethal(view, attack)) return play(view, attack, "LETHAL: this attack kills the opponent")

        // Rule 2: SHIELD up to the worst-case threat + margin.
        // Only the points that fill the gap count, so the cheapest plan that covers it wins.
        val threat = expectedThreat(view, threatPerCoin)                         // the opponent's possible damage
        val shieldGoal = minOf(GameConfig.MAX_SHIELD, threat + shieldMargin)     // the shield we want
        val missingShield = shieldGoal - view.myShield                           // what is missing to reach it
        if (missingShield > 0) {
            val plan = bestCombination(hand, shields, view.myCoins) { cards ->
                minOf(missingShield, pointsOf(cards))
            }
            if (plan.isNotEmpty()) {
                return play(view, plan, "SHIELD: up to $shieldGoal, the opponent could deal $threat damage next turn")
            }
        }

        // Rule 3: HEAL the missing HP. A plan that would heal more than is missing scores 0.
        val missing = missingHp(view)
        if (missing > 0) {
            val plan = bestCombination(hand, heals, view.myCoins) { cards ->
                val healing = pointsOf(cards)
                if (healing <= missing) healing else 0
            }
            if (plan.isNotEmpty()) return play(view, plan, "HEAL: $missing HP missing")
        }

        // Rule 4: REFRESH to find a shield card
        if (missingShield > 0 && shields.isEmpty() && canRefreshAndKeep(view, CardType.SHIELD.cheapestCost)) {
            return refresh("REFRESH: shield too low and no shield card")
        }

        // Rule 5: ATTACK with the coins left
        if (attack.isNotEmpty()) return play(view, attack, "ATTACK: defense done, attacking with the coins left")

        // Rule 6: REFRESH to find attack cards (without it, a hand of useless cards blocked the agent:
        // a bug found with the bot vs bot simulations)
        if (attacks.isEmpty() && canRefreshAndKeep(view, CardType.ATTACK.cheapestCost)) {
            return refresh("REFRESH: defense done, looking for attack cards")
        }

        // Rule 7
        return endTurn()
    }
}
