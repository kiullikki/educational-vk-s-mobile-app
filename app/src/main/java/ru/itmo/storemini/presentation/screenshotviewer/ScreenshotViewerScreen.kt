package ru.itmo.storemini.presentation.screenshotviewer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImagePainter
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import ru.itmo.storemini.R
import ru.itmo.storemini.presentation.theme.AppTheme

private val CounterTopPadding = 12.dp
private val CounterBlockHeight = 56.dp

@Composable
fun ScreenshotViewerScreen(
    urls: List<String>,
    index: Int,
    onPreviousClick: () -> Unit,
    onNextClick: () -> Unit,
    onCloseClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().statusBarsPadding()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onCloseClick) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(R.string.close),
                )
            }
        }
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            var imageAspect by remember { mutableStateOf<Float?>(null) }
            val photoHeight = imageAspect
                ?.let { minOf(maxWidth / it, maxHeight - CounterBlockHeight) }
                ?: (maxHeight - CounterBlockHeight)

            Column(Modifier.align(Alignment.Center)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(photoHeight),
                ) {
                    SubcomposeAsyncImage(
                        model = urls[index],
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        onState = { state ->
                            if (state is AsyncImagePainter.State.Success) {
                                val size = state.painter.intrinsicSize
                                if (size.width > 0f && size.height > 0f) {
                                    imageAspect = size.width / size.height
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        val painterState = painter.state
                        if (painterState is AsyncImagePainter.State.Error) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = stringResource(R.string.screenshot_load_error),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            SubcomposeAsyncImageContent()
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.Center)
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        NavChip(enabled = index > 0, onClick = onPreviousClick) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.previous_screenshot),
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        NavChip(enabled = index < urls.lastIndex, onClick = onNextClick) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = stringResource(R.string.next_screenshot),
                            )
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.screenshot_counter, index + 1, urls.size),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = CounterTopPadding),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}

@Composable
private fun NavChip(
    enabled: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 4.dp,
    ) {
        IconButton(onClick = onClick, enabled = enabled, content = content)
    }
}

@Preview
@Composable
private fun ScreenshotViewerScreenPreview() {
    AppTheme {
        ScreenshotViewerScreen(
            urls = listOf("1", "2", "3"),
            index = 1,
            onPreviousClick = {},
            onNextClick = {},
            onCloseClick = {},
        )
    }
}
