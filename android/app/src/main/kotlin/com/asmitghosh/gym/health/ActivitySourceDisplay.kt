package com.asmitghosh.gym.health

fun String.sourceDisplayName(): String = when (this) {
    "com.nothing.smartcenter" -> "Nothing X"
    "com.google.android.apps.fitness" -> "Fit"
    "com.google.android.gms" -> "Google Play services"
    else -> substringAfterLast('.').replaceFirstChar(Char::uppercase)
}
