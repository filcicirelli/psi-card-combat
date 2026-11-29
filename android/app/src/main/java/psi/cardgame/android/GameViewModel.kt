/*
 * =================================================================================================
 *  GameViewModel.kt  -  the logic of the Android app (no drawing here)         Presented by: Franco
 * =================================================================================================
 *  It connects the engine and the agents to the screens. In the app nobody plays by hand: two
 *  agents (agentA and agentB) play and the user watches. The screens (GameScreens.kt) only READ
 *  the variables below and CALL the functions when a button is pressed.
 *  A ViewModel survives the rotation of the phone, so nothing is lost when the screen turns.
 *
 *  Kotlin / Android:
 *    `by mutableStateOf(...)`  when the value changes, the screen redraws by itself
 *    coroutine                 code that can wait (delay) without blocking the app:
 *                              viewModelScope.launch { ... } starts one, job.cancel() stops it
 *    Dispatchers.Default       a background thread for the many games: the screen does not freeze
 *    val g = game ?: return    means "if there is no game, stop here"
 * =================================================================================================
 */
package psi.cardgame.android

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import psi.cardgame.agents.Agent
import psi.cardgame.agents.Agents
import psi.cardgame.agents.SimulationReport
import psi.cardgame.agents.TournamentReport
import psi.cardgame.agents.runTournament
import psi.cardgame.agents.simulateGames
import psi.cardgame.engine.Card
import psi.cardgame.engine.CardType
import psi.cardgame.engine.EndReason
import psi.cardgame.engine.Game
import psi.cardgame.engine.GameConfig
import psi.cardgame.engine.GameEvent
import kotlin.random.Random

/** The screens of the app. */
enum class Screen { MENU, WATCH, SIMULATION, TOURNAMENT }

/** One player of the game being watched. Both hands are shown: the user only watches. */
data class Seat(val name: String, val hp: Int, val shield: Int, val coins: Int, val hand: List<Card>)

/** The game being watched, at one moment. */
data class Table(val seats: List<Seat>, val round: Int, val currentPlayer: Int, val isOver: Boolean)

/** One line of the "What happened" list. [why] is the reason the agent gave ("" = none). */
data class LogLine(val text: String, val why: String = "", val isTitle: Boolean = false)

/** Pause before each move of the game being watched. */
const val MOVE_PAUSE_MS = 700L

class GameViewModel : ViewModel() {

    // ---- Menu -----------------------------------------------------------------------------------

    var screen by mutableStateOf(Screen.MENU)            // which screen is shown
        private set
    var agentA by mutableStateOf("heuristic")            // the two agents chosen in the menu
    var agentB by mutableStateOf("aggressive")

    /** Stops everything and shows the menu. */
    fun backToMenu() {
        autoplay?.cancel()
        work?.cancel()
        busy = false
        game = null
        table = null
        result = null
        log.clear()
        screen = Screen.MENU
    }

    // ---- Watch one game -------------------------------------------------------------------------

    var table by mutableStateOf<Table?>(null)            // the game being watched, copied after every move
        private set
    var result by mutableStateOf<String?>(null)          // e.g. "Heuristic wins (knockout)"; null while playing
        private set
    var paused by mutableStateOf(false)
        private set
    val log = mutableStateListOf<LogLine>()              // the "What happened" list

    private var game: Game? = null                       // the game being watched (null = none)
    private var players: List<Agent> = emptyList()       // its two agents
    private var names: List<String> = emptyList()        // their names on screen
    private var autoplay: Job? = null                    // the coroutine that plays one move every 700 ms

    /** A new game between agentA and agentB. A coin toss decides who starts. */
    fun watchGame() {
        autoplay?.cancel()
        players = listOf(Agents.create(agentA), Agents.create(agentB))
        names = Agents.displayNames(players[0].name, players[1].name)
        val newGame = Game()
        newGame.addListener { event -> describe(newGame, event) }
        game = newGame
        result = null
        paused = false
        log.clear()
        screen = Screen.WATCH
        log.add(LogLine("${names[newGame.firstPlayer]} starts (coin toss).", isTitle = true))
        newGame.start()
        update()
        startAutoplay()
    }

    /** The Pause / Play button. */
    fun togglePause() {
        val g = game ?: return
        if (g.isOver) return
        paused = !paused
        if (paused) autoplay?.cancel() else startAutoplay()
    }

    /** One move, while the game is paused. */
    fun nextMove() {
        if (paused) playOneMove()
    }

    /** Plays the rest of the game at once. */
    fun playToEnd() {
        autoplay?.cancel()
        val g = game ?: return
        while (!g.isOver) playOneMove()
    }

    /** A loop in a coroutine: wait 700 ms, play one move, until the game is over. */
    private fun startAutoplay() {
        autoplay?.cancel()
        val g = game ?: return
        autoplay = viewModelScope.launch {
            while (!g.isOver) {
                delay(MOVE_PAUSE_MS)
                playOneMove()
            }
        }
    }

