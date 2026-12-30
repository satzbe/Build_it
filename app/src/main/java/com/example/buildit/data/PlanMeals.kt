package com.example.buildit.data

/** The meal option for the user's calorie level, falling back like the plan does. */
fun mealForLevel(options: List<MealOptionJson>?, level: Int): MealOptionJson? {
    if (options.isNullOrEmpty()) return null
    return options.firstOrNull { it.level == level }
        ?: options.firstOrNull { it.level == 2300 }
        ?: options.first()
}
