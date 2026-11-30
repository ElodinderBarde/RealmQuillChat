package ch.elodin.realmquill.chat.usecase

import ch.elodin.realmquill.chat.BO_ID
import ch.elodin.realmquill.chat.DM_ID
import ch.elodin.realmquill.chat.OWN_ID
import ch.elodin.realmquill.chat.ROOM
import ch.elodin.realmquill.chat.info
import ch.elodin.realmquill.chat.message
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class ChatMessagesTest {

    @Test
    fun merge_addsOnlyUnknownIds_andKeepsInfos() {
        val current = listOf(message(1, DM_ID), info("Bo ist beigetreten"))
        val merged = current.mergedWith(listOf(message(1, DM_ID), message(2, BO_ID), message(2, BO_ID), info("Cara ist beigetreten")))
        assertEquals(listOf(1L, 0L, 2L, 0L), merged.map { it.id })
    }

    @Test
    fun merge_withoutNewMessages_keepsTheSameList() {
        val current = listOf(message(1, DM_ID))
        assertSame(current, current.mergedWith(listOf(message(1, DM_ID))))
    }

    @Test
    fun lastStoredId_ignoresInfos() {
        assertEquals(0L, emptyList<ch.elodin.realmquill.chat.entity.ChatMessage>().lastStoredId())
        assertEquals(7L, listOf(message(7, DM_ID), info("x")).lastStoredId())
    }

    @Test
    fun toggled_switchesTheRecipient() {
        assertEquals(listOf(BO_ID), emptyList<Long>().toggled(BO_ID))
        assertEquals(emptyList<Long>(), listOf(BO_ID).toggled(BO_ID))
    }

    @Test
    fun audience_fromTheViewOfTheReader() {
        assertEquals(Audience.All, message(1, DM_ID).audienceFor(ROOM))
        assertEquals(Audience.Only(true, listOf("Bo")), message(2, DM_ID, recipientIds = listOf(OWN_ID, BO_ID)).audienceFor(ROOM))
        assertEquals(Audience.Only(false, listOf("Spielleiter")), message(3, OWN_ID, recipientIds = listOf(DM_ID)).audienceFor(ROOM))
    }
}
