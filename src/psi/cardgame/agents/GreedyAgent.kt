/*
 * =================================================================================================
 *  GreedyAgent.kt  -  GREEDY strategy: one rule, no planning              Presented by: Filippo
 * =================================================================================================
 *  WHAT IT IS
 *    The simplest "intelligent" agent. Every time it is asked, it plays the card that gives the
 *    most USEFUL points per coin right now. It refreshes only when it cannot play anything.
 *    It does not look at the opponent's coins and does not plan for later turns: this is exactly
 *    what the other strategies add.
 *    Surprise of the simulations: it is 2nd in the tournament. Shields give the most points per
 *    coin, so Greedy keeps its shield high and attacks with the rest.
 *
 *  "USEFUL" POINTS  (points that would be lost do not count)
 *    attack   at most the damage needed to knock the opponent out (its shield + HP)
 *    shield   at most the shield still missing to 100
 *    heal     at most the HP still missing to 100
 *
 *  FUNCTIONS
 *    chooseAction(view)        the card with the most useful points per coin; otherwise a refresh
 *                              (if 2 coins remain for a shield); otherwise end of turn
 *    usefulPoints(card, view)  the useful points of a card, as explained above
 * =================================================================================================
 */
package psi.cardgame.agents

import psi.cardgame.engine.Action
import psi.cardgame.engine.Card
import psi.cardgame.engine.CardType
import psi.cardgame.engine.GameView

class GreedyAgent : Agent("Greedy") {

    override fun chooseAction(view: GameView): Action {
        val hand = view.myHand
        var best: Int? = null                                  // null = no card found yet
        var bestPointsPerCoin = 0.0
        for (position in hand.indices) {
            val card = hand[position]
            if (card.cost > view.myCoins) continue             // too expensive
            val pointsPerCoin = usefulPoints(card, view).toDouble() / card.cost
            if (pointsPerCoin > bestPointsPerCoin) {
                best = position
                bestPointsPerCoin = pointsPerCoin
            }
        }
        if (best != null) {
            return play(view, listOf(best), "GREEDY: the card with the most useful points per coin")
        }
        if (canRefreshAndKeep(view, CardType.SHIELD.cheapestCost)) {
            return refresh("REFRESH: nothing useful to play")
        }
        return endTurn()
    }

    private fun usefulPoints(card: Card, view: GameView): Int {
        return when (card.type) {
            CardType.ATTACK -> minOf(card.value, damageToKill(view))
            CardType.SHIELD -> minOf(card.value, shieldRoom(view))
            CardType.HEAL -> minOf(card.value, missingHp(view))
        }
    }
}
