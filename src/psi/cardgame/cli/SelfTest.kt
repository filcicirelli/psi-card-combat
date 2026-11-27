/*
 * =================================================================================================
 *  SelfTest.kt  -  automatic checks of the rules and of the agents          Presented by: Oskar
 * =================================================================================================
 *  WHAT IT IS
 *    32 automatic checks, run with ./run.sh test. They prove that the engine follows Rules.pdf
 *    (and our team choices) and that the agents decide as described. Every check prepares a
 *    situation, does one action, and compares the result with the expected one: PASS or FAIL.
 *
 *  GROUPS OF CHECKS
 *    engineChecks()     the rules: start of the game, attack against the shield, maximum shield
 *                       and HP, costs, refresh, cards kept in the hand, knockout, round limit,
 *                       surrender, and the drop chances measured on 200,000 random cards
 *    toolChecks()       the helpers of AgentTools.kt: 16 combinations, strongest attack, threat,
 *                       turns to wait
 *    decisionChecks()   single decisions of the agents in hand-made situations
 *                       (Heuristic: LETHAL, SURVIVE, SAVE; Strategist: FINISH, LAST TURN, SAVE)
 *    allAgentsCheck()   every agent against every agent, 20 games each (7 x 7 x 20 = 980 games):
 *                       all must end normally, with no illegal action
 *
 *  HELPERS
 *    check(name, ok)    prints PASS or FAIL and counts the results (passed, failed)
 *    setup(hand, coins) a started game where player 0 is on turn with the given hand and coins
 *                       (it changes the state directly through Game.state(), only allowed in tests)
 *    viewOf(...)        a GameView built by hand: it tests one decision without playing a game
 *    run()              runs all the checks; returns true if all of them passed
 * =================================================================================================
 */
package psi.cardgame.cli

import psi.cardgame.agents.Agents
import psi.cardgame.agents.HeuristicAgent
import psi.cardgame.agents.Match
import psi.cardgame.agents.StrategistAgent
import psi.cardgame.agents.allCombinations
import psi.cardgame.agents.expectedThreat
import psi.cardgame.agents.strongestAttack
import psi.cardgame.agents.turnsToAfford
import psi.cardgame.engine.Action
import psi.cardgame.engine.Card
import psi.cardgame.engine.CardType
import psi.cardgame.engine.EndReason
import psi.cardgame.engine.Game
import psi.cardgame.engine.GameConfig
import psi.cardgame.engine.GameView
import psi.cardgame.engine.Rarity
import psi.cardgame.engine.drawCard
import java.util.Locale
import kotlin.math.abs
import kotlin.random.Random

object SelfTest {
    private var passed = 0
    private var failed = 0

    private fun check(name: String, ok: Boolean) {
        if (ok) passed++ else failed++
        println("  ${if (ok) Ansi.green("PASS") else Ansi.red("FAIL")}  $name")
    }

    private fun setup(hand: List<Card>, coins: Int): Game {
        val game = Game(Random(7), firstPlayer = 0)
        game.start()
        game.state(0).hand.clear()
        game.state(0).hand.addAll(hand)
        game.state(0).coins = coins
        return game
    }

    private fun viewOf(
        hand: List<Card>,
        coins: Int,
        hp: Int = 100,
        shield: Int = 0,
        oppHp: Int = 100,
        oppShield: Int = 0,
        oppCoins: Int = 0,
        turnNumber: Int = 3,
    ): GameView {
        val legal = mutableListOf<Action>()
        for (i in hand.indices) {
            if (hand[i].cost <= coins) legal.add(Action.PlayCard(i))
        }
        if (coins >= GameConfig.REFRESH_COST) legal.add(Action.Refresh)
        legal.add(Action.EndTurn)
        legal.add(Action.Surrender)
        return GameView(
            turnNumber = turnNumber, myHp = hp, myShield = shield, myCoins = coins, myHand = hand,
            oppHp = oppHp, oppShield = oppShield, oppCoins = oppCoins, legalActions = legal,
        )
    }

    fun run(): Boolean {
        passed = 0
        failed = 0
        println(Ansi.bold("\nRule self-test"))
        engineChecks()
        println(Ansi.bold(" Agent tools"))
        toolChecks()
        println(Ansi.bold(" Agent decisions"))
        decisionChecks()
        println(Ansi.bold(" All agents"))
        allAgentsCheck()
        if (failed == 0) {
            println(Ansi.green("All $passed checks passed."))
        } else {
            println(Ansi.red("$failed of ${passed + failed} checks failed."))
        }
        return failed == 0
    }

