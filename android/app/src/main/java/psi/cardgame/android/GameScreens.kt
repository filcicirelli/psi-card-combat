/*
 * =================================================================================================
 *  GameScreens.kt  -  what the Android app draws (Jetpack Compose)             Presented by: Franco
 * =================================================================================================
 *  Each @Composable function describes a piece of the screen. Compose redraws it by itself every
 *  time a value it reads from GameViewModel changes. So there is no game logic here: we read
 *  model.xxx, and call model.xxx() when a button is pressed.
 *    CardGameApp        the whole app: the menu, or the screen chosen in the menu
 *    MenuScreen         choose Player A and B, then Watch a game / Play 100 games / Tournament / Rules
 *    WatchScreen        one game: the two players with their cards, the buttons, "What happened"
 *    SimulationScreen   many games between A and B: who won, how long, averages per game
 *    TournamentScreen   every agent against every other agent: the ranking
 *    RulesDialog        the rules and the card table, in a pop-up window
 *  Compose: Column / Row = one under the other / side by side. Modifier = size, padding, borders.
 *           remember { mutableStateOf(false) } = a small value that only this screen remembers.
 * =================================================================================================
 */
package psi.cardgame.android

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import psi.cardgame.agents.Agents
import psi.cardgame.agents.PlayerStats
import psi.cardgame.agents.SimulationReport
import psi.cardgame.agents.TournamentReport
import psi.cardgame.engine.Card
import psi.cardgame.engine.CardType
import psi.cardgame.engine.GameConfig
import psi.cardgame.engine.Rarity
import java.util.Locale

/** The whole app. The phone's "back" button returns to the menu. */
@Composable
fun CardGameApp(model: GameViewModel) {
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().padding(16.dp)) {
            if (model.screen != Screen.MENU) BackHandler { model.backToMenu() }
            when (model.screen) {
                Screen.MENU -> MenuScreen(model)
                Screen.WATCH -> WatchScreen(model)
                Screen.SIMULATION -> SimulationScreen(model)
                Screen.TOURNAMENT -> TournamentScreen(model)
            }
        }
    }
}

// ---- Menu ---------------------------------------------------------------------------------------

/** The menu: choose the two agents, then press a button. */
@Composable
fun MenuScreen(model: GameViewModel) {
    var showRules by remember { mutableStateOf(false) }           // is the rules window open?
    val names = Agents.displayNames(agentLabel(model.agentA), agentLabel(model.agentB))
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("PSI Card Combat", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Text("Two computer players (agents) play against each other. Choose them, then press a button.")
        AgentPicker("Player A", model.agentA) { name -> model.agentA = name }
        AgentPicker("Player B", model.agentB) { name -> model.agentB = name }
        HorizontalDivider()
        BigButton("Watch a game", "${names[0]} and ${names[1]} play one game, move by move, with the reason of every move.") {
            model.watchGame()
        }
        BigButton("Play 100 games", "${names[0]} and ${names[1]} play 100 games in a few seconds: who wins and how.") {
            model.openSimulation()
        }
        BigButton("Tournament", "Every agent plays every other agent, then the ranking.") {
            model.openTournament()
        }
        OutlinedButton(onClick = { showRules = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Rules of the game")
        }
    }
    if (showRules) RulesDialog(onClose = { showRules = false })
}

/** One chip per agent; the chosen one is highlighted, with its description below. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AgentPicker(title: String, selected: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (name in Agents.names) {
                FilterChip(
                    selected = name == selected,
                    onClick = { onSelect(name) },
                    label = { Text(agentLabel(name)) },
                )
            }
        }
        Text(
            Agents.descriptions.getValue(selected).replaceFirstChar { it.uppercase() },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** A large button with a title and one line of explanation. */
@Composable
fun BigButton(title: String, description: String, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(description, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

// ---- Watch one game -----------------------------------------------------------------------------

/** One game, move by move: the two players, the buttons and the "What happened" list. */
@Composable
fun WatchScreen(model: GameViewModel) {
    val table = model.table ?: return
    val result = model.result
    val status = when {
        result != null -> "Game over"
        model.paused -> "Paused"
        else -> "${table.seats[table.currentPlayer].name} is playing"
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Round ${table.round} of ${GameConfig.MAX_ROUNDS}", Modifier.weight(1f))
            Text(status, fontWeight = FontWeight.Bold)
        }
        for (player in 0..1) {
            SeatPanel(table.seats[player], playing = !table.isOver && table.currentPlayer == player)
        }

        if (result != null) {
            Text(
                result,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            )
        } else {
            WatchControls(model)
        }

        Text("What happened", style = MaterialTheme.typography.titleSmall)
        EventList(model.log, Modifier.weight(1f))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { model.watchGame() }, modifier = Modifier.weight(1f)) { Text("New game") }
            OutlinedButton(onClick = { model.backToMenu() }, modifier = Modifier.weight(1f)) { Text("Menu") }
        }
    }
}

