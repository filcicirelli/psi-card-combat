/*
 * =================================================================================================
 *  Actions.kt  -  what a player can do, and what can happen in a game     Presented by: Filippo
 * =================================================================================================
 *  WHAT IT IS
 *    The "vocabulary" shared by the engine, the agents and the user interfaces.
 *
 *  TYPES
 *    Action      the 4 things a player can do during their turn:
 *                  PlayCard(handIndex)   pay for a card and use it (handIndex 0 = first card)
 *                  Refresh               pay 3 coins, throw the hand away, draw 4 new cards
 *                  EndTurn               pass the turn to the opponent
 *                  Surrender             give up (only the human player uses it)
 *
 *    EndReason   why a game ended: KNOCKOUT (someone reached 0 HP), ROUND_LIMIT (50 rounds were
 *                played), SURRENDER.
 *
 *    GameEvent   something that happened. The engine announces every event to its listeners:
 *                the terminal narrator, the Android "What happened" list and the statistics.
 *                  TurnStarted(player, round)
 *                  CardPlayed(player, card, absorbedByShield, hpDamage, shieldGained, healed)
 *                  HandRefreshed(player)
 *                  TurnEnded(player)
 *                  GameOver(winner, reason)            winner = null means a draw
 *                Events contain only public information: an opponent's hand is never revealed.
 *
 *  KOTLIN NOTE
 *    `sealed` means that the cases listed here are ALL the possible ones: a `when` on an Action
 *    must handle the 4 cases, and the compiler checks that none is forgotten.
 *    `data class` / `data object` get equals() and toString() for free, so we can write
 *    `action == Action.EndTurn` or `Action.PlayCard(2) in legalActions`.
 * =================================================================================================
 */
package psi.cardgame.engine

sealed interface Action {
    data class PlayCard(val handIndex: Int) : Action
    data object Refresh : Action
    data object EndTurn : Action
    data object Surrender : Action
}

enum class EndReason { KNOCKOUT, ROUND_LIMIT, SURRENDER }

sealed interface GameEvent {
    data class TurnStarted(val player: Int, val round: Int) : GameEvent

    /** Only the fields of the card's type are filled in; the others stay 0. */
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

    data class GameOver(val winner: Int?, val reason: EndReason) : GameEvent
}
