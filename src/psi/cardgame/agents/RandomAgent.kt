/*
 * =================================================================================================
 *  RandomAgent.kt  -  the baseline: a player that chooses at random             Presented by: Oskar
 * =================================================================================================
 *  The simplest possible agent: it picks one of the legal actions at random (never Surrender).
 *  It does not think at all, so every other agent must beat it by far: it is the "baseline" used
 *  to check that the other agents are really intelligent.
 * =================================================================================================
 */
package psi.cardgame.agents

import psi.cardgame.engine.Action
import psi.cardgame.engine.GameView
import kotlin.random.Random

/** rng comes from outside, so the same seed repeats the same games. */
class RandomAgent(private val rng: Random = Random.Default) : Agent("Random") {

    override fun chooseAction(view: GameView): Action {
        val choices = view.legalActions.filter { action -> action != Action.Surrender }    // all except giving up
        return choices.random(rng)                                                         // one of them, at random
    }
}
