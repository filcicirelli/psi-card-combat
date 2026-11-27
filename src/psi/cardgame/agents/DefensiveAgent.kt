/*
 * =================================================================================================
 *  DefensiveAgent.kt  -  DEFENSIVE strategy ("turtle"): protect the HP first   Presented by: Oskar
 * =================================================================================================
 *  WHAT IT IS
 *    It expects the worst case: the opponent spends all its coins on the most efficient attack
 *    cards (4.7 damage per coin). It keeps its shield above that threat and heals, and attacks
 *    only with the coins defense does not need. It wins by outlasting the opponent: shields are
 *    the cheapest cards per point, and after 50 rounds the player with more HP wins.
 *
 *  PARAMETERS
 *    threatPerCoin   4.7   damage per enemy coin we expect (the best attack card: worst case)
 *    shieldMargin     10   extra shield points above the expected threat
 *
 *  RULES  (checked in this order; the first one that applies decides the action)
 *    1. LETHAL    the attack cards we can pay for knock the opponent out -> attack
 *    2. SHIELD    raise the shield to (threat + margin), at most 100
 *    3. HEAL      heal the missing HP, without wasting healing
 *    4. REFRESH   the shield is still too low and there is no shield card -> look for one
 *    5. ATTACK    with the coins left, the attack cards with the most damage
 *    6. REFRESH   defense done and no attack card -> look for attack cards
 *                 (without this rule a hand full of useless cards would block the agent:
 *                 a bug we found with the bot vs bot simulations)
 *    7. END TURN
 *
 *  VARIABLES (inside chooseAction)
 *    attacks, shields, heals   positions of the cards of each type in the hand
 *    threat         damage the opponent could deal next turn (see expectedThreat in AgentTools)
 *    shieldGoal     the shield we want: threat + margin, at most 100
 *    missingShield  shield points still missing to reach the goal
 * =================================================================================================
 */
package psi.cardgame.agents

import psi.cardgame.engine.Action
import psi.cardgame.engine.CardType
import psi.cardgame.engine.GameConfig
import psi.cardgame.engine.GameView

class DefensiveAgent : Agent("Defensive") {
    private val threatPerCoin = 4.7
    private val shieldMargin = 10

    override fun chooseAction(view: GameView): Action {
        val hand = view.myHand
        val attacks = positionsOfType(hand, CardType.ATTACK)
        val shields = positionsOfType(hand, CardType.SHIELD)
        val heals = positionsOfType(hand, CardType.HEAL)

        // Rule 1: LETHAL
        val attack = strongestAttack(hand, attacks, view.myCoins)
        if (isLethal(view, attack)) return play(view, attack, "LETHAL: this attack kills the opponent")

        // Rule 2: SHIELD up to the worst-case threat + margin.
        // Only the points that fill the gap count, so the cheapest plan that covers it wins.
        val threat = expectedThreat(view, threatPerCoin)
        val shieldGoal = minOf(GameConfig.MAX_SHIELD, threat + shieldMargin)
        val missingShield = shieldGoal - view.myShield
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

        // Rule 6: REFRESH to find attack cards
        if (attacks.isEmpty() && canRefreshAndKeep(view, CardType.ATTACK.cheapestCost)) {
            return refresh("REFRESH: defense done, looking for attack cards")
        }

        // Rule 7
        return endTurn()
    }
}
