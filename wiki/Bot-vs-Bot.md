# Bot vs Bot

Two bots play many games against each other, with no human involved, and the program measures what
happened: who won, how long the games lasted, how much damage went through, which cards were used.
This is how every number in this wiki was produced, and it is the right tool to compare strategies or
to test a change to the rules.

## Running it

From the interactive menu (`./run.sh`): option **3** (choose two bots and the number of games) or
option **4** (tournament). From the command line:

```bash
./run.sh sim defensive aggressive 100                 # 100 games, Defensive (A) vs Aggressive (B)
./run.sh sim defensive aggressive 100 --seed=7        # another set of games, still repeatable
./run.sh tournament 500                               # every bot against every other, 500 games each
./run.sh watch defensive aggressive                   # a single game, every move with its reason
```

Bots: `heuristic`, `aggressive`, `defensive`, `saver`, `greedy`, `strategist`, `random`.
See [Strategies](Strategies.md).

**Fair and repeatable.**
- The same seed gives exactly the same games (default seed: 42).
- A and B take turns starting: A starts the 1st, 3rd, 5th, ... game, B the others, so neither gets the
  first-player advantage more often.
- Every game uses new bot objects, so no bot remembers the previous game.
- In a tournament every pairing uses the same seed, so `./run.sh sim A B N --seed=S` reproduces one
  cell of the tournament table exactly.

## Example: 100 games, Defensive vs Aggressive

```
DEFENSIVE vs AGGRESSIVE: 100 games  (they take turns to start)

 Who won
  Defensive               98 games   98.0%
  Aggressive               2 games    2.0%
  Draw                     0 games    0.0%
  The player who started won 52.0% of the games with a winner.

 How long a game lasted  (1 round = one turn of each player)
  On average            19.3 rounds
  Median                18.0 rounds   (half of the games were shorter)
  Standard deviation     8.4 rounds   (how much the length changes)
  Shortest game            4 rounds
  Longest game            50 rounds
  Ended by knockout       99 games   99.0%
  Reached round 50         1 game     1.0%

 Average per game              Defensive  Aggressive
  Damage dealt                     162.1       543.4
    of which to HP                  97.6        65.3
    of which to the shield          64.5       478.1
  Shield gained                    518.2        65.1
  HP healed                         57.7         0.0
  Attack cards played                9.5        25.8
  Shield cards played               22.1         4.8
  Heal cards played                  4.2         0.0
  New cards (refresh)               12.2        13.2
  Coins spent                      189.5       185.8
  HP at the end                     92.5         2.4
  (seed 42, computed in 0.1 s)
```

How to read it:
- **A game lasts 19.3 rounds on average** (a round is one turn of each player). Half of the games
  end within 18 rounds (the median). Lengths vary from 4 to 50 rounds, with a standard deviation of 8.4.
- Aggressive deals more than three times the damage of Defensive (543 against 162), but **88% of it
  is blocked by the shield** (478 of 543). Defensive deals less, yet 60% of its damage reaches HP
  (97.6 of 162), because Aggressive almost never shields.
- Both spend about the same number of coins (190). The difference is only *how* they spend them.
  This is the card tables at work: shields give more points per coin than attacks.

## Metrics

| Metric (as printed) | Meaning |
|---|---|
| Who won | Games won by each bot, and draws. A draw happens when both have the same HP after round 50. |
| The player who started won ... | Share of the games with a winner that the player who started won (first-player advantage). |
| On average, Median | Game length in rounds. 1 round = one turn of each player (2 turns). |
| Standard deviation, Shortest / Longest game | How much the game length varies. |
| Ended by knockout, Reached round 50 | How the games ended: someone reached 0 HP, or round 50 was over. |
| Damage dealt, of which to HP / to the shield | Attack damage per game, split into what reached the opponent's HP and what its shield blocked. |
| Shield gained, HP healed | Shield points and HP really added (after the cap of 100). |
| Attack / Shield / Heal cards played | Cards played per game by type. |
| New cards (refresh), Coins spent | Hand refreshes and total coins spent (cards + refreshes). |
| HP at the end | HP at the end of the game. |

## Tournament results

`./run.sh tournament 1000`: 7 bots, 21 pairings, 1000 games per pairing, seed 42 (21,000 games in
about 5 seconds). The console prints the ranking first (score, games won, drawn and lost), then the
win table and the game length table. The draws table below is not printed: it comes from the same
numbers (draws = 100 − the wins of the two bots).

**Win rate (%) of the row bot against the column bot**

| | Heuristic | Aggressive | Defensive | Saver | Greedy | Strategist | Random |
|---|---|---|---|---|---|---|---|
| **Heuristic** | – | 97.5 | 30.0 | 95.2 | 27.4 | 0.7 | 99.9 |
| **Aggressive** | 2.5 | – | 2.3 | 3.6 | 10.9 | 1.7 | 84.4 |
| **Defensive** | 22.5 | 97.7 | – | 96.9 | 3.9 | 0.0 | 97.0 |
| **Saver** | 3.8 | 96.3 | 2.2 | – | 7.6 | 1.3 | 98.0 |
| **Greedy** | 49.3 | 89.1 | 20.0 | 91.8 | – | 0.1 | 97.0 |
| **Strategist** | 97.6 | 97.7 | 99.0 | 96.0 | 99.5 | – | 100.0 |
| **Random** | 0.1 | 15.6 | 0.6 | 1.3 | 0.2 | 0.0 | – |

