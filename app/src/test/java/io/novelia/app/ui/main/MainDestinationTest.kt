package io.novelia.app.ui.main

import org.junit.Test
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals

class MainDestinationTest {

    @Test
    fun `legacy routes migrate without turning rss into forum`() {
        assertEquals(
            listOf(
                MainDestination.Home,
                MainDestination.Bookshelf,
                MainDestination.Discover,
                MainDestination.Rank,
                MainDestination.Forum,
                MainDestination.My,
            ),
            MainDestination.ordered("home,bookshelf,explore,rss,my"),
        )
        assertEquals("discover", MainDestination.migrateRoute("explore"))
        assertEquals("bookshelf", MainDestination.migrateRoute("rss"))
        assertTrue(MainDestination.Rank in MainDestination.ordered("bookshelf,my"))
    }

    @Test
    fun `bookshelf and my cannot be hidden`() {
        assertEquals(
            listOf(MainDestination.Bookshelf, MainDestination.My),
            MainDestination.visible(false, false, false, false),
        )
    }
}
