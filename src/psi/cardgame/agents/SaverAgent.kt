/*
 * =================================================================================================
 *  SaverAgent.kt  -  SAVER strategy: save coins, then one huge attack turn     Presented by: Franco
 * =================================================================================================
 *  Rules.pdf suggests to "save resources over several turns to play higher rarity cards". The Saver
 *  keeps its coins until it has enough for one big attack turn (a "burst"), then spends everything.
 *  The idea: the shield can never go above 100, but coins can be saved without any limit.
 *  Rules, in order (the first one that applies decides):
 *
 *    1. LETHAL    our attack cards can kill the opponent now -> attack
 *    2. SURVIVE   the opponent's next attack would leave us under safetyMargin HP -> the cheapest
 *                 shield/heal cards that cover the gap, or a refresh (never during a burst)
 *    3. BURST     30+ coins, or a burst already started this turn -> attack with everything,
 *                 refreshing to find more attack cards
 *    4. SAVE      otherwise keep the coins and end the turn
 * =================================================================================================
 */
package psi.cardgame.agents

import psi.cardgame.engine.Action
import psi.cardgame.engine.CardType
import psi.cardgame.engine.GameView

class SaverAgent(
    private val burstCoins: Int = 30,        // coins needed to start a burst (the Strategist gives Int.MAX_VALUE = never)
    private val safetyMargin: Int = 10,      // HP to keep after the opponent's attack (the Strategist gives 90)
) : Agent("Saver") {
    private val threatPerCoin = 4.5          // as in HeuristicAgent
    private var burstTurn = -1               // MEMORY: the turn of the last burst, so that it lasts the whole turn

    override fun chooseAction(view: GameView): Action {
        val hand = view.myHand
        // The strongest attack we can pay for now (used by rules 1 and 3)
        val attack = strongestAttack(hand, positionsOfType(hand, CardType.ATTACK), view.myCoins)

        // Rule 1: LETHAL
        if (isLethal(view, attack)) return play(view, attack, "LETHAL: this attack kills the opponent")

        // Rule 2: SURVIVE (never during a burst)
        val burstRunning = burstTurn == view.turnNumber                        // a burst started this turn
        val threat = expectedThreat(view, threatPerCoin)                        // the opponent's possible damage
        val missingProtection = safetyMargin - hpAfterAttack(view, threat)      // shield + healing still needed
        if (!burstRunning && missingProtection > 0) {
            val shieldRoom = shieldRoom(view)
            val healRoom = missingHp(view)
            val defensiveCards = positionsOfType(hand, CardType.SHIELD) + positionsOfType(hand, CardType.HEAL)
            val defense = bestCombination(hand, defensiveCards, view.myCoins) { cards ->
                val shield = minOf(shieldRoom, pointsOfType(cards, CardType.SHIELD))
                val heal = minOf(healRoom, pointsOfType(cards, CardType.HEAL))
                minOf(missingProtection, shield + heal)
            }
            if (defense.isNotEmpty()) {
                return play(view, defense, "SURVIVE: the opponent could deal $threat damage next turn, $missingProtection more protection needed")
            }
            // No defensive card: redraw (the hand may be full of attack cards kept for the burst)
            if (shieldRoom + healRoom > 0 && canRefreshAndKeep(view, CardType.SHIELD.cheapestCost)) {
                return refresh("SURVIVE: no shield or heal card, looking for one")
            }
        }

        // Rule 3: BURST
        if (!burstRunning && view.myCoins >= burstCoins) {
            burstTurn = view.turnNumber                       // the burst starts now
        }
        if (burstTurn == view.turnNumber) {
            if (attack.isNotEmpty()) return play(view, attack, "BURST: everything on damage")
            if (canRefreshAndKeep(view, CardType.ATTACK.cheapestCost)) {
                return refresh("BURST: refreshing to find more attack cards")
            }
            return endTurn("BURST: over, no more attack cards to play")
        }

        // Rule 4: SAVE
        return endTurn("SAVE: ${view.myCoins} coins saved")
    }
}