/** Pause / Play, Next move (only while paused), To the end. */
@Composable
fun WatchControls(model: GameViewModel) {
    val small = PaddingValues(horizontal = 8.dp)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { model.togglePause() }, contentPadding = small, modifier = Modifier.weight(1f)) {
            Text(if (model.paused) "Play" else "Pause")
        }
        OutlinedButton(onClick = { model.nextMove() }, enabled = model.paused, contentPadding = small, modifier = Modifier.weight(1f)) {
            Text("Next move")
        }
        OutlinedButton(onClick = { model.playToEnd() }, contentPadding = small, modifier = Modifier.weight(1f)) {
            Text("To the end")
        }
    }
}

/** One player: name, shield, coins, HP bar and the 4 cards. A thick border shows whose turn it is. */
@Composable
fun SeatPanel(seat: Seat, playing: Boolean) {
    val border = if (playing) {
        BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    }
    OutlinedCard(Modifier.fillMaxWidth(), border = border) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row {
                Text(seat.name, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("Shield ${seat.shield}    Coins ${seat.coins}")
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("HP", Modifier.width(32.dp))
                LinearProgressIndicator(
                    progress = { seat.hp.toFloat() / GameConfig.MAX_HP },
                    color = hpColor(seat.hp),
                    modifier = Modifier.weight(1f).height(10.dp),
                )
                Text("${seat.hp}/${GameConfig.MAX_HP}", Modifier.width(80.dp), textAlign = TextAlign.End, maxLines = 1)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (position in 0 until GameConfig.HAND_SIZE) {
                    SmallCard(seat.hand.getOrNull(position), Modifier.weight(1f))
                }
            }
        }
    }
}

