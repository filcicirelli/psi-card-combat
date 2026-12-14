# PSI Card Combat (Group C)

Turn-based card combat game (PvE) from `../Rules.pdf`: a player against an AI agent.
It runs on a PC in the terminal and as an Android app (folder `android/`). The engine and the
agents are plain Kotlin with no Android or JVM-only dependencies, so both versions compile exactly
the same files.

## Run it

Needs **Java 17 or newer** (e.g. Temurin from https://adoptium.net) on macOS, Linux or Windows.
The Kotlin compiler 2.2.0 is taken from the `PATH` or from `../tools/kotlinc`. If it is missing,
the build script downloads it there once (about 80 MB).

macOS / Linux:

```bash
./run.sh                               # the menu
./run.sh play                          # play against the computer (Normal level)
./run.sh play hard                     # levels: easy, normal, hard (or the name of any agent)
./run.sh watch strategist greedy       # watch two AIs play one game, with the reason of every move
./run.sh sim defensive aggressive 100  # bot vs bot: play 100 games and print statistics
./run.sh tournament 1000               # every agent against every other, 1000 games per pairing
./run.sh agents                        # list the agents (strategies)
./run.sh rules                         # how to play, with the card table
./run.sh test                          # check that the engine and the agents follow the rules
```

Windows (Command Prompt, PowerShell, or a double click on `run.bat` for the menu):

```bat
run.bat
run.bat play
run.bat sim heuristic random 2000
run.bat test
```

In PowerShell, write `.\run.bat ...`.

Options: `--seed=N` (repeatable games), `--fast` (no delays), `--no-color` (plain text without colours).

**Documentation:** the [wiki](wiki/Home.md) explains how the AI decides ([Agent logic](wiki/Agent-Logic.md)),
the seven strategies ([Strategies](wiki/Strategies.md)) and the bot vs bot mode ([Bot vs Bot](wiki/Bot-vs-Bot.md)).
A match between two different heuristics is commented in [Heuristic vs Greedy](wiki/Heuristic-Match.md), and the
progress of the project is in [Progress](wiki/Progress.md) and [Week by week](wiki/Weekly-Log.md).
Every source file starts with a short comment that says what the file does and who presents it
([TEAM.md](TEAM.md)), and every function has a one-line comment.
`run.sh` / `run.bat` recompile when a source file has changed. `build.sh` / `build.bat` compile only.

The compiled `build/psi-card-game.jar` contains the Kotlin runtime, so it also runs without
any script: `java -jar build/psi-card-game.jar`.

Colours are detected automatically: Windows Terminal, the VS Code terminal and Git Bash get colours,
the old Windows console gets plain text. The screen uses only plain characters (for example
`##########..........` for the HP bar), so it looks the same in every terminal.

During a game, type a card number to play it, `R` for new cards (refresh), `E` to end the turn,
`H` for help and `Q` to give up. The menu offers three levels: Easy (the `aggressive` agent),
Normal (`heuristic`) and Hard (`strategist`).

## Android app

The folder `android/` is an Android Studio project (Kotlin, Jetpack Compose). Its build file adds
`src/psi/cardgame/engine` and `src/psi/cardgame/agents` to the app's sources, so the app uses the same
rules and the same AI as the terminal version, without a copy.

- **Android Studio:** File > Open > `card-game/android`, then Run on an emulator or a phone.
- **Command line (macOS / Linux):** start an emulator, then `cd android && ./gradlew installDebug`.
  The emulator used for testing: `~/Library/Android/sdk/emulator/emulator -avd PSI_Pixel`.

It needs the Android SDK with Android 17 (API 37), which Android Studio installs. The first build
downloads Gradle 9.6.0 and, if it is missing, the Java 25 runtime used by the build.

In the app nobody plays by hand: two agents play against each other and the user watches. In the menu
you choose **Player A** and **Player B** (any of the seven agents), then press one of the buttons:

- **Watch a game:** the two agents play one game by themselves, move by move. Both hands are shown,
  and under **What happened** every move appears with its reason (`why:`). Buttons: **Pause** /
  **Play**, **Next move** (one move while paused), **To the end**, **New game**, **Menu**.
- **Play 100 games:** A and B play many games without pauses (buttons for 10, 100 or 1000 games):
  who won, how long the games lasted, and the averages per game. These are the same statistics as
  `./run.sh sim`.
- **Tournament:** every agent plays every other agent (100 or 1000 games per pair): the ranking, as
  in `./run.sh tournament` (the terminal also prints the full tables of the results).

The statistics screens show their seed and the terminal command that plays exactly the same games
(e.g. `./run.sh sim strategist aggressive 100 --seed=19586`).

| File in `android/app/src/main/java/psi/cardgame/android/` | What it does |
|---|---|
| `GameViewModel.kt` | connects the engine and the agents to the screen: the two chosen agents, one game played move by move with a pause before each move, the "What happened" list, and the statistics and tournament computed on a background thread |
| `GameScreens.kt` | the screens, written with Compose: menu, watch a game, many games, tournament, rules |
| `MainActivity.kt` | opens the screen |

## Rules implemented

From `Rules.pdf`:

- 100 HP to start (also the maximum), 0 shield, shield capped at 100.
- +10 coins at the start of each of your turns. Unspent coins are kept.
- Refresh costs 3 coins: discard the hand and draw 4 new cards. It can be used as long as you have coins.
- Each card drawn has a rarity of Common 50%, Rare 25%, Very Rare 15%, Epic 8% or Legendary 2%.
- Costs and values come from the three tables (Attack, Shield, Heal); see `./run.sh rules`.
  The "Shield Points" column in the Attack and Heal tables is read as damage and healing.
- An attack hits the shield first, then HP. Healing cannot go above 100 HP.

Where `Rules.pdf` is silent:

| Topic | Choice | Status |
|---|---|---|
| Unplayed cards | They stay in hand. At the start of each turn the hand is refilled to 4 cards. | decided |
| Turns | Alternating. On their turn a player can play any number of cards their coins allow. A coin toss decides who starts. | decided |
| Card type | Attack, Shield and Heal are equally likely (1/3 each). | to confirm |
| Information | HP, shield, coins and hand size of both players are public. The cards in the opponent's hand are hidden. | to confirm |
| End of game | 0 HP (knockout) or surrender. After 50 rounds the player with more HP wins, and equal HP is a draw. | to confirm |

All numbers live in `engine/GameConfig.kt` and `engine/Cards.kt`.

## Code structure

```
src/psi/cardgame/
  engine/   rules only, pure Kotlin  -> also compiled into the Android app
    GameConfig.kt   all the constants of the rules (HP, shield, income, refresh cost, ...)
    Cards.kt        card types, rarities, cost/value tables, random draw
    Actions.kt      actions (PlayCard, Refresh, EndTurn, Surrender) and game events
    GameView.kt     what one player can see (the agent's perception)
    Game.kt         the engine: start(), legalActions(), apply(action), view(player)
  agents/   AI, pure Kotlin            -> also compiled into the Android app
    Agent.kt            abstract class Agent + factory (Agents.create("name"))
    AgentTools.kt       shared helpers: exhaustive search of card combinations, threat estimate, ...
    HeuristicAgent.kt   the default rule-based agent (8 rules)
    AggressiveAgent.kt, DefensiveAgent.kt, SaverAgent.kt, GreedyAgent.kt   strategies
    StrategistAgent.kt  picks one of the strategies every turn
    RandomAgent.kt      baseline
    Match.kt            plays a full game between two agents and collects statistics
    Simulation.kt       bot vs bot: many games, statistics, tournament
  cli/      terminal only, not needed on Android
    Main.kt         commands and menu
    Console.kt      colours, cards on screen, rules, narrator, human player
    SelfTest.kt     32 automatic checks (./run.sh test)
android/    Android app (Android Studio project), compiles engine/ and agents/ from src/
  app/build.gradle.kts                        build settings and the shared source folders
  app/src/main/java/psi/cardgame/android/     MainActivity.kt, GameViewModel.kt, GameScreens.kt
wiki/       documentation (Home, Agent logic, Strategies, Bot vs Bot, Heuristic vs Greedy, Progress, Week by week)
TEAM.md     who presents which part of the code
STUDY_GUIDE.pdf  what each member must remember for the presentation
```

In the Android app (`GameViewModel.kt`), the player whose turn it is is always an agent: the app calls
`players[p].chooseAction(game.view(p))` and `game.apply(...)`, with a pause before each move, until the
game is over. It listens to `game.addListener { event -> ... }` to write what happened. The statistics
screens call `simulateGames` and `runTournament`, the same functions as the terminal.

## Agents

Seven agents, all created by name with `Agents.create(...)`. Details and results in
[wiki/Strategies.md](wiki/Strategies.md).

| Agent | How it plays |
|---|---|
| `heuristic` | 8 rules by priority (below). The default AI. |
| `aggressive` | every coin into attacks, defends only with coins attacks cannot use |
| `defensive` | shield against the worst-case threat and heal first, attack with spare coins |
| `saver` | saves up to 30 coins, then attacks with everything in one turn |
| `greedy` | one rule: the card with the most useful points per coin |
| `strategist` | knows the strategies and picks one every turn: saves coins safely (Saver), then wins in one big turn (Aggressive) |
| `random` | a random legal action (baseline) |

**HeuristicAgent** re-reads the state before every action and applies the first rule that fits:

1. **LETHAL**: if the affordable attack cards can kill the opponent now, attack.
2. **SURVIVE**: estimate the opponent's damage next turn from the coins they will have
   (`threat = (opponent coins + 10) × 4.5`). If it would leave us below 10 HP, play the cheapest
   shield/heal cards that cover the gap, or refresh to find some.
3. **SAVE**: if the hand holds a strong attack card (35+ damage) that is affordable within 2 turns, keep coins for it.
4. **ATTACK**: spend the remaining budget on the attack cards with the most total damage.
5. **FORTIFY**: raise the shield up to the expected threat.
6. **HEAL**: use spare coins on heal cards that waste no healing.
7. **REFRESH**: if nothing in the hand is useful or worth saving for, redraw.
8. **END TURN**.

Card choices inside a rule are exact: the hand has at most 4 cards, so all 16 subsets are tried.
The reason for each AI move is printed under it, e.g.
`why: SURVIVE: the opponent could deal 59 damage next turn, 9 more protection needed`.

The four parameters (`threatPerCoin`, `safetyMargin`, `minSaveDamage`, `maxSaveTurns`, at the top of
`HeuristicAgent.kt`) were tuned by simulation: change one and compare, for example with
`./run.sh sim heuristic greedy 2000` (`run.sh` recompiles by itself).

The step-by-step explanation of this agent, with a real game commented move by move, is in
[wiki/Agent-Logic.md](wiki/Agent-Logic.md).

## Tournament (`./run.sh tournament 1000`: 1000 games per pairing, seed 42, first player alternates)

| # | Agent | Score (wins + half the draws) |
|---|---|---|
| 1 | Strategist | 98.8% |
| 2 | Greedy | 66.5% |
| 3 | Heuristic | 64.6% |
| 4 | Defensive | 63.7% |
| 5 | Saver | 35.4% |
| 6 | Aggressive | 17.6% |
| 7 | Random | 3.5% |

Example of bot vs bot (`./run.sh sim defensive aggressive 100`): Defensive wins 98 games out of 100,
and a game lasts 19.3 rounds on average (median 18, from 4 to 50). The full tables are in
[wiki/Bot-vs-Bot.md](wiki/Bot-vs-Bot.md).

## Heuristic tuning results (2000 games per pairing, seed 42, first player alternates)

| A vs B | A wins | B wins | Draws | Avg rounds | Reached round 50 |
|---|---|---|---|---|---|
| Heuristic vs Random | 99.6% | 0.2% | 0.3% | 17.7 | 3.1% |
| Heuristic vs first version (threat 3.2, heal 3.5)* | 85.9% | 12.2% | 2.0% | 38.1 | 47.2% |
| Heuristic vs Heuristic | 40.7% | 43.6% | 15.8% | 47.2 | 87.7% |
| Random vs Random | 20.4% | 19.6% | 60.1% | 45.4 | 83.7% |

\* Measured during development; the first version of the agent is no longer in the code.

Tuning findings: keeping a margin against the opponent's coins (`threatPerCoin` 4.5 instead of 3.2) and
healing with spare coins raise the win rate the most. Without the SAVE rule, the win rate against the
default agent drops to 35%.

## Team: who presents what

The code is divided among the three members, in the order of the presentation. Oskar presents the
simplest part; Filippo and Franco share the harder parts equally. Every file names its presenter in
its first comment. Details, key ideas and likely questions: [TEAM.md](TEAM.md); a printable study guide
for the presentation: [STUDY_GUIDE.pdf](STUDY_GUIDE.pdf).

| Member | Part | Files |
|---|---|---|
| Oskar | the rules in code, the terminal, the two simplest agents | `GameConfig.kt`, `Cards.kt`, `Actions.kt`, `GameView.kt`, `cli/Console.kt`, `RandomAgent.kt`, `GreedyAgent.kt`, scripts |
| Filippo | the engine and how the AI decides, tests | `Game.kt`, `Agent.kt`, `AgentTools.kt`, `HeuristicAgent.kt`, `AggressiveAgent.kt`, `DefensiveAgent.kt`, `cli/SelfTest.kt` |
| Franco | the best strategy, bot vs bot, terminal commands, Android app | `SaverAgent.kt`, `StrategistAgent.kt`, `Match.kt`, `Simulation.kt`, `cli/Main.kt`, `android/` |

## Open point for the team: saving coins beats every other plan

The Strategist wins 98.8% of its tournament games with one simple plan: save coins while staying safe,
then win in a single turn. The shield stops at 100 and HP at 100, so an opponent never has more than
200 points of protection. Coins can be saved without limit, and refreshes per turn are unlimited, so
about 70 saved coins turn into enough attack cards to knock out any opponent in one turn. Rules.pdf
presents saving as one choice among others, but with these numbers it dominates. Possible fixes:
a coin cap (e.g. 30), at most 2 refreshes per turn or a refresh cost that grows within the turn, or a
limit on the cards played per turn. Details and measurements in
[wiki/Strategies.md](wiki/Strategies.md#what-this-means-for-the-game-rules).

## Open point for the team: long games

Two good players rarely knock each other out. 88% of Heuristic vs Heuristic games reach round 50.
The cause is in the card tables: shields give 5 to 7.1 points per coin, while attacks deal 3.3 to 4.7.
With the same income, a player who defends well cancels most of the opponent's damage every turn.
Possible rule changes, to be decided together with the professor:

- shields lose part of their value at the start of their owner's turn (they still anticipate one attack);
- income grows with the rounds (e.g. +1 coin per round), so late attacks get stronger;
- after round N, healing is disabled ("sudden death");
- a shorter round limit (e.g. 20) where the HP difference decides.

Each option is a small change in `Game.kt` / `GameConfig.kt`, and its effect can be measured with `./run.sh sim`.
