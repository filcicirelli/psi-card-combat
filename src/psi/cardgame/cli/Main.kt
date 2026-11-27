/*
 * =================================================================================================
 *  Main.kt  -  the start of the program: commands and menu (terminal)     Presented by: Filippo
 * =================================================================================================
 *  WHAT IT IS
 *    main() reads the command line and starts what was asked. Without a command it shows the menu.
 *      ./run.sh                          the menu
 *      ./run.sh play [easy|normal|hard]  play against the computer
 *      ./run.sh watch A B                watch two agents play one game, with the reason of every move
 *      ./run.sh sim A B [N]              bot vs bot: N games and their statistics
 *      ./run.sh tournament [N]           every agent against every other, N games per pair
 *      ./run.sh agents | rules | test    the list of agents, the rules, the self-test
 *    Options: --seed=N (the same games every time), --fast (no pauses), --no-color.
 *
 *  VARIABLES
 *    USAGE        the help text printed for a wrong command
 *    Options      the options read from the command line: seed (null = random) and fast
 *    LEVELS       the 3 difficulty levels: Easy = aggressive, Normal = heuristic, Hard = strategist
 *
 *  FUNCTIONS
 *    main(args)                  reads the options and the command, then calls one of the functions below
 *    menu(opts)                  the numbered menu, repeated until the user chooses 0 (exit)
 *    ask(prompt)                 prints a question and reads one line (null when the input ends)
 *    askNumber, chooseAgent, chooseLevel   read a number, an agent, a difficulty level
 *    play(level, opts)           a game human vs computer: the human is a ConsoleHumanAgent
 *    watch(a, b, opts)           a game between two agents, told by the Narrator
 *    simulate(a, b, games, opts) + printReport(report)     bot vs bot statistics
 *    tournament(n, opts) + printTournament(t) + printTable(...)   the tournament tables
 *    printAgents()               the numbered list of the agents
 *    f1(x)                       a number with one decimal, e.g. 19.3 (always with a dot)
 * =================================================================================================
 */
package psi.cardgame.cli

import psi.cardgame.agents.Agents
import psi.cardgame.agents.Match
import psi.cardgame.agents.PlayerStats
import psi.cardgame.agents.SimulationReport
import psi.cardgame.agents.TournamentReport
import psi.cardgame.agents.runTournament
import psi.cardgame.agents.simulateGames
import psi.cardgame.engine.Game
import psi.cardgame.engine.GameConfig
import java.util.Locale
import kotlin.random.Random
import kotlin.system.exitProcess

private val USAGE = """
    |Usage: ./run.sh [command] [options]
    |  (no command)         the menu
    |  play [level]         play against the computer: easy, normal (default) or hard
    |  watch <A> <B>        watch two strategies play one game
    |  sim <A> <B> [N]      bot vs bot: N games between two strategies (default 1000), with statistics
    |  tournament [N]       every strategy against every other, N games for each pair (default 500)
    |  agents               list the strategies
    |  rules                how to play, with the card table
    |  test                 check that the game and the strategies follow the rules
    |Options: --seed=N (the same games every time)  --fast (no pauses)  --no-color (no colours)
    |Strategies: ${Agents.names.joinToString()}
""".trimMargin()

class Options(val seed: Long?, val fast: Boolean)

fun main(args: Array<String>) {
    // Split the arguments into options (they start with "--") and words (the command and its values)
    val words = mutableListOf<String>()
    var seed: Long? = null
    var fast = false
    var colors = Ansi.terminalSupportsColors()
    for (arg in args) {
        if (arg.startsWith("--seed=")) {
            seed = arg.removePrefix("--seed=").toLongOrNull()
        } else if (arg == "--fast") {
            fast = true
        } else if (arg == "--no-color") {
            colors = false
        } else if (arg.startsWith("--")) {                    // --help, or an option we do not know
            println(USAGE)
            return
        } else {
            words.add(arg)
        }
    }
    Ansi.enabled = colors
    val opts = Options(seed, fast)

    try {
        when (words.getOrNull(0)) {
            null -> menu(opts)
            "play" -> play(words.getOrElse(1) { "normal" }, opts)
            "watch" -> watch(words.getOrElse(1) { "heuristic" }, words.getOrElse(2) { "aggressive" }, opts)
            "sim" -> simulate(words.getOrElse(1) { "defensive" }, words.getOrElse(2) { "aggressive" }, numberAt(words, 3, 1000), opts)
            "tournament" -> tournament(numberAt(words, 1, 500), opts)
            "agents" -> printAgents()
            "rules" -> printHowToPlay()
            "test" -> if (!SelfTest.run()) exitProcess(1)
            else -> println(USAGE)
        }
    } catch (e: IllegalArgumentException) {                    // e.g. the name of an agent that does not exist
        println(e.message)
        println(USAGE)
        exitProcess(2)
    }
}