**Draws (%)**: the high values are always between careful bots that reach the round limit with equal HP.

| | Heuristic | Aggressive | Defensive | Saver | Greedy | Strategist | Random |
|---|---|---|---|---|---|---|---|
| **Heuristic** | – | 0.0 | 47.5 | 1.0 | 23.3 | 1.7 | 0.0 |
| **Defensive** | 47.5 | 0.0 | – | 0.9 | 76.1 | 1.0 | 2.4 |
| **Greedy** | 23.3 | 0.0 | 76.1 | 0.6 | – | 0.4 | 2.8 |

**Average game length (rounds)**

| | Heuristic | Aggressive | Defensive | Saver | Greedy | Strategist | Random |
|---|---|---|---|---|---|---|---|
| **Heuristic** | – | 8.7 | 49.6 | 46.0 | 46.0 | 30.6 | 17.6 |
| **Aggressive** | 8.7 | – | 20.1 | 14.1 | 9.9 | 23.7 | 9.2 |
| **Defensive** | 49.6 | 20.1 | – | 49.5 | 49.9 | 29.1 | 26.1 |
| **Saver** | 46.0 | 14.1 | 49.5 | – | 47.2 | 32.3 | 17.6 |
| **Greedy** | 46.0 | 9.9 | 49.9 | 47.2 | – | 26.2 | 25.8 |
| **Strategist** | 30.6 | 23.7 | 29.1 | 32.3 | 26.2 | – | 12.8 |
| **Random** | 17.6 | 9.2 | 26.1 | 17.6 | 25.8 | 12.8 | – |

**Ranking** (score = wins + half of the draws, over the 6000 games of each bot)

| # | Bot | Score | Won | Draws | Lost |
|---|---|---|---|---|---|
| 1 | Strategist | 98.8% | 5898 | 64 | 38 |
| 2 | Greedy | 66.5% | 3473 | 1032 | 1495 |
| 3 | Heuristic | 64.6% | 3507 | 735 | 1758 |
| 4 | Defensive | 63.7% | 3180 | 1279 | 1541 |
| 5 | Saver | 35.4% | 2092 | 60 | 3848 |
| 6 | Aggressive | 17.6% | 1054 | 7 | 4939 |
| 7 | Random | 3.5% | 178 | 59 | 5763 |

What the tables say:
- **Games with Aggressive are short** (8.7 rounds against the Heuristic): it attacks without
  defending and is knocked out quickly.
- **Careful bots against each other play until the round limit** (Heuristic vs Defensive 49.6
  rounds, Greedy vs Defensive 49.9) and often draw. This is the "long games" problem described in the
  README: shields are too efficient compared with attacks.
- **The Strategist's games last 24 to 32 rounds** (13 against Random): the time to save about 70
  coins while defending, then one burst ends the game. Against itself it needs only 11.7 rounds,
  because neither player attacks while saving.

## How it works in the code

All of this is pure Kotlin in the `agents` package, so the Android app reuses it for its "Play 100
games" and "Tournament" screens. The console only prints the results (`cli/Main.kt`).

**1. Play the games:** `simulateGames` in [Simulation.kt](../src/psi/cardgame/agents/Simulation.kt).

```kotlin
fun simulateGames(agentA: String, agentB: String, games: Int, seed: Long): SimulationReport {
    val rng = Random(seed)
    val results = mutableListOf<MatchResult>()
    for (i in 0 until games) {
        val a = Agents.create(agentA, Random(rng.nextLong()))     // new bots for every game
        val b = Agents.create(agentB, Random(rng.nextLong()))
        val game = Game(Random(rng.nextLong()), firstPlayer = i % 2)   // A and B start in turn
        results.add(Match(game, listOf(a, b)).play())
    }
    return SimulationReport(nameA, nameB, seed, results)       // nameA, nameB: the bots' display names
}
```

**2. Collect the statistics of one game:** `Match` listens to the game events and fills a
`PlayerStats` object for each player ([Match.kt](../src/psi/cardgame/agents/Match.kt)).

```kotlin
is GameEvent.CardPlayed -> {
    val s = stats[event.player]
    s.coinsSpent += event.card.cost
    when (event.card.type) {
        CardType.ATTACK -> { s.attackCards++; s.damageToShield += event.absorbedByShield; s.damageToHp += event.hpDamage }
        CardType.SHIELD -> { s.shieldCards++; s.shieldGained += event.shieldGained }
        CardType.HEAL   -> { s.healCards++; s.hpHealed += event.healed }
    }
}
```

**3. Summarise many games:** `SimulationReport` computes wins, the average, median and standard
deviation of the length, and per-player averages (`averageOf(player) { it.damageDealt }`).
`runTournament` plays every pairing and `TournamentReport` builds the tables and the ranking.

### Adding a new metric

Example: *the biggest single hit of each player*.

1. Add a field to `PlayerStats`: `var biggestHit = 0`.
2. Update it in `Match.record()`, in the `CardType.ATTACK` branch:
   `s.biggestHit = max(s.biggestHit, event.absorbedByShield + event.hpDamage)`.
3. Print it in `printReport` (Main.kt): `averageLine("Biggest hit") { it.biggestHit }`.
