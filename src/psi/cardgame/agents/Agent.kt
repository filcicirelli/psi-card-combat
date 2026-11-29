/*
 * =================================================================================================
 *  Agent.kt  -  what every player is, and how to create one by name           Presented by: Filippo
 * =================================================================================================
 *  The base class of all the players: the 7 AI agents and the human of the terminal.
 *  The game loop only calls chooseAction(view) and applies the answer, so it never knows who is
 *  playing. This is the agent cycle of the course:
 *
 *      PERCEIVE (the GameView)  ->  DECIDE (chooseAction)  ->  ACT (the Action returned)
 *
 *  During its turn an agent is asked again and again, ONE action at a time, until it answers
 *  EndTurn. So after every card it sees the new situation and decides again.
 *
 *  Kotlin: `abstract` = it cannot be created directly, only its subclasses can.
 *          `protected set` = everybody can read lastReason, only the agent itself can change it.
 * =================================================================================================
 */
package psi.cardgame.agents

import psi.cardgame.engine.Action
import psi.cardgame.engine.GameView
import kotlin.random.Random

abstract class Agent(val name: String) {

    /** Why the agent chose its last action, e.g. "LETHAL: ...". The screens print it ("why: ..."). */
    var lastReason: String = ""
        protected set

    /** The decision: every agent writes its own logic here. */
    abstract fun chooseAction(view: GameView): Action

    // Helpers for the subclasses: they record the reason (why) and return the action.

    /**
     * Plays the strongest card of the plan (a list of positions in the hand, see AgentTools.kt).
     * The rest of the plan is decided again at the next call.
     */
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

/** The "factory": it creates the agents from their names. */
object Agents {
    /** Every agent name with a one-line description, in the order of the menu. */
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

    /** A new agent from its name. rng is used only by the random agent. */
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

    /** Two names that can be told apart on screen: ("Greedy", "Greedy") -> ["Greedy 1", "Greedy 2"]. */
    fun displayNames(a: String, b: String): List<String> {
        if (a == b) return listOf("$a 1", "$b 2")
        return listOf(a, b)
    }
}
