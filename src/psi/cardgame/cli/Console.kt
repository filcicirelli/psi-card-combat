/*
 * =================================================================================================
 *  Console.kt  -  how the game looks in the terminal                      Presented by: Filippo
 * =================================================================================================
 *  WHAT IT IS
 *    Everything the terminal version shows, and the human player who types on the keyboard.
 *    None of this goes into the Android app (the app has its own screens).
 *
 *  OBJECT Ansi  (colours)
 *    enabled                    false = plain text (option --no-color, or a terminal without colours)
 *    bold(), dim(), red(), green(), yellow(), blue(), magenta(), cyan()
 *                               wrap a text in an ANSI escape code: "\u001B[31m" starts red,
 *                               "\u001B[0m" goes back to normal
 *    terminalSupportsColors()   macOS and Linux: yes. Windows: only the modern terminals
 *                               (Windows Terminal, VS Code, Git Bash); the old console would show
 *                               the codes as strange characters
 *
 *  CARDS AND PLAYERS ON SCREEN
 *    cardName(card)       "Rare Attack" with colours (rarity colour + type colour)
 *    cardLine(card)       one aligned line of the hand: "ATTACK  Rare        20 damage     5 coins"
 *    bar(value, max)      an HP bar of 20 characters: "##########.........."
 *                         (green above 2/3 of the HP, yellow above 1/3, red below)
 *    statusLine(...)      name, HP bar, shield and coins of a player, on one line
 *    printHowToPlay()     the rules in a few lines, then printCardTable()
 *    printCardTable()     the 15 cards (3 types x 5 rarities) and the drop chances
 *
 *  CLASS Narrator  (it tells what happens in the game)
 *    It is registered as a listener of the Game: onEvent(event) is called for every GameEvent
 *    and prints it in plain words. After each move of a computer player it prints the reason
 *    ("why: ..."), and waits delayMs milliseconds so that a human can follow the game.
 *      names       the names of the two players
 *      agents      the two players (to read their lastReason)
 *      humanSeat   the seat of the human player (0), or null when two computers play
 *
 *  CLASS ConsoleHumanAgent  (the human player)
 *    It is an Agent like the AI ones, so the engine cannot tell a human from a computer.
 *    chooseAction() shows the board and reads one command: a card number, R (refresh),
 *    E (end turn), H (help) or Q (give up). Wrong commands are explained and asked again,
 *    so it only returns legal actions.
 * =================================================================================================
 */
package psi.cardgame.cli

import psi.cardgame.agents.Agent
import psi.cardgame.engine.Action
import psi.cardgame.engine.Card
import psi.cardgame.engine.CardType
import psi.cardgame.engine.EndReason
import psi.cardgame.engine.Game
import psi.cardgame.engine.GameConfig
import psi.cardgame.engine.GameEvent
import psi.cardgame.engine.GameView
import psi.cardgame.engine.Rarity

object Ansi {
    var enabled = true

    private fun color(code: String, text: String): String {
        if (!enabled) return text
        return "\u001B[${code}m$text\u001B[0m"
    }

    fun bold(text: String) = color("1", text)
    fun dim(text: String) = color("2", text)
    fun red(text: String) = color("31", text)
    fun green(text: String) = color("32", text)
    fun yellow(text: String) = color("33", text)
    fun blue(text: String) = color("34", text)
    fun magenta(text: String) = color("35", text)
    fun cyan(text: String) = color("36", text)

    fun terminalSupportsColors(): Boolean {
        val isWindows = System.getProperty("os.name").lowercase().startsWith("windows")
        if (!isWindows) return true
        return System.getenv("WT_SESSION") != null ||         // Windows Terminal
            System.getenv("TERM_PROGRAM") == "vscode" ||       // the VS Code terminal
            System.getenv("TERM") != null                      // Git Bash
    }
}

// ---- Cards and players on screen ----------------------------------------------------------------

private fun rarityColor(rarity: Rarity, text: String): String {
    return when (rarity) {
        Rarity.COMMON -> text
        Rarity.RARE -> Ansi.green(text)
        Rarity.VERY_RARE -> Ansi.blue(text)
        Rarity.EPIC -> Ansi.magenta(text)
        Rarity.LEGENDARY -> Ansi.yellow(text)
    }
}

private fun typeColor(type: CardType, text: String): String {
    return when (type) {
        CardType.ATTACK -> Ansi.red(text)
        CardType.SHIELD -> Ansi.cyan(text)
        CardType.HEAL -> Ansi.green(text)
    }
}

fun cardName(card: Card): String =
    rarityColor(card.rarity, card.rarity.label) + " " + typeColor(card.type, card.type.label)

fun cardLine(card: Card): String {
    val type = typeColor(card.type, card.type.label.uppercase().padEnd(7))
    val rarity = rarityColor(card.rarity, card.rarity.label.padEnd(10))
    val effect = card.effect.padEnd(12)
    return "$type $rarity $effect ${card.cost.toString().padStart(2)} coins"
}