/** One card (red attack, blue shield, green heal) with value and cost; an empty place if [card] is null. */
@Composable
fun SmallCard(card: Card?, modifier: Modifier) {
    val shape = RoundedCornerShape(8.dp)
    if (card == null) {
        Box(modifier.height(44.dp).border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape))
        return
    }
    Column(
        modifier.height(44.dp).background(colorOf(card.type), shape),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            "${card.type.label} ${card.value}",
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
        Text("${card.cost} coins", color = Color.White, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

/** The "What happened" list: one line per move with its "why:", always scrolled to the end. */
@Composable
fun EventList(lines: List<LogLine>, modifier: Modifier) {
    val listState = rememberLazyListState()
    LaunchedEffect(lines.size) {                       // every time a line is added: scroll down
        if (lines.isNotEmpty()) listState.scrollToItem(lines.size - 1)
    }
    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items(lines) { line ->
            Column {
                Text(
                    line.text,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (line.isTitle) FontWeight.Bold else FontWeight.Normal,
                )
                if (line.why.isNotEmpty()) {
                    Text(
                        "why: ${line.why}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

// ---- Many games ---------------------------------------------------------------------------------

/** Many games between A and B (buttons for 10, 100, 1000 games), then the results. */
@Composable
fun SimulationScreen(model: GameViewModel) {
    val names = Agents.displayNames(agentLabel(model.agentA), agentLabel(model.agentB))
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("${names[0]} vs ${names[1]}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Many games without pauses. The two agents take turns to start.")
        CountButtons(listOf(10, 100, 1000), "games", model.busy) { count -> model.runSimulation(count) }
        val report = model.simulation
        if (model.busy) {
            Busy("Playing ${model.requestedGames} games...")
        } else if (report != null) {
            SimulationResult(report, model.agentA, model.agentB)
        }
        OutlinedButton(onClick = { model.backToMenu() }, modifier = Modifier.fillMaxWidth()) { Text("Menu") }
    }
}

/** The results in three boxes: who won, how long a game lasted, averages per game. */
@Composable
fun SimulationResult(r: SimulationReport, agentA: String, agentB: String) {
    val names = Agents.displayNames(r.nameA, r.nameB)
    Section("Who won (${r.games} games)") {
        PercentRow(names[0], r.percent(r.winsA))
        PercentRow(names[1], r.percent(r.winsB))
        PercentRow("Draw", r.percent(r.draws))
        val decisive = r.games - r.draws
        if (decisive > 0) Note("The player who started won ${f1(100.0 * r.firstPlayerWins / decisive)}% of the games with a winner.")
    }
    Section("How long a game lasted") {
        ValueRow("On average", "${f1(r.averageRounds)} rounds")
        ValueRow("Shortest / longest", "${r.shortestGame} / ${r.longestGame} rounds")
        ValueRow("Ended by knockout", "${f1(r.percent(r.knockouts))}%")
        ValueRow("Reached round ${GameConfig.MAX_ROUNDS}", "${f1(r.percent(r.roundLimitGames))}%")
    }
    Section("Average per game") {
        StatRow("", names[0], names[1], bold = true)
        StatRow("Damage dealt", f1(r.averageOf(0) { it.damageDealt }), f1(r.averageOf(1) { it.damageDealt }))
        StatRow("Shield gained", f1(r.averageOf(0) { it.shieldGained }), f1(r.averageOf(1) { it.shieldGained }))
        StatRow("HP healed", f1(r.averageOf(0) { it.hpHealed }), f1(r.averageOf(1) { it.hpHealed }))
        StatRow("Attack cards", f1(r.averageOf(0) { it.attackCards }), f1(r.averageOf(1) { it.attackCards }))
        StatRow("Shield cards", f1(r.averageOf(0) { it.shieldCards }), f1(r.averageOf(1) { it.shieldCards }))
        StatRow("Heal cards", f1(r.averageOf(0) { it.healCards }), f1(r.averageOf(1) { it.healCards }))
        StatRow("New cards", f1(r.averageOf(0) { it.refreshes }), f1(r.averageOf(1) { it.refreshes }))
        StatRow("Coins spent", f1(r.averageOf(0) { it.coinsSpent }), f1(r.averageOf(1) { it.coinsSpent }))
        StatRow("HP at the end", f1(r.averageFinalHp(0)), f1(r.averageFinalHp(1)))
    }
    Note("Seed ${r.seed}. The same games in the terminal: ./run.sh sim $agentA $agentB ${r.games} --seed=${r.seed}")
}

// ---- Tournament ---------------------------------------------------------------------------------

/** Every agent against every other agent (100 or 1000 games per pair), then the ranking. */
@Composable
fun TournamentScreen(model: GameViewModel) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Tournament", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Every agent plays every other agent. A win counts 1 point, a draw half a point.")
        CountButtons(listOf(100, 1000), "games per pair", model.busy) { count -> model.runTournamentOf(count) }
        val report = model.tournament
        if (model.busy) {
            Busy("Every pair plays ${model.requestedGames} games...")
        } else if (report != null) {
            TournamentResult(report)
        }
        OutlinedButton(onClick = { model.backToMenu() }, modifier = Modifier.fillMaxWidth()) { Text("Menu") }
    }
}

/** The ranking, from the best score to the worst. */
@Composable
fun TournamentResult(t: TournamentReport) {
    Section("Ranking (${t.gamesPerPair} games per pair)") {
        val ranking = t.ranking()
        for (place in ranking.indices) {
            val i = ranking[place]
            PercentRow("${place + 1}. ${agentLabel(t.agentNames[i])}", t.score(i))
        }
    }
    Note("Seed ${t.seed}. The same games in the terminal: ./run.sh tournament ${t.gamesPerPair} --seed=${t.seed}")
}

// ---- Pieces shared by the statistics screens ----------------------------------------------------

/** One button for every number of games, e.g. "10 games", "100 games", "1000 games". */
@Composable
fun CountButtons(counts: List<Int>, unit: String, busy: Boolean, onClick: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (count in counts) {
            Button(
                onClick = { onClick(count) },
                enabled = !busy,
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text("$count $unit", textAlign = TextAlign.Center)
            }
        }
    }
}

/** A spinning wheel and a text, while the games are computed. */
@Composable
fun Busy(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
        Text(text)
    }
}

/** A box with a title. */
@Composable
fun Section(title: String, content: @Composable () -> Unit) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

/** "Heuristic  ======----  62.0%" */
@Composable
fun PercentRow(label: String, percent: Double) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), maxLines = 1)
        LinearProgressIndicator(
            progress = { (percent / 100).toFloat() },
            modifier = Modifier.width(110.dp).height(8.dp),
        )
        Text("${f1(percent)}%", Modifier.width(64.dp), textAlign = TextAlign.End)
    }
}

