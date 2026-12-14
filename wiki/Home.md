# PSI Card Combat

A turn-based card combat game (PvE) built for the course *Intelligent Systems Programming*: a player
fights an AI agent with attack, shield and heal cards, managing a coin economy (rules in `Rules.pdf`).
The engine and the agents are plain Kotlin: the same files run in the terminal and in the Android
app (`card-game/android`).

## The team

<p align="center">
  <img src="images/team-placeholder.svg" alt="The three members of the team" width="640">
</p>

| Left | Centre | Right |
|:---:|:---:|:---:|
| **Name Surname** | **Name Surname** | **Name Surname** |

<!-- To add the real photo: save it as wiki/images/team.jpg, change the src above to images/team.jpg
     and write the three names from left to right in the table. -->

**Who presents what.** Oskar presents the simplest part (the rules in code, the terminal, the
simplest bots), Filippo the engine and how the AI decides, Franco the winning strategy, bot vs bot and
the Android app: see [TEAM.md](../TEAM.md). The first comment of every source file names its presenter.

## Pages of this wiki

| Page | What you will find |
|---|---|
| [Agent logic](Agent-Logic.md) | **Start here.** How the default AI decides every move: what it sees, its 8 rules, the card-choice algorithm, a real game explained step by step, and how to reuse it elsewhere. |
| [Strategies](Strategies.md) | The seven bots (Aggressive, Defensive, Saver, Greedy, Heuristic, Strategist, Random), how each one plays, and how the Strategist was designed with experiments. |
| [Bot vs Bot](Bot-vs-Bot.md) | Playing hundreds of games without humans, the metrics collected (game length, damage, cards, ...), and the tournament results. |
| [Heuristic vs Greedy](Heuristic-Match.md) | A match between two agents with different heuristics, commented move by move, and the same pair over 1000 games. |
| [Progress](Progress.md) | Where the project stands: the status of each part, the milestones, the numbers version by version, the open points. |
| [Week by week](Weekly-Log.md) | The steps of the project, week by week, from the rules (9 November) to today. |

## Quick start

Needs Java 17 or newer. From the `card-game` folder:

```bash
./run.sh                                  # the menu
./run.sh play                             # play against the computer (also: play easy, play hard)
./run.sh watch strategist greedy          # watch two bots play one game, with the reason of every move
./run.sh sim defensive aggressive 100     # bot vs bot: 100 games and their statistics
./run.sh tournament 1000                  # every bot against every other bot
./run.sh rules                            # how to play and the card table
./run.sh test                             # rule and agent self-test (32 checks)
```

On Windows use `run.bat` with the same arguments.

Android app: open the `android` folder in Android Studio and press Run (details in the
[README](../README.md#android-app)).

## Main results in three lines

1. The default AI (`heuristic`) is a rule-based agent: it checks 8 rules in a fixed order and plays the
   first one that applies. It beats a random player in 99.6% of the games.
2. Among simple strategies, keeping the shield high is the strongest. The shield is the cheapest
   card type per point, so `greedy` and `defensive` outlast agents that attack every turn.
3. The `strategist` wins 98.8% of its tournament games. It saves coins safely and then wins
   in one big turn of attacks. This exposes a balance problem in the rules (coins can be saved
   without limit, protection cannot), discussed in [Strategies](Strategies.md#what-this-means-for-the-game-rules).

## Project structure

```
card-game/
  src/psi/cardgame/
    engine/   game rules (pure Kotlin): cards, configuration, the step-driven Game, GameView, actions
    agents/   the bots (pure Kotlin): Agent class, AgentTools, 7 agents, Match, Simulation
    cli/      terminal front end: menu, narrator, human player, self-test
  android/    Android app (Android Studio project): uses engine/ and agents/ from src/
  wiki/       this documentation (matches/: the full log of the commented match)
  TEAM.md     who presents which part of the code
  STUDY_GUIDE.pdf  what each member must remember for the presentation
  run.sh / run.bat, build.sh / build.bat
```
