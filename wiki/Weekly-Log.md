# Week by week

The steps of the project, from the rules (Monday 9 November) to today. The dates come from the
versions we delivered (the zip files of 14 and 23 November) and from the git history. Inside a week,
the steps are listed in the order in which they depend on each other.

| Week | Dates | Main result |
|---|---|---|
| 1 | 9 – 15 Nov | from the rules to a playable game in the terminal (first version, 14 Nov) |
| 2 | 16 – 22 Nov | seven agents, bot vs bot and tournament, Android app, wiki |
| 3 | 23 – 29 Nov | code simplified and split among the three of us, GitHub, study guide |
| 4 | 30 Nov – 6 Dec | presentation material: machine learning slides, explanations |
| 5 | 7 – 13 Dec | progress pages and a match between two heuristics |
| 6 | 14 – 20 Dec | (in progress) GitHub `main` up to date, the whole wiki on Moovi |

---

## Week 1 (9 – 15 November): from the rules to a playable game

**Goal:** a complete game in the terminal, with one AI that plays well.

1. We read `Rules.pdf` (received on 9 November) and listed what it does not say. We chose an answer
   for each point: cards not played stay in the hand, turns alternate and a coin toss decides who
   starts, the three card types are equally likely, the opponent's hand is hidden, and the game ends
   after 50 rounds. The last three points were marked "to confirm" with the professor.
2. The **engine** in plain Kotlin: all the numbers of the rules in one place (`GameConfig`, `Cards`),
   the actions (`Actions`), what a player can see (`GameView`), and the game itself (`Game`), which
   applies one action at a time.
3. The `Agent` class and the **random agent**, the baseline that every other agent must beat.
4. The **Heuristic agent**: 8 rules checked by priority. The cards inside a rule are chosen by trying
   all the combinations of the hand (at most 16).
5. The **terminal**: a menu, playing against the AI, watching two AIs, simulating many games, the card
   table, colours, and the same commands on Windows.
6. The **self-test**: 20 automatic checks of the rules.
7. **Tuning by simulation.** The first version of the Heuristic estimated the threat with 3.2 damage
   per enemy coin. With 4.5, and with healing when coins are left over, the new version beats the
   first one in 85.9% of 2000 games, and a random player in 99.6%.
8. The scripts `build.sh` / `run.sh` (and `.bat` for Windows) and one jar that runs everywhere.
9. **Delivered:** the first version (`PSI_Group6_CardCombat.zip`, 14 November): 12 Kotlin files,
   about 1,240 lines, 2 agents.

**Problem found:** two good players rarely knock each other out (88% of Heuristic vs Heuristic
games reach round 50), because shields give more points per coin than attacks. Written down as an
open point for the team.

## Week 2 (16 – 22 November): more agents, bot vs bot, Android

**Goal:** compare different strategies with numbers, and bring the game to a phone.

1. The helpers of the Heuristic moved to `AgentTools.kt`, so other agents can reuse them (the search
   for the best combination of cards, the threat).
2. Four new strategies: **Aggressive**, **Defensive**, **Saver** and **Greedy**.
3. **Bot vs bot**: `Simulation.kt` plays many games and computes the statistics (wins, first-player
   advantage, average, median and standard deviation of the game length, averages per player).
   The **tournament** plays every agent against every other.
4. The **Strategist**, designed with experiments: the first version, built on intuition, scored 64.4
   and was worse than the plain Heuristic. Six changes, each measured with thousands of games,
   brought it to 99.0. The
   simulations also revealed a bug in the Saver (no refresh when in danger), which we fixed.
5. **Second problem found:** saving coins and then attacking in one turn beats every other plan,
   because coins have no limit and protection does. We proposed rule changes (a coin cap, a limit on
   refreshes).
6. The self-test grew from 20 to 32 checks, including 980 games between all the agents with 0 illegal
   actions.
7. The **Android app** (Jetpack Compose). It uses the same engine and agents, without a copy. The
   interface was made as simple as possible: the agents play by themselves and the user only
   presses buttons (watch a game, 100 games, tournament).
8. The **wiki**: Home, Agent logic, Strategies, Bot vs Bot.
9. **Delivered:** the second version (`PSI_Group6_CardCombat_2026-11-23.zip`, packed on Monday
   23 November): 19 Kotlin files, about 2,540 lines, 7 agents, plus the Android app.

## Week 3 (23 – 29 November): make it presentable

**Goal:** each of us must be able to explain their part of the code.

1. The code was simplified to the level of a university course: we removed the extra options of the
   terminal (`--csv`, `--ascii`, agent parameters written on the command line). The lines went from
   about 2,540 to 2,395 while the behaviour stayed the same.
2. Every source file got a first comment with what it does and who presents it, and every function
   a one-line comment.
3. **The split among the three of us** in `TEAM.md`: Oskar the rules in code, the terminal and the
   simplest bots; Filippo the engine and how the AI decides; Franco the winning strategy, bot vs bot and
   the Android app.
4. A **git repository**, published on GitHub, with the jar as release v1.0.
5. The Android app built again and tested on an emulator.
6. Comments rewritten to be short and direct. The split was changed to give Oskar the simplest part
   (difficulty points: Oskar 12, Filippo 23, Franco 23).
7. **The study guide** (`STUDY_GUIDE.pdf`, 12 pages): the map of the code, what every file does, the
   likely questions and the demo.
8. A first version of the slides on machine learning (5 slides).

## Week 4 (30 November – 6 December): presentation material

**Goal:** prepare the presentation and the questions.

1. The slides **"ML for PSI Card Combat"** rewritten around one idea: a DQN (a small neural network,
   15 → 64 → 64 → 6) that could learn the value of each action instead of our hand-written rules.
   It is a design only: nothing was trained. 7 slides.
2. A short speech in Italian for the first slides.
3. A 2-page explanation in Italian of the engine and the Heuristic, for the person who presents them.
4. A review of the differences between the seven agents, for the questions of the professor.

## Week 5 (7 – 13 December): progress and a match between two heuristics

**Goal:** document the progress and compare two heuristics directly.

1. This page and the [Progress](Progress.md) page.
2. [A match between two heuristics](Heuristic-Match.md): Heuristic against Greedy. One game commented
   move by move (seed 117), then 1000 games. Greedy wins more games (49.3% against 27.4%), but the
   Heuristic wins most of the games that end by knockout.

## Week 6 (14 – 20 December): in progress

**Goal:** the latest version where the professor looks for it.

1. The branch `study-guide-and-split` merged into `main`: the GitHub page now shows the latest code,
   the study guide and all the wiki pages.
2. All the pages of this wiki copied into the Project Wiki on Moovi, the one the professor grades. Its
   main page keeps the first prototype and the team photo, and links to the other pages.

## Next steps

- Show the open points on the rules to the professor (long games, saving that dominates) and agree on
  the rule changes to test.
- Put the team photo on the [Home](Home.md) page here too (it is already on the Moovi wiki).
- By 8 January: the ZIP for Moovi (the wiki in PDF, the source code with a description of the classes,
  the APK tested on a phone, the presentation in PDF).
- Rehearse the presentation with the demo of [TEAM.md](../TEAM.md#a-short-demo-about-5-minutes).
