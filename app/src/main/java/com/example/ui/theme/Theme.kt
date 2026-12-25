package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val NunDarkColorScheme = darkColorScheme(
    primary = NunColors.GoldLight,
    onPrimary = NunColors.LapisInk,
    secondary = NunColors.JadeBright,
    onSecondary = NunColors.BlazeWhite,
    tertiary = NunColors.GoldMid,
    background = NunColors.LapisInk,
    onBackground = NunColors.ParchmentText,
    surface = NunColors.LapisMid,
    onSurface = NunColors.ParchmentText,
    error = NunColors.CrimsonBright,
    onError = NunColors.BlazeWhite
)

@Composable
fun NunTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NunDarkColorScheme,
        typography = NunTypography,
        content = content
    )
}