/** A label and its value in bold. */
@Composable
fun ValueRow(label: String, value: String) {
    Row {
        Text(label, Modifier.weight(1f))
        Text(value, fontWeight = FontWeight.Bold)
    }
}

/** A label and one value for each agent. */
@Composable
fun StatRow(label: String, a: String, b: String, bold: Boolean = false) {
    val weight = if (bold) FontWeight.Bold else FontWeight.Normal
    Row {
        Text(label, Modifier.weight(1f))
        Text(a, Modifier.width(92.dp), textAlign = TextAlign.End, fontWeight = weight, maxLines = 1)
        Text(b, Modifier.width(92.dp), textAlign = TextAlign.End, fontWeight = weight, maxLines = 1)
    }
}

/** A small grey text. */
@Composable
fun Note(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

// ---- Rules --------------------------------------------------------------------------------------

/** The rules and the card table, in a pop-up window. */
@Composable
fun RulesDialog(onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClick = onClose) { Text("OK") } },
        title = { Text("Rules of the game") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Goal: bring the other player's HP to 0. Both players start with ${GameConfig.MAX_HP} HP.")
                Text("At the start of its turn a player gets ${GameConfig.INCOME} coins, and its hand is filled up to ${GameConfig.HAND_SIZE} cards.")
                Text("It plays the cards it wants, then ends the turn. Coins it does not spend are kept.")
                Text("ATTACK damages the other player: first its shield, then its HP.")
                Text("SHIELD protects: damage hits the shield before the HP (at most ${GameConfig.MAX_SHIELD}).")
                Text("HEAL gives back HP (at most ${GameConfig.MAX_HP}).")
                Text("New cards: pay ${GameConfig.REFRESH_COST} coins to throw away the hand and draw ${GameConfig.HAND_SIZE} new cards.")
                Text("After ${GameConfig.MAX_ROUNDS} rounds, the player with more HP wins.")
                Text("Cards: what they give, for their cost in coins", fontWeight = FontWeight.Bold)
                for (rarity in Rarity.entries) {
                    var cards = ""
                    for (type in CardType.entries) {
                        val card = Card(type, rarity)
                        if (cards.isNotEmpty()) cards += "  |  "
                        cards += "${card.effect} for ${card.cost}"
                    }
                    Text("${rarity.label} (${rarity.dropChance}%): $cards", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
    )
}

// ---- Small helpers ------------------------------------------------------------------------------

/** "heuristic" -> "Heuristic" */
fun agentLabel(name: String): String = name.replaceFirstChar { it.uppercase() }

/** A number with one decimal and a dot, e.g. 19.3. */
fun f1(x: Double): String = String.format(Locale.ROOT, "%.1f", x)

/** The colour of a card type. */
fun colorOf(type: CardType): Color {
    return when (type) {
        CardType.ATTACK -> Color(0xFFC62828)        // red
        CardType.SHIELD -> Color(0xFF1565C0)        // blue
        CardType.HEAL -> Color(0xFF2E7D32)          // green
    }
}

/** Green above 2/3 of the HP, yellow above 1/3, red below. */
fun hpColor(hp: Int): Color {
    val max = GameConfig.MAX_HP
    if (hp * 3 > max * 2) return Color(0xFF2E7D32)  // green
    if (hp * 3 > max) return Color(0xFFF9A825)      // yellow
    return Color(0xFFC62828)                        // red
}
