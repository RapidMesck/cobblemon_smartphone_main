package com.nbp.cobblemon_smartphone.client.social

import com.nbp.cobblemon_smartphone.client.ui.hd.HdUiPreferences
import com.nbp.cobblemon_smartphone.social.SocialPostView
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.util.UUID

class SocialFeedCacheTest {

    @BeforeEach
    fun setUp() {
        SocialFeedCache.clear()
        HdUiPreferences.resetOverridesForTest()
    }

    @AfterEach
    fun tearDown() {
        SocialFeedCache.clear()
        HdUiPreferences.resetOverridesForTest()
    }

    private fun post(id: Long): SocialPostView = SocialPostView(
        id = id,
        authorUuid = UUID.randomUUID(),
        authorName = "Trainer$id",
        timestamp = id * 1000L,
        text = "Post #$id",
        attachment = null,
        photo = null,
        likeCount = 0,
        likedByMe = false,
        commentCount = 0
    )

    @Test
    fun `first visit initializes last seen to newest post with no unread jump`() {
        SocialFeedCache.accept(listOf(post(10), post(9), post(8)), hasMore = false, append = false)

        assertNull(SocialFeedCache.oldestUnreadPost())
        assertEquals(0, SocialFeedCache.unreadPostCount())
        assertEquals(10L, HdUiPreferences.getSocialLastSeenPostId())
    }

    @Test
    fun `oldest unread points to bottom-most unseen post and advances once caught up`() {
        HdUiPreferences.setSocialLastSeenPostId(10L)
        SocialFeedCache.accept(
            listOf(post(13), post(12), post(11), post(10), post(9)),
            hasMore = false,
            append = false
        )

        // Posts 13, 12, 11 are unread; oldest unread is 11
        assertEquals(3, SocialFeedCache.unreadPostCount())
        assertEquals(11L, SocialFeedCache.oldestUnreadPost()?.id)

        // Seeing the top post (13) still leaves 11 as oldest unread
        SocialFeedCache.markPostSeen(13L)
        assertEquals(2, SocialFeedCache.unreadPostCount())
        assertEquals(11L, SocialFeedCache.oldestUnreadPost()?.id)

        // Jumping down to 11 and scrolling up through 12 catches up completely
        SocialFeedCache.markPostSeen(11L)
        assertEquals(1, SocialFeedCache.unreadPostCount())
        assertEquals(12L, SocialFeedCache.oldestUnreadPost()?.id)

        SocialFeedCache.markPostSeen(12L)
        assertEquals(0, SocialFeedCache.unreadPostCount())
        assertNull(SocialFeedCache.oldestUnreadPost())
        assertEquals(13L, HdUiPreferences.getSocialLastSeenPostId())
    }

    @Test
    fun `auto load social photos preference defaults false and toggles cleanly`() {
        assertFalse(HdUiPreferences.isAutoLoadSocialPhotos())
        HdUiPreferences.setAutoLoadSocialPhotos(true)
        assertTrue(HdUiPreferences.isAutoLoadSocialPhotos())
        HdUiPreferences.setAutoLoadSocialPhotos(false)
        assertFalse(HdUiPreferences.isAutoLoadSocialPhotos())
    }
}