    /** The loop of Match.play(), ONE move at a time: the agent on turn decides, the engine applies. */
    private fun playOneMove() {
        val g = game ?: return
        if (g.isOver) return
        val player = g.currentPlayer
        val action = players[player].chooseAction(g.view(player))
        g.apply(action)
        update()
    }

    /** Copies the state of the game into `table` (and `result` at the end): the screen redraws. */
    private fun update() {
        val g = game ?: return
        val seats = listOf(
            Seat(names[0], g.hp(0), g.shield(0), g.coins(0), g.hand(0)),
            Seat(names[1], g.hp(1), g.shield(1), g.coins(1), g.hand(1)),
        )
        table = Table(seats, g.round, g.currentPlayer, g.isOver)
        if (g.isOver) result = resultText(g)
    }

    /** E.g. "Heuristic wins (knockout)", or a draw. */
    private fun resultText(g: Game): String {
        val winner = g.winner
        if (winner == null) return "Draw (same HP after ${GameConfig.MAX_ROUNDS} rounds)"
        val how = when (g.endReason) {
            EndReason.KNOCKOUT -> "knockout"
            EndReason.ROUND_LIMIT -> "more HP after ${GameConfig.MAX_ROUNDS} rounds"
            else -> "the other player gave up"
        }
        return "${names[winner]} wins ($how)"
    }

    // ---- Many games (statistics) and tournament -------------------------------------------------

    var busy by mutableStateOf(false)                    // true while games are being computed
        private set
    var requestedGames by mutableStateOf(0)              // how many games are being computed
        private set
    var simulation by mutableStateOf<SimulationReport?>(null)      // the results of "Play 100 games"
        private set
    var tournament by mutableStateOf<TournamentReport?>(null)      // the results of "Tournament"
        private set

    private var work: Job? = null                        // the coroutine that computes them

    /** Opens the statistics screen and plays 100 games. */
    fun openSimulation() {
        autoplay?.cancel()
        simulation = null
        screen = Screen.SIMULATION
        runSimulation(100)
    }

    /** Opens the tournament screen: 100 games per pair. */
    fun openTournament() {
        autoplay?.cancel()
        tournament = null
        screen = Screen.TOURNAMENT
        runTournamentOf(100)
    }

    /** agentA and agentB play [games] games without pauses, on a background thread. A new seed every time. */
    fun runSimulation(games: Int) {
        work?.cancel()
        busy = true
        requestedGames = games
        val seed = Random.nextLong(1, 100_000)
        work = viewModelScope.launch {
            simulation = withContext(Dispatchers.Default) { simulateGames(agentA, agentB, games, seed) }
            busy = false
        }
    }

    /** Every agent plays [gamesPerPair] games against every other agent, on a background thread. */
    fun runTournamentOf(gamesPerPair: Int) {
        work?.cancel()
        busy = true
        requestedGames = gamesPerPair
        val seed = Random.nextLong(1, 100_000)
        work = viewModelScope.launch {
            tournament = withContext(Dispatchers.Default) { runTournament(Agents.names, gamesPerPair, seed) }
            busy = false
        }
    }

    // ---- The "What happened" list ---------------------------------------------------------------

    /** Turns a GameEvent into one line of the "What happened" list (with the reason of the agent). */
    private fun describe(g: Game, event: GameEvent) {
        when (event) {
            is GameEvent.TurnStarted ->
                log.add(LogLine("Round ${event.round}: ${names[event.player]} (+${GameConfig.INCOME} coins)", isTitle = true))
            is GameEvent.CardPlayed ->
                log.add(LogLine("${names[event.player]} plays ${event.card.name}: ${effectOf(g, event)}", players[event.player].lastReason))
            is GameEvent.HandRefreshed ->
                log.add(LogLine("${names[event.player]} takes new cards (-${GameConfig.REFRESH_COST} coins)", players[event.player].lastReason))
            is GameEvent.TurnEnded ->
                log.add(LogLine("${names[event.player]} ends the turn.", players[event.player].lastReason))
            is GameEvent.GameOver -> {}                  // the result is shown by `result`
        }
    }

    /** What a card did, e.g. "20 damage (5 blocked by the shield) -> Aggressive HP 85". */
    private fun effectOf(g: Game, e: GameEvent.CardPlayed): String {
        val target = 1 - e.player
        return when (e.card.type) {
            CardType.ATTACK -> {
                val blocked = if (e.absorbedByShield > 0) " (${e.absorbedByShield} blocked by the shield)" else ""
                "${e.absorbedByShield + e.hpDamage} damage$blocked -> ${names[target]} HP ${g.hp(target)}"
            }
            CardType.SHIELD -> "+${e.shieldGained} shield (now ${g.shield(e.player)})"
            CardType.HEAL -> "+${e.healed} HP (now ${g.hp(e.player)})"
        }
    }
}
