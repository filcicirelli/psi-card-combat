/*
 * =================================================================================================
 *  Match.kt  -  plays one whole game between two agents                     Presented by: Franco
 * =================================================================================================
 *  WHAT IT IS
 *    The game loop of the terminal version and of the bot vs bot statistics: it asks the player
 *    whose turn it is for an action, gives it to the engine, and repeats until the game is over.
 *    While the game runs it listens to the GameEvents and counts what each player did.
 *
 *  CLASSES
 *    PlayerStats   what one player did in one game:
 *                    attackCards, shieldCards, healCards   cards played of each type
 *                    refreshes                             hand refreshes
 *                    coinsSpent                            coins spent on cards and refreshes
 *                    damageToShield, damageToHp            damage of our attacks absorbed by the
 *                                                          opponent's shield / that reached its HP
 *                    damageDealt                           the sum of the two above
 *                    shieldGained, hpHealed                shield and HP really gained (max 100)
 *    MatchResult   the result of one game: winner (0, 1 or null for a draw), reason (how it
 *                  ended), rounds, firstPlayer, finalHp of the two players, stats of the two
 *    Match         plays the game. agents[0] plays for player 0, agents[1] for player 1.
 *
 *  FUNCTIONS
 *    play()          starts the game, runs the loop, returns the MatchResult
 *    record(event)   (private) updates the PlayerStats after every event of the game
 *
 *  NOTE
 *    The agents never send illegal actions (the self-test plays 980 games to check it). If one
 *    did, game.apply() would stop the program with an error, so a bug cannot go unnoticed.
 * =================================================================================================
 */
package psi.cardgame.agents

import psi.cardgame.engine.CardType
import psi.cardgame.engine.EndReason
import psi.cardgame.engine.Game
import psi.cardgame.engine.GameConfig
import psi.cardgame.engine.GameEvent

class PlayerStats {
    var attackCards = 0
    var shieldCards = 0
    var healCards = 0
    var refreshes = 0
    var coinsSpent = 0
    var damageToShield = 0
    var damageToHp = 0
    var shieldGained = 0
    var hpHealed = 0

    val damageDealt: Int
        get() = damageToShield + damageToHp
}

class MatchResult(
    val winner: Int?,
    val reason: EndReason?,
    val rounds: Int,
    val firstPlayer: Int,
    val finalHp: List<Int>,
    val stats: List<PlayerStats>,
)

class Match(private val game: Game, private val agents: List<Agent>) {
    private val stats = listOf(PlayerStats(), PlayerStats())

    fun play(): MatchResult {
        game.addListener { event -> record(event) }
        game.start()
        while (!game.isOver) {
            val player = game.currentPlayer
            val action = agents[player].chooseAction(game.view(player))
            game.apply(action)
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
