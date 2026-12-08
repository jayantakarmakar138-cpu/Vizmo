package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.VideoCategory
import com.example.ui.theme.VizmoBackground
import com.example.ui.theme.VizmoChipSurface
import com.example.ui.theme.VizmoDivider
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoTextPrimary

@Composable
fun CategoryFilterBar(
    selectedCategory: VideoCategory,
    onCategorySelected: (VideoCategory) -> Unit,
    onExploreClick: () -> Unit = {},
    categories: List<VideoCategory> = VideoCategory.entries,
    showExploreButton: Boolean = true,
    isExploreActive: Boolean = false,
    isTvMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .background(VizmoBackground)
            .padding(vertical = if (isTvMode) 8.dp else 4.dp),
        contentPadding = PaddingValues(horizontal = if (isTvMode) 36.dp else 12.dp),
        horizontalArrangement = Arrangement.spacedBy(if (isTvMode) 12.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showExploreButton) {
            item(key = "explore_chip") {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = if (isTvMode) 44.dp else 38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .vizmoFocusHighlight(
                            shape = RoundedCornerShape(10.dp),
                            isTvMode = isTvMode,
                            onActivate = onExploreClick
                        )
                        .background(if (isExploreActive) VizmoOrange else VizmoChipSurface)
                        .border(
                            width = 1.dp,
                            color = if (isExploreActive) VizmoOrange else VizmoDivider,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable(onClick = onExploreClick)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("explore_pill"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Explore,
                        contentDescription = "Explore categories and topics",
                        tint = if (isExploreActive) Color.White else VizmoTextPrimary,
                        modifier = Modifier.size(if (isTvMode) 22.dp else 19.dp)
                    )
                }
            }
        }

        items(
            items = categories,
            key = { it.name }
        ) { category ->
            val isSelected = category == selectedCategory
            val bgColor by animateColorAsState(
                targetValue = if (isSelected) VizmoOrange else VizmoChipSurface,
                animationSpec = tween(durationMillis = 180),
                label = "CategoryChipBackground"
            )
            val textColor by animateColorAsState(
                targetValue = if (isSelected) Color.White else VizmoTextPrimary,
                animationSpec = tween(durationMillis = 180),
                label = "CategoryChipText"
            )

            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .heightIn(min = if (isTvMode) 44.dp else 38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .vizmoFocusHighlight(
                        shape = RoundedCornerShape(10.dp),
                        isTvMode = isTvMode,
                        onActivate = { onCategorySelected(category) }
                    )
                    .background(bgColor)
                    .border(
                        width = 1.dp,
                        color = if (isSelected) VizmoOrange else VizmoDivider,
                        shape = RoundedCornerShape(10.dp)
                    )
                    .clickable { onCategorySelected(category) }
                    .padding(horizontal = if (isTvMode) 18.dp else 14.dp, vertical = 8.dp)
                    .testTag("category_pill_${category.name.lowercase()}"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = category.label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = textColor
                    )
                )
            }
        }
    }
}
