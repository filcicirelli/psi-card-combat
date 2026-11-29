/*
 * =================================================================================================
 *  Cards.kt  -  the cards: types, rarities, costs, values, random draw          Presented by: Oskar
 * =================================================================================================
 *  A card is just a pair (type, rarity). From these two it finds its cost and its value in the
 *  tables below (Rules.pdf: "Card Balancing" and "Probability System").
 *    Rarity     the 5 rarities and the chance of drawing each one
 *    CardType   ATTACK, SHIELD, HEAL: 5 costs and 5 values each, one per rarity
 *    Card       one card: cost, value, name ("Rare Attack") and effect ("20 damage")
 *    drawCard   a random card (to fill the hands and for the refresh)
 *  Note: Rules.pdf calls the value column "Shield Points" in every table; we read it as damage
 *  for Attack and as HP healed for Heal.
 * =================================================================================================
 */
package psi.cardgame.engine

import kotlin.random.Random

/** The 5 rarities. dropChance = the chance (in %) of drawing it: 50 + 25 + 15 + 8 + 2 = 100. */
enum class Rarity(val label: String, val dropChance: Int) {
    COMMON("Common", 50),
    RARE("Rare", 25),
    VERY_RARE("Very Rare", 15),
    EPIC("Epic", 8),
    LEGENDARY("Legendary", 2),
}

/**
 * The 3 card types. costs[i] and values[i] belong to rarity number i (0 = Common ... 4 = Legendary).
 * A value is damage (Attack), shield points (Shield) or HP healed (Heal).
 */
enum class CardType(val label: String, val costs: List<Int>, val values: List<Int>) {
    //                     Common  Rare  Very Rare  Epic  Legendary
    ATTACK("Attack", costs = listOf(3, 5, 8, 12, 18), values = listOf(10, 20, 35, 55, 85)),
    SHIELD("Shield", costs = listOf(2, 4, 7, 10, 14), values = listOf(10, 25, 45, 70, 100)),
    HEAL("Heal", costs = listOf(4, 7, 10, 15, 20), values = listOf(10, 20, 35, 55, 85));

    /** Price of the cheapest card of this type (the Common one). The agents use it. */
    val cheapestCost: Int
        get() = costs[0]
}

/** One card. rarity.ordinal = the position of its rarity (COMMON = 0 ... LEGENDARY = 4) in the lists. */
data class Card(val type: CardType, val rarity: Rarity) {
    val cost: Int                                  // e.g. Rare Attack -> 5 coins
        get() = type.costs[rarity.ordinal]

    val value: Int                                 // e.g. Rare Attack -> 20 damage
        get() = type.values[rarity.ordinal]

    val name: String                               // e.g. "Rare Attack"
        get() = rarity.label + " " + type.label

    val effect: String                             // e.g. "20 damage", "+25 shield", "+20 HP"
        get() = when (type) {
            CardType.ATTACK -> "$value damage"
            CardType.SHIELD -> "+$value shield"
            CardType.HEAL -> "+$value HP"
        }

    override fun toString(): String = name
}

/** A random card: the type has 1 chance in 3 (TEAM CHOICE), the rarity follows the drop chances. */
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