/** The word at [index] as a number, or [default] if it is missing or not a number. */
private fun numberAt(words: List<String>, index: Int, default: Int): Int {
    if (index >= words.size) return default
    return words[index].toIntOrNull() ?: default
}

// ---- Menu ---------------------------------------------------------------------------------------

private fun menu(opts: Options) {
    while (true) {
        println()
        println(Ansi.bold("PSI CARD COMBAT"))
        println("  1  Play against the computer")
        println("  2  Watch two computer players")
        println("  3  Bot vs Bot: many games between two strategies, with statistics")
        println("  4  Tournament: every strategy against every other")
        println("  5  How to play")
        println("  0  Exit")
        val choice = ask("Choose a number: ") ?: return          // null: the input ended, so we stop
        when (choice) {
            "1" -> play(chooseLevel(), opts)
            "2" -> {
                printAgents()
                val a = chooseAgent("First player", "heuristic")
                val b = chooseAgent("Second player", "aggressive")
                watch(a, b, opts)
            }
            "3" -> {
                printAgents()
                val a = chooseAgent("First strategy", "defensive")
                val b = chooseAgent("Second strategy", "aggressive")
                val games = askNumber("How many games", 100)
                simulate(a, b, games, opts)
            }
            "4" -> tournament(askNumber("How many games for each pair of strategies", 200), opts)
            "5" -> printHowToPlay()
            "0", "q" -> return
            else -> {
                println("  Type a number from 0 to 5.")
                continue
            }
        }
        // Keep the results on the screen until the user has read them.
        ask(Ansi.dim("\nPress Enter to go back to the menu.")) ?: return
    }
}

private fun ask(prompt: String): String? {
    print(prompt)
    System.out.flush()
    val line = readlnOrNull() ?: return null
    return line.trim()
}

/** Reads a positive number. Enter (or a wrong answer) gives [default]. */
private fun askNumber(question: String, default: Int): Int {
    val answer = ask("$question (Enter = $default): ") ?: return default
    val number = answer.toIntOrNull()
    if (number != null && number > 0) return number
    if (answer.isNotEmpty()) println("  Not a valid number, using $default.")
    return default
}

/** "heuristic" -> "Heuristic" */
private fun capitalized(name: String): String = name.replaceFirstChar { it.uppercase() }

private fun printAgents() {
    println()
    println(Ansi.bold("Strategies"))
    for (i in Agents.names.indices) {
        val name = Agents.names[i]
        println("  ${i + 1}  ${capitalized(name).padEnd(11)} ${Ansi.dim(Agents.descriptions.getValue(name))}")
    }
}

/** Reads the choice of a strategy: its number in the list of printAgents(), or its name. Enter = [default]. */
private fun chooseAgent(question: String, default: String): String {
    while (true) {
        val answer = ask("$question, 1-${Agents.names.size} (Enter = ${capitalized(default)}): ") ?: return default
        if (answer.isEmpty()) return default
        val number = answer.toIntOrNull()
        if (number != null && number >= 1 && number <= Agents.names.size) return Agents.names[number - 1]
        if (answer.lowercase() in Agents.names) return answer.lowercase()
        println("  Type a number from 1 to ${Agents.names.size}.")
    }
}

// ---- Difficulty levels --------------------------------------------------------------------------

/** A difficulty level for the human player. Each level is played by one of the strategies. */
private class Level(val name: String, val agent: String, val description: String)

private val LEVELS = listOf(
    Level("Easy", "aggressive", "the computer always attacks and almost never defends"),
    Level("Normal", "heuristic", "the computer attacks, defends and saves coins when it makes sense"),
    Level("Hard", "strategist", "the computer saves coins safely, then wins in one big turn"),
)

/** "easy" -> "aggressive", "hard" -> "strategist"; the name of a strategy is returned unchanged. */
private fun agentForLevel(name: String): String {
    for (level in LEVELS) {
        if (level.name.equals(name, ignoreCase = true)) return level.agent
    }
    return name
}

