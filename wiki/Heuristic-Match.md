# A match between two heuristics: Heuristic vs Greedy

Two AI players with **different heuristics** play the same game. Both receive the same `GameView`
and draw from the same random cards (the seed). Only the way each one judges a move is different.

```bash
./run.sh watch heuristic greedy --seed=117     # the match commented below (full log: matches/heuristic-vs-greedy-seed-117.txt)
./run.sh sim heuristic greedy 1000             # the same two players over 1000 games
```

The Heuristic is in Filippo's part of the code, the Greedy in Oskar's ([TEAM.md](../TEAM.md)).

## The two players

| | Heuristic | Greedy |
|---|---|---|
| File | `agents/HeuristicAgent.kt` | `agents/GreedyAgent.kt` |
| Type of agent | rule-based reflex agent with a small model of the opponent | simple reflex agent with one rule |
| Its heuristic | the first of 8 rules that applies: LETHAL, SURVIVE, SAVE, ATTACK, FORTIFY, HEAL, REFRESH, END TURN | the card with the most **useful points per coin** |
| Looks at the opponent | yes: threat = (opponent's coins + 10) × 4.5 | only to avoid wasted damage (its shield + HP) |
| Plans ahead | yes: SAVE keeps coins for a strong attack it can pay within 2 turns | no, only the move it is making |
| Weak point | attacks even when the opponent's shield will absorb the damage | does not see danger: with low HP it can still choose to attack |

"Useful points" are the points that are not wasted: an attack counts at most the damage needed to
knock the opponent out, a shield at most the shield missing to 100, a heal at most the missing HP.

## The match, move by move (seed 117)

Greedy starts (coin toss). Only the important rounds are shown. The `why:` line is the reason each
agent gives for its move.

**Rounds 1 and 2. The Heuristic saves for a big card.**
```
Heuristic plays Very Rare Attack: 35 damage -> Greedy HP 65
    why: ATTACK: the most damage possible with 8 coins (saving coins for the Epic Attack)
Heuristic ends the turn.
    why: SAVE: keeping the coins for the Epic Attack
...
Heuristic plays Epic Attack: 55 damage -> Greedy HP 30
    why: ATTACK: the most damage possible with 12 coins
```
In round 1 the Heuristic has 10 coins and an Epic Attack that costs 12. After the next income it will
have 10 + 10 = 20 coins, so it may spend 20 − 12 = 8 coins now (the budget of rule 3). In round 2
it plays the Epic Attack: Greedy drops from 85 to 30 HP. In the same rounds Greedy simply plays its best
ratio every time: a Common Attack (10 points for 3 coins = 3.3 per coin) before a Rare Heal
(20 for 7 = 2.9 per coin).

**Rounds 4 to 10. A shield war.**
```
Greedy plays Very Rare Shield: +45 shield (now 70)
    why: GREEDY: the card with the most useful points per coin
...
Heuristic plays Epic Attack: 55 damage (55 blocked by the shield) -> Greedy HP 100
    why: ATTACK: the most damage possible with 16 coins
```
Shields give the most points per coin (the Very Rare Shield gives 6.4), so Greedy's single rule keeps
its shield high without any rule about defence. In round 10 the Heuristic's Epic Attack is blocked
completely. This is the usual picture between these two players: over 1000 games, 86% of the
Heuristic's damage hits a shield (table below).

**Round 11. The shield is down.** The Epic Attack still removed 55 shield points (70 → 15). Now a Very
Rare Attack (35 damage, 15 blocked) and a Rare Attack (20) go through: Greedy falls to 60 HP.

**Round 13. SURVIVE.**
```
Heuristic plays Rare Heal: +20 HP (now 85)
    why: SURVIVE: the opponent could deal 63 damage next turn, 8 more protection needed
Heuristic plays Rare Attack: 20 damage (10 blocked by the shield) -> Greedy HP 40
Heuristic plays Common Attack: 10 damage -> Greedy HP 30
```
Greedy kept 4 coins, so the threat is (4 + 10) × 4.5 = 63. With 65 HP and no shield, the Heuristic
would be left with 2 HP, 8 under its safety margin of 10. It first plays the cheapest plan of its hand that covers
the 8 points (a Rare Heal), then attacks with the rest of its coins.

**Round 14. Greedy does not see the danger. The Heuristic finishes.**
```
Greedy plays Epic Attack: 55 damage -> Heuristic HP 30
    why: GREEDY: the card with the most useful points per coin
Greedy ends the turn.
...
Heuristic plays Very Rare Attack: 30 damage -> Greedy HP 0
    why: LETHAL: this attack kills the opponent
```
Greedy has 30 HP, no shield and 14 coins. It spends 12 of them on an Epic Attack and ends the turn
with no protection. Thanks to the heal of round 13 the Heuristic still has 30 HP instead of 10, and its
first rule, LETHAL, wins the game.

In Greedy's place the Heuristic would have defended first: the threat was (0 + 10) × 4.5 = 45, more
than 30 HP, so SURVIVE would have played a shield or heal card, or refreshed to find one. Greedy's
hand had no shield card: a shield gives at least 5 points per coin, more than the 4.6 of the Epic
Attack, so Greedy would have played it first.

**Heuristic wins by knockout in round 14, with 30 HP.**

## 1000 games: which heuristic is better?

`./run.sh sim heuristic greedy 1000` (seed 42, the two players take turns to start):

```
 Who won
  Heuristic              274 games   27.4%
  Greedy                 493 games   49.3%
  Draw                   233 games   23.3%

 How long a game lasted
  On average            46.0 rounds
  Ended by knockout      151 games   15.1%
  Reached round 50       849 games   84.9%

 Average per game              Heuristic      Greedy
  Damage dealt                     987.0       792.7
    of which to HP                 133.9       154.6
    of which to the shield         853.2       638.1
  Shield gained                    670.0       900.5
  HP healed                        136.8       114.1
  Coins spent                      457.4       457.2
```

How to read it:
- **Over many games Greedy wins more** (49.3% against 27.4%). 85% of the games reach round 50, where
  the player with more HP wins, often by a few points (with `--seed=1`: Greedy 100 HP, Heuristic 95).
- **The two heuristics win in different ways.** We also watched 120 single games
  (`watch` with seeds 1 to 120). 20 of them ended by knockout, and the Heuristic won 18 of these, thanks
  to SAVE and LETHAL. Of the 66 games decided at round 50, Greedy won 50, because its shield is
  higher and it ends with more HP.
- **The same coins, spent differently.** Both spend 457 coins per game. The Heuristic deals more damage
  (987 against 793), but 86% of it is blocked by a shield. Greedy gains 900 shield points against 670:
  shields give 5 to 7.1 points per coin and attacks only 3.3 to 4.7, and its ratio rule picks them
  by itself.

## What this match shows

- A heuristic does not need to be complex to be good. One rule that follows the numbers of the game
  (points per coin) beats 8 rules over 1000 games, because these rules reward shields.
- The more complex heuristic is still better at one thing: it looks at the opponent's threat and plans
  a big attack, so it wins the short games by knockout.
- An idea we have not built: Greedy's ratio rule, plus the SURVIVE and LETHAL rules of the
  Heuristic. Its value would be measured with `./run.sh sim` against both.

Other pairs can be watched in the same way, for example `./run.sh watch defensive aggressive --seed=7`.
All the pairs over 1000 games are in the tournament table ([Bot vs Bot](Bot-vs-Bot.md#tournament-results)).
