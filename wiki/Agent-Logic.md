# Agent logic: how the AI decides

This page explains the default AI, `HeuristicAgent`
([source](../src/psi/cardgame/agents/HeuristicAgent.kt)), from the outside in: how it talks to the
game, what it can see, the 8 rules it follows, the algorithm it uses to choose cards, and a real game
explained move by move. The other bots reuse the same building blocks
([AgentTools.kt](../src/psi/cardgame/agents/AgentTools.kt)). Once this page is clear, the
[Strategies](Strategies.md) page reads quickly.

Contents:
1. [The agent and the game loop](#1-the-agent-and-the-game-loop)
2. [What the agent can see](#2-what-the-agent-can-see)
3. [The decision: 8 rules by priority](#3-the-decision-8-rules-by-priority)
4. [Building blocks](#4-building-blocks)
5. [The 8 rules one by one](#5-the-8-rules-one-by-one)
6. [A real game, move by move](#6-a-real-game-move-by-move)
7. [Parameters](#7-parameters)
8. [Strengths and limits](#8-strengths-and-limits)
9. [Using the agent in another context](#9-using-the-agent-in-another-context)

---

## 1. The agent and the game loop

Every bot extends the same small abstract class
([Agent.kt](../src/psi/cardgame/agents/Agent.kt)):

```kotlin
abstract class Agent(val name: String) {
    var lastReason: String = ""                         // the reason of the last decision ("why:")
        protected set

    abstract fun chooseAction(view: GameView): Action   // perceive -> decide -> act

    // helpers for the subclasses: they save the reason and return the action
    protected fun play(view: GameView, plan: List<Int>, why: String): Action { ... }
    protected fun refresh(why: String): Action { ... }
    protected fun endTurn(why: String = ""): Action { ... }
}
```

A new bot only has to write `chooseAction`.

During its turn the agent is asked for **one action at a time**. It answers `PlayCard(i)`, `Refresh` or
`EndTurn`, the engine applies the action, and then asks again. The turn ends when the agent answers
`EndTurn`.

```mermaid
sequenceDiagram
    participant E as Engine (Match + Game)
    participant A as Agent
    loop until the agent answers EndTurn
        E->>A: chooseAction(view)
        A-->>E: PlayCard(i), Refresh or EndTurn
        E->>E: apply the action (coins, hand, HP and shield change)
    end
    E->>E: the opponent's turn starts
```

The loop lives in `Match.play()` ([Match.kt](../src/psi/cardgame/agents/Match.kt)):

```kotlin
while (!game.isOver) {
    val player = game.currentPlayer
    val action = agents[player].chooseAction(game.view(player))
    game.apply(action)
}
```

The human player goes through the same class (`ConsoleHumanAgent` reads the keyboard), so the
engine cannot tell a human from a bot.

## 2. What the agent can see

The agent never touches the game itself. It receives a read-only snapshot, the `GameView`
([GameView.kt](../src/psi/cardgame/engine/GameView.kt)):

| Field | Meaning | Who can see it |
|---|---|---|
| `myHp`, `myShield`, `myCoins` | our state | public |
| `myHand` | our cards; each card has a type and a rarity, which give its `cost` and `value` | only us |
| `oppHp`, `oppShield`, `oppCoins` | the opponent's state (its cards are hidden) | public |
| `turnNumber` | time: turn 1, 2, 3, ... (a round = one turn of each player, so 50 rounds = 100 turns) | public |
| `legalActions` | the actions allowed right now (`canPlay(i)` and `canRefresh` check them) | only us |

The game constants (income 10, refresh cost 3, maximum HP and shield 100, ...) are in `GameConfig`,
which every agent can read.

The opponent's coins are public, and this is what the agent uses most: coins are the only way to
predict how hard the opponent can hit on its next turn.

**In the terms of the course** (Russell & Norvig):

- **PEAS.** Performance: win, by knockout or with more HP after 50 rounds. Environment: the card game
  against one opponent. Actuators: play a card, refresh, end the turn. Sensors: the `GameView`.
- **Environment.** Partially observable (the opponent's hand is hidden), stochastic (random card
  draws), sequential (coins and cards carry over), static during our turn, discrete, and
  multi-agent and competitive.
- **Agent type.** A rule-based reflex agent. It has no memory between calls: every decision is
  computed again from the current view. Its rules use a small prediction of the opponent (the
  *threat*, section 4.1) and small exact optimizations (section 4.3).

## 3. The decision: 8 rules by priority

Every call of `chooseAction` runs the same checklist from the top. **The first rule that produces an
action wins**, and the rules below it are not even looked at.

```mermaid
flowchart TD
    S(["chooseAction(view)"]) --> L{"1. LETHAL<br/>can our affordable attacks<br/>knock the opponent out?"}
    L -- yes --> LA["play the strongest card of that attack"]
    L -- no --> D{"2. SURVIVE<br/>would the expected enemy attack<br/>leave us below 10 HP?"}
    D -- yes --> DA["play the cheapest shield/heal cards that cover the gap,<br/>or refresh to find some"]
    D -- no --> SV["3. SAVE<br/>strong attack card affordable within 2 turns?<br/>then lower the budget to keep coins for it"]
    DA -.->|"no card and no refresh possible"| SV
    SV --> AT{"4. ATTACK<br/>attack cards within the budget?"}
    AT -- yes --> ATA["play the most damaging combination"]
    AT -- no --> FO{"5. FORTIFY<br/>shield below the threat<br/>and shield cards in budget?"}
    FO -- yes --> FOA["play shield cards up to the threat"]
    FO -- no --> HE{"6. HEAL<br/>a heal card that wastes nothing?"}
    HE -- yes --> HEA["play it"]
    HE -- no --> RE{"7. REFRESH<br/>nothing useful and nothing saved?"}
    RE -- yes --> REA["refresh the hand"]
    RE -- no --> EN["8. END TURN"]
```

The code follows the diagram line by line:

```kotlin
override fun chooseAction(view: GameView): Action {
    val lethal = tryLethal(view)                                   // Rule 1
    if (lethal != null) return lethal

    val threat = expectedThreat(view, threatPerCoin)                // Rule 2
    val inDanger = hpAfterAttack(view, threat) < safetyMargin
    if (inDanger) {
        val survive = trySurvive(view, threat)
        if (survive != null) return survive
    }

    val savedCard = if (inDanger) null else cardWorthSavingFor(view)   // Rule 3
    val budget = coinsWeMaySpend(view, savedCard)
    val note = if (savedCard == null) "" else " (saving coins for the ${view.myHand[savedCard].name})"

    val attack = tryAttack(view, budget, savedCard, note)          // Rule 4
    if (attack != null) return attack
    val fortify = tryFortify(view, budget, threat, note)           // Rule 5
    if (fortify != null) return fortify
    val heal = tryHeal(view, budget)                               // Rule 6
    if (heal != null) return heal
    val refresh = tryRefresh(view, savedCard)                      // Rule 7
    if (refresh != null) return refresh

    if (savedCard != null) return endTurn("SAVE: keeping the coins for the ${view.myHand[savedCard].name}")
    return endTurn()                                               // Rule 8
}
```

Each `tryXxx` function returns an action, or `null` when its rule does not apply. The order of the
rules is the whole personality of the agent: putting FORTIFY before ATTACK, for example, would make a
more defensive bot.

## 4. Building blocks

### 4.1 The threat: how hard can the opponent hit next turn?

```
threat = round( (opponent's coins + income) × 4.5 )
```

On its next turn the opponent will have its current coins plus the income of 10. Attack cards deal
3.3 to 4.7 damage per coin, so each coin is worth about 4.5 damage in the worst realistic case.

| Opponent's coins now | Coins on its turn | Threat |
|---|---|---|
| 0 | 10 | 45 |
| 6 | 16 | 72 |
| 11 | 21 | 95 |

The value 4.5 was found by simulation. The first version used 3.2, and the current agent beat that
version in 84% of 2000 games (measured during development).

### 4.2 Projected HP: are we in danger?

The shield absorbs damage first, so after the expected attack our HP would be:

```
hpAfterAttack = myHp − max(0, threat − myShield)
```

Example: 60 HP, 30 shield, threat 72, so 60 − (72 − 30) = 18. That is at least 10, so we are safe.
With no shield it would be 60 − 72 = −12: in danger, and **22 points of protection are missing**
(10 − (−12)).

### 4.3 Choosing cards: try every combination

Inside a rule the question is always the same: *which of my cards should I play with the coins I
have?* This is a small knapsack problem. A hand has at most 4 cards, so there are only 2⁴ = 16
combinations, and the agent simply tries them all
([AgentTools.kt](../src/psi/cardgame/agents/AgentTools.kt)):

```kotlin
/** Every combination (subset) of the positions. [0, 1] -> [], [0], [1], [0, 1]. */
fun allCombinations(positions: List<Int>): List<List<Int>> {
    var combinations: List<List<Int>> = listOf(emptyList())
    for (position in positions) {
        val withThisCard = combinations.map { combination -> combination + position }
        combinations = combinations + withThisCard
    }
    return combinations
}

/** The affordable combination with the highest score; on a tie the cheaper one wins. */
fun bestCombination(hand: List<Card>, candidates: List<Int>, budget: Int,
                    score: (List<Card>) -> Int): List<Int> {
    var best: List<Int> = emptyList()
    var bestScore = 0
    var bestCost = Int.MAX_VALUE
    for (combination in allCombinations(candidates)) {
        if (combination.isEmpty()) continue
        val cost = totalCost(hand, combination)
        if (cost > budget) continue                          // we cannot pay for it
        val cards = combination.map { position -> hand[position] }
        val value = score(cards)
        val isBetter = value > bestScore
        val isAsGoodButCheaper = value == bestScore && value > 0 && cost < bestCost
        if (isBetter || isAsGoodButCheaper) {
            best = combination
            bestScore = value
            bestCost = cost
        }
    }
    return best
}
```

Example: hand = Legendary Attack (85 damage, 18 coins), Common Attack (10, 3), Rare Attack (20, 5),
with 10 coins and *score = total damage*:

| Combination | Cost | Affordable? | Damage |
|---|---|---|---|
| Legendary | 18 | no | |
| Common | 3 | yes | 10 |
| Rare | 5 | yes | 20 |
| Common + Rare | 8 | yes | **30**, the best |
| any combination with the Legendary | 21 or more | no | |

What changes from rule to rule is only the **score function**:

| Rule | Candidates | Score of a combination |
|---|---|---|
| LETHAL, ATTACK | attack cards | total damage |
| SURVIVE | shield and heal cards | protection really added, **counted only up to what is missing** |
| FORTIFY | shield cards | shield points, counted only up to the threat |

Counting points only up to what is missing is a small but important trick. Every combination that
covers the gap gets the same score, so the tie-break picks the **cheapest** one. The agent protects
itself exactly as much as needed and keeps the other coins.

### 4.4 One card at a time, then decide again

A rule finds a whole plan (for example "Common + Rare attack"), but the agent plays **only the
strongest card of the plan** and returns. The engine applies it and calls `chooseAction` again, so
the agent re-plans with the new coins and hand. This matters for three reasons:

- a refresh brings 4 random cards, so a plan made before it would be stale;
- the situation changes after each card, and the next card may come from a different rule (after a
  SURVIVE shield, for example, the agent may be safe and start attacking);
- the code stays simple, because each call is one decision with one explanation (`lastReason`).

Recomputing everything costs microseconds, so nothing is lost.

### 4.5 Illegal actions are refused by the engine

The agents do not check their own answers: the engine does. `Game.apply` starts with

```kotlin
require(action in legalActions()) { "Illegal action $action for player $currentPlayer" }
```

so an illegal action (a card we cannot pay for, a refresh with fewer than 3 coins, ...) stops the
program with a clear error instead of being silently replaced: a bug in an agent shows up at once.
The self-test plays 980 games between all the bots and checks that this never happens
(0 illegal actions).

## 5. The 8 rules one by one

**Rule 1. LETHAL: win now if you can.**
*When:* the most damaging affordable attack deals at least `oppShield + oppHp`.
*Why first:* nothing else matters if the game can end now.
*Example:* 20 damage (Rare Attack) against an opponent with 15 HP and no shield.

**Rule 2. SURVIVE: do not die on the next turn.**
*When:* `hpAfterAttack < 10` (section 4.2) and our shield or HP is not already full.
*What:* the cheapest shield/heal combination that covers the missing protection. If the hand has no
defensive card, refresh (only if at least 2 coins remain, enough for a Common Shield).
*Example:* 30 HP, no shield, the opponent has 10 coins. The threat is 90, the projected HP is −60,
so 70 points are missing. With a Very Rare Shield (45) and a Rare Shield (25) in hand, the agent
plays both (exactly 70), starting with the 45.

**Rule 3. SAVE: keep coins for a big attack.** This rule plays no card. It decides the **budget**,
that is how many coins rules 4 to 6 may spend.
*When:* not in danger, and the hand holds an attack card with at least 35 damage that we cannot pay
for now but can within 2 turns of income.
*Budget:* the coins we can spend now and still afford the saved card when the income arrives:
`min(coins, coins + turnsToWait × 10 − cost)`.
*Example:* 9 coins and a Legendary Attack (18 coins). After one turn we will have 19, so we may spend
19 − 18 = 1 coin now and the Legendary is played on the next turn.

**Rule 4. ATTACK: spend the budget on damage.**
The most damaging combination of attack cards within the budget, except the saved card.

**Rule 5. FORTIFY: shield up to the threat.**
*When:* the shield is below `min(100, threat)`. Plays the cheapest shield combination that reaches
the goal, within the remaining budget.

**Rule 6. HEAL: use spare coins without waste.**
The heal card with the most healing that fits the budget and heals **at most** the missing HP, so
no healing is wasted.

**Rule 7. REFRESH: nothing useful in hand.**
*When:* we reached this point (nothing above applied), no card is being saved, and after paying 3
coins at least 3 remain (enough for a Common Attack).

**Rule 8. END TURN.** Unspent coins are kept for the next turn.

## 6. A real game, move by move

Command: `./run.sh watch heuristic aggressive --seed=45 --fast`. The `why:` line under each move is the
agent's `lastReason` (it is not printed when the reason is empty, as for a plain end of turn).
Only the Heuristic's turns are shown.

**Round 1.** Aggressive attacked (Heuristic at 90 HP). Heuristic has 10 coins; Aggressive has 0.
```
Heuristic plays Very Rare Shield: +45 shield (now 45)
    why: FORTIFY: shield up to 45, the opponent could deal 45 damage next turn
Heuristic ends the turn.
```
Threat = (0 + 10) × 4.5 = 45 and projected HP = 90 − 45 = 45, so no danger. There is no attack
card in hand, so ATTACK is skipped. FORTIFY raises the shield to the threat. Refreshing would leave
0 coins, so the turn ends with 3 coins saved.

**Round 2.** Aggressive's two attacks are absorbed by the shield (45 → 25).
```
Heuristic plays Epic Shield: +70 shield (now 95)
    why: FORTIFY: shield up to 50, the opponent could deal 50 damage next turn
```
Aggressive has 1 coin, so the threat is (1 + 10) × 4.5 ≈ 50 and 25 shield points are missing. The Epic
Shield is the cheapest way the hand offers to cover them (a Rare Shield, 25 points for 4 coins, would
have been chosen instead if the hand had one).

**Round 3.** The hand has nothing useful.
```
Heuristic takes new cards (-3 coins)
    why: REFRESH: nothing useful in hand
Heuristic takes new cards (-3 coins)
    why: REFRESH: nothing useful in hand
Heuristic ends the turn.
    why: SAVE: keeping the coins for the Legendary Attack
```
The second refresh finds a Legendary Attack. With 7 coins it is affordable in 2 turns, so SAVE keeps
it and the coins: no third refresh (it would throw the Legendary away).

**Round 4.** 17 coins. The Legendary needs one more income (17 + 10 = 27 ≥ 18), so the budget is
27 − 18 = 9.
```
Heuristic plays Very Rare Attack: 35 damage (30 blocked by the shield) -> Aggressive HP 95
    why: ATTACK: the most damage possible with 9 coins (saving coins for the Legendary Attack)
Heuristic ends the turn.
    why: SAVE: keeping the coins for the Legendary Attack
```

**Round 5.** 19 coins. The saving pays off.
```
Heuristic plays Legendary Attack: 85 damage -> Aggressive HP 10
    why: ATTACK: the most damage possible with 19 coins
```

**Round 7.** One turn shows the order of rules 4, 5 and 6:
```
Heuristic plays Common Attack: 10 damage (5 blocked by the shield) -> Aggressive HP 5
    why: ATTACK: the most damage possible with 10 coins
Heuristic plays Common Shield: +10 shield (now 35)
    why: FORTIFY: shield up to 68, the opponent could deal 68 damage next turn
Heuristic plays Common Heal: +10 HP (now 80)
    why: HEAL: spare coins, no healing wasted
```

**Round 9.** Aggressive saved 11 coins, so the threat is (11 + 10) × 4.5 = 95. With 95 HP and no
shield the projected HP is 0, below 10.
```
Heuristic plays Common Shield: +10 shield (now 10)
    why: SURVIVE: the opponent could deal 95 damage next turn, 10 more protection needed
Heuristic takes new cards (-3 coins)
    why: REFRESH: nothing useful in hand
Heuristic plays Rare Attack: 15 damage (10 blocked by the shield) -> Aggressive HP 0
    why: LETHAL: this attack kills the opponent
```
SURVIVE first covers exactly the missing 10 points. Now safe, the agent finds nothing else to do and
refreshes. The new hand holds a Rare Attack (20) against 5 HP + 10 shield: LETHAL.
**Heuristic wins by knockout in round 9 with 95 HP.**

## 7. Parameters

| Parameter | Default | Meaning |
|---|---|---|
| `threatPerCoin` | 4.5 | expected damage per enemy coin |
| `safetyMargin` | 10 | HP to keep after the expected attack |
| `minSaveDamage` | 35 | minimum damage of a card worth saving for |
| `maxSaveTurns` | 2 | maximum turns to wait for a saved card |

They are at the top of `HeuristicAgent.kt`. To test a variant, change one value and play many games
(`run.sh` recompiles by itself after a change):

```bash
./run.sh sim heuristic greedy 2000
```

## 8. Strengths and limits

Strengths:
- **Explainable.** Every move comes with its reason, which makes debugging and tuning easy.
- **Fast.** A decision takes microseconds; 1000 games are simulated in well under a second.
- **Exact where it matters.** Inside a rule the choice of cards is optimal (all combinations tried).
- **Easy to tune.** Four numbers at the top of the file, each one checked with a simulation.

Limits:
- **Short horizon.** It looks one enemy turn ahead (the threat) and at most two of its own turns
  ahead (SAVE).
- **A rough model of the opponent.** The threat assumes the opponent spends all its coins on attacks.
  The agent does not know the opponent's cards, and it does not learn its style (it remembers
  nothing of the past turns).
- **Fixed priorities.** ATTACK comes before FORTIFY, so outside danger it attacks even when its
  shield is below the threat.
- **It does not exploit coin banking.** Saving many coins for one huge turn is the strongest plan in
  this game, and the Strategist beats the Heuristic in 97.8% of the games with it (see
  [Strategies](Strategies.md)).

## 9. Using the agent in another context

**In the Android app.** The `engine` and `agents` packages are plain Kotlin, and the app in
`card-game/android` compiles them as they are. In the app two agents play against each other and the
user watches. Its `GameViewModel.kt` asks the agent whose turn it is for one action at a time, with a
pause before each move so the user can follow:

```kotlin
// GameViewModel.startAutoplay() and playOneMove() in the Android app (kotlinx.coroutines)
autoplay = viewModelScope.launch {
    while (!g.isOver) {
        delay(MOVE_PAUSE_MS)                                  // 700 ms between two moves
        val player = g.currentPlayer
        val action = players[player].chooseAction(g.view(player))
        g.apply(action)
        update()                                              // copies the game to the screen
    }
}
```

The app shows `agent.lastReason` under each move (`why:`): players like to see why the AI did something.

**In another programming language.** The whole agent fits in this pseudocode:

```
constants: INCOME = 10, REFRESH_COST = 3, MAX_HP = MAX_SHIELD = 100
parameters: THREAT_PER_COIN = 4.5, SAFETY_MARGIN = 10, MIN_SAVE_DAMAGE = 35, MAX_SAVE_TURNS = 2

function chooseAction(view):
    attacks, shields, heals = positions of the cards of each type in view.myHand

    # 1 LETHAL
    plan = bestCombination(attacks, view.myCoins, score = total damage)
    if plan not empty and damage(plan) >= view.oppShield + view.oppHp: return play strongest card of plan

    # 2 SURVIVE
    threat   = round((view.oppCoins + INCOME) * THREAT_PER_COIN)
    hpAfter  = view.myHp - max(0, threat - view.myShield)
    inDanger = hpAfter < SAFETY_MARGIN
    if inDanger and (shield or HP not full):
        missing = SAFETY_MARGIN - hpAfter
        plan = bestCombination(shields + heals, view.myCoins,
                               score = min(missing, useful shield + useful healing))
        if plan not empty: return play strongest card of plan
        if refresh allowed and view.myCoins - REFRESH_COST >= 2: return Refresh

    # 3 SAVE (budget only)
    saved  = attack card with the most damage among those with cost > coins, damage >= MIN_SAVE_DAMAGE
             and affordable within MAX_SAVE_TURNS turns (none if inDanger)
    budget = coins if saved is none else min(coins, coins + turnsToWait(saved) * INCOME - saved.cost)

    # 4 ATTACK
    plan = bestCombination(attacks except saved, budget, score = total damage)
    if plan not empty: return play strongest card of plan

    # 5 FORTIFY
    goal = min(MAX_SHIELD, threat)
    if view.myShield < goal:
        plan = bestCombination(shields, budget, score = min(goal - view.myShield, total shield))
        if plan not empty: return play strongest card of plan

    # 6 HEAL
    card = heal card with the most healing, cost <= budget, healing <= missing HP
    if card exists: return play card

    # 7 REFRESH
    if saved is none and refresh allowed and view.myCoins - REFRESH_COST >= 3: return Refresh

    # 8
    return EndTurn

function bestCombination(candidates, budget, score):
    best = none; bestScore = 0; bestCost = infinity
    for each non-empty subset S of candidates:            # at most 16
        if cost(S) > budget: continue
        if score(S) > bestScore or (score(S) == bestScore and bestScore > 0 and cost(S) < bestCost):
            best = S; bestScore = score(S); bestCost = cost(S)
    return best
```

**In another game.** The same recipe works for most turn-based games:

1. **Perception.** Give the agent a read-only view with only what a human player could see.
2. **Actions.** Keep a small set of actions and let the engine reject illegal ones.
3. **Rules by priority.** Urgent situations first (win now, avoid losing now), then the normal plan.
4. **Small exact searches.** Inside a rule, try all the options when there are few, with a score function.
5. **Re-plan after every action.** Never trust a plan made before the world changed.
6. **Explain every decision.** A one-line reason per move saves hours of debugging.
7. **Tune with simulations, not with intuition.** Bot vs bot with fixed seeds (see [Bot vs Bot](Bot-vs-Bot.md)).
