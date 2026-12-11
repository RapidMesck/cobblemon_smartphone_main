package com.nbp.cobblemon_smartphone.client.social

import com.nbp.cobblemon_smartphone.client.ui.hd.HdUiPreferences
import com.nbp.cobblemon_smartphone.network.packet.RequestFeedPagePacket
import com.nbp.cobblemon_smartphone.social.SocialPostView
import java.util.UUID

/**
 * Client-side view of the feed. Filled by [com.nbp.cobblemon_smartphone.network.handler.FeedPageHandler];
 * the screen only reads from here so it survives being closed and reopened.
 */
object SocialFeedCache {
    private val posts = mutableListOf<SocialPostView>()

    var followingOnly: Boolean = false
        private set
    var hashtag: String? = null
        private set
    var hasMore: Boolean = false
        private set
    var loading: Boolean = false
        private set

    /** Preserved feed scroll offset across post detail / profile / photo viewer navigation. */
    var savedScrollOffset: Float = 0f

    /** Optional post ID to jump to on the next [com.nbp.cobblemon_smartphone.client.gui.SocialScreen] layout pass. */
    var pendingScrollToPostId: Long? = null

    /** Posts whose inline comment previews are currently expanded in the feed. */
    val expandedCommentPosts = mutableSetOf<Long>()

    private var unreadBaselineInitialized = false
    private var unreadCutoffId: Long = 0L
    private val seenPostIds = mutableSetOf<Long>()

    fun posts(): List<SocialPostView> = posts

    fun isEmpty(): Boolean = posts.isEmpty()

    private fun ensureUnreadBaseline() {
        if (unreadBaselineInitialized || posts.isEmpty()) return
        val persisted = HdUiPreferences.getSocialLastSeenPostId()
        if (persisted > 0L) {
            unreadCutoffId = persisted
        } else {
            // First time opening Social on this world/character: treat existing posts as already seen.
            val newest = posts.maxOfOrNull { it.id } ?: 0L
            unreadCutoffId = newest
            if (newest > 0L) HdUiPreferences.setSocialLastSeenPostId(newest)
        }
        unreadBaselineInitialized = true
    }

    /** Returns the oldest (bottom-most) post in the current feed that hasn't been seen yet. */
    fun oldestUnreadPost(): SocialPostView? {
        if (followingOnly || hashtag != null) return null
        ensureUnreadBaseline()
        if (unreadCutoffId <= 0L) return null
        return posts.lastOrNull { it.id > unreadCutoffId && it.id !in seenPostIds }
    }

    fun unreadPostCount(): Int {
        if (followingOnly || hashtag != null) return 0
        ensureUnreadBaseline()
        if (unreadCutoffId <= 0L) return 0
        return posts.count { it.id > unreadCutoffId && it.id !in seenPostIds }
    }

    /** Marks a post as seen when it enters the feed viewport and advances the persisted cutoff once caught up. */
    fun markPostSeen(postId: Long) {
        if (followingOnly || hashtag != null || postId <= 0L) return
        ensureUnreadBaseline()
        if (postId <= unreadCutoffId) return
        if (!seenPostIds.add(postId)) return
        // If no loaded posts above the cutoff remain unseen, advance the persisted watermark.
        val anyRemaining = posts.any { it.id > unreadCutoffId && it.id !in seenPostIds }
        if (!anyRemaining) {
            val newest = maxOf(postId, posts.maxOfOrNull { it.id } ?: postId)
            unreadCutoffId = newest
            seenPostIds.clear()
            HdUiPreferences.setSocialLastSeenPostId(newest)
        }
    }

    fun setFilter(followingOnly: Boolean) {
        if (this.followingOnly == followingOnly) return
        this.followingOnly = followingOnly
        posts.clear()
        hasMore = false
        savedScrollOffset = 0f
        pendingScrollToPostId = null
        refresh()
    }

    fun setHashtag(tag: String?) {
        val clean = tag?.removePrefix("#")?.trim()?.takeIf { it.isNotBlank() }
        if (this.hashtag == clean) return
        this.hashtag = clean
        posts.clear()
        hasMore = false
        savedScrollOffset = 0f
        pendingScrollToPostId = null
        refresh()
    }

    fun clearHashtag() {
        setHashtag(null)
    }

    fun accept(page: List<SocialPostView>, hasMore: Boolean, append: Boolean) {
        if (append) {
            // Guard against a duplicate page arriving twice (double request, resend).
            val known = posts.mapTo(mutableSetOf()) { it.id }
            posts.addAll(page.filter { it.id !in known })
        } else {
            posts.clear()
            posts.addAll(page)
        }
        this.hasMore = hasMore
        this.loading = false
        ensureUnreadBaseline()
    }

    /** Requests the newest page, replacing whatever is cached. */
    fun refresh() {
        loading = true
        RequestFeedPagePacket(0L, followingOnly, hashtag).sendToServer()
    }

    /** Requests the next page of older posts. No-op while a request is already in flight. */
    fun loadMore() {
        if (loading || !hasMore) return
        val oldest = posts.lastOrNull() ?: return refresh()
        loading = true
        RequestFeedPagePacket(oldest.id, followingOnly, hashtag).sendToServer()
    }

    /**
     * Optimistic local like toggle so the heart reacts instantly; the server is the source of
     * truth and the next page load reconciles.
     */
    fun toggleLikeLocally(postId: Long): Boolean? {
        val index = posts.indexOfFirst { it.id == postId }
        if (index == -1) return null
        val post = posts[index]
        val liked = !post.likedByMe
        posts[index] = post.copy(
            likedByMe = liked,
            likeCount = (post.likeCount + if (liked) 1 else -1).coerceAtLeast(0)
        )
        return liked
    }

    fun applyUpdate(deletedId: Long, post: SocialPostView?) {
        if (deletedId > 0) posts.removeIf { it.id == deletedId }
        if (post != null) {
            val index = posts.indexOfFirst { it.id == post.id }
            if (index >= 0) posts[index] = post else posts.add(0, post)
        }
    }

    fun updateAuthorProfile(authorUuid: UUID, displayName: String, status: String) {
        for (i in posts.indices) {
            val post = posts[i]
            if (post.authorUuid == authorUuid &&
                (post.authorDisplayName != displayName || post.authorStatus != status)
            ) {
                posts[i] = post.copy(authorDisplayName = displayName, authorStatus = status)
            }
        }
    }

    fun clear() {
        posts.clear()
        hasMore = false
        loading = false
        followingOnly = false
        hashtag = null
        savedScrollOffset = 0f
        pendingScrollToPostId = null
        expandedCommentPosts.clear()
        unreadBaselineInitialized = false
        unreadCutoffId = 0L
        seenPostIds.clear()
    }
}
