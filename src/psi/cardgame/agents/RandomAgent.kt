/*
 * =================================================================================================
 *  RandomAgent.kt  -  the baseline: a player that chooses at random       Presented by: Filippo
 * =================================================================================================
 *  WHAT IT IS
 *    The simplest possible agent: it picks one of the legal actions at random (it never
 *    surrenders). It does not think at all, so every other agent must beat it by far: it is the
 *    "baseline" used to check that the other agents are really intelligent.
 *
 *  VARIABLES
 *    rng    the random number generator (given from outside, so a seed repeats the same games)
 *
 *  FUNCTIONS
 *    chooseAction(view)   a random action among view.legalActions, except Surrender
 * =================================================================================================
 */
package psi.cardgame.agents

import psi.cardgame.engine.Action
import psi.cardgame.engine.GameView
import kotlin.random.Random

class RandomAgent(private val rng: Random = Random.Default) : Agent("Random") {

    override fun chooseAction(view: GameView): Action {
        val choices = view.legalActions.filter { action -> action != Action.Surrender }
        return choices.random(rng)
    }
}