    private fun engineChecks() {
        val g = Game(Random(1), firstPlayer = 0)
        g.start()
        check("start: 100 HP and 0 shield for both", g.hp(0) == 100 && g.shield(0) == 0 && g.hp(1) == 100 && g.shield(1) == 0)
        check("start: first player gets 10 coins and 4 cards", g.coins(0) == 10 && g.hand(0).size == 4)
        check("start: second player has nothing until their turn", g.coins(1) == 0 && g.hand(1).isEmpty())

        val atk = setup(listOf(Card(CardType.ATTACK, Rarity.RARE)), 10)
        atk.state(1).shield = 15
        atk.apply(Action.PlayCard(0))
        check("attack: shield absorbs first, rest goes to HP (20 dmg vs 15 shield)", atk.shield(1) == 0 && atk.hp(1) == 95)
        check("attack: cost paid (10 - 5 = 5 coins)", atk.coins(0) == 5)
        check("attack: played card leaves the hand", atk.hand(0).isEmpty())

        val sh = setup(listOf(Card(CardType.SHIELD, Rarity.LEGENDARY)), 20)
        sh.state(0).shield = 90
        sh.apply(Action.PlayCard(0))
        check("shield: capped at 100", sh.shield(0) == 100)

        val heal = setup(listOf(Card(CardType.HEAL, Rarity.RARE)), 10)
        heal.state(0).hp = 95
        heal.apply(Action.PlayCard(0))
        check("heal: capped at 100 HP", heal.hp(0) == 100)

        val poor = setup(listOf(Card(CardType.ATTACK, Rarity.COMMON)), 2)
        check("cannot play a card without enough coins", Action.PlayCard(0) !in poor.legalActions())
        check("cannot refresh with less than 3 coins", Action.Refresh !in poor.legalActions())

        val ref = setup(listOf(Card(CardType.HEAL, Rarity.COMMON)), 5)
        ref.apply(Action.Refresh)
        check("refresh: costs 3 coins and gives 4 new cards", ref.coins(0) == 2 && ref.hand(0).size == 4)

        val keep = setup(listOf(Card(CardType.ATTACK, Rarity.EPIC)), 7)
        keep.apply(Action.EndTurn)
        keep.apply(Action.EndTurn)
        check("unplayed cards stay and the hand is refilled to 4", keep.hand(0).size == 4 && keep.hand(0)[0] == Card(CardType.ATTACK, Rarity.EPIC))
        check("unspent coins are saved (7 + 10 = 17)", keep.coins(0) == 17)
        check("turns alternate", keep.currentPlayer == 0 && keep.round == 2)

        val ko = setup(listOf(Card(CardType.ATTACK, Rarity.COMMON)), 10)
        ko.state(1).hp = 10
        ko.apply(Action.PlayCard(0))
        check("knockout ends the game at once", ko.isOver && ko.winner == 0 && ko.endReason == EndReason.KNOCKOUT && ko.hp(1) == 0)

        // 50 rounds = 100 turns: both players only end their turns, player 1 has less HP
        val limit = setup(emptyList(), 0)
        limit.state(1).hp = 60
        repeat(2 * GameConfig.MAX_ROUNDS) { limit.apply(Action.EndTurn) }
        check("round limit: after 50 rounds more HP wins", limit.isOver && limit.winner == 0 && limit.endReason == EndReason.ROUND_LIMIT)

        val sur = setup(emptyList(), 0)
        sur.apply(Action.Surrender)
        check("surrender gives the win to the opponent", sur.isOver && sur.winner == 1)

        // Draw 200,000 random cards and count the rarities and the types
        val rng = Random(3)
        val draws = 200_000
        val rarityCounts = IntArray(Rarity.entries.size)
        val typeCounts = IntArray(CardType.entries.size)
        repeat(draws) {
            val card = drawCard(rng)
            rarityCounts[card.rarity.ordinal]++
            typeCounts[card.type.ordinal]++
        }
        var measured = ""
        var ratesOk = true
        for (rarity in Rarity.entries) {
            val percent = 100.0 * rarityCounts[rarity.ordinal] / draws
            if (measured.isNotEmpty()) measured += " / "
            measured += String.format(Locale.ROOT, "%.1f", percent)
            if (abs(percent - rarity.dropChance) >= 0.5) ratesOk = false
        }
        check("drop rates 50/25/15/8/2 % (measured $measured)", ratesOk)
        check("card types equally likely", typeCounts.all { count -> abs(100.0 * count / draws - 33.33) < 0.5 })
    }

