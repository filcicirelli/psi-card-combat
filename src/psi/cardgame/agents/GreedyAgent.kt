/*
 * =================================================================================================
 *  GreedyAgent.kt  -  GREEDY strategy: one rule, no planning                    Presented by: Oskar
 * =================================================================================================
 *  The simplest "intelligent" agent. Every time it is asked, it plays the card with the most
 *  USEFUL points per coin right now, and refreshes only when no card is useful.
 *  It ignores the opponent's coins and never plans ahead, yet it is 2nd in the tournament:
 *  shields give the most points per coin, so Greedy keeps its shield high.
 *
 *  "Useful" points = the points that are not wasted:
 *    attack   at most the damage needed to knock the opponent out (its shield + HP)
 *    shield   at most the shield missing to 100
 *    heal     at most the HP missing to 100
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
        var best: Int? = null                                  // position of the best card; null = none yet
        var bestPointsPerCoin = 0.0
        for (position in hand.indices) {                       // look at every card we can pay for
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
        // Nothing useful: refresh, if 2 coins remain to play at least the cheapest shield
        if (canRefreshAndKeep(view, CardType.SHIELD.cheapestCost)) {
            return refresh("REFRESH: nothing useful to play")
        }
        return endTurn()
    }

    /** The points of the card that are not wasted (see the top of the file). */
    private fun usefulPoints(card: Card, view: GameView): Int {
        return when (card.type) {
            CardType.ATTACK -> minOf(card.value, damageToKill(view))
            CardType.SHIELD -> minOf(card.value, shieldRoom(view))
            CardType.HEAL -> minOf(card.value, missingHp(view))
        }
    }
}
