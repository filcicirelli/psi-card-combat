/*
 * =================================================================================================
 *  Game.kt  -  the game engine: the state of a match and the rules        Presented by: Filippo
 * =================================================================================================
 *  WHAT IT IS
 *    The referee. It keeps the state of the two players and it is the ONLY code that changes it,
 *    following Rules.pdf. The rest of the program uses it with this loop:
 *
 *        game.start()
 *        while (!game.isOver) {
 *            val view = game.view(game.currentPlayer)     // what the player can see
 *            val action = <the player chooses>            // an AI agent, or a human
 *            game.apply(action)                           // the engine applies the rules
 *        }
 *
 *    (The loop is written in Match.play() for the terminal and in GameViewModel for Android.)
 *
 *  ONE TURN
 *    start    the player receives 10 coins and the hand is refilled to 4 cards
 *             (the cards not played in the previous turn stay in the hand)
 *    during   the player plays the cards they can pay for, and may refresh while they have coins
 *    end      EndTurn passes the turn to the other player
 *    An attack hits the shield first, then the HP. The game ends at 0 HP (knockout), with a
 *    surrender, or after 50 rounds (more HP wins; equal HP is a draw).
 *
 *  MAIN VARIABLES
 *    players          the two PlayerState objects (index 0 and 1): hp, shield, coins, hand
 *    currentPlayer    whose turn it is: 0 or 1
 *    firstPlayer      who started; if it is not given, a coin toss decides: rng.nextInt(2)
 *    turnNumber       turns started so far (each player's turn counts as one)
 *    round            one round = one turn of each player: round = (turnNumber + 1) / 2
 *    isOver, winner, endReason    the result of the game (winner = null means a draw)
 *    listeners        the functions to call for every GameEvent (the "observer" pattern)
 *    rng              the random number generator: the same seed always gives the same cards
 *
 *  MAIN FUNCTIONS
 *    start()          begins the first turn
 *    addListener(f)   f will be called with every GameEvent (user interfaces, statistics)
 *    legalActions()   what the current player is allowed to do now
 *    view(player)     the GameView of a player: what that player can see (see GameView.kt)
 *    apply(action)    executes one action of the current player (an illegal action is an error)
 *    hp(p), shield(p), coins(p), hand(p)    read-only access, used by the user interfaces
 *    state(p)         direct access to a player's state, only for the tests (SelfTest.kt)
 *    beginTurn(), playCard(), refresh(), endTurn(), finish(), emit()   (private) the rules
 *
 *  KOTLIN NOTE
 *    `private set` = everybody can read the variable, only this class can change it.
 *    `(GameEvent) -> Unit` is the type of a function that receives a GameEvent and returns
 *    nothing: `listeners` is a list of such functions.
 * =================================================================================================
 */
package psi.cardgame.engine

import kotlin.random.Random

/** The state of one player. Only the engine changes it (and the tests, through Game.state()). */
class PlayerState {
    var hp = GameConfig.MAX_HP
    var shield = GameConfig.START_SHIELD
    var coins = 0
    val hand = mutableListOf<Card>()
}

