package com.coolApps.MultipleAlarmClock.presentation.mission

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Chair
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Countertops
import androidx.compose.material.icons.rounded.Curtains
import androidx.compose.material.icons.rounded.Desk
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import com.coolApps.MultipleAlarmClock.R
import com.coolApps.MultipleAlarmClock.domain.mission.HuntItem

private val HUNT_ITEM_META: Map<HuntItem, Pair<Int, ImageVector>> = mapOf(
	HuntItem.SINK to (R.string.hunt_item_sink to Icons.Rounded.Countertops),
	HuntItem.CUP to (R.string.hunt_item_cup to Icons.Rounded.LocalCafe),
	HuntItem.CHAIR to (R.string.hunt_item_chair to Icons.Rounded.Chair),
	HuntItem.SHOE to (R.string.hunt_item_shoe to Icons.AutoMirrored.Rounded.DirectionsWalk),
	HuntItem.CURTAIN to (R.string.hunt_item_curtain to Icons.Rounded.Curtains),
	HuntItem.DESK to (R.string.hunt_item_desk to Icons.Rounded.Desk),
	HuntItem.COUCH to (R.string.hunt_item_couch to Icons.Rounded.Weekend),
	HuntItem.KITCHEN to (R.string.hunt_item_kitchen to Icons.Rounded.Kitchen),
	HuntItem.SHELF to (R.string.hunt_item_shelf to Icons.Rounded.Inventory2),
	HuntItem.PLANT to (R.string.hunt_item_plant to Icons.Rounded.LocalFlorist),
	HuntItem.BAG to (R.string.hunt_item_bag to Icons.Rounded.ShoppingBag),
	HuntItem.COMPUTER to (R.string.hunt_item_computer to Icons.Rounded.Computer),
).also { entries ->
	check(entries.size == HuntItem.entries.size) { "Every HuntItem must have a UI title and icon mapping" }
}

@StringRes
fun HuntItem.titleRes(): Int = HUNT_ITEM_META.getValue(this).first

fun HuntItem.icon(): ImageVector = HUNT_ITEM_META.getValue(this).second

@Composable
fun HuntItem.displayLabel(): String {
	val locale = LocalLocale.current.platformLocale
	return stringResource(titleRes()).replaceFirstChar { ch ->
		if (ch.isLowerCase()) ch.titlecase(locale) else ch.toString()
	}
}
