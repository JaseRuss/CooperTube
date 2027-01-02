package com.jaseruss.coopertube.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import coil.Coil
import coil.ImageLoader
import coil.intercept.Interceptor
import coil.request.ErrorResult
import com.jaseruss.coopertube.data.local.PlayableChannel
import com.jaseruss.coopertube.data.local.PlayableVideo
import com.jaseruss.coopertube.data.local.VideoSource
import com.jaseruss.coopertube.data.repository.SyncStatus
import com.jaseruss.coopertube.ui.kid.KidTheme
import com.jaseruss.coopertube.ui.kid.KidThemed
import java.io.IOException
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w1280dp-h800dp-land")
class HomePageTest {
    @get:Rule
    val compose = createComposeRule()

    /** Keeps the thumbnails from being loaded, because tests don't go online. */
    @Before
    fun blockImages() = Coil.setImageLoader(
        ImageLoader.Builder(ApplicationProvider.getApplicationContext())
            .components { add(Interceptor { ErrorResult(null, it.request, IOException("offline")) }) }
            .build(),
    )

    @After
    fun tearDown() = Coil.reset()

    private val channel = PlayableChannel("UC1", "Brick Science", null)
    private val video = PlayableVideo("v1", "UC1", "A robot made of bricks", "Brick Science", 1, 0, 1, VideoSource.CHANNEL_SYNC)
    private val state = HomeState(listOf(channel), HomeSection.Latest, listOf(video), emptySet(), null, emptySet())

    @Test
    fun `a child can pick a theme without a PIN`() {
        var theme by mutableStateOf(KidTheme.SPACE)
        compose.setContent {
            KidThemed(theme) { HomePage(state, SyncStatus(), false, HomeActions(pickTheme = { theme = it })) }
        }
        compose.onNodeWithContentDescription("Change the look").performClick()
        compose.onNodeWithText("Space").assertIsSelected()
        compose.onNodeWithText("Dinosaurs").performClick()
        compose.waitForIdle()
        assertEquals(KidTheme.DINOSAURS, theme)
        compose.onNodeWithText("Dinosaurs").assertDoesNotExist() // The picker has closed
    }

    @Test
    fun `videos, channels and hearts do what they say`() {
        val done = mutableListOf<String>()
        compose.setContent {
            KidThemed(KidTheme.BRICKS) {
                HomePage(
                    state, SyncStatus(), false,
                    HomeActions(
                        select = { done += "select ${(it as HomeSection.Channel).channel.channelId}" },
                        setFavourite = { id, on -> done += "favourite $id $on" },
                        play = { done += "play $it" },
                    ),
                )
            }
        }
        compose.onNodeWithContentDescription("Add to favourites").performClick()
        compose.onNodeWithText("A robot made of bricks").performClick()
        // The channel's button, and not its name on the video's card
        compose.onNode(isSelectable() and hasText("Brick Science")).performClick()
        assertEquals(listOf("favourite v1 true", "play v1", "select UC1"), done)
    }
}
