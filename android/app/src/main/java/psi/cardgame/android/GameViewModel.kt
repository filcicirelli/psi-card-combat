/*
 * =================================================================================================
 *  GameViewModel.kt  -  the logic of the Android app (no drawing here)     Presented by: Franco
 * =================================================================================================
 *  WHAT IT IS
 *    It connects the game engine and the agents to the screens. In the app nobody plays by hand:
 *    two agents (agentA and agentB) play and the user watches. The screens (GameScreens.kt) only
 *    READ the variables below and CALL the functions when a button is pressed.
 *    A ViewModel survives the rotation of the phone, so nothing is lost when the screen turns.
 *
 *  STATE READ BY THE SCREENS  (`by mutableStateOf`: when the value changes, the screen redraws)
 *    screen           which screen is shown: MENU, WATCH, SIMULATION or TOURNAMENT
 *    agentA, agentB   the names of the two agents chosen in the menu
 *    table            the game being watched, copied after every move (null = no game)
 *    result           e.g. "Heuristic wins (knockout)"; null while the game is running
 *    paused           true when the automatic play is paused
 *    log              the "What happened" list: one LogLine per move, with its reason ("why")
 *    busy             true while many games are being computed
 *    requestedGames   how many games are being computed
 *    simulation, tournament   the results of "Play 100 games" and "Tournament"
 *
 *  PRIVATE VARIABLES
 *    game, players, names   the game being watched, its two agents and their names on screen
 *    autoplay               the coroutine that plays one move every MOVE_PAUSE_MS milliseconds
 *    work                   the coroutine that computes the statistics or the tournament
 *
 *  FUNCTIONS CALLED BY THE BUTTONS
 *    watchGame()                             a new game between agentA and agentB
 *    togglePause(), nextMove(), playToEnd()  control the game being watched
 *    openSimulation(), runSimulation(games)  many games without pauses: the statistics
 *    openTournament(), runTournamentOf(n)    every agent against every other agent
 *    backToMenu()                            stops everything and shows the menu
 *  PRIVATE FUNCTIONS
 *    startAutoplay()      a loop: wait, play one move, until the game is over
 *    playOneMove()        the loop of Match.play(), ONE move at a time:
 *                         players[p].chooseAction(game.view(p)), then game.apply(action)
 *    update()             copies the state of the game into `table` (and `result` at the end)
 *    describe(), effectOf()   turn a GameEvent into one line of the "What happened" list
 *
 *  KOTLIN / ANDROID NOTES
 *    coroutine              code that can wait (delay) without blocking the app.
 *                           viewModelScope.launch { ... } starts one, job.cancel() stops it.
 *    Dispatchers.Default    a background thread: thousands of games are played there, so the
 *                           screen does not freeze; withContext(...) returns their result.
 *    val g = game ?: return    means "if there is no game, stop here".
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

    var screen by mutableStateOf(Screen.MENU)
        private set
    var agentA by mutableStateOf("heuristic")
    var agentB by mutableStateOf("aggressive")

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

    var table by mutableStateOf<Table?>(null)
        private set
    var result by mutableStateOf<String?>(null)
        private set
    var paused by mutableStateOf(false)
        private set
    val log = mutableStateListOf<LogLine>()

    private var game: Game? = null
    private var players: List<Agent> = emptyList()
    private var names: List<String> = emptyList()
    private var autoplay: Job? = null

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

    private fun playOneMove() {
        val g = game ?: return
        if (g.isOver) return
        val player = g.currentPlayer
        val action = players[player].chooseAction(g.view(player))
        g.apply(action)
        update()
    }

    private fun update() {
        val g = game ?: return
        val seats = listOf(
            Seat(names[0], g.hp(0), g.shield(0), g.coins(0), g.hand(0)),
            Seat(names[1], g.hp(1), g.shield(1), g.coins(1), g.hand(1)),
        )
        table = Table(seats, g.round, g.currentPlayer, g.isOver)
        if (g.isOver) result = resultText(g)
    }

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

    var busy by mutableStateOf(false)
        private set
    var requestedGames by mutableStateOf(0)
        private set
    var simulation by mutableStateOf<SimulationReport?>(null)
        private set
    var tournament by mutableStateOf<TournamentReport?>(null)
        private set

    private var work: Job? = null

    fun openSimulation() {
        autoplay?.cancel()
        simulation = null
        screen = Screen.SIMULATION
        runSimulation(100)
    }

    fun openTournament() {
        autoplay?.cancel()
        tournament = null
        screen = Screen.TOURNAMENT
        runTournamentOf(100)
    }

    /** agentA and agentB play [games] games without pauses. A new random seed every time. */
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

    /** Every agent plays [gamesPerPair] games against every other agent. */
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
