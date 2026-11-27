# Team: who presents what

The code is split among the three of us so that each person presents a similar amount of work and
difficulty. Every source file starts with a comment that says what the file does, lists its main
variables and functions, adds notes on the less common Kotlin syntax, and names who presents it
(`Presented by: ...`). Read that comment first, then the code.

## The split

| | Filippo | Oskar | Franco |
|---|---|---|---|
| Topic | the game: rules, engine, terminal | the AI: how an agent decides, tests | the best strategy, bot vs bot, Android app |
| Files | 9 Kotlin files + 4 scripts | 6 Kotlin files | 7 Kotlin files |
| Kotlin lines (with comments) | 1273 | 887 | 1341 |
| Difficulty points | 19 | 19 | 20 |

**Difficulty points.** Each file scores from 1 (very simple) to 5 (one of the hardest ideas in the
project). Line counts alone would be misleading. Oskar has the fewest lines but the two hardest
files: the card search in `AgentTools.kt` and the 8 rules in `HeuristicAgent.kt`. Filippo and Franco
have more lines, but much of that is display code (terminal output, Android screens), which is long
but easy.

**Order of the presentation.** Filippo first (the game and how it works), then Oskar (how an agent
thinks), then Franco (the strongest strategy, the experiments and the app). Each part builds on the
one before it.

## What everyone must know

