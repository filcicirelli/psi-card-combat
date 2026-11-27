/*
 * =================================================================================================
 *  StrategistAgent.kt  -  the agent that chooses a strategy every turn     Presented by: Franco
 * =================================================================================================
 *  WHAT IT IS
 *    The strongest agent (1st in the tournament, 98.8%) and the "Hard" level of the game.
 *    It does not play by itself: at the start of each of its turns it looks at the situation,
 *    chooses one of two strategies (Aggressive or a patient Saver) and lets that strategy play
 *    the whole turn. In AI terms it is a simple "meta-agent" that delegates to other agents.
 *
 *  WHY IT WORKS
 *    The shield stops at 100 and the HP at 100, so an opponent never has more than 200 points of
 *    protection. Coins instead can be saved without limit, and refreshes are unlimited. So the
 *    Strategist saves coins safely, and then knocks the opponent out in ONE big turn.
 *    About 3 damage per saved coin (attack cards plus refreshes): 70 coins x 3 = 210 >= 200.
 *
 *  RULES  (to choose the strategy of the turn; the first one that applies)
 *    1. FINISH      our attack cards kill the opponent now, or our saved coins x 3 reach its
 *                   shield + HP                                              -> Aggressive
 *    2. LAST TURN   this is our last turn of the game: saved coins are worth
 *                   nothing afterwards                                       -> Aggressive
 *    3. SAVE        any other turn: save coins and keep 90 HP safe against
 *                   the opponent's expected attack                           -> Saver (patient)
 *
 *  PARAMETERS
 *    burstDamagePerCoin   3.0   damage we expect from each saved coin during a burst
 *    savingMargin          90   HP the Saver keeps safe while saving
 *
 *  VARIABLES
 *    aggressive, saver   the two strategies it can use (they are agents too)
 *    current             the strategy chosen for this turn
 *    why                 why it was chosen (shown in the reason of every move)
 *    turnOfChoice        the turn in which `current` was chosen: when the turn number changes,
 *                        a new turn has started and a new strategy is chosen
 *
 *  FUNCTIONS
 *    chooseAction(view)     at the first action of a turn calls chooseStrategy(); then asks the
 *                           current strategy for the action and builds the reason
 *    chooseStrategy(view)   the 3 rules above
 *    use(strategy, reason)  remembers the chosen strategy and why
 * =================================================================================================
 */
package psi.cardgame.agents

import psi.cardgame.engine.Action
import psi.cardgame.engine.CardType
import psi.cardgame.engine.GameConfig
import psi.cardgame.engine.GameView
import kotlin.math.roundToInt

class StrategistAgent : Agent("Strategist") {
    private val burstDamagePerCoin = 3.0
    private val savingMargin = 90

    // The two strategies of the plan. Int.MAX_VALUE: this Saver never starts a burst by itself.
    private val aggressive = AggressiveAgent()
    private val saver = SaverAgent(burstCoins = Int.MAX_VALUE, safetyMargin = savingMargin)

    private var current: Agent = saver
    private var why = ""
    private var turnOfChoice = -1

    override fun chooseAction(view: GameView): Action {
        if (view.turnNumber != turnOfChoice) {               // first action of a new turn
            chooseStrategy(view)
            turnOfChoice = view.turnNumber
        }
        val action = current.chooseAction(view)
        lastReason = "${current.name} strategy: $why"
        if (current.lastReason.isNotEmpty()) lastReason += ". " + current.lastReason
        return action
    }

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

    private fun use(strategy: Agent, reason: String) {
        current = strategy
        why = reason
    }
}
