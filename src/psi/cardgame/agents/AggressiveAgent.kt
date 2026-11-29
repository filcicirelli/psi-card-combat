/*
 * =================================================================================================
 *  AggressiveAgent.kt  -  AGGRESSIVE strategy: "attack is the best defense"   Presented by: Filippo
 * =================================================================================================
 *  Every coin goes into attacks as soon as possible; shields get only the coins attacks cannot
 *  use, and it never heals. It is the "Easy" level, and the attacking half of the Strategist.
 *  Rules, in order (the first one that applies decides):
 *
 *    1. LETHAL    our attack cards can kill the opponent now -> attack
 *    2. ATTACK    the attack cards with the most damage we can pay for
 *    3. WAIT      attack cards in the hand, but too expensive -> keep the coins
 *    4. REFRESH   no attack card in the hand -> pay 3 coins to look for some
 *    5. SHIELD    no attack card and no refresh possible -> the last coins into shields
 *    6. END TURN
 *
 *  Weak (6th of 7 in the tournament): shields give more points per coin than attacks.
 * =================================================================================================
 */
package psi.cardgame.agents

import psi.cardgame.engine.Action
import psi.cardgame.engine.CardType
import psi.cardgame.engine.GameView

class AggressiveAgent : Agent("Aggressive") {

    override fun chooseAction(view: GameView): Action {
        val hand = view.myHand
        val attacks = positionsOfType(hand, CardType.ATTACK)               // positions of the attack cards

        // Rules 1 and 2: the strongest attack we can pay for
        val attack = strongestAttack(hand, attacks, view.myCoins)          // the plan (empty = none)
        if (isLethal(view, attack)) return play(view, attack, "LETHAL: this attack kills the opponent")
        if (attack.isNotEmpty()) return play(view, attack, "ATTACK: all coins on damage")

        // Rule 3: attack cards in the hand, but too expensive for now
        if (attacks.isNotEmpty()) return endTurn("WAIT: attack cards too expensive for now, keeping the coins")

        // Rule 4: no attack card at all
        if (canRefreshAndKeep(view, CardType.ATTACK.cheapestCost)) {
            return refresh("REFRESH: no attack card, looking for some")
        }

        // Rule 5: the last coins go into shields (this also frees places in the hand for new cards)
        val room = shieldRoom(view)
        val shields = bestCombination(hand, positionsOfType(hand, CardType.SHIELD), view.myCoins) { cards ->
            minOf(room, pointsOf(cards))
        }
        if (shields.isNotEmpty()) return play(view, shields, "SHIELD: with the coins the attacks cannot use")

        // Rule 6
        return endTurn()
    }
}
