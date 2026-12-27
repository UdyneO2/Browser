package com.udyneos.kalenderhijriah.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.udyneos.kalenderhijriah.ui.icons.AppIcons
import com.udyneos.kalenderhijriah.ui.theme.Motion
import com.udyneos.kalenderhijriah.ui.theme.pressScale

private data class Tab(val route: Int, val label: String, val icon: ImageVector, val active: ImageVector)

private val TABS = listOf(
    Tab(Route.CALENDAR, "Kalender", AppIcons.Calendar, AppIcons.CalendarFilled),
    Tab(Route.PRAYER, "Sholat", AppIcons.Clock, AppIcons.ClockFilled),
    Tab(Route.QURAN, "Qur'an", AppIcons.Book, AppIcons.BookFilled),
    Tab(Route.FEATURES, "Fitur", AppIcons.Grid, AppIcons.GridFilled),
    Tab(Route.SETTINGS, "Settings", AppIcons.Settings, AppIcons.SettingsFilled),
)

@Composable
private fun TabItem(tab: Tab, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val pop = remember { Animatable(1f) }
    LaunchedEffect(selected) {
        if (selected) pop.animateTo(1.12f, Motion.micro())
        pop.animateTo(1f, Motion.micro())
    }
    val color by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        Motion.fade(),
        label = "tab",
    )
    Column(
        modifier.pressScale().clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Tab, onClick = onClick).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            if (selected) tab.active else tab.icon, null,
            Modifier.size(20.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value },
            tint = color,
        )
        Text(tab.label, color = color, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Bar melayang semi-transparan; penanda aktif meluncur antar tab. */
@Composable
fun BottomNavBar(current: Int, open: (Int) -> Unit) {
    Surface(
        Modifier.navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp).fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 4.dp,
    ) {
        BoxWithConstraints(Modifier.padding(4.dp)) {
            val width = maxWidth / TABS.size
            val index = TABS.indexOfFirst { it.route == current }.coerceAtLeast(0)
            val x by animateDpAsState(width * index, Motion.main(), label = "indicator")
            Box(Modifier.matchParentSize()) {
                Box(
                    Modifier.offset(x = x).width(width).fillMaxHeight()
                        .clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.primaryContainer),
                )
            }
            Row {
                TABS.forEach { tab -> TabItem(tab, tab.route == current, Modifier.width(width)) { open(tab.route) } }
            }
        }
    }
}

/** Untuk tablet dan foldable. */
@Composable
fun SideNavBar(current: Int, open: (Int) -> Unit) {
    Column(Modifier.width(88.dp).fillMaxHeight().padding(8.dp), Arrangement.spacedBy(8.dp, Alignment.CenterVertically)) {
        TABS.forEach { tab -> TabItem(tab, tab.route == current, Modifier.fillMaxWidth()) { open(tab.route) } }
    }
}
