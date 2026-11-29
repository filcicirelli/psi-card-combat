/*
 * =================================================================================================
 *  Match.kt  -  plays one whole game between two agents                        Presented by: Franco
 * =================================================================================================
 *  The game loop of the terminal and of the bot vs bot statistics: ask the player on turn for an
 *  action, give it to the engine, repeat until the game is over. Meanwhile it listens to the game
 *  events and counts what each player did.
 *    PlayerStats   what one player did in one game: cards played, refreshes, coins, damage, ...
 *    MatchResult   the result of one game: winner, how it ended, rounds, final HP, stats
 *    Match         agents[0] plays for player 0, agents[1] for player 1; play() runs the game
 *  An illegal action stops the program with an error (in game.apply), so a bug cannot go unnoticed.
 * =================================================================================================
 */
package psi.cardgame.agents

import psi.cardgame.engine.CardType
import psi.cardgame.engine.EndReason
import psi.cardgame.engine.Game
import psi.cardgame.engine.GameConfig
import psi.cardgame.engine.GameEvent

/** What one player did in one game. */
class PlayerStats {
    var attackCards = 0              // cards played of each type
    var shieldCards = 0
    var healCards = 0
    var refreshes = 0
    var coinsSpent = 0               // on cards and refreshes
    var damageToShield = 0           // damage of our attacks stopped by the opponent's shield
    var damageToHp = 0               // damage of our attacks that reached its HP
    var shieldGained = 0             // shield really gained (it stops at 100)
    var hpHealed = 0                 // HP really healed (they stop at 100)

    val damageDealt: Int             // all the damage of our attacks
        get() = damageToShield + damageToHp
}

/** The result of one game. */
class MatchResult(
    val winner: Int?,                // 0, 1, or null for a draw
    val reason: EndReason?,
    val rounds: Int,
    val firstPlayer: Int,
    val finalHp: List<Int>,
    val stats: List<PlayerStats>,
)

class Match(private val game: Game, private val agents: List<Agent>) {
    private val stats = listOf(PlayerStats(), PlayerStats())

    /** Runs the game until the end and returns the result. */
    fun play(): MatchResult {
        game.addListener { event -> record(event) }                       // count everything that happens
        game.start()
        while (!game.isOver) {
            val player = game.currentPlayer
            val action = agents[player].chooseAction(game.view(player))   // the agent decides from its view
            game.apply(action)                                            // the engine applies the rules
        }
        return MatchResult(
            winner = game.winner,
            reason = game.endReason,
            rounds = game.round,
            firstPlayer = game.firstPlayer,
            finalHp = listOf(game.hp(0), game.hp(1)),
            stats = stats,
        )
    }

    /** Updates the statistics after an event. */
    private fun record(event: GameEvent) {
        when (event) {
            is GameEvent.HandRefreshed -> {
                stats[event.player].refreshes++
                stats[event.player].coinsSpent += GameConfig.REFRESH_COST
            }
            is GameEvent.CardPlayed -> {
                val s = stats[event.player]
                s.coinsSpent += event.card.cost
                when (event.card.type) {
                    CardType.ATTACK -> {
                        s.attackCards++
                        s.damageToShield += event.absorbedByShield
                        s.damageToHp += event.hpDamage
                    }
                    CardType.SHIELD -> {
                        s.shieldCards++
                        s.shieldGained += event.shieldGained
                    }
                    CardType.HEAL -> {
                        s.healCards++
                        s.hpHealed += event.healed
                    }
                }
            }
            else -> {}                       // the other events do not change the statistics
        }
    }
}
