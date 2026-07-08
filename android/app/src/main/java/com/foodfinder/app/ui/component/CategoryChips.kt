package com.foodfinder.app.ui.component

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val CATEGORY_LIST = listOf(
    null to "全部",
    "hotpot" to "火锅",
    "bbq" to "烧烤",
    "japanese" to "日料",
    "fast_food" to "快餐",
    "chinese" to "中餐",
    "noodles" to "面食",
    "dessert" to "甜品",
    "drinks" to "饮品"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryChips(
    selected: String?,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CATEGORY_LIST.forEach { (key, label) ->
            FilterChip(
                selected = selected == key,
                onClick = { onSelect(key) },
                label = { Text(label, fontSize = 13.sp) }
            )
        }
    }
}
