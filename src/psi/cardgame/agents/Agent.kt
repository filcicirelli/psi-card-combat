/*
 * =================================================================================================
 *  Agent.kt  -  what every player is, and how to create one by name         Presented by: Oskar
 * =================================================================================================
 *  WHAT IT IS
 *    The base class of all the players: the 7 AI agents and the human player of the terminal.
 *    The game loop does not know which kind of player it is talking to: it only calls
 *    chooseAction(view) and applies the answer. This is the agent cycle seen in the course:
 *
 *        PERCEIVE (the GameView)  ->  DECIDE (chooseAction)  ->  ACT (the Action returned)
 *
 *    During its turn an agent is asked again and again, ONE action at a time, until it answers
 *    EndTurn. So after every card it looks at the new situation and decides again.
 *
 *  CLASS Agent  (abstract: it cannot be created directly, only its subclasses can)
 *    name                    the name shown on screen, e.g. "Heuristic"
 *    lastReason              why the agent chose its last action, e.g. "LETHAL: this attack kills
 *                            the opponent". The interfaces print it under each move ("why: ...").
 *                            Empty when there is nothing to explain.
 *    chooseAction(view)      abstract: every agent writes its own decision logic here
 *    play(view, plan, why)   helpers for the subclasses: they record the reason and return the
 *    refresh(why)            action. A `plan` is a list of positions of cards in the hand;
 *    endTurn(why)            play() plays only the strongest card of the plan (see AgentTools.kt).
 *
 *  OBJECT Agents  (the "factory": it creates agents from their names)
 *    descriptions            every agent name with a one-line description, in the menu order
 *    names                   the names: heuristic, aggressive, defensive, saver, greedy,
 *                            strategist, random
 *    create(name, rng)       a new agent from its name; rng is used only by the random agent
 *    displayNames(a, b)      two names that can be told apart on screen:
 *                            ("Greedy", "Greedy") -> ["Greedy 1", "Greedy 2"]
 *
 *  KOTLIN NOTE
 *    `protected set` = everybody can read lastReason, only the agent itself can change it.
 * =================================================================================================
 */
package psi.cardgame.agents

import psi.cardgame.engine.Action
import psi.cardgame.engine.GameView
import kotlin.random.Random

abstract class Agent(val name: String) {

    var lastReason: String = ""
        protected set

    abstract fun chooseAction(view: GameView): Action

    /** Plays the strongest card of the plan. The rest of the plan is decided again at the next call. */
    protected fun play(view: GameView, plan: List<Int>, why: String): Action {
        lastReason = why
        return Action.PlayCard(strongestCard(view.myHand, plan))
    }

    protected fun refresh(why: String): Action {
        lastReason = why
        return Action.Refresh
    }

    protected fun endTurn(why: String = ""): Action {
        lastReason = why
        return Action.EndTurn
    }
}

object Agents {
    val descriptions: Map<String, String> = mapOf(
        "heuristic" to "balanced: attacks, defends and saves coins when it makes sense",
        "aggressive" to "always attacks, defends only with the coins left over",
        "defensive" to "protects itself first (shield and healing), then attacks",
        "saver" to "saves 30 coins, then attacks with everything in one turn",
        "greedy" to "always plays the card that gives the most for its cost",
        "strategist" to "the strongest: saves coins safely, then wins in one big turn",
        "random" to "plays at random (useful to compare the others with)",
    )

    val names: List<String> = descriptions.keys.toList()

    fun create(name: String, rng: Random = Random.Default): Agent {
        return when (name.lowercase()) {
            "heuristic" -> HeuristicAgent()
            "aggressive" -> AggressiveAgent()
            "defensive" -> DefensiveAgent()
            "saver" -> SaverAgent()
            "greedy" -> GreedyAgent()
            "strategist" -> StrategistAgent()
            "random" -> RandomAgent(rng)
            else -> throw IllegalArgumentException("Unknown agent '$name'. Available: ${names.joinToString()}")
        }
    }

    fun displayNames(a: String, b: String): List<String> {
        if (a == b) return listOf("$a 1", "$b 2")
        return listOf(a, b)
    }
}
