package com.asmitghosh.gym.data

import kotlinx.serialization.Serializable

@Serializable
data class FoodOption(
    val key: String,
    val name: String,
    val defaultUnit: String,
    val servingDescription: String,
    val caloriesKcal: Double,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val source: String = "offline_seed",
    val sourceId: String? = null,
)

fun interface FoodSearchService {
    suspend fun search(query: String, limit: Int): List<FoodOption>
}

object FoodCatalog {
    val foods = listOf(
        FoodOption("cooked_rice", "Cooked rice", "100 g", "100 g", 130.0, 2.7, 28.0, 0.3),
        FoodOption("basmati_rice", "Basmati rice", "100 g", "100 g cooked", 121.0, 3.5, 25.0, 0.4),
        FoodOption("jeera_rice", "Jeera rice", "1 bowl", "1 bowl prepared", 260.0, 5.0, 45.0, 7.0),
        FoodOption("veg_pulao", "Veg pulao", "1 bowl", "1 bowl prepared", 310.0, 7.0, 52.0, 9.0),
        FoodOption("chicken_biryani", "Chicken biryani", "1 plate", "1 medium plate", 520.0, 24.0, 65.0, 18.0),
        FoodOption("roti", "Roti", "1 piece", "1 medium roti", 110.0, 3.0, 22.0, 3.0),
        FoodOption("chapati", "Chapati", "1 piece", "1 medium chapati", 105.0, 3.0, 21.0, 2.5),
        FoodOption("paratha", "Paratha", "1 piece", "1 medium plain paratha", 260.0, 6.0, 36.0, 10.0),
        FoodOption("naan", "Naan", "1 piece", "1 plain naan", 310.0, 9.0, 52.0, 8.0),
        FoodOption("dal", "Dal", "1 bowl", "1 bowl", 180.0, 9.0, 28.0, 5.0),
        FoodOption("dal_tadka", "Dal tadka", "1 bowl", "1 bowl", 230.0, 10.0, 30.0, 9.0),
        FoodOption("rajma", "Rajma", "1 bowl", "1 bowl", 240.0, 12.0, 38.0, 5.0),
        FoodOption("chole", "Chole", "1 bowl", "1 bowl", 280.0, 13.0, 42.0, 8.0),
        FoodOption("paneer", "Paneer", "100 g", "100 g", 265.0, 18.0, 6.0, 20.0),
        FoodOption("palak_paneer", "Palak paneer", "1 bowl", "1 bowl", 330.0, 17.0, 15.0, 23.0),
        FoodOption("paneer_bhurji", "Paneer bhurji", "1 bowl", "1 bowl", 360.0, 22.0, 12.0, 26.0),
        FoodOption("chicken_breast", "Chicken breast", "100 g", "100 g cooked", 165.0, 31.0, 0.0, 3.6),
        FoodOption("chicken_curry", "Chicken curry", "1 bowl", "1 bowl", 320.0, 28.0, 8.0, 20.0),
        FoodOption("fish_curry", "Fish curry", "1 bowl", "1 bowl", 260.0, 24.0, 6.0, 16.0),
        FoodOption("egg", "Egg", "1 piece", "1 large egg", 72.0, 6.3, 0.4, 5.0),
        FoodOption("boiled_egg", "Boiled egg", "1 piece", "1 large boiled egg", 78.0, 6.3, 0.6, 5.3),
        FoodOption("sunny_side_up", "Sunny side up egg", "1 piece", "1 large egg cooked with light oil", 110.0, 6.5, 0.6, 8.8),
        FoodOption("omelette", "Omelette", "1 piece", "2-egg plain omelette", 190.0, 13.0, 1.2, 15.0),
        FoodOption("whey_protein", "Whey protein", "1 scoop", "1 scoop", 120.0, 24.0, 3.0, 2.0),
        FoodOption("banana", "Banana", "1 piece", "1 medium banana", 105.0, 1.3, 27.0, 0.4),
        FoodOption("oats", "Oats", "40 g", "40 g dry", 150.0, 5.0, 27.0, 3.0),
        FoodOption("pancake", "Pancake", "1 piece", "1 medium pancake", 175.0, 4.0, 28.0, 6.0),
        FoodOption("curd", "Curd", "100 g", "100 g", 98.0, 3.5, 4.7, 4.3),
        FoodOption("buttermilk", "Buttermilk", "250 ml", "250 ml plain chaas", 80.0, 4.0, 8.0, 3.0),
        FoodOption("lassi", "Lassi", "250 ml", "250 ml sweet lassi", 210.0, 7.0, 32.0, 6.0),
        FoodOption("milk", "Milk", "250 ml", "250 ml", 150.0, 8.0, 12.0, 8.0),
        FoodOption("greek_yogurt", "Greek yogurt", "100 g", "100 g plain", 97.0, 9.0, 3.6, 5.0),
        FoodOption("peanut_butter", "Peanut butter", "1 tbsp", "1 tablespoon", 95.0, 3.5, 3.0, 8.0),
        FoodOption("apple", "Apple", "1 piece", "1 medium apple", 95.0, 0.5, 25.0, 0.3),
        FoodOption("poha", "Poha", "1 bowl", "1 bowl prepared", 250.0, 5.0, 45.0, 6.0),
        FoodOption("upma", "Upma", "1 bowl", "1 bowl prepared", 230.0, 6.0, 38.0, 7.0),
        FoodOption("idli", "Idli", "2 pieces", "2 medium idlis", 130.0, 4.0, 28.0, 1.0),
        FoodOption("dosa", "Dosa", "1 piece", "1 plain dosa", 170.0, 4.0, 30.0, 4.0),
        FoodOption("masala_dosa", "Masala dosa", "1 piece", "1 medium masala dosa", 330.0, 8.0, 52.0, 10.0),
        FoodOption("sambar", "Sambar", "1 bowl", "1 bowl", 150.0, 6.0, 22.0, 5.0),
        FoodOption("vada", "Vada", "1 piece", "1 medu vada", 135.0, 4.0, 16.0, 7.0),
        FoodOption("uttapam", "Uttapam", "1 piece", "1 medium uttapam", 260.0, 7.0, 42.0, 8.0),
        FoodOption("dhokla", "Dhokla", "4 pieces", "4 small pieces", 160.0, 6.0, 28.0, 3.0),
        FoodOption("aloo_sabzi", "Aloo sabzi", "1 bowl", "1 bowl", 220.0, 4.0, 34.0, 8.0),
        FoodOption("mixed_veg_sabzi", "Mixed veg sabzi", "1 bowl", "1 bowl", 180.0, 5.0, 20.0, 9.0),
        FoodOption("bhindi_sabzi", "Bhindi sabzi", "1 bowl", "1 bowl", 170.0, 4.0, 16.0, 10.0),
        FoodOption("salad_kachumber", "Kachumber salad", "1 bowl", "1 bowl", 45.0, 2.0, 9.0, 0.5),
    )

    fun search(query: String): List<FoodOption> {
        if (query.isBlank()) return foods
        return foods.filter { food ->
            food.name.contains(query, ignoreCase = true) ||
                food.key.contains(query.replace(" ", "_"), ignoreCase = true)
        }
    }
}
