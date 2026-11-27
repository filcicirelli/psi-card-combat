/*
 * =================================================================================================
 *  GameView.kt  -  what one player can see of the game                    Presented by: Filippo
 * =================================================================================================
 *  WHAT IT IS
 *    A read-only snapshot of the game, made by Game.view(player). Agents decide ONLY from this
 *    object: they cannot change the game and they cannot see the opponent's cards.
 *    In the terms of the course these are the agent's SENSORS (its perception). The environment
 *    is "partially observable", because the opponent's hand is hidden.
 *
 *  FIELDS
 *    turnNumber                        turns played so far, counting both players: 1, 2, 3, ...
 *                                      (one round = two turns, so round = (turnNumber + 1) / 2)
 *    myHp, myShield, myCoins, myHand   our own state; only we can see our hand
 *    oppHp, oppShield, oppCoins        the opponent's state: public information
 *    legalActions                      the actions we are allowed to do right now
 *                                      (empty when it is not our turn)
 *
 *  FUNCTIONS
 *    canPlay(i)    true if we can pay for the card at position i of our hand
 *    canRefresh    true if we have the coins for a refresh
 * =================================================================================================
 */
package psi.cardgame.engine

data class GameView(
    val turnNumber: Int,
    val myHp: Int,
    val myShield: Int,
    val myCoins: Int,
    val myHand: List<Card>,
    val oppHp: Int,
    val oppShield: Int,
    val oppCoins: Int,
    val legalActions: List<Action>,
) {
    fun canPlay(handIndex: Int): Boolean = Action.PlayCard(handIndex) in legalActions

    val canRefresh: Boolean
        get() = Action.Refresh in legalActions
}
