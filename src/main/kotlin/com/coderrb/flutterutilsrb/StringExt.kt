package com.coderrb.flutterutilsrb

fun String.pascalCase(): String =
    split("_", " ", "-")
        .filter { it.isNotBlank() }
        .joinToString("") {
            it.lowercase().replaceFirstChar { c -> c.uppercase() }
        }

fun String.snakeCase(): String =
    lowercase()
        .replace(" ", "_")
        .replace("-", "_")