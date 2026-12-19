package fr.cnvquotidien.app.domain

enum class Axis {
    SOI,
    DIALOGUE;

    val label: String
        get() = if (this == SOI) "Travail sur soi" else "Pratique relationnelle"
}

fun axisLabel(axis: String): String = Axis.valueOf(axis).label