/** Asks for the difficulty and returns the strategy that plays it. Enter = Normal. */
private fun chooseLevel(): String {
    println()
    println(Ansi.bold("Difficulty"))
    for (i in LEVELS.indices) {
        println("  ${i + 1}  ${LEVELS[i].name.padEnd(7)} ${Ansi.dim(LEVELS[i].description)}")
    }
    while (true) {
        val answer = ask("Choose 1, 2 or 3 (Enter = 2): ") ?: return LEVELS[1].agent
        if (answer.isEmpty()) return LEVELS[1].agent
        val number = answer.toIntOrNull()
        if (number != null && number >= 1 && number <= LEVELS.size) return LEVELS[number - 1].agent
        println("  Type 1, 2 or 3.")
    }
}

// ---- Playing and watching -----------------------------------------------------------------------

/** With a seed the games are always the same; without one they are different every time. */
private fun randomFor(opts: Options): Random {
    if (opts.seed == null) return Random.Default
    return Random(opts.seed)
}

/** A game between the human (player 0) and the computer. [level] is a difficulty level or the name of a strategy. */
private fun play(level: String, opts: Options) {
    val rng = randomFor(opts)
    val computer = Agents.create(agentForLevel(level), Random(rng.nextLong()))
    val game = Game(Random(rng.nextLong()))
    val names = listOf("You", "Computer")
    val players = listOf(ConsoleHumanAgent("You", "Computer"), computer)
    val narrator = Narrator(game, names, players, humanSeat = 0, delayMs = if (opts.fast) 0 else 700)
    game.addListener { event -> narrator.onEvent(event) }
    println()
    println(Ansi.bold(if (game.firstPlayer == 0) "You start (coin toss)." else "The computer starts (coin toss)."))
    println(Ansi.dim("The computer plays the ${computer.name} strategy. Type H at any time to read the rules."))
    Match(game, players).play()
}

/** One game between two strategies, move by move, with the reason of every move. */
private fun watch(a: String, b: String, opts: Options) {
    val rng = randomFor(opts)
    val players = listOf(Agents.create(a, Random(rng.nextLong())), Agents.create(b, Random(rng.nextLong())))
    val names = Agents.displayNames(players[0].name, players[1].name)
    val game = Game(Random(rng.nextLong()))
    val narrator = Narrator(game, names, players, humanSeat = null, delayMs = if (opts.fast) 0 else 250)
    game.addListener { event -> narrator.onEvent(event) }
    println()
    println(Ansi.bold("${names[game.firstPlayer]} starts (coin toss)."))
    Match(game, players).play()
}

// ---- Bot vs bot ---------------------------------------------------------------------------------

/** A number with one decimal and a dot as separator (the same on every computer). */
private fun f1(x: Double): String = String.format(Locale.ROOT, "%.1f", x)

/** "1 game", "5 games" */
private fun gamesText(count: Int): String = if (count == 1) "1 game" else "$count games"

private fun simulate(a: String, b: String, games: Int, opts: Options) {
    val seed = opts.seed ?: 42                                // the default seed is 42
    println(Ansi.dim("\nPlaying ${gamesText(games)}..."))
    val start = System.currentTimeMillis()
    val report = simulateGames(a, b, games, seed)
    val seconds = (System.currentTimeMillis() - start) / 1000.0
    printReport(report)
    println(Ansi.dim("  (seed $seed, computed in ${f1(seconds)} s)"))
}

