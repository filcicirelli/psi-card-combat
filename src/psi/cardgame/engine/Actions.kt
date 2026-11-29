/*
 * =================================================================================================
 *  Actions.kt  -  what a player can do, and what can happen in a game           Presented by: Oskar
 * =================================================================================================
 *  The "words" shared by the engine, the agents and the screens:
 *    Action      the 4 things a player can do on its turn
 *    EndReason   why a game ended
 *    GameEvent   something that happened. The engine sends every event to its listeners
 *                (the terminal narrator, the Android "What happened" list, the statistics).
 *
 *  Kotlin: `sealed` = the cases listed here are ALL the possible ones, so a `when` must handle
 *          each of them (the compiler checks it).
 *          `data class` / `data object` = equals() and toString() for free, so we can write
 *          `action == Action.EndTurn` or `Action.PlayCard(2) in legalActions`.
 * =================================================================================================
 */
package psi.cardgame.engine

sealed interface Action {
    data class PlayCard(val handIndex: Int) : Action    // pay for the card at this position and use it (0 = first)
    data object Refresh : Action                         // pay 3 coins, throw the hand away, draw 4 new cards
    data object EndTurn : Action                         // pass the turn to the opponent
    data object Surrender : Action                       // give up (only the human player uses it)
}

/** KNOCKOUT = someone reached 0 HP, ROUND_LIMIT = 50 rounds were played, SURRENDER = someone gave up. */
enum class EndReason { KNOCKOUT, ROUND_LIMIT, SURRENDER }

/** Events contain only public information: the opponent's hand is never revealed. */
sealed interface GameEvent {
    data class TurnStarted(val player: Int, val round: Int) : GameEvent

    /** A card was played. Only the fields of its type are filled in; the others stay 0. */
    data class CardPlayed(
        val player: Int,
        val card: Card,
        val absorbedByShield: Int = 0,   // ATTACK: damage stopped by the opponent's shield
        val hpDamage: Int = 0,           // ATTACK: damage that reached the opponent's HP
        val shieldGained: Int = 0,       // SHIELD: shield really gained (it stops at 100)
        val healed: Int = 0,             // HEAL: HP really recovered (they stop at 100)
    ) : GameEvent

    data class HandRefreshed(val player: Int) : GameEvent

    data class TurnEnded(val player: Int) : GameEvent

    data class GameOver(val winner: Int?, val reason: EndReason) : GameEvent    // winner null = a draw
}
