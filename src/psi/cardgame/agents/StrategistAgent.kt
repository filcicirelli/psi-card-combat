/*
 * =================================================================================================
 *  StrategistAgent.kt  -  the agent that chooses a strategy every turn         Presented by: Franco
 * =================================================================================================
 *  The strongest agent (1st in the tournament, 98.8%) and the "Hard" level. It does not play by
 *  itself: at the first action of each turn it chooses Aggressive or a patient Saver, and that
 *  agent plays the whole turn. In AI terms it is a "meta-agent" that delegates to other agents.
 *
 *  Why it works: shield and HP stop at 100, so an opponent never has more than 200 points of
 *  protection, while coins (and refreshes) have no limit. Each saved coin is worth about
 *  3 damage: 70 coins x 3 = 210 >= 200.
 *
 *    1. FINISH      our attack cards kill now, or saved coins x 3 >= its shield + HP -> Aggressive
 *    2. LAST TURN   our last turn of the game (saved coins are worth nothing after)  -> Aggressive
 *    3. SAVE        any other turn: save coins and keep 90 HP safe                   -> Saver
 * =================================================================================================
 */
package psi.cardgame.agents

import psi.cardgame.engine.Action
import psi.cardgame.engine.CardType
import psi.cardgame.engine.GameConfig
import psi.cardgame.engine.GameView
import kotlin.math.roundToInt

class StrategistAgent : Agent("Strategist") {
    private val burstDamagePerCoin = 3.0     // damage we expect from each saved coin in a burst
    private val savingMargin = 90            // HP the Saver keeps safe while saving

    // The two strategies it can use (they are agents too). Int.MAX_VALUE: this Saver never bursts by itself.
    private val aggressive = AggressiveAgent()
    private val saver = SaverAgent(burstCoins = Int.MAX_VALUE, safetyMargin = savingMargin)

    private var current: Agent = saver       // the strategy chosen for this turn
    private var why = ""                     // why it was chosen (shown in every reason)
    private var turnOfChoice = -1            // the turn in which `current` was chosen

    override fun chooseAction(view: GameView): Action {
        if (view.turnNumber != turnOfChoice) {               // first action of a new turn: choose again
            chooseStrategy(view)
            turnOfChoice = view.turnNumber
        }
        val action = current.chooseAction(view)              // delegation: the chosen agent decides
        lastReason = "${current.name} strategy: $why"
        if (current.lastReason.isNotEmpty()) lastReason += ". " + current.lastReason
        return action
    }

    /** The 3 rules at the top of the file: FINISH, LAST TURN, SAVE. */
    private fun chooseStrategy(view: GameView) {
        val hand = view.myHand
        val attack = strongestAttack(hand, positionsOfType(hand, CardType.ATTACK), view.myCoins)
        val burstDamage = (view.myCoins * burstDamagePerCoin).roundToInt()
        // Turns are numbered 1, 2, 3, ... and the game ends after turn 2 x 50 = 100, so the last
        // turn of each player is turn 99 or turn 100.
        val isMyLastTurn = view.turnNumber >= 2 * GameConfig.MAX_ROUNDS - 1

        if (isLethal(view, attack)) {
            use(aggressive, "our attack cards can knock the opponent out")
        } else if (burstDamage >= damageToKill(view)) {
            use(aggressive, "saved coins can knock the opponent out ($burstDamage >= ${damageToKill(view)})")
        } else if (isMyLastTurn) {
            use(aggressive, "last turn, spend everything")
        } else {
            use(saver, "saving for one big turn")
        }
    }

    /** Remembers the chosen strategy and why. */
    private fun use(strategy: Agent, reason: String) {
        current = strategy
        why = reason
    }
}