    private fun toolChecks() {
        check("a hand of 4 cards has 16 combinations", allCombinations(listOf(0, 1, 2, 3)).size == 16)

        // Legendary 85 dmg (18 coins), Common 10 dmg (3), Rare 20 dmg (5). With 10 coins the best is Common + Rare.
        val hand = listOf(Card(CardType.ATTACK, Rarity.LEGENDARY), Card(CardType.ATTACK, Rarity.COMMON), Card(CardType.ATTACK, Rarity.RARE))
        check("strongest attack with 10 coins: Common + Rare (30 dmg, 8 coins)", strongestAttack(hand, listOf(0, 1, 2), 10) == listOf(1, 2))
        check("strongest attack with 20 coins: the Legendary (85 dmg)", strongestAttack(hand, listOf(0, 1, 2), 20) == listOf(0))

        check("threat of an opponent with 6 coins: (6 + 10) x 4.5 = 72", expectedThreat(viewOf(emptyList(), 0, oppCoins = 6), 4.5) == 72)
        check("a card of 18 coins with 9 coins: 1 turn to wait", turnsToAfford(18, 9) == 1)
        check("a card of 5 coins with 9 coins: no wait", turnsToAfford(5, 9) == 0)
    }

    private fun decisionChecks() {
        val h = HeuristicAgent()

        // LETHAL: 20 damage against an opponent with 15 HP
        val lethal = h.chooseAction(viewOf(listOf(Card(CardType.ATTACK, Rarity.RARE)), 10, oppHp = 15))
        check("heuristic LETHAL: attacks when the attack kills", lethal == Action.PlayCard(0) && h.lastReason.startsWith("LETHAL"))

        // SURVIVE: 30 HP, no shield, the opponent will have 20 coins (threat 90). Shields 45 + 25 cover the gap.
        val danger = listOf(Card(CardType.ATTACK, Rarity.EPIC), Card(CardType.SHIELD, Rarity.VERY_RARE), Card(CardType.SHIELD, Rarity.RARE))
        val survive = h.chooseAction(viewOf(danger, 12, hp = 30, oppCoins = 10))
        check("heuristic SURVIVE: shields up instead of attacking", survive == Action.PlayCard(1) && h.lastReason.startsWith("SURVIVE"))

        // SAVE: a Legendary attack (18 coins) with 9 coins, not in danger: keep the coins
        val save = h.chooseAction(viewOf(listOf(Card(CardType.ATTACK, Rarity.LEGENDARY)), 9, shield = 50))
        check("heuristic SAVE: keeps the coins for a Legendary attack", save == Action.EndTurn && h.lastReason.startsWith("SAVE"))

        // Strategist: 70 saved coins x 3 = 210 >= 100 shield + 100 HP, so it bursts (no attack card: it refreshes)
        val s1 = StrategistAgent()
        val burst = s1.chooseAction(viewOf(listOf(Card(CardType.HEAL, Rarity.COMMON)), 70, oppShield = 100))
        check("strategist FINISH: bursts when the saved coins can knock out", burst == Action.Refresh && s1.lastReason.contains("saved coins"))

        // Strategist: last turn of the game (turn 99 of 100), it spends everything
        val s2 = StrategistAgent()
        val last = s2.chooseAction(viewOf(listOf(Card(CardType.ATTACK, Rarity.COMMON)), 20, oppShield = 100, turnNumber = 99))
        check("strategist LAST TURN: attacks with everything", last == Action.PlayCard(0) && s2.lastReason.contains("last turn"))

        // Strategist: a normal turn, safe: it saves
        val s3 = StrategistAgent()
        val normal = s3.chooseAction(viewOf(listOf(Card(CardType.ATTACK, Rarity.COMMON)), 20, shield = 100))
        check("strategist SAVE: keeps the coins on a normal turn", normal == Action.EndTurn && s3.lastReason.contains("SAVE"))
    }

    private fun allAgentsCheck() {
        var finished = 0
        var illegal = 0
        for (a in Agents.names) {
            for (b in Agents.names) {
                for (i in 0 until 20) {
                    val game = Game(Random(i * 31L + a.length * 7 + b.length), firstPlayer = i % 2)
                    val players = listOf(Agents.create(a, Random(i.toLong())), Agents.create(b, Random(i + 1L)))
                    try {
                        val result = Match(game, players).play()
                        if (result.reason == EndReason.KNOCKOUT || result.reason == EndReason.ROUND_LIMIT) finished++
                    } catch (e: IllegalArgumentException) {      // game.apply() refused an illegal action
                        illegal++
                    }
                }
            }
        }
        val n = Agents.names.size
        check("$n agents, every pairing: $finished games finished, $illegal illegal actions", illegal == 0 && finished == n * n * 20)
    }
}
