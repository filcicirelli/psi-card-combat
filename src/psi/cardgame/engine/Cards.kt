/*
 * =================================================================================================
 *  Cards.kt  -  the cards: types, rarities, costs, values, random draw    Presented by: Filippo
 * =================================================================================================
 *  WHAT IT IS
 *    The three card tables of Rules.pdf ("Card Balancing") and the drop chances ("Probability
 *    System"). A card is just a pair (type, rarity): from these two it knows its cost and value.
 *
 *  TYPES
 *    Rarity     COMMON, RARE, VERY_RARE, EPIC, LEGENDARY. Each rarity stores:
 *                 label        the name shown on screen, e.g. "Very Rare"
 *                 dropChance   the chance of drawing it, in %: 50, 25, 15, 8, 2 (total 100)
 *    CardType   ATTACK, SHIELD, HEAL. Each type stores two lists of 5 numbers, one number per
 *               rarity, in the same order as Rarity (Common first, Legendary last):
 *                 costs        the price in coins
 *                 values       what the card gives: damage, shield points or HP healed
 *                 cheapestCost the price of its Common card (used by the agents)
 *    Card       a (type, rarity) pair. Its properties:
 *                 cost         type.costs[rarity.ordinal]     e.g. Rare Attack -> 5 coins
 *                 value        type.values[rarity.ordinal]    e.g. Rare Attack -> 20 damage
 *                 name         e.g. "Rare Attack"
 *                 effect       e.g. "20 damage", "+25 shield", "+20 HP"
 *               (rarity.ordinal is the position of the rarity in the enum: COMMON = 0 ...
 *               LEGENDARY = 4, so it is also the position of its number in the lists)
 *
 *  FUNCTIONS
 *    drawCard(rng)   a random card. The type: Attack, Shield and Heal have 1/3 chance each
 *                    (TEAM CHOICE, Rules.pdf does not say). The rarity: the drop chances.
 *                    The engine uses it to fill the hands and for the refresh.
 *
 *  NOTE: in the Attack and Heal tables Rules.pdf calls the column "Shield Points"; we read it as
 *  damage (Attack) and healing (Heal).
 * =================================================================================================
 */
package psi.cardgame.engine

import kotlin.random.Random

enum class Rarity(val label: String, val dropChance: Int) {
    COMMON("Common", 50),
    RARE("Rare", 25),
    VERY_RARE("Very Rare", 15),
    EPIC("Epic", 8),
    LEGENDARY("Legendary", 2),
}

enum class CardType(val label: String, val costs: List<Int>, val values: List<Int>) {
    //                     Common  Rare  Very Rare  Epic  Legendary
    ATTACK("Attack", costs = listOf(3, 5, 8, 12, 18), values = listOf(10, 20, 35, 55, 85)),
    SHIELD("Shield", costs = listOf(2, 4, 7, 10, 14), values = listOf(10, 25, 45, 70, 100)),
    HEAL("Heal", costs = listOf(4, 7, 10, 15, 20), values = listOf(10, 20, 35, 55, 85));

    /** Price of the cheapest card of this type: the Common one. */
    val cheapestCost: Int
        get() = costs[0]
}

data class Card(val type: CardType, val rarity: Rarity) {
    val cost: Int
        get() = type.costs[rarity.ordinal]

    val value: Int
        get() = type.values[rarity.ordinal]

    val name: String
        get() = rarity.label + " " + type.label

    val effect: String
        get() = when (type) {
            CardType.ATTACK -> "$value damage"
            CardType.SHIELD -> "+$value shield"
            CardType.HEAL -> "+$value HP"
        }

    override fun toString(): String = name
}

fun drawCard(rng: Random): Card {
    // 1. The type: a number 0, 1 or 2 picks ATTACK, SHIELD or HEAL.
    val type = CardType.entries[rng.nextInt(CardType.entries.size)]

    // 2. The rarity: a number from 0 to 99 falls into one interval:
    //    0-49 Common, 50-74 Rare, 75-89 Very Rare, 90-97 Epic, 98-99 Legendary.
    var number = rng.nextInt(100)
    for (rarity in Rarity.entries) {
        if (number < rarity.dropChance) return Card(type, rarity)
        number -= rarity.dropChance
    }
    return Card(type, Rarity.COMMON)      // never reached: the chances add up to 100
}
