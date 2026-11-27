/*
 * =================================================================================================
 *  GameConfig.kt  -  all the numbers of the game                          Presented by: Filippo
 * =================================================================================================
 *  WHAT IT IS
 *    One place for every constant of the rules. The values come from Rules.pdf ("Base Rules and
 *    Economy"); the ones marked TEAM CHOICE are not written in Rules.pdf and were decided by us
 *    (see README.md, "Where Rules.pdf is silent").
 *    To try a different rule, change a number here and measure the effect with ./run.sh sim ...
 *
 *  CONSTANTS
 *    MAX_HP         100   health at the start of the game, and the maximum health
 *    START_SHIELD     0   shield at the start of the game
 *    MAX_SHIELD     100   the shield never goes above this value
 *    INCOME          10   coins received at the start of each of your turns
 *    REFRESH_COST     3   price of a refresh: throw the hand away and draw 4 new cards
 *    HAND_SIZE        4   cards in hand at the start of a turn
 *                         (TEAM CHOICE: cards not played stay in the hand, which is refilled to 4)
 *    MAX_ROUNDS      50   TEAM CHOICE: after 50 rounds the player with more HP wins
 *
 *  KOTLIN NOTE
 *    `object` creates exactly one GameConfig for the whole program: here it is simply a box of
 *    constants, used as GameConfig.MAX_HP, GameConfig.INCOME, ...
 *    `const val` is a constant whose value is known when the program is compiled.
 *
 *  The cards (costs, values, drop chances) are in Cards.kt.
 * =================================================================================================
 */
package psi.cardgame.engine

object GameConfig {
    const val MAX_HP = 100
    const val START_SHIELD = 0
    const val MAX_SHIELD = 100
    const val INCOME = 10
    const val REFRESH_COST = 3
    const val HAND_SIZE = 4
    const val MAX_ROUNDS = 50
}
