/*
 * =================================================================================================
 *  Simulation.kt  -  bot vs bot: many games, statistics, tournament        Presented by: Franco
 * =================================================================================================
 *  WHAT IT IS
 *    Plays many games between agents, without any human, and summarises them. This is how every
 *    number of the README and of the wiki was measured, and how the strategies were compared.
 *    Used by the terminal (./run.sh sim, ./run.sh tournament) and by the Android app.
 *
 *  FAIR AND REPEATABLE
 *    - the same seed always gives exactly the same games (all the random numbers come from it);
 *    - A and B take turns to start (A starts games 1, 3, 5, ...), so the advantage of playing
 *      first is shared equally;
 *    - new agent objects for every game, so no agent remembers the previous game.
 *
 *  FUNCTIONS AND CLASSES
 *    simulateGames(agentA, agentB, games, seed)   plays the games and returns a SimulationReport
 *    SimulationReport   the statistics of those games:
 *                         winsA, winsB, draws, firstPlayerWins    who won
 *                         knockouts, roundLimitGames              how the games ended
 *                         averageRounds, medianRounds, roundsStandardDeviation,
 *                         shortestGame, longestGame               how long they lasted, in rounds
 *                         percent(count)                          a count as % of the games
 *                         averageOf(player) { statistic }         average per game of one
 *                                                                 statistic of PlayerStats
 *                         averageFinalHp(player)                  average HP at the end
 *    runTournament(agentNames, gamesPerPair, seed)   every agent against every other agent
 *    TournamentReport   the results as tables (row i = agent i, column j = agent j):
 *                         wins[i][j]       games agent i won against agent j
 *                         draws[i][j]      draws between i and j
 *                         rounds[i][j]     average length of their games
 *                         winRate(i, j)    wins of i against j, in %
 *                         score(i)         points of i (win = 1, draw = 0.5) in % of its games
 *                         ranking()        agents from the best score to the worst
 *    average, median, standardDeviation   small statistics helpers
 * =================================================================================================
 */
package psi.cardgame.agents

import psi.cardgame.engine.EndReason
import psi.cardgame.engine.Game
import kotlin.math.sqrt
import kotlin.random.Random

fun simulateGames(agentA: String, agentB: String, games: Int, seed: Long): SimulationReport {
    require(games > 0) { "The number of games must be positive" }
    val rng = Random(seed)
    val results = mutableListOf<MatchResult>()
    var nameA = agentA
    var nameB = agentB
    for (i in 0 until games) {
        // New agents for every game, so no agent remembers the previous game.
        val a = Agents.create(agentA, Random(rng.nextLong()))
        val b = Agents.create(agentB, Random(rng.nextLong()))
        nameA = a.name
        nameB = b.name
        val game = Game(Random(rng.nextLong()), firstPlayer = i % 2)
        results.add(Match(game, listOf(a, b)).play())
    }
    return SimulationReport(nameA, nameB, seed, results)
}

class SimulationReport(
    val nameA: String,
    val nameB: String,
    val seed: Long,
    val results: List<MatchResult>,
) {
    val games: Int = results.size

    // Who won
    val winsA: Int = results.count { it.winner == 0 }
    val winsB: Int = results.count { it.winner == 1 }
    val draws: Int = results.count { it.winner == null }
    val firstPlayerWins: Int = results.count { it.winner != null && it.winner == it.firstPlayer }

    // How the games ended
    val knockouts: Int = results.count { it.reason == EndReason.KNOCKOUT }
    val roundLimitGames: Int = results.count { it.reason == EndReason.ROUND_LIMIT }

    // How long the games lasted (one round = one turn of each player)
    private val rounds: List<Int> = results.map { it.rounds }
    val averageRounds: Double = average(rounds)
    val medianRounds: Double = median(rounds)
    val roundsStandardDeviation: Double = standardDeviation(rounds)
    val shortestGame: Int = rounds.min()
    val longestGame: Int = rounds.max()

    fun percent(count: Int): Double = 100.0 * count / games

    /** Average per game of one statistic of player 0 (A) or 1 (B), e.g. averageOf(0) { it.damageDealt }. */
    fun averageOf(player: Int, statistic: (PlayerStats) -> Int): Double {
        val values = results.map { result -> statistic(result.stats[player]) }
        return average(values)
    }

    fun averageFinalHp(player: Int): Double = average(results.map { it.finalHp[player] })
}

/** Every pairing uses the same seed, so `sim A B N --seed=S` repeats one cell of the tournament. */
fun runTournament(agentNames: List<String>, gamesPerPair: Int, seed: Long): TournamentReport {
    val n = agentNames.size
    val wins = Array(n) { IntArray(n) }          // an n x n table of zeros
    val draws = Array(n) { IntArray(n) }
    val rounds = Array(n) { DoubleArray(n) }
    for (i in 0 until n) {
        for (j in i + 1 until n) {               // each pair once: agent i is A, agent j is B
            val report = simulateGames(agentNames[i], agentNames[j], gamesPerPair, seed)
            wins[i][j] = report.winsA
            wins[j][i] = report.winsB
            draws[i][j] = report.draws
            draws[j][i] = report.draws
            rounds[i][j] = report.averageRounds
            rounds[j][i] = report.averageRounds
        }
    }
    return TournamentReport(agentNames, gamesPerPair, seed, wins, draws, rounds)
}

class TournamentReport(
    val agentNames: List<String>,
    val gamesPerPair: Int,
    val seed: Long,
    val wins: Array<IntArray>,
    val draws: Array<IntArray>,
    val rounds: Array<DoubleArray>,
) {
    val size: Int = agentNames.size

    fun winRate(i: Int, j: Int): Double = 100.0 * wins[i][j] / gamesPerPair

    fun score(i: Int): Double {
        var points = 0.0
        for (j in 0 until size) {
            if (j == i) continue
            points += wins[i][j] + 0.5 * draws[i][j]
        }
        val gamesPlayed = (size - 1) * gamesPerPair
        return 100.0 * points / gamesPlayed
    }

    fun ranking(): List<Int> = (0 until size).sortedByDescending { score(it) }
}

// ---- Small statistics helpers -------------------------------------------------------------------

fun average(values: List<Int>): Double = if (values.isEmpty()) 0.0 else values.sum().toDouble() / values.size

/** The middle value of the sorted list (the average of the two middle values for an even size). */
fun median(values: List<Int>): Double {
    if (values.isEmpty()) return 0.0
    val sorted = values.sorted()
    val middle = sorted.size / 2
    if (sorted.size % 2 == 1) return sorted[middle].toDouble()
    return (sorted[middle - 1] + sorted[middle]) / 2.0
}

/** How far the values are from their average, on average (population standard deviation). */
fun standardDeviation(values: List<Int>): Double {
    if (values.isEmpty()) return 0.0
    val mean = average(values)
    var sumOfSquares = 0.0
    for (v in values) sumOfSquares += (v - mean) * (v - mean)
    return sqrt(sumOfSquares / values.size)
}
