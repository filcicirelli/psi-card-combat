/*
 * =================================================================================================
 *  Game.kt  -  the game engine: the state of a match and the rules            Presented by: Filippo
 * =================================================================================================
 *  The referee. It keeps the state of the two players and it is the ONLY code that changes it.
 *  The rest of the program uses it with this loop (in Match.play() and in GameViewModel):
 *
 *      game.start()
 *      while (!game.isOver) {
 *          val view = game.view(game.currentPlayer)     // 1. what the player can see
 *          val action = <the player chooses>            // 2. an AI agent, or a human, decides
 *          game.apply(action)                           // 3. the engine applies the rules
 *      }
 *
 *  One turn: +10 coins and the hand refilled to 4 cards -> play cards / refresh -> EndTurn.
 *  An attack hits the shield first, then the HP. The game ends at 0 HP (knockout), with a
 *  surrender, or after 50 rounds (more HP wins, equal HP is a draw).
 *
 *  Kotlin: `private set` = everybody can read the variable, only this class can change it.
 *          `(GameEvent) -> Unit` = a function that receives a GameEvent and returns nothing.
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

/** rng gives every random number (the same seed gives the same cards). firstPlayer: a coin toss if not given. */
class Game(
    private val rng: Random = Random.Default,
    val firstPlayer: Int = rng.nextInt(2),
) {
    private val players = listOf(PlayerState(), PlayerState())        // player 0 and player 1
    private val listeners = mutableListOf<(GameEvent) -> Unit>()      // who wants to hear the events

    var currentPlayer = firstPlayer          // whose turn it is: 0 or 1
        private set
    var turnNumber = 0                       // turns started so far (each player's turn counts as one)
        private set
    val round: Int                           // one round = one turn of each player
        get() = (turnNumber + 1) / 2

    var isOver = false
        private set
    var winner: Int? = null                  // 0 or 1; null = a draw
        private set
    var endReason: EndReason? = null
        private set

    /** The listener will be called with every GameEvent (the "observer" pattern). */
    fun addListener(listener: (GameEvent) -> Unit) {
        listeners.add(listener)
    }

    /** Begins the first turn. */
    fun start() {
        beginTurn()
    }

    // ---- Reading the state ----------------------------------------------------------------------

    fun hp(player: Int): Int = players[player].hp
    fun shield(player: Int): Int = players[player].shield
    fun coins(player: Int): Int = players[player].coins
    fun hand(player: Int): List<Card> = players[player].hand.toList()    // a copy, not our list

    /** Direct access to a player's state: only for the tests (SelfTest.kt). */
    internal fun state(player: Int): PlayerState = players[player]

    /** What the current player may do now: the cards it can pay for, Refresh (3+ coins), EndTurn, Surrender. */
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

    /** What one player can see: its own hand, but only the public numbers of the opponent. */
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

    /** Executes one action of the current player. All the rules are checked here: an illegal action is an error. */
    fun apply(action: Action) {
        require(action in legalActions()) { "Illegal action $action for player $currentPlayer" }
        when (action) {
            is Action.PlayCard -> playCard(action.handIndex)
            Action.Refresh -> refresh()
            Action.EndTurn -> endTurn()
            Action.Surrender -> finish(1 - currentPlayer, EndReason.SURRENDER)
        }
    }

    /** Start of a turn: +10 coins, then the hand is refilled to 4 cards. */
    private fun beginTurn() {
        turnNumber++
        val me = players[currentPlayer]
        me.coins += GameConfig.INCOME
        while (me.hand.size < GameConfig.HAND_SIZE) {
            me.hand.add(drawCard(rng))
        }
        emit(GameEvent.TurnStarted(currentPlayer, round))
    }

    /** Pays for the card and applies its effect. */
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
        if (opponent.hp <= 0) finish(currentPlayer, EndReason.KNOCKOUT)          // knockout: the game ends at once
    }

    /** Pays 3 coins, throws the hand away and draws 4 new cards. */
    private fun refresh() {
        val me = players[currentPlayer]
        me.coins -= GameConfig.REFRESH_COST
        me.hand.clear()
        repeat(GameConfig.HAND_SIZE) {
            me.hand.add(drawCard(rng))
        }
        emit(GameEvent.HandRefreshed(currentPlayer))
    }

    /** After the last turn of round 50 the game ends; otherwise the other player starts its turn. */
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

    /** Ends the game and announces the result. */
    private fun finish(winner: Int?, reason: EndReason) {
        isOver = true
        this.winner = winner
        endReason = reason
        emit(GameEvent.GameOver(winner, reason))
    }

    /** Sends the event to every listener. */
    private fun emit(event: GameEvent) {
        for (listener in listeners) {
            listener(event)
        }
    }
}
