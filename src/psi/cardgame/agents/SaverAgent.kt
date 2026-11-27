/*
 * =================================================================================================
 *  SaverAgent.kt  -  SAVER strategy: save coins, then one huge attack turn   Presented by: Franco
 * =================================================================================================
 *  WHAT IT IS
 *    Rules.pdf suggests to "save resources over several turns to play higher rarity cards with a
 *    devastating impact". The Saver does not attack every turn: it keeps its coins until it has
 *    enough for a big attack turn (a "burst"), then spends everything at once.
 *    The idea: the opponent's shield can never go above 100, but coins can be saved without any
 *    limit, so one huge turn breaks through a shield that small attacks never get past.
 *
 *  PARAMETERS
 *    burstCoins      30   coins needed before starting a burst. The Strategist uses Int.MAX_VALUE
 *                         ("never"), so this Saver only saves and defends, and the Strategist
 *                         decides itself when to attack.
 *    safetyMargin    10   HP we want to keep after the opponent's expected attack (Strategist: 90)
 *    threatPerCoin  4.5   expected damage per coin of the opponent (as in HeuristicAgent)
 *
 *  MEMORY
 *    burstTurn     the turn in which the last burst started: the burst goes on until the end of
 *                  that turn, even when the coins fall below burstCoins. This is the only agent
 *                  (with the Strategist) that remembers something between two calls.
 *
 *  RULES  (checked in this order; the first one that applies decides the action)
 *    1. LETHAL    the attack cards we can pay for knock the opponent out -> attack
 *    2. SURVIVE   the opponent's expected attack would leave us below safetyMargin HP -> play the
 *                 cheapest shield/heal cards that cover the gap, or refresh to find some
 *                 (never during a burst: the burst is the best use of the coins)
 *    3. BURST     at least burstCoins coins, or a burst already started this turn -> attack with
 *                 everything, refreshing to find more attack cards
 *    4. SAVE      otherwise keep the coins and end the turn
 *
 *  VARIABLES (inside chooseAction)
 *    attack              the strongest attack plan we can pay for now
 *    threat              damage the opponent could deal next turn
 *    missingProtection   shield + healing we still need to stay at safetyMargin HP
 * =================================================================================================
 */
package psi.cardgame.agents

import psi.cardgame.engine.Action
import psi.cardgame.engine.CardType
import psi.cardgame.engine.GameView

class SaverAgent(
    private val burstCoins: Int = 30,
    private val safetyMargin: Int = 10,
) : Agent("Saver") {
    private val threatPerCoin = 4.5
    private var burstTurn = -1

    override fun chooseAction(view: GameView): Action {
        val hand = view.myHand
        val attack = strongestAttack(hand, positionsOfType(hand, CardType.ATTACK), view.myCoins)

        // Rule 1: LETHAL
        if (isLethal(view, attack)) return play(view, attack, "LETHAL: this attack kills the opponent")

        // Rule 2: SURVIVE (never during a burst)
        val burstRunning = burstTurn == view.turnNumber
        val threat = expectedThreat(view, threatPerCoin)
        val missingProtection = safetyMargin - hpAfterAttack(view, threat)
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
