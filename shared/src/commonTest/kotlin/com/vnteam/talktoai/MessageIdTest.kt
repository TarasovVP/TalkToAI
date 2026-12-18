package com.vnteam.talktoai

import com.vnteam.talktoai.domain.models.Message
import com.vnteam.talktoai.domain.models.MessageContent
import com.vnteam.talktoai.domain.models.withAssignedId
import kotlin.test.Test
import kotlin.test.assertEquals

class MessageIdTest {

    @Test
    fun missingIdIsReplacedByFallback() {
        val message = Message(chatId = 1L, content = listOf(MessageContent.Text("hi")))

        assertEquals(42L, message.withAssignedId(42L).id)
    }

    @Test
    fun existingIdIsKept() {
        val message = Message(id = 7L, chatId = 1L)

        assertEquals(7L, message.withAssignedId(42L).id)
    }

    @Test
    fun otherFieldsAreUntouched() {
        val message = Message(chatId = 3L, author = "me", updatedAt = 9L)
        val assigned = message.withAssignedId(42L)

        assertEquals(message.copy(id = 42L), assigned)
    }
}
