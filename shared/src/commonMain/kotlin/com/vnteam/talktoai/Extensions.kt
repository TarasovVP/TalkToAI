package com.vnteam.talktoai

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavHostController
import com.vnteam.talktoai.presentation.uimodels.MessageUI
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

fun List<MessageUI>?.clearCheckToAction() {
    this?.forEach { message ->
        message.isCheckedToDelete.value = false
    }
}

fun List<MessageUI>?.textToAction(): String {
    return this?.filter { it.isCheckedToDelete.value }
        ?.joinToString(separator = "\n") {
            val author =
                if (it.author == Constants.MESSAGE_ROLE_ME) Constants.MESSAGE_AUTHOR_LABEL_ME else Constants.MESSAGE_AUTHOR_LABEL_AI
            val text = it.message.ifEmpty { it.errorMessage }
            "$author: $text"
        }.orEmpty()
}

fun Instant.dateToMilliseconds(): Long {
    return toEpochMilliseconds() / 1000
}

fun Long.millsSecondsToDateTime(): String {
    val instant = Instant.fromEpochMilliseconds(this)
    val localDateTime = instant.toLocalDateTime(TimeZone.currentSystemDefault())
    return "${
        localDateTime.dayOfMonth.toString().padStart(2, '0')
    }-${
        localDateTime.monthNumber.toString().padStart(2, '0')
    }-${localDateTime.year}, ${
        localDateTime.hour.toString().padStart(2, '0')
    }:${localDateTime.minute.toString().padStart(2, '0')}:${
        localDateTime.second.toString().padStart(2, '0')
    }"
}

fun Instant.isDefineSecondsLater(seconds: Int, updated: Long): Boolean {
    val targetTime = this.plus(seconds, kotlinx.datetime.DateTimeUnit.SECOND, TimeZone.UTC)
    val updatedTime = Instant.fromEpochSeconds(updated)
    return targetTime < updatedTime
}

@Composable
fun NavHostController.checkCurrentDestUpdateWithStartDest(
    startDestination: String,
) {
    LaunchedEffect(startDestination) {
        val currentRouteBase = currentBackStackEntry?.destination?.route?.substringBefore("/")
        val startDestBase = startDestination.substringBefore("/")
        if (currentRouteBase != startDestBase) {
            navigate(startDestination) {
                popUpTo(graph.startDestinationRoute.orEmpty()) {
                    inclusive = true
                }
            }
        }
    }
}

