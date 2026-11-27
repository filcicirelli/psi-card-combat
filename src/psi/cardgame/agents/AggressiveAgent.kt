/*
 * =================================================================================================
 *  AggressiveAgent.kt  -  AGGRESSIVE strategy: "attack is the best defense"  Presented by: Oskar
 * =================================================================================================
 *  WHAT IT IS
 *    Coins go into attacks as soon as possible; defense only gets the coins attacks cannot use.
 *    It never heals (healing is the least efficient way to spend coins).
 *    It is the "Easy" level of the terminal game, and the attacking half of the Strategist.
 *
 *  RULES  (checked in this order; the first one that applies decides the action)
 *    1. LETHAL    the attack cards we can pay for knock the opponent out -> attack
 *    2. ATTACK    play the attack cards with the most total damage (no saving, no reserve)
 *    3. WAIT      the hand has attack cards, but they are too expensive -> keep the coins
 *    4. REFRESH   no attack card in the hand -> pay 3 coins to look for some
 *    5. SHIELD    no attack card and no refresh possible -> put the last coins into shields
 *    6. END TURN
 *
 *  VARIABLES (inside chooseAction)
 *    attacks   positions of the attack cards in the hand
 *    attack    the plan: the attack cards with the most damage that our coins can pay for
 *    shields   the plan of shield cards for rule 5
 *
 *  Result in the tournament: 6th of 7. Shields give more points per coin than attacks, so a
 *  careful opponent cancels most of its damage.
 * =================================================================================================
 */
package psi.cardgame.agents

import psi.cardgame.engine.Action
import psi.cardgame.engine.CardType
import psi.cardgame.engine.GameView

class AggressiveAgent : Agent("Aggressive") {

    override fun chooseAction(view: GameView): Action {
        val hand = view.myHand
        val attacks = positionsOfType(hand, CardType.ATTACK)

        // Rules 1 and 2: the strongest attack we can pay for
        val attack = strongestAttack(hand, attacks, view.myCoins)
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
