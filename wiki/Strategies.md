# Strategies

Seven bots are available. Each one is a small Kotlin class in
[src/psi/cardgame/agents](../src/psi/cardgame/agents), and they share the helper functions of
[AgentTools.kt](../src/psi/cardgame/agents/AgentTools.kt). If you have not read it yet, start from
[Agent logic](Agent-Logic.md): it explains the default bot and every building block used here.

| Bot | Idea in one line | Tournament score | Class |
|---|---|---|---|
| `strategist` | knows the other strategies; saves coins safely, then wins in one big turn | **98.8%** | `StrategistAgent` |
| `greedy` | plays the card with the most useful points per coin, no planning | 66.5% | `GreedyAgent` |
| `heuristic` | 8 rules by priority, the default AI | 64.6% | `HeuristicAgent` |
| `defensive` | shield against the worst case and heal first, attack with spare coins | 63.7% | `DefensiveAgent` |
| `saver` | saves up to 30 coins, then attacks with everything | 35.4% | `SaverAgent` |
| `aggressive` | every coin into attacks | 17.6% | `AggressiveAgent` |
| `random` | a random legal action (baseline) | 3.5% | `RandomAgent` |

*Score = wins + half of the draws, over 6000 games against the other six bots (1000 per pairing,
seed 42, first player alternating). Full tables in [Bot vs Bot](Bot-vs-Bot.md#tournament-results).*

All the rule-based bots follow the same pattern as the Heuristic: a `chooseAction()` function that checks
rules from the most to the least urgent, plays **one card per call** (the strongest card of the chosen
combination), and writes the reason of each move into `lastReason`. Watch any of them with:

```bash
./run.sh watch <bot> <bot> --seed=1
```

---

## Aggressive

*"The best defense is a good offense."* ([AggressiveAgent.kt](../src/psi/cardgame/agents/AggressiveAgent.kt))

1. **LETHAL**: if the affordable attacks kill the opponent, attack.
2. **ATTACK**: play the most damaging attack combination with **all** the coins.
3. **WAIT**: the hand holds attack cards that are too expensive, so keep the coins for them.
4. **REFRESH**: no attack card at all, so redraw to look for some.
5. **SHIELD**: no attack card and no refresh possible, so the last coins go into shields.
6. **END TURN**. It never heals.

**How it does.** It wins only against Random (84.4%) and loses almost every game against the others.
Its games are the shortest (8.7 rounds on average against the Heuristic). The reason is in the card
tables: attack cards give 3.3 to 4.7 damage per coin, shield cards 5 to 7.1 points per coin. With the
same income, a defender cancels more damage than an attacker can deal.

## Defensive

*"Protect the HP first."* ([DefensiveAgent.kt](../src/psi/cardgame/agents/DefensiveAgent.kt))

1. **LETHAL**.
2. **SHIELD**: raise the shield to the **worst-case** threat (4.7 damage per enemy coin) + 10.
3. **HEAL**: heal the missing HP without wasting healing.
4. **REFRESH**: shield below the goal and no shield card in hand.
5. **ATTACK**: with the coins left.
6. **REFRESH**: defense done and no attack card in hand.
7. **END TURN**.

Parameters (at the top of the class): `threatPerCoin = 4.7`, `shieldMargin = 10`.

**How it does.** It almost never loses to attackers (97.7% against Aggressive, 96.9% against Saver), but
it rarely wins against other careful bots: 76% draws against Greedy and 47.5% against the Heuristic.
Its games last until the round limit (49.6 rounds on average against the Heuristic).

**A bug found by simulation.** The first version had no rule 6. With a hand full of useless cards
(shield already at 100, HP full), it never refreshed, never found attack cards, and drew 62.6% of its
games against **Random**. The tournament table showed the anomaly at once.

## Saver

*"Save resources over several turns to play cards with a devastating impact"* (Rules.pdf).
([SaverAgent.kt](../src/psi/cardgame/agents/SaverAgent.kt))

1. **LETHAL**.
2. **SURVIVE**: if the expected enemy attack would leave less than 10 HP, play the cheapest covering
   shield/heal cards, or refresh to find some.
3. **BURST**: with at least 30 coins (or if a burst already started this turn), attack with
   everything, refreshing to find more attack cards.
4. **SAVE**: otherwise keep the coins and end the turn.

Parameters: `SaverAgent(burstCoins = 30, safetyMargin = 10)`, plus `threatPerCoin = 4.5` inside the class.

**How it does.** Only 35.4%. A burst of 30 coins deals about 85 damage, not enough to get through a
shield of 100, and a margin of 10 HP is thin. Yet **the same class with different parameters** (never
burst on its own, safety margin 90) is the core of the best bot, the Strategist. Parameters matter as
much as rules.

## Greedy

*One rule, no planning.* ([GreedyAgent.kt](../src/psi/cardgame/agents/GreedyAgent.kt))

Play the affordable card with the most **useful** points per coin. Points that would be lost do not
count: shield above 100, healing above 100 HP, damage beyond the knockout. Refresh only when nothing
can be played.

**How it does.** Second place, 66.5%, ahead of the Heuristic (49.3% wins against 27.4% losses in their
duel). Since shields have the best value per coin, Greedy in practice keeps its shield at 100 and
attacks with what is left. The simplest strategy is among the best ones, a clear sign that the shield
is the strongest card type in the rules.

## Heuristic (Balanced)

The default AI, explained in detail in [Agent logic](Agent-Logic.md): LETHAL, SURVIVE, SAVE, ATTACK,
FORTIFY, HEAL, REFRESH, END TURN.

**How it does.** 64.6%. It beats attackers easily (97.5% against Aggressive, 95.2% against Saver,
99.9% against Random). Against shield-heavy bots its games go to the round limit and are decided by a
few HP: 30.0% wins, 47.5% draws and 22.5% losses against Defensive.

## Random

Picks a random legal action (never surrenders). It is the baseline every bot must beat by far.

---

## Strategist: the bot that knows all the strategies

([StrategistAgent.kt](../src/psi/cardgame/agents/StrategistAgent.kt))

At the start of each of its turns, the Strategist looks at the situation and **chooses which strategy
plays the turn**, then passes every `chooseAction` call of that turn to it. Its final rules are:

| # | Situation | Strategy for this turn |
|---|---|---|
| 1 | **FINISH**: our attack cards can knock the opponent out, or our saved coins × 3 ≥ opponent's shield + HP | Aggressive (burst) |
| 2 | **LAST TURN**: this is our last turn of the game, saved coins are worth nothing afterwards | Aggressive (burst) |
| 3 | **SAVE**: any other turn | Saver in *patient* mode: never bursts on its own, keeps 90 HP after the expected enemy attack |

```kotlin
// chooseStrategy(view), called at the first action of each of its turns
if (isLethal(view, attack))                 use(aggressive, "our attack cards can knock the opponent out")
else if (burstDamage >= damageToKill(view)) use(aggressive, "saved coins can knock the opponent out (...)")
else if (isMyLastTurn)                      use(aggressive, "last turn, spend everything")
else                                        use(saver, "saving for one big turn")
```

Here `burstDamage = coins × 3` and `saver = SaverAgent(burstCoins = Int.MAX_VALUE, safetyMargin = 90)`:
a Saver that never starts a burst by itself.

A real burst (`./run.sh watch strategist greedy --seed=6 --fast`). The `why:` line starts with the
strategy chosen for the turn and its reason, then gives the reason of that strategy's rule. In round 14
the Strategist is still saving. In round 15 it has 74 coins (74 × 3 = 222 ≥ 100 shield + 100 HP), so it
switches to Aggressive for the whole turn (repeated `why:` lines are left out):

```
-- Round 14 of 50: Strategist's turn --  (+10 coins)
Strategist ends the turn.
    why: Saver strategy: saving for one big turn. SAVE: 64 coins saved
...
-- Round 15 of 50: Strategist's turn --  (+10 coins)
Strategist plays Very Rare Attack: 35 damage (35 blocked by the shield) -> Greedy HP 100
    why: Aggressive strategy: saved coins can knock the opponent out (222 >= 200). ATTACK: all coins on damage
Strategist takes new cards (-3 coins)
    why: Aggressive strategy: saved coins can knock the opponent out (222 >= 200). REFRESH: no attack card, looking for some
Strategist plays Common Attack: 10 damage (10 blocked by the shield) -> Greedy HP 100
Strategist plays Common Attack: 10 damage (10 blocked by the shield) -> Greedy HP 100
Strategist takes new cards (-3 coins)
Strategist plays Epic Attack: 55 damage (45 blocked by the shield) -> Greedy HP 90
Strategist plays Rare Attack: 20 damage -> Greedy HP 70
Strategist takes new cards (-3 coins)
Strategist plays Common Attack: 10 damage -> Greedy HP 60
Strategist takes new cards (-3 coins)
Strategist plays Epic Attack: 55 damage -> Greedy HP 5
    why: Aggressive strategy: saved coins can knock the opponent out (222 >= 200). LETHAL: this attack kills the opponent
Strategist plays Common Attack: 5 damage -> Greedy HP 0

======== STRATEGIST WINS (knockout) ========
  Final HP: Strategist 100 | Greedy 0 | rounds played: 15
```

### Why it works

- **Protection has a ceiling, coins do not.** The shield stops at 100 and HP at 100, so no
  opponent can ever have more than **200** points of protection. Unspent coins are kept without any
  limit.
- **Refreshes turn coins into attack cards.** Refreshes per turn are unlimited ("as long as you have
  money", Rules.pdf). Each refresh costs 3 coins and shows 4 cards. On average 4/3 of them are
  attacks, each worth 21.35 damage for 5.27 coins (from the drop rates). That is about **2.8 damage
  per coin**, plus the attack cards already in hand: roughly 3. So **about 67 to 70 saved coins knock out
  any opponent in one turn**.
- **Saving safely.** While saving, the patient Saver spends only what keeps its HP at 90 after the
  expected enemy attack, so the opponent cannot knock it out first. If the burst is not possible
  before the end, the last turn is a burst anyway.

### How it was designed: experiments, not intuition

The rules above were **not** the first idea. They were selected by playing thousands of games for
each candidate rule set, with a test harness kept outside the project. The score is the average of
(wins + half the draws) against seven opponents: Heuristic, Aggressive, Defensive, Saver, Greedy,
Random and the first Strategist version, with 1000 to 2000 games each.

| Step | Rule set | Score |
|---|---|---|
| reference | plain Heuristic | 69.4 |
| reference | plain Greedy | 73.4 |
| 1 | **first version**, by intuition: FINISH, DANGER → Balanced, ENDGAME (ahead → Defensive, behind → Aggressive), COUNTER the opponent's style (turtle → Saver, attacker → Defensive), default Balanced | **64.4** (worse than plain Heuristic) |
| 2 | default Greedy instead of Balanced | 74.0 |
| 3 | COUNTER removed | 74.9 |
| 4 | save coins in the last 8 rounds (Saver, margin 70) and burst on the last turn | 77.1 |
| 5 | save in the last 20 rounds / the last 40 rounds | 80.5 / 88.0 |
| 6 | Saver bug fixed (see below), save the whole game with margin 90, early burst at coins × 2.5 | 99.1 |
| 7 | **final**: early burst at coins × 3, no DANGER rule | 99.0, and it wins the duels below |

The Saver opponent in the pool was improved at step 6, and the seeds changed between runs, so
neighbouring scores are not comparable to the decimal. The trend is very clear, though.

**Another bug found by simulation.** At step 5, removing the DANGER rule made the score collapse to
21%. Saver's SURVIVE rule had no refresh: with a hand full of attack cards (kept for the burst) it
could not find defensive cards and died. After the fix (refresh when there is no defensive card,
as the Heuristic does), the DANGER rule was no longer needed.

**Choosing the early-burst factor.** Against the pool, factors from 2.0 to 3.0 score almost the same
(99.0 to 99.3), because saving is slow against opponents that attack every turn. Between two Strategists, however, the game
becomes a race: whoever bursts first wins. Duels of 2000 games:

| Duel | Result |
|---|---|
| early burst (× 2.5) vs no early burst | **100%** vs 0% |
| × 3.0 vs × 2.5 (bursting a little earlier) | **63.3%** vs 36.7% |
| × 3.5 vs × 3.0 (too early: the burst often fails) | 44.7% vs **55.1%** |
| × 4.0 vs × 3.0 | 23.3% vs **73.2%** |
| DANGER → Defensive vs no DANGER rule (both × 2.5) | 13.1% vs **85.8%** |

A factor of 3.0 matches the estimate of about 3 damage per saved coin computed above.

**Rejected rules**, which the data showed to be useless or harmful:
- *Counter the opponent's style* (recognise turtles and attackers from the coins they spend):
  removing it raised the score from 74.0 to 74.9.
- *Protect the HP lead in the last rounds* with Defensive, *catch up* with Aggressive: replaced by the
  saving plan, which scored better and better as the saving window grew (77.1 → 88.0).
- *Switch strategy when in danger*: DANGER → Defensive lost its duel 13.1% vs 85.8%, and
  DANGER → Balanced scored 98.8 against 99.3 without it (it spends the savings).

**Strategist against itself:** 49.5% vs 50.5% over 1000 games. Every game ends by knockout, after
11.7 rounds on average, and the first player wins 61.3% of them, because it can burst first.

### What this means for the game rules

With the current rules **one plan dominates: bank coins, then win in one turn.** Rules.pdf describes
saving as one option among others ("spend immediately, refresh, or save resources over several
turns"), but here it beats everything else by a wide margin. Two rules make it possible: coins have no
cap while protection does (200), and refreshes per turn are unlimited.

Possible fixes, each a small change in `GameConfig.kt` / `Game.kt` whose effect can be measured with
`./run.sh tournament`:
- a coin cap (for example 30 coins);
- a limit on refreshes per turn (for example 2), or a refresh cost that grows within the turn (3, 6, 9, ...);
- a limit on the cards played per turn;
- the proposals already listed in the README against long games (shields that decay, growing income,
  sudden death).

Until the rules are settled, the default opponent for humans stays the Heuristic. The Strategist saves
for many rounds and then wins in a single turn, which is strong but not fun to play against.

---

## Adding a new strategy

1. Create `MyAgent.kt` in `src/psi/cardgame/agents` with `class MyAgent : Agent("Mine")`.
2. Write `chooseAction` with your rules in order of priority, using the helpers of `AgentTools.kt`.
   Return each action with `play(view, plan, why)`, `refresh(why)` or `endTurn(why)`: they also save
   the reason in `lastReason`.
3. Add it to `Agents.descriptions` and `Agents.create` in [Agent.kt](../src/psi/cardgame/agents/Agent.kt).
4. Try it: `./run.sh watch mine heuristic`, then `./run.sh sim mine heuristic 1000`, then `./run.sh tournament`.
5. `./run.sh test` automatically plays it against every other bot and checks that it never tries an
   illegal action (the engine would refuse it with an error).
