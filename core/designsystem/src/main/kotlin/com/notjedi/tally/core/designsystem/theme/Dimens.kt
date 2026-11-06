package com.notjedi.tally.core.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/** Corner radii from the mockups. */
object TallyShapes {
    val Key = RoundedCornerShape(20.dp)
    val Tile = RoundedCornerShape(14.dp)
    val TileSmall = RoundedCornerShape(10.dp)
    val Control = RoundedCornerShape(16.dp)
    val ControlInner = RoundedCornerShape(12.dp)
    val Field = RoundedCornerShape(18.dp)
    val Card = RoundedCornerShape(24.dp)
    val Hero = RoundedCornerShape(30.dp)
    val Sheet = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    val Bar = RoundedCornerShape(32.dp)
}

/** Spacing scale. Screens use a 20dp gutter and 16–18dp between blocks. */
object TallySpacing {
    val xxs = 2.dp
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    val gutter = 20.dp
    val block = 18.dp
}
