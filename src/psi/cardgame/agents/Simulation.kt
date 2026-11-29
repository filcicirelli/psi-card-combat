/*
 * =================================================================================================
 *  Simulation.kt  -  bot vs bot: many games, statistics, tournament            Presented by: Franco
 * =================================================================================================
 *  Plays many games between agents, with no human, and summarises them. Every number in the
 *  README and the wiki was measured here. The games are fair and repeatable:
 *    - the same seed always gives exactly the same games (all the random numbers come from it);
 *    - A and B take turns to start (A starts games 1, 3, 5, ...);
 *    - new agents for every game, so no agent remembers the previous game.
 *
 *    simulateGames(A, B, games, seed)    -> SimulationReport: wins, draws, game length, averages
 *    runTournament(names, games, seed)   -> TournamentReport: every agent against every other
 * =================================================================================================
 */
package psi.cardgame.agents

import psi.cardgame.engine.EndReason
import psi.cardgame.engine.Game
import kotlin.math.sqrt
import kotlin.random.Random

/** Plays [games] games between agentA (player 0) and agentB (player 1). */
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
        val game = Game(Random(rng.nextLong()), firstPlayer = i % 2)      // A and B take turns to start
        results.add(Match(game, listOf(a, b)).play())
    }
    return SimulationReport(nameA, nameB, seed, results)
}

/** The statistics of the games of one simulation. */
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

    /** A count as % of the games. */
    fun percent(count: Int): Double = 100.0 * count / games

    /** Average per game of one statistic of player 0 (A) or 1 (B), e.g. averageOf(0) { it.damageDealt }. */
    fun averageOf(player: Int, statistic: (PlayerStats) -> Int): Double {
        val values = results.map { result -> statistic(result.stats[player]) }
        return average(values)
    }

    /** Average HP of player 0 (A) or 1 (B) at the end of the games. */
    fun averageFinalHp(player: Int): Double = average(results.map { it.finalHp[player] })
}

/**
 * Every agent against every other agent. Every pair uses the same seed, so
 * `sim A B N --seed=S` repeats one cell of the tournament.
 */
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

/** The results as tables: row i = agent i, column j = agent j. */
class TournamentReport(
    val agentNames: List<String>,
    val gamesPerPair: Int,
    val seed: Long,
    val wins: Array<IntArray>,           // wins[i][j] = games agent i won against agent j
    val draws: Array<IntArray>,          // draws[i][j] = draws between i and j
    val rounds: Array<DoubleArray>,      // rounds[i][j] = average length of their games
) {
    val size: Int = agentNames.size

    /** Wins of i against j, in %. */
    fun winRate(i: Int, j: Int): Double = 100.0 * wins[i][j] / gamesPerPair

    /** Points of agent i (win = 1, draw = 0.5), in % of the games it played. */
    fun score(i: Int): Double {
        var points = 0.0
        for (j in 0 until size) {
            if (j == i) continue
            points += wins[i][j] + 0.5 * draws[i][j]
        }
        val gamesPlayed = (size - 1) * gamesPerPair
        return 100.0 * points / gamesPlayed
    }

    /** The agents from the best score to the worst. */
    fun ranking(): List<Int> = (0 until size).sortedByDescending { score(it) }
}

// ---- Small statistics helpers -------------------------------------------------------------------

/** The sum of the values divided by their number. */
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