- **The rules** ([README](README.md#rules-implemented)): 100 HP, 10 coins per turn, a hand of 4
  cards, attack, shield and heal cards, a refresh costs 3 coins, the game lasts at most 50 rounds.
- **The loop of a game.** The engine asks the agent whose turn it is for one action
  (`chooseAction(view)`) and applies it. It then asks again, until the game is over (`Match.play()`).
- **What an agent sees.** Only a `GameView` (its own cards and the public numbers of both players),
  never the `Game` itself.
- **How to run it:** `./run.sh` (the menu), `./run.sh watch heuristic aggressive --seed=45`,
  `./run.sh test`.

---

## Filippo: the game (engine, terminal, simplest agents)

| File | What it does | Points |
|---|---|---|
| `engine/GameConfig.kt` | the constants of the rules | 1 |
| `engine/Cards.kt` | card types, rarities, cost and value tables, random draw | 2 |
| `engine/Actions.kt` | the actions an agent can choose and the events the game announces | 1 |
| `engine/GameView.kt` | what one player can see | 1 |
| `engine/Game.kt` | the engine: turns, legal actions, effects of the cards, end of the game | 4 |
| `cli/Console.kt` | colours, cards on screen, the rules, the narrator, the human player | 3 |
| `cli/Main.kt` | commands, menu, printing of the statistics and the tournament | 3 |
| `agents/RandomAgent.kt` | the baseline: a random legal action | 1 |
| `agents/GreedyAgent.kt` | one rule: the most useful points per coin | 2 |
| `build.sh`, `run.sh`, `build.bat`, `run.bat` | compile and start the game | 1 |

**Be ready to explain**
- **`Game.kt` step by step:**
  - `start()`;
  - `beginTurn` (income, then the hand is filled up to 4 cards);
  - `legalActions()`;
  - `apply(action)`;
  - `playCard` (an attack hits the shield first, then the HP);
  - `refresh`;
  - `endTurn` (with the round limit);
  - `finish`.
- **Why the engine runs one action at a time** instead of one big loop. The same engine then works in
  the terminal, in the Android app (with a pause between moves) and in simulations of thousands of
  games.
- **The rules are enforced in one place.** `legalActions()` lists what is allowed, and `apply` refuses
  anything else with `require(...)`.
- **The observer pattern** (`addListener` + `GameEvent`). The terminal narrator, the statistics
  (`Match`) and the Android log all listen to the same events. The engine does not know who is
  listening.
- **Partial observability.** `view(player)` hides the opponent's hand. A human (`ConsoleHumanAgent`)
  and a bot receive exactly the same `GameView`.
- **The random draw** (`drawCard`). First the type (1 chance in 3). Then a number from 0 to 99 is
  compared with the drop chances 50 / 25 / 15 / 8 / 2.
- **Greedy against Random.** Greedy has a single rule and is still second in the tournament, because
  shields give the most points per coin.

**Study:**
- the [README](README.md): the rules, how to run it, the code structure;
- [Agent logic](wiki/Agent-Logic.md), sections 1 and 2;
- [Strategies](wiki/Strategies.md): Greedy and Random.

**Likely questions**
- *What happens if an agent tries to play a card it cannot pay for?* `apply` checks
  `action in legalActions()` and stops with an error, so no illegal move can change the game.
- *Why does the agent get a `GameView` and not the `Game`?* So it cannot cheat: it cannot see the
  opponent's hand or change the state. The `GameView` is the agent's perception (its sensors).
- *How can a game be repeated exactly?* Every random choice uses the `Random` object given to `Game`,
  so the same seed gives the same cards.
- *How does a game end?* Either by knockout (HP at 0), or after 50 rounds (100 turns), when the player
  with more HP wins and equal HP is a draw. The human player can also give up (`Surrender`).

---

## Oskar: the AI (how an agent decides, tests)

| File | What it does | Points |
|---|---|---|
| `agents/Agent.kt` | the abstract class of every agent, plus the factory `Agents.create(name)` | 2 |
| `agents/AgentTools.kt` | shared helpers: search for the best combination of cards, threat estimate, ... | 5 |
| `agents/HeuristicAgent.kt` | the default AI: 8 rules by priority | 5 |
| `agents/AggressiveAgent.kt` | always attacks | 2 |
| `agents/DefensiveAgent.kt` | protects itself first, then attacks | 2 |
| `cli/SelfTest.kt` | 32 automatic checks of the rules and the agents | 3 |

**Be ready to explain**
- **The agent in the terms of the course:**
  - PEAS;
  - the environment: partially observable, stochastic, sequential, multi-agent, competitive;
  - the agent type: a rule-based reflex agent with a small prediction of the opponent.
- **`chooseAction` of the Heuristic.** It checks 8 rules in order: LETHAL, SURVIVE, SAVE, ATTACK,
  FORTIFY, HEAL, REFRESH, END TURN. The first rule that gives an action wins.
- **The threat.** `(opponent's coins + 10) × 4.5`, then the HP we would have left after that attack
  (the shield absorbs damage first).
- **The exhaustive search** (`allCombinations`, `bestCombination`). A hand has at most 4 cards, so all
  2⁴ = 16 combinations are tried. Only the score function changes from rule to rule, and on a tie the
  cheaper plan wins.
- **One card per call.** The agent plays the strongest card of its plan and then decides again,
  because a refresh changes the hand.
- **`lastReason`.** Every move comes with its explanation (the `why:` lines).
- **How the tests work:**
  - `check(name, ok)`;
  - a game prepared with a chosen hand (`setup`);
  - 980 games between all the agents, with 0 illegal actions.

**Study:**
- [Agent logic](wiki/Agent-Logic.md): all of it, especially sections 3 to 6;
- [Strategies](wiki/Strategies.md): Aggressive, Defensive, Heuristic.

**Likely questions**
- *Why rules, and not search (minimax) or learning?* The opponent's hand is hidden and the draws are
  random, so a full game tree would be huge. Rules are fast and explainable. Tuned by simulation, they
  beat a random player in almost every game.
- *Is trying every combination efficient?* With 4 cards there are only 16. For a hand of n cards there
  would be 2ⁿ (exponential), so a bigger hand would need a greedy or dynamic-programming method.
- *Where does 4.5 come from?* Attack cards deal 3.3 to 4.7 damage per coin, so 4.5 is close to the
  worst case. It was also the value that won the most games in simulations.
- *Why is Aggressive so weak?* Shields give 5 to 7.1 points per coin, attacks only 3.3 to 4.7. With
  the same income, a defender cancels more damage than an attacker can deal.

---

## Franco: the best strategy, bot vs bot, Android app

| File | What it does | Points |
|---|---|---|
| `agents/SaverAgent.kt` | saves coins, then attacks with everything in one turn | 3 |
| `agents/StrategistAgent.kt` | the strongest agent: each turn it chooses which strategy plays | 4 |
| `agents/Match.kt` | plays one game between two agents and collects the statistics | 2 |
| `agents/Simulation.kt` | many games, statistics, tournament | 3 |
| `android/.../MainActivity.kt` | the entry point of the app | 1 |
| `android/.../GameViewModel.kt` | the logic of the app: the game being watched, statistics, tournament | 4 |
| `android/.../GameScreens.kt` | the screens (Jetpack Compose) | 3 |

**Be ready to explain**
- **The Strategist is a meta-agent.** At the first action of each turn it picks Aggressive or a
  patient Saver (`chooseStrategy`). It then passes every call of that turn to the chosen agent, which
  is delegation: it reuses existing agents instead of rewriting their rules.
- **Why saving coins wins.** Protection is capped (100 shield + 100 HP = 200), while coins and
  refreshes are not limited. Each saved coin is worth about 3 damage, so `coins × 3 ≥ shield + HP`
  means a burst can win right now.
- **How the Strategist's rules were chosen:** by experiments, not intuition (the table in Strategies).
  The first version was designed by intuition, and it was worse than the plain Heuristic.
- **Fair and repeatable simulations:**
  - a seed;
  - new agents for every game;
  - A and B take turns starting (`firstPlayer = i % 2`).
- **The statistics:**
  - wins and draws;
  - the first-player advantage;
  - the average, median and standard deviation of game length;
  - averages for each player.
- **The Android app reuses the same code.**
  - `app/build.gradle.kts` compiles `src/psi/cardgame/engine` and `src/psi/cardgame/agents`.
  - The ViewModel calls `chooseAction` and `apply` one move at a time, with a 700 ms pause between
    moves.
  - The simulations run on `Dispatchers.Default`, so the screen does not freeze.

**Study:**
- [Strategies](wiki/Strategies.md): Saver, Strategist, "Why it works", the experiments, and "What this
  means for the game rules";
- [Bot vs Bot](wiki/Bot-vs-Bot.md);
- the README, section "Android app".

**Likely questions**
- *Is the Strategist intelligent, or does it just exploit the rules?* It exploits a balance problem in
  the rules, which the simulations revealed. The wiki proposes fixes (a coin cap, a limit on
  refreshes), and each one can be tested with `./run.sh tournament`.
- *Why show the median next to the average?* A few very long games (50 rounds) pull the average up.
  The median shows what a typical game looks like.
- *How do you know the first player has an advantage?* The report counts how many of the games with a
  winner were won by the player who started.
- *Why a ViewModel and coroutines?* The ViewModel survives the rotation of the phone. Coroutines can
  wait (`delay`) and compute in the background without blocking the screen.

---

## A short demo (about 5 minutes)

```bash
./run.sh rules                                   # Filippo: the rules and the card table
./run.sh watch heuristic aggressive --seed=45    # Oskar: every move with its reason (Agent logic, section 6)
./run.sh sim strategist heuristic 1000           # Franco: bot vs bot statistics
./run.sh tournament 1000                         # Franco: the ranking of the seven agents
./run.sh test                                    # Oskar: the 32 checks
```

On Windows, use `run.bat` with the same arguments. The Android app shows the same agents: Franco can
start it from Android Studio, or show the "Watch a game" and "Tournament" screens.
