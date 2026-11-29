/*
 * =================================================================================================
 *  GameView.kt  -  what one player can see of the game                          Presented by: Oskar
 * =================================================================================================
 *  A read-only copy of the game, made by Game.view(player). Agents decide ONLY from this object:
 *  they cannot change the game and they cannot see the opponent's cards.
 *  In the terms of the course it is the agent's PERCEPTION (its sensors). The environment is
 *  "partially observable" because the opponent's hand is hidden.
 * =================================================================================================
 */
package psi.cardgame.engine

data class GameView(
    val turnNumber: Int,             // turns played so far by both players: 1, 2, 3, ...
    val myHp: Int,                   // our own state (only we can see our hand)
    val myShield: Int,
    val myCoins: Int,
    val myHand: List<Card>,
    val oppHp: Int,                  // the opponent's state: public numbers only, no cards
    val oppShield: Int,
    val oppCoins: Int,
    val legalActions: List<Action>,  // what we may do now (empty when it is not our turn)
) {
    /** True if we can pay for the card at this position of our hand. */
    fun canPlay(handIndex: Int): Boolean = Action.PlayCard(handIndex) in legalActions

    /** True if we have the coins for a refresh. */
    val canRefresh: Boolean
        get() = Action.Refresh in legalActions
}
