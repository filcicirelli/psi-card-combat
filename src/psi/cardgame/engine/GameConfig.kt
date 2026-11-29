/*
 * =================================================================================================
 *  GameConfig.kt  -  all the numbers of the rules                               Presented by: Oskar
 * =================================================================================================
 *  One place for every constant of the game. The values come from Rules.pdf; TEAM CHOICE marks
 *  the ones Rules.pdf does not give (we decided them). Change a number here to try another rule.
 *  The cards (costs, values, chances) are in Cards.kt.
 *
 *  Kotlin: `object` = only one GameConfig exists: a box of constants, used as GameConfig.INCOME.
 *          `const val` = a constant fixed when the program is compiled.
 * =================================================================================================
 */
package psi.cardgame.engine

object GameConfig {
    const val MAX_HP = 100          // health at the start, and the maximum
    const val START_SHIELD = 0      // shield at the start
    const val MAX_SHIELD = 100      // the shield never goes above this
    const val INCOME = 10           // coins received at the start of each of your turns
    const val REFRESH_COST = 3      // a refresh: pay 3 coins, throw the hand away, draw 4 new cards
    const val HAND_SIZE = 4         // the hand is refilled to 4 cards at the start of a turn
                                    // (TEAM CHOICE: the cards not played stay in the hand)
    const val MAX_ROUNDS = 50       // TEAM CHOICE: after 50 rounds the player with more HP wins
}
