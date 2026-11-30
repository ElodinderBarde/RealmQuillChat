package ch.elodin.realmquill.chat.usecase

import ch.elodin.realmquill.chat.BO_ID
import ch.elodin.realmquill.chat.DM_ID
import ch.elodin.realmquill.chat.OWN_ID
import ch.elodin.realmquill.chat.info
import ch.elodin.realmquill.chat.message
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Same cases as the check of chatThreads.js in the web app. */
class ChatThreadsTest {

    private val toAll = message(1, DM_ID)
    private val boToMe = message(2, BO_ID, recipientIds = listOf(OWN_ID))
    private val meToBo = message(3, OWN_ID, recipientIds = listOf(BO_ID))
    private val dmToMeAndBo = message(4, DM_ID, recipientIds = listOf(OWN_ID, BO_ID))
    private val boToDmAndMe = message(5, BO_ID, recipientIds = listOf(DM_ID, OWN_ID))

    @Test
    fun chatKey_isTheSameFromBothSides_andForTheSameGroup() {
        assertEquals(ChatKey.ROOM, toAll.chatKeyFor(OWN_ID))
        assertEquals(ChatKey.ROOM, info("Bo ist beigetreten").chatKeyFor(OWN_ID))
        assertEquals(ChatKey.of(listOf(BO_ID)), boToMe.chatKeyFor(OWN_ID))
        assertEquals(boToMe.chatKeyFor(OWN_ID), meToBo.chatKeyFor(OWN_ID))
        assertEquals(ChatKey.of(listOf(DM_ID, BO_ID)), dmToMeAndBo.chatKeyFor(OWN_ID))
        assertEquals(dmToMeAndBo.chatKeyFor(OWN_ID), boToDmAndMe.chatKeyFor(OWN_ID))
    }

    @Test
    fun memberIds_areTheRecipientsOfANewMessage() {
        assertEquals(emptyList<Long>(), ChatKey.ROOM.memberIds)
        assertEquals(listOf(DM_ID, BO_ID), ChatKey.of(listOf(BO_ID, DM_ID)).memberIds)
        assertTrue(ChatKey.of(emptyList()).isRoom)
    }

    @Test
    fun grouped_roomFirst_thenNewestPrivateChat_withNewChatsWithoutMessage() {
        val newChat = ChatKey.of(listOf(DM_ID))
        val threads = listOf(toAll, boToMe, meToBo, dmToMeAndBo, boToDmAndMe).groupedIntoChats(OWN_ID, listOf(newChat))

        assertEquals(listOf(ChatKey.ROOM, ChatKey.of(listOf(DM_ID, BO_ID)), ChatKey.of(listOf(BO_ID)), newChat), threads.map { it.key })
        assertEquals(listOf(1, 2, 2, 0), threads.map { it.messages.size })
    }

    @Test
    fun unread_countsOnlyMessagesOfOthersAfterTheSeenId() {
        val chat = listOf(boToMe, meToBo, message(6, BO_ID, recipientIds = listOf(OWN_ID))).groupedIntoChats(OWN_ID)[1]
        assertEquals(2, chat.unreadAfter(seenId = 0L, ownId = OWN_ID))
        assertEquals(1, chat.unreadAfter(seenId = 3L, ownId = OWN_ID))
        assertEquals(0, chat.unreadAfter(seenId = 6L, ownId = OWN_ID))
    }
}