private fun bar(value: Int, max: Int): String {
    val width = 20
    val filled = (value * width + max - 1) / max        // rounded up: 1 HP still shows one "#"
    val text = "#".repeat(filled) + ".".repeat(width - filled)
    if (value * 3 > max * 2) return Ansi.green(text)
    if (value * 3 > max) return Ansi.yellow(text)
    return Ansi.red(text)
}

fun statusLine(name: String, hp: Int, shield: Int, coins: Int): String {
    val max = GameConfig.MAX_HP
    return "  ${Ansi.bold(name.padEnd(12))} HP ${bar(hp, max)} ${hp.toString().padStart(3)}/$max" +
        "   Shield ${Ansi.cyan(shield.toString().padStart(3))}   Coins ${Ansi.yellow(coins.toString().padStart(3))}"
}

// ---- Rules and card table -----------------------------------------------------------------------

fun printHowToPlay() {
    println()
    println(Ansi.bold("HOW TO PLAY"))
    println("  Goal: bring the other player's HP to 0. Both players start with ${GameConfig.MAX_HP} HP.")
    println("  At the start of your turn you get ${GameConfig.INCOME} coins, and your hand is filled up to ${GameConfig.HAND_SIZE} cards.")
    println("  Play as many cards as your coins allow, then end the turn. Coins you do not spend are kept.")
    println("    ${typeColor(CardType.ATTACK, "ATTACK")}  damages the other player: first its shield, then its HP")
    println("    ${typeColor(CardType.SHIELD, "SHIELD")}  protects you: damage hits the shield before your HP (at most ${GameConfig.MAX_SHIELD})")
    println("    ${typeColor(CardType.HEAL, "HEAL  ")}  gives you back HP (at most ${GameConfig.MAX_HP})")
    println("  New cards: pay ${GameConfig.REFRESH_COST} coins to throw away your hand and draw ${GameConfig.HAND_SIZE} new cards.")
    println("  After ${GameConfig.MAX_ROUNDS} rounds, the player with more HP wins.")
    println("  During your turn type a card number to play it, R for new cards, E to end the turn,")
    println("  H for this help, Q to give up.")
    println()
    printCardTable()
}

fun printCardTable() {
    println(Ansi.bold("  CARDS: what each card gives, and what it costs"))
    var header = "            "
    for (rarity in Rarity.entries) header += rarity.label.padStart(11)
    println(Ansi.dim(header))
    for (type in CardType.entries) {
        var cells = ""
        for (rarity in Rarity.entries) {
            val card = Card(type, rarity)
            cells += "${card.value} for ${card.cost}".padStart(11)
        }
        println("  " + typeColor(type, type.label.uppercase().padEnd(10)) + cells)
    }
    var chances = ""
    for (rarity in Rarity.entries) chances += "${rarity.dropChance}%".padStart(11)
    println("  " + "Chance".padEnd(10) + chances)
    val example = Card(CardType.ATTACK, Rarity.RARE)
    println(Ansi.dim("  Example: a ${example.name} deals ${example.value} damage and costs ${example.cost} coins."))
}

// ---- Narrator: what happens in the game ---------------------------------------------------------

