package com.vnteam.talktoai.domain.models

import com.vnteam.talktoai.domain.enums.MessageStatus

fun Chat.touched(nowSeconds: Long): Chat =
    copy(updated = maxOf(nowSeconds, (updated ?: 0L) + 1L))

fun Message.completenessRank(): Int = when (status) {
    MessageStatus.REQUESTING -> 0
    MessageStatus.STREAMING -> 1
    else -> if (isComplete) 3 else 2
}

fun Message.isNewerThan(other: Message): Boolean {
    val own = updatedAt ?: 0L
    val theirs = other.updatedAt ?: 0L
    return own > theirs || (own == theirs && completenessRank() > other.completenessRank())
}

fun Message.withAssignedId(fallbackId: Long): Message =
    if (id == null) copy(id = fallbackId) else this