private fun printReport(r: SimulationReport) {
    val names = Agents.displayNames(r.nameA, r.nameB)
    val width = maxOf(12, names[0].length + 2, names[1].length + 2)

    /** "  Defensive               98 games   98.0%" */
    fun countLine(label: String, count: Int) {
        val unit = if (count == 1) "game " else "games"
        println("  ${label.padEnd(20)}${count.toString().padStart(6)} $unit ${f1(r.percent(count)).padStart(6)}%")
    }

    /** "  On average            19.3 rounds" */
    fun roundsLine(label: String, value: String, note: String = "") {
        println("  ${label.padEnd(20)}${value.padStart(6)} rounds" + Ansi.dim(note))
    }

    /** One line of the last table: the average of one statistic for each player. */
    fun averageLine(label: String, statistic: (PlayerStats) -> Int) {
        println("  ${label.padEnd(26)}${f1(r.averageOf(0, statistic)).padStart(width)}${f1(r.averageOf(1, statistic)).padStart(width)}")
    }

    println()
    println(Ansi.bold("${names[0].uppercase()} vs ${names[1].uppercase()}: ${gamesText(r.games)}") +
        Ansi.dim("  (they take turns to start)"))

    println()
    println(Ansi.bold(" Who won"))
    countLine(names[0], r.winsA)
    countLine(names[1], r.winsB)
    countLine("Draw", r.draws)
    val decisive = r.games - r.draws
    if (decisive > 0) {
        println(Ansi.dim("  The player who started won ${f1(100.0 * r.firstPlayerWins / decisive)}% of the games with a winner."))
    }

    println()
    println(Ansi.bold(" How long a game lasted") + Ansi.dim("  (1 round = one turn of each player)"))
    roundsLine("On average", f1(r.averageRounds))
    roundsLine("Median", f1(r.medianRounds), "   (half of the games were shorter)")
    roundsLine("Standard deviation", f1(r.roundsStandardDeviation), "   (how much the length changes)")
    roundsLine("Shortest game", r.shortestGame.toString())
    roundsLine("Longest game", r.longestGame.toString())
    countLine("Ended by knockout", r.knockouts)
    countLine("Reached round ${GameConfig.MAX_ROUNDS}", r.roundLimitGames)

    println()
    println(Ansi.bold(" Average per game".padEnd(28) + names[0].padStart(width) + names[1].padStart(width)))
    averageLine("Damage dealt") { it.damageDealt }
    averageLine("  of which to HP") { it.damageToHp }
    averageLine("  of which to the shield") { it.damageToShield }
    averageLine("Shield gained") { it.shieldGained }
    averageLine("HP healed") { it.hpHealed }
    averageLine("Attack cards played") { it.attackCards }
    averageLine("Shield cards played") { it.shieldCards }
    averageLine("Heal cards played") { it.healCards }
    averageLine("New cards (refresh)") { it.refreshes }
    averageLine("Coins spent") { it.coinsSpent }
    println("  ${"HP at the end".padEnd(26)}${f1(r.averageFinalHp(0)).padStart(width)}${f1(r.averageFinalHp(1)).padStart(width)}")
}

private fun tournament(gamesPerPair: Int, opts: Options) {
    val seed = opts.seed ?: 42
    val pairs = Agents.names.size * (Agents.names.size - 1) / 2
    println(Ansi.dim("\nPlaying $pairs pairs of strategies, ${gamesText(gamesPerPair)} each..."))
    val start = System.currentTimeMillis()
    val t = runTournament(Agents.names, gamesPerPair, seed)
    val seconds = (System.currentTimeMillis() - start) / 1000.0
    printTournament(t)
    println(Ansi.dim("  (seed $seed, computed in ${f1(seconds)} s)"))
}

private fun printTournament(t: TournamentReport) {
    val names = t.agentNames.map { capitalized(it) }
    val gamesPlayed = (t.size - 1) * t.gamesPerPair          // games of one strategy, against all the others

    println()
    println(Ansi.bold("TOURNAMENT: ${t.size} strategies, ${gamesText(t.gamesPerPair)} for each pair") +
        Ansi.dim("  (each strategy plays $gamesPlayed games)"))

    println()
    println(Ansi.bold(" Ranking") + Ansi.dim("  (score = wins + half of the draws, in % of the games played)"))
    println(Ansi.dim("".padEnd(17) + "score".padStart(7) + "won".padStart(9) + "draws".padStart(9) + "lost".padStart(9)))
    val ranking = t.ranking()
    for (place in ranking.indices) {
        val i = ranking[place]
        var won = 0
        var lost = 0
        for (j in 0 until t.size) {
            if (j == i) continue
            won += t.wins[i][j]
            lost += t.wins[j][i]
        }
        val draws = gamesPlayed - won - lost
        println("  ${place + 1}. ${names[i].padEnd(12)}${f1(t.score(i)).padStart(6)}%" +
            won.toString().padStart(9) + draws.toString().padStart(9) + lost.toString().padStart(9))
    }

    println()
    println(Ansi.bold(" Wins in %") + Ansi.dim("  (how often the strategy on the left beat the one above)"))
    printTable(names) { i, j -> f1(t.winRate(i, j)) }

    println()
    println(Ansi.bold(" Average length of a game, in rounds"))
    printTable(names) { i, j -> f1(t.rounds[i][j]) }
}

/** A table with one row and one column for each strategy; [cell] gives the text of row i, column j. */
private fun printTable(names: List<String>, cell: (Int, Int) -> String) {
    var header = "".padEnd(14)
    for (name in names) header += name.take(6).padStart(8)
    println(Ansi.dim(header))
    for (i in names.indices) {
        var row = "  ${names[i].padEnd(12)}"
        for (j in names.indices) {
            val text = if (i == j) "-" else cell(i, j)
            row += text.padStart(8)
        }
        println(row)
    }
}