class Narrator(
    private val game: Game,
    private val names: List<String>,
    private val agents: List<Agent>,
    private val humanSeat: Int?,
    private val delayMs: Long,
) {
    fun onEvent(event: GameEvent) {
        when (event) {
            is GameEvent.TurnStarted -> {
                println()
                val title = if (event.player == humanSeat) "your turn" else "${names[event.player]}'s turn"
                println(Ansi.bold("-- Round ${event.round} of ${GameConfig.MAX_ROUNDS}: $title --") +
                    Ansi.dim("  (+${GameConfig.INCOME} coins)"))
                pause(event.player)
            }
            is GameEvent.CardPlayed -> {
                println("  ${names[event.player]} ${verb(event.player, "plays")} ${cardName(event.card)}: ${effect(event)}")
                printReason(event.player)
                pause(event.player)
            }
            is GameEvent.HandRefreshed -> {
                println("  ${names[event.player]} ${verb(event.player, "takes")} new cards (-${GameConfig.REFRESH_COST} coins)")
                printReason(event.player)
                pause(event.player)
            }
            is GameEvent.TurnEnded -> {
                if (event.player != humanSeat) {
                    println("  ${names[event.player]} ends the turn.")
                    printReason(event.player)
                }
                if (humanSeat == null) printStatus()        // two computers: show the state after each turn
                pause(event.player)
            }
            is GameEvent.GameOver -> printGameOver(event)
        }
    }

    /** "You play" for the human, "Computer plays" for the others. */
    private fun verb(player: Int, thirdPerson: String): String {
        if (player == humanSeat) return thirdPerson.removeSuffix("s")
        return thirdPerson
    }

    /** "Your HP" for the human, "Computer HP" for the others. */
    private fun hpOf(player: Int): String {
        if (player == humanSeat) return "Your HP"
        return "${names[player]} HP"
    }

    /** What the card did, e.g. "20 damage (5 blocked by the shield) -> Computer HP 85". */
    private fun effect(e: GameEvent.CardPlayed): String {
        val target = 1 - e.player
        return when (e.card.type) {
            CardType.ATTACK -> {
                var text = Ansi.red("${e.absorbedByShield + e.hpDamage} damage")
                if (e.absorbedByShield > 0) text += " (${e.absorbedByShield} blocked by the shield)"
                "$text -> ${hpOf(target)} ${game.hp(target)}"
            }
            CardType.SHIELD -> Ansi.cyan("+${e.shieldGained} shield") + " (now ${game.shield(e.player)})"
            CardType.HEAL -> Ansi.green("+${e.healed} HP") + " (now ${game.hp(e.player)})"
        }
    }

    /** The reason of the last move of a computer player, on its own line. */
    private fun printReason(player: Int) {
        if (player == humanSeat) return
        val reason = agents[player].lastReason
        if (reason.isEmpty()) return                        // nothing to explain
        println(Ansi.dim("      why: $reason"))
    }

    private fun printStatus() {
        for (p in 0..1) {
            println(statusLine(names[p], game.hp(p), game.shield(p), game.coins(p)))
        }
    }

    private fun printGameOver(e: GameEvent.GameOver) {
        val result = when {
            e.winner == null -> "DRAW"
            e.winner == humanSeat -> "YOU WIN!"
            humanSeat != null -> "THE COMPUTER WINS"
            else -> "${names[e.winner].uppercase()} WINS"
        }
        val how = when (e.reason) {
            EndReason.KNOCKOUT -> "knockout"
            EndReason.ROUND_LIMIT ->
                if (e.winner == null) "same HP after ${GameConfig.MAX_ROUNDS} rounds" else "more HP after ${GameConfig.MAX_ROUNDS} rounds"
            EndReason.SURRENDER -> "surrender"
        }
        println()
        println(Ansi.bold("======== $result ($how) ========"))
        println("  Final HP: ${names[0]} ${game.hp(0)} | ${names[1]} ${game.hp(1)} | rounds played: ${game.round}")
    }

    private fun pause(player: Int) {
        if (player != humanSeat && delayMs > 0) Thread.sleep(delayMs)
    }
}

// ---- The human player ---------------------------------------------------------------------------

class ConsoleHumanAgent(name: String, private val opponentName: String) : Agent(name) {

    override fun chooseAction(view: GameView): Action {
        printBoard(view)
        while (true) {
            print(Ansi.bold("  > "))
            System.out.flush()
            val line = readlnOrNull() ?: return Action.Surrender          // the input was closed
            val command = line.trim().lowercase()

            // A number: play that card (if it exists and we have the coins)
            val number = command.toIntOrNull()
            if (number != null) {
                val position = number - 1
                if (position !in view.myHand.indices) {
                    println("  There is no card $number. Type a number from 1 to ${view.myHand.size}.")
                } else if (!view.canPlay(position)) {
                    println("  Not enough coins: this card costs ${view.myHand[position].cost}, you have ${view.myCoins}.")
                } else {
                    return Action.PlayCard(position)
                }
                continue
            }

            // A letter: one of the commands
            when (command) {
                "e", "end" -> return Action.EndTurn
                "r", "refresh" -> {
                    if (view.canRefresh) return Action.Refresh
                    println("  New cards cost ${GameConfig.REFRESH_COST} coins, you have ${view.myCoins}.")
                }
                "h", "help", "?" -> {
                    printHowToPlay()
                    printBoard(view)
                }
                "q", "quit" -> if (confirm("  Do you really want to give up? (y/n) ")) return Action.Surrender
                "" -> {}
                else -> println("  Unknown command. Type a card number, R, E or H.")
            }
        }
    }

    /** The opponent on top, the player below, then the player's cards and the commands. */
    private fun printBoard(v: GameView) {
        println()
        println(statusLine(opponentName, v.oppHp, v.oppShield, v.oppCoins))
        println(statusLine(name, v.myHp, v.myShield, v.myCoins))
        println()
        println(Ansi.bold("  Your cards:"))
        if (v.myHand.isEmpty()) println("    (no cards)")
        for (i in v.myHand.indices) {
            val note = if (v.canPlay(i)) "" else Ansi.dim("   (not enough coins)")
            println("    ${i + 1}  ${cardLine(v.myHand[i])}$note")
        }
        println()
        println(Ansi.dim("  Type a card number to play it.   R = new cards (${GameConfig.REFRESH_COST} coins)   E = end turn   H = help"))
    }

    private fun confirm(question: String): Boolean {
        print(question)
        System.out.flush()
        val answer = readlnOrNull() ?: return false
        return answer.trim().lowercase() == "y"
    }
}
