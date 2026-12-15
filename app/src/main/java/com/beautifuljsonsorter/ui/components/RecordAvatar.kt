package com.beautifuljsonsorter.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.beautifuljsonsorter.domain.image.ResolvedImageTarget

@Composable
fun RecordAvatar(
    displayName: String,
    resolvedTarget: ResolvedImageTarget,
    modifier: Modifier = Modifier,
    size: Dp? = 56.dp,
    shape: Shape = RoundedCornerShape(16.dp),
    onImageClick: ((String) -> Unit)? = null,
    onBlockedClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val initials = remember(displayName) { computeInitials(displayName) }
    val url = resolvedTarget.url
    val sizedModifier = if (size != null) modifier.size(size) else modifier

    if (url != null) {
        val request = remember(url, resolvedTarget.cacheKey, context) {
            ImageRequest.Builder(context)
                .data(url)
                .apply {
                    resolvedTarget.cacheKey?.let {
                        memoryCacheKey(it)
                        diskCacheKey(it)
                    }
                }
                .crossfade(160)
                .build()
        }
        var loadFailed by remember(url) { mutableStateOf(false) }

        Box(
            modifier = sizedModifier
                .clip(shape)
                .background(MaterialTheme.colorScheme.secondaryContainer)
                .then(
                    if (onImageClick != null) Modifier.clickable { onImageClick(url) }
                    else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            MonogramFallback(
                initials = initials,
                showErrorBadge = loadFailed,
                modifier = Modifier.fillMaxSize()
            )
            AsyncImage(
                model = request,
                contentDescription = displayName,
                contentScale = ContentScale.Crop,
                onState = { state ->
                    loadFailed = state is AsyncImagePainter.State.Error
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    } else {
        val isBlocked = resolvedTarget.blockReason != null
        Box(
            modifier = sizedModifier
                .clip(shape)
                .background(MaterialTheme.colorScheme.secondaryContainer)
                .then(
                    if (isBlocked && onBlockedClick != null) Modifier.clickable { onBlockedClick() }
                    else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            MonogramFallback(
                initials = initials,
                showLockBadge = isBlocked,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun MonogramFallback(
    initials: String,
    modifier: Modifier = Modifier,
    showErrorBadge: Boolean = false,
    showLockBadge: Boolean = false
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSecondaryContainer
        )
        if (showErrorBadge || showLockBadge) {
            Surface(
                shape = CircleShape,
                color = if (showErrorBadge) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(3.dp)
                    .size(18.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (showErrorBadge) Icons.Rounded.BrokenImage else Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = if (showErrorBadge) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(11.dp)
                    )
                }
            }
        }
    }
}

private fun computeInitials(name: String): String {
    val parts = name.trim().split(' ').filter { it.isNotEmpty() }
    return when {
        parts.isEmpty() -> "?"
        parts.size == 1 -> parts.first().take(2).uppercase()
        else -> "${parts.first().first()}${parts.last().first()}".uppercase()
    }
}
