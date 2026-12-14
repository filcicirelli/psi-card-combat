# Progress

Where the project stands, how it grew, and what is still open. Updated on **14 December 2026**
(week 6). The steps of every week are in the [Week by week](Weekly-Log.md) page.

## Status of each part

| Part | Status | Since | How to check it |
|---|---|---|---|
| Rules engine (`engine/`) | done | week 1 | `./run.sh test` (32 checks) |
| Terminal game: menu, play, watch | done | week 1 | `./run.sh` |
| Agents | 7 agents, done | 2 in week 1, 7 in week 2 | `./run.sh agents` |
| Bot vs bot and tournament | done | week 2 | `./run.sh sim A B N`, `./run.sh tournament N` |
| Android app | done, tested on an emulator | week 2 (tested in week 3) | Android Studio > Run |
| Code simple enough to present, split in three | done | week 3 | [TEAM.md](../TEAM.md), first comment of every file |
| Study guide | done | week 3 | `STUDY_GUIDE.pdf` |
| GitHub repository and release v1.0 (jar) | done | week 3 (`main` up to date in week 6) | the repository page |
| Machine learning (DQN) | design only, not trained | weeks 3 and 4 | the slides "ML for PSI Card Combat" |
| Match between two heuristics | done | week 5 | [Heuristic vs Greedy](Heuristic-Match.md) |
| Rule changes against long games and saving | proposed, waiting for the professor | weeks 1 and 2 | [Strategies](Strategies.md#what-this-means-for-the-game-rules) |
| Wiki on Moovi (the one the professor grades) with all the pages | done | week 6 | the Project Wiki of the course |
| Team photo and names | on the Moovi wiki; the Home page here still has a placeholder | | [Home](Home.md) |

## Milestones

| Date | Milestone |
|---|---|
| Mon 9 Nov | rules received (`Rules.pdf`) |
| Sat 14 Nov | **first version** delivered: engine, terminal, Random and Heuristic agents |
| Sun 22 Nov | seven agents, bot vs bot, tournament, Android app, wiki |
| Mon 23 Nov | **second version** delivered (zip) |
| Fri 27 Nov | code simplified, every file with its presenter, published on GitHub |
| Sun 29 Nov | short comments, new split (Oskar the simplest part), study guide |
| Mon 30 Nov | machine learning slides (DQN) and explanations in Italian |
| Sun 13 Dec | progress pages and the match Heuristic vs Greedy |
| Mon 14 Dec | latest version merged into `main` on GitHub; all the wiki pages copied to the Moovi wiki |

## The project in numbers

| | First version (14 Nov) | Second version (23 Nov) | Today (13 Dec) |
|---|---|---|---|
| Kotlin files (terminal and shared code) | 12 | 19 | 19 |
| Lines of Kotlin (with comments) | 1,240 | 2,535 | 2,395 |
| Agents | 2 | 7 | 7 |
| Automatic checks (`./run.sh test`) | 20 | 32 | 32 |
| Android app | no | yes (3 files) | yes (3 files) |
| Wiki pages | 0 | 4 | 7 |

The lines went down in week 3 although no rule or agent was removed: the extra terminal options
were dropped and the code was written more simply, so that each of us can explain it.

## Results, as they were found

| Week | Result | Command |
|---|---|---|
| 1 | The Heuristic beats a random player in 99.6% of the games | `./run.sh sim heuristic random 2000` |
| 1 | The tuned Heuristic (threat 4.5) beats its first version (threat 3.2) in 85.9% of the games | (first version, not kept in the code) |
| 2 | Keeping the shield high is the strongest simple strategy: Greedy and Defensive outlast the attackers | `./run.sh tournament 1000` |
| 2 | The Strategist wins 98.8% of its tournament games, by saving coins and attacking in one turn | `./run.sh tournament 1000` |
| 5 | Greedy beats the Heuristic over 1000 games (49.3% against 27.4%), but the Heuristic wins most games that end by knockout | `./run.sh sim heuristic greedy 1000` |

## Problems found and what we did

| Week | Problem | What we did |
|---|---|---|
| 1 | `Rules.pdf` does not say everything (unplayed cards, who starts, end of the game) | chose a rule for each point and marked three of them "to confirm" ([README](../README.md#rules-implemented)) |
| 1 | Two good players rarely knock each other out: most games reach round 50 | measured it and proposed rule changes (shields that decay, growing income, sudden death) |
| 2 | Saving coins and then attacking in one turn beats every other plan | proposed a coin cap or a limit on refreshes; the Strategist shows the problem |
| 2 | The Saver died with a hand full of attack cards | found by simulation: it now refreshes to look for a shield when in danger |
| 2 | The first Strategist, built on intuition, was worse than the plain Heuristic | rebuilt it with experiments, one change at a time ([Strategies](Strategies.md#how-it-was-designed-experiments-not-intuition)) |
| 3 | The code was too complex to present in a short time | simplified it, wrote short comments, split it in three parts with a study guide |

## Still open

- Agree with the professor on the three rules marked "to confirm" and on the rule changes.
- Put the team photo on the Home page here too (it is already on the Moovi wiki).
- By 8 January: the ZIP for Moovi (the wiki in PDF, the source code with a description of the classes,
  the APK tested on a phone, the presentation in PDF).
- The DQN is only a design: training it would be the next step if the course asks for learning.
