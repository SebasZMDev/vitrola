package com.sebas.musicplayer.widget

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetSizeTest {
    @Test fun `elige el diseno segun el alto`() {
        assertEquals(WidgetSize.MEDIUM, widgetSizeFor(0))
        assertEquals(WidgetSize.SMALL, widgetSizeFor(60))
        assertEquals(WidgetSize.SMALL, widgetSizeFor(109))
        assertEquals(WidgetSize.MEDIUM, widgetSizeFor(110))
        assertEquals(WidgetSize.MEDIUM, widgetSizeFor(229))
        assertEquals(WidgetSize.LARGE, widgetSizeFor(230))
    }

    @Test fun `solo el widget grande dibuja la funda en alta`() {
        assertEquals(600, artSideFor(WidgetSize.LARGE))
        assertEquals(300, artSideFor(WidgetSize.MEDIUM))
        assertEquals(300, artSideFor(WidgetSize.SMALL))
    }
}