class Game(
    private val rng: Random = Random.Default,
    val firstPlayer: Int = rng.nextInt(2),
) {
    private val players = listOf(PlayerState(), PlayerState())
    private val listeners = mutableListOf<(GameEvent) -> Unit>()

    var currentPlayer = firstPlayer
        private set
    var turnNumber = 0
        private set
    val round: Int
        get() = (turnNumber + 1) / 2

    var isOver = false
        private set
    var winner: Int? = null
        private set
    var endReason: EndReason? = null
        private set

    fun addListener(listener: (GameEvent) -> Unit) {
        listeners.add(listener)
    }

    fun start() {
        beginTurn()
    }

    // ---- Reading the state ----------------------------------------------------------------------

    fun hp(player: Int): Int = players[player].hp
    fun shield(player: Int): Int = players[player].shield
    fun coins(player: Int): Int = players[player].coins
    fun hand(player: Int): List<Card> = players[player].hand.toList()    // a copy, not our list

    internal fun state(player: Int): PlayerState = players[player]

    fun legalActions(): List<Action> {
        if (isOver) return emptyList()
        val me = players[currentPlayer]
        val actions = mutableListOf<Action>()
        for (i in me.hand.indices) {
            if (me.hand[i].cost <= me.coins) actions.add(Action.PlayCard(i))
        }
        if (me.coins >= GameConfig.REFRESH_COST) actions.add(Action.Refresh)
        actions.add(Action.EndTurn)
        actions.add(Action.Surrender)
        return actions
    }

    fun view(player: Int): GameView {
        val me = players[player]
        val opponent = players[1 - player]
        return GameView(
            turnNumber = turnNumber,
            myHp = me.hp,
            myShield = me.shield,
            myCoins = me.coins,
            myHand = me.hand.toList(),
            oppHp = opponent.hp,
            oppShield = opponent.shield,
            oppCoins = opponent.coins,
            legalActions = if (player == currentPlayer) legalActions() else emptyList(),
        )
    }

    // ---- Changing the state ---------------------------------------------------------------------

    fun apply(action: Action) {
        require(action in legalActions()) { "Illegal action $action for player $currentPlayer" }
        when (action) {
            is Action.PlayCard -> playCard(action.handIndex)
            Action.Refresh -> refresh()
            Action.EndTurn -> endTurn()
            Action.Surrender -> finish(1 - currentPlayer, EndReason.SURRENDER)
        }
    }

    private fun beginTurn() {
        turnNumber++
        val me = players[currentPlayer]
        me.coins += GameConfig.INCOME
        while (me.hand.size < GameConfig.HAND_SIZE) {
            me.hand.add(drawCard(rng))
        }
        emit(GameEvent.TurnStarted(currentPlayer, round))
    }

    private fun playCard(handIndex: Int) {
        val me = players[currentPlayer]
        val opponent = players[1 - currentPlayer]
        val card = me.hand.removeAt(handIndex)
        me.coins -= card.cost
        when (card.type) {
            CardType.ATTACK -> {
                val absorbed = minOf(opponent.shield, card.value)            // the shield is hit first
                opponent.shield -= absorbed
                val hpDamage = minOf(opponent.hp, card.value - absorbed)     // the rest hits the HP
                opponent.hp -= hpDamage
                emit(GameEvent.CardPlayed(currentPlayer, card, absorbedByShield = absorbed, hpDamage = hpDamage))
            }
            CardType.SHIELD -> {
                val gained = minOf(card.value, GameConfig.MAX_SHIELD - me.shield)   // stops at 100
                me.shield += gained
                emit(GameEvent.CardPlayed(currentPlayer, card, shieldGained = gained))
            }
            CardType.HEAL -> {
                val healed = minOf(card.value, GameConfig.MAX_HP - me.hp)           // stops at 100
                me.hp += healed
                emit(GameEvent.CardPlayed(currentPlayer, card, healed = healed))
            }
        }
        if (opponent.hp <= 0) finish(currentPlayer, EndReason.KNOCKOUT)
    }

    private fun refresh() {
        val me = players[currentPlayer]
        me.coins -= GameConfig.REFRESH_COST
        me.hand.clear()
        repeat(GameConfig.HAND_SIZE) {
            me.hand.add(drawCard(rng))
        }
        emit(GameEvent.HandRefreshed(currentPlayer))
    }

    private fun endTurn() {
        emit(GameEvent.TurnEnded(currentPlayer))
        if (turnNumber >= 2 * GameConfig.MAX_ROUNDS) {          // the last turn of round 50 is over
            val hp0 = players[0].hp
            val hp1 = players[1].hp
            val winner = if (hp0 > hp1) 0 else if (hp1 > hp0) 1 else null
            finish(winner, EndReason.ROUND_LIMIT)
            return
        }
        currentPlayer = 1 - currentPlayer
        beginTurn()
    }

    private fun finish(winner: Int?, reason: EndReason) {
        isOver = true
        this.winner = winner
        endReason = reason
        emit(GameEvent.GameOver(winner, reason))
    }

    private fun emit(event: GameEvent) {
        for (listener in listeners) {
            listener(event)
        }
    }
}
